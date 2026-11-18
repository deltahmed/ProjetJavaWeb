package fr.projet.philo.commun;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Vérifie, à partir d'une TRACE d'événements, les propriétés du dîner :
 * <ul>
 *   <li><b>sûreté</b> : une fourchette n'est jamais utilisée par deux philosophes en même temps ;</li>
 *   <li><b>équité</b> : repas par philosophe, temps d'attente (HUNGRY → EATING), indice de Jain.</li>
 * </ul>
 * Limite : la sûreté est évaluée sur l'heure physique des événements (valide sur une même machine ou des horloges
 * synchronisées). Elle ne détecte que les chevauchements observables, pas ceux qui se produiraient entre deux événements.
 */
public final class InvariantChecker {

    private InvariantChecker() {
    }

    public record Violation(int fork, String first, String second, Instant at) {
    }

    private record Interval(String philosopher, Instant start, Instant end, List<Integer> forks) {
    }

    /** Intervalles [EATING, DONE] par philosophe, appariés dans l'ordre de Lamport. Un repas en cours reste ouvert. */
    private static List<Interval> intervals(Collection<PhilosopherEvent> events) {
        List<PhilosopherEvent> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparingLong(PhilosopherEvent::lamport));
        Map<String, PhilosopherEvent> open = new HashMap<>();
        List<Interval> result = new ArrayList<>();
        for (PhilosopherEvent e : sorted) {
            if (e.type() == EventType.EATING) {
                open.put(e.philosopherId(), e);
            } else if (e.type() == EventType.DONE && open.containsKey(e.philosopherId())) {
                PhilosopherEvent start = open.remove(e.philosopherId());
                result.add(new Interval(e.philosopherId(), start.physicalTime(), e.physicalTime(), start.forks()));
            }
        }
        open.values().forEach(s -> result.add(new Interval(s.philosopherId(), s.physicalTime(), Instant.MAX, s.forks())));
        return result;
    }

    public static List<Violation> safetyViolations(Collection<PhilosopherEvent> events) {
        List<Interval> all = intervals(events);
        List<Violation> violations = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                Interval a = all.get(i);
                Interval b = all.get(j);
                if (a.philosopher().equals(b.philosopher())) {
                    continue;
                }
                boolean overlap = a.start().isBefore(b.end()) && b.start().isBefore(a.end());
                if (!overlap) {
                    continue;
                }
                for (int fork : a.forks()) {
                    if (b.forks().contains(fork)) {
                        Instant at = a.start().isAfter(b.start()) ? a.start() : b.start();
                        violations.add(new Violation(fork, a.philosopher(), b.philosopher(), at));
                    }
                }
            }
        }
        return violations;
    }

    /** Nombre de repas terminés (DONE) par philosophe. */
    public static Map<String, Long> meals(Collection<PhilosopherEvent> events) {
        Map<String, Long> meals = new TreeMap<>();
        events.stream().filter(e -> e.type() == EventType.DONE).forEach(e -> meals.merge(e.philosopherId(), 1L, Long::sum));
        return meals;
    }

    /** Temps d'attente (HUNGRY → EATING) de chaque repas, par philosophe. */
    public static Map<String, List<Duration>> waitTimes(Collection<PhilosopherEvent> events) {
        List<PhilosopherEvent> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparingLong(PhilosopherEvent::lamport));
        Map<String, PhilosopherEvent> hungry = new HashMap<>();
        Map<String, List<Duration>> waits = new TreeMap<>();
        for (PhilosopherEvent e : sorted) {
            if (e.type() == EventType.HUNGRY) {
                hungry.put(e.philosopherId(), e);
            } else if (e.type() == EventType.EATING && hungry.containsKey(e.philosopherId())) {
                PhilosopherEvent h = hungry.remove(e.philosopherId());
                waits.computeIfAbsent(e.philosopherId(), k -> new ArrayList<>())
                        .add(Duration.between(h.physicalTime(), e.physicalTime()));
            }
        }
        return waits;
    }

    /**
     * Indice d'équité de Jain : (Σx)² / (n·Σx²). Vaut 1 si tout le monde est servi pareil, 1/n si un seul est servi.
     */
    public static double jainIndex(Collection<? extends Number> values) {
        if (values.isEmpty()) {
            return 1.0;
        }
        double sum = 0;
        double sumSquares = 0;
        for (Number v : values) {
            sum += v.doubleValue();
            sumSquares += v.doubleValue() * v.doubleValue();
        }
        return sumSquares == 0 ? 1.0 : (sum * sum) / (values.size() * sumSquares);
    }
}
