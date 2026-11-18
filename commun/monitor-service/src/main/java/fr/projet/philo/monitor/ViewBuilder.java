package fr.projet.philo.monitor;

import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.InvariantChecker;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.monitor.View.Alert;
import fr.projet.philo.monitor.View.ForkView;
import fr.projet.philo.monitor.View.PhilosopherView;
import fr.projet.philo.monitor.View.Segment;
import fr.projet.philo.monitor.View.Stats;
import fr.projet.philo.monitor.View.TokenView;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Fonction PURE : liste d'événements → vue du tableau de bord. Sans état, donc testable sans Spring.
 * <p>
 * Deux ordres sont utilisés, volontairement :
 * <ul>
 *   <li>l'<b>état d'un philosophe</b> suit son dernier événement au sens de Lamport (ordre propre au philosophe, fiable) ;</li>
 *   <li>le <b>détenteur d'une fourchette</b> replie les événements dans l'ordre de l'heure physique (même machine/Docker) ;
 *       c'est une approximation assumée : sans messages entre philosophes, Lamport ne suffit pas à ordonner un acquire
 *       d'un philosophe et un release d'un autre. Pour les jetons, la version (strictement croissante) donne un ordre exact.</li>
 * </ul>
 */
public final class ViewBuilder {

    static final long TIMELINE_WINDOW_MILLIS = 60_000;
    private static final int JOURNAL_SIZE = 60;

    private ViewBuilder() {
    }

    public static View build(List<PhilosopherEvent> arrival, String etape, String variante, long nowMillis,
                             List<String> persistentDeadlock) {
        List<PhilosopherEvent> byLamport = new ArrayList<>(arrival);
        byLamport.sort(Comparator.comparingLong(PhilosopherEvent::lamport).thenComparing(PhilosopherEvent::philosopherId));
        List<PhilosopherEvent> byTime = new ArrayList<>(arrival);
        byTime.sort(Comparator.comparing(PhilosopherEvent::physicalTime).thenComparingLong(PhilosopherEvent::lamport));

        Map<String, String> holders = new HashMap<>();      // fork -> philosophe
        Map<String, Integer> requested = new HashMap<>();   // philosophe -> fourchette demandée en attente
        for (PhilosopherEvent e : byTime) {
            switch (e.type()) {
                case EATING, FORK_ACQUIRED -> {
                    e.forks().forEach(f -> holders.put(String.valueOf(f), e.philosopherId()));
                    e.forks().forEach(f -> requested.remove(e.philosopherId(), f));
                }
                case DONE, FORK_RELEASED -> e.forks().forEach(f -> holders.remove(String.valueOf(f), e.philosopherId()));
                case FORK_REQUESTED -> e.forks().stream().findFirst().ifPresent(f -> requested.put(e.philosopherId(), f));
                default -> { }
            }
            if (e.type() == EventType.DONE) {
                requested.remove(e.philosopherId());
            }
        }

        List<PhilosopherView> philosophers = philosophers(byLamport, nowMillis);
        List<ForkView> forks = forks(byLamport, holders);
        Stats stats = stats(arrival);
        return new View(etape, variante, nowMillis, philosophers, forks, tokens(arrival), stats,
                alerts(arrival, persistentDeadlock),
                byLamport.subList(Math.max(0, byLamport.size() - JOURNAL_SIZE), byLamport.size()).reversed(),
                timeline(byLamport, nowMillis));
    }

    /** Graphe d'attente courant : philosophe → philosophe dont il attend une fourchette. */
    public static Map<String, String> waitsFor(List<PhilosopherEvent> arrival) {
        List<PhilosopherEvent> byTime = new ArrayList<>(arrival);
        byTime.sort(Comparator.comparing(PhilosopherEvent::physicalTime).thenComparingLong(PhilosopherEvent::lamport));
        Map<Integer, String> holders = new HashMap<>();
        Map<String, Integer> requested = new HashMap<>();
        for (PhilosopherEvent e : byTime) {
            switch (e.type()) {
                case EATING, FORK_ACQUIRED -> e.forks().forEach(f -> {
                    holders.put(f, e.philosopherId());
                    requested.remove(e.philosopherId(), f);
                });
                case DONE, FORK_RELEASED -> e.forks().forEach(f -> holders.remove(f, e.philosopherId()));
                case FORK_REQUESTED -> e.forks().stream().findFirst().ifPresent(f -> requested.put(e.philosopherId(), f));
                default -> { }
            }
            if (e.type() == EventType.DONE) {
                requested.remove(e.philosopherId());
            }
        }
        Map<String, String> waits = new TreeMap<>();
        requested.forEach((p, f) -> {
            String holder = holders.get(f);
            if (holder != null && !holder.equals(p)) {
                waits.put(p, holder);
            }
        });
        return waits;
    }

    private static List<PhilosopherView> philosophers(List<PhilosopherEvent> byLamport, long now) {
        Map<String, PhilosopherEvent> last = new TreeMap<>();
        Map<String, Long> meals = InvariantChecker.meals(byLamport);
        for (PhilosopherEvent e : byLamport) {
            if (e.type() == EventType.HUNGRY || e.type() == EventType.EATING || e.type() == EventType.DONE
                    || e.type() == EventType.THINKING) {
                last.put(e.philosopherId(), e);
            }
        }
        List<PhilosopherView> views = new ArrayList<>();
        last.forEach((id, e) -> {
            String state = switch (e.type()) {
                case HUNGRY -> "HUNGRY";
                case EATING -> "EATING";
                default -> "THINKING";
            };
            long waiting = e.type() == EventType.HUNGRY ? Math.max(0, now - e.physicalTime().toEpochMilli()) : 0;
            views.add(new PhilosopherView(id, state, e.lamport(), meals.getOrDefault(id, 0L), waiting));
        });
        return views;
    }

    private static List<ForkView> forks(List<PhilosopherEvent> events, Map<String, String> holders) {
        int max = -1;
        for (PhilosopherEvent e : events) {
            for (int f : e.forks()) {
                max = Math.max(max, f);
            }
        }
        List<ForkView> forks = new ArrayList<>();
        for (int f = 0; f <= max; f++) {
            forks.add(new ForkView(f, holders.get(String.valueOf(f))));
        }
        return forks;
    }

    /** Jeton d'une fourchette : on garde l'événement de plus grande version (RECEIVED l'emporte sur SENT à version égale). */
    private static List<TokenView> tokens(List<PhilosopherEvent> events) {
        Map<Integer, TokenView> best = new TreeMap<>();
        Map<Integer, Integer> rank = new HashMap<>();
        for (PhilosopherEvent e : events) {
            if (e.type() != EventType.TOKEN_SENT && e.type() != EventType.TOKEN_RECEIVED || e.forks().isEmpty()) {
                continue;
            }
            int fork = e.forks().get(0);
            long version = parseLong(e.details().get("version"));
            int r = e.type() == EventType.TOKEN_RECEIVED ? 1 : 0;
            TokenView current = best.get(fork);
            if (current == null || version > current.version() || (version == current.version() && r > rank.get(fork))) {
                boolean received = e.type() == EventType.TOKEN_RECEIVED;
                best.put(fork, new TokenView(fork, received ? e.philosopherId() : e.details().get("to"), version,
                        received ? "HELD" : "TRANSIT"));
                rank.put(fork, r);
            }
        }
        return new ArrayList<>(best.values());
    }

    private static Stats stats(List<PhilosopherEvent> events) {
        Map<String, Long> meals = InvariantChecker.meals(events);
        List<Long> waits = new ArrayList<>();
        InvariantChecker.waitTimes(events).values().forEach(list -> list.forEach(d -> waits.add(d.toMillis())));
        long totalMeals = meals.values().stream().mapToLong(Long::longValue).sum();
        long messages = 0;
        for (PhilosopherEvent e : events) {
            if (e.type() == EventType.REQUEST_BROADCAST) {
                messages += Math.max(1, parseLong(e.details().get("messages")));
            } else if (e.type() == EventType.TOKEN_SENT) {
                messages++;
            }
        }
        double avg = waits.stream().mapToLong(Long::longValue).average().orElse(0);
        long max = waits.stream().mapToLong(Long::longValue).max().orElse(0);
        return new Stats(events.size(), totalMeals, meals, avg, max, InvariantChecker.jainIndex(meals.values()),
                totalMeals == 0 ? 0 : (double) messages / totalMeals);
    }

    private static List<Alert> alerts(List<PhilosopherEvent> events, List<String> deadlock) {
        List<Alert> alerts = new ArrayList<>();
        InvariantChecker.safetyViolations(events).stream().limit(10).forEach(v -> alerts.add(new Alert("SAFETY",
                "Fourchette " + v.fork() + " utilisée en même temps par " + v.first() + " et " + v.second())));
        if (!deadlock.isEmpty()) {
            alerts.add(new Alert("DEADLOCK", "Interblocage : cycle d'attente " + String.join(" → ", deadlock)
                    + " → " + deadlock.get(0)));
        }
        return alerts;
    }

    private static Map<String, List<Segment>> timeline(List<PhilosopherEvent> byLamport, long now) {
        Map<String, List<Segment>> result = new TreeMap<>();
        Map<String, Segment> open = new HashMap<>();
        long windowStart = now - TIMELINE_WINDOW_MILLIS;
        for (PhilosopherEvent e : byLamport) {
            String state = switch (e.type()) {
                case HUNGRY -> "HUNGRY";
                case EATING -> "EATING";
                case DONE -> "THINKING";
                default -> null;
            };
            if (state == null) {
                continue;
            }
            long t = e.physicalTime().toEpochMilli();
            Segment prev = open.get(e.philosopherId());
            if (prev != null) {
                close(result, e.philosopherId(), prev, t, windowStart);
            }
            open.put(e.philosopherId(), new Segment(state, t, -1));
        }
        open.forEach((id, s) -> close(result, id, s, now, windowStart));
        return result;
    }

    private static void close(Map<String, List<Segment>> result, String id, Segment s, long end, long windowStart) {
        if (end >= windowStart) {
            result.computeIfAbsent(id, k -> new ArrayList<>())
                    .add(new Segment(s.state(), Math.max(s.startMillis(), windowStart), end));
        }
    }

    private static long parseLong(String s) {
        try {
            return s == null ? 0 : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static String describe(Duration d) {
        return d.toMillis() + " ms";
    }
}
