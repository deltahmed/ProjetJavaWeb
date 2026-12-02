package fr.projet.philo.etape6;

import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.InvariantChecker;
import fr.projet.philo.commun.PhilosopherEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Analyse hors ligne d'une trace (GET /api/trace.json) : violations de sûreté, temps d'attente, équité, messages par repas.
 * Usage : {@code java -cp ... fr.projet.philo.etape6.TraceAnalyzer trace.json}
 */
public final class TraceAnalyzer {

    public record Report(int events, Map<String, Long> meals, int violations, List<String> violationDetails,
                         double avgWaitMs, long maxWaitMs, double jain, double messagesPerMeal) {
    }

    private TraceAnalyzer() {
    }

    public static Report analyze(List<PhilosopherEvent> events) {
        Map<String, Long> meals = new TreeMap<>(InvariantChecker.meals(events));
        var violations = InvariantChecker.safetyViolations(events);
        List<Long> waits = new ArrayList<>();
        InvariantChecker.waitTimes(events).values().forEach(l -> l.forEach(d -> waits.add(d.toMillis())));
        long totalMeals = meals.values().stream().mapToLong(Long::longValue).sum();
        long messages = 0;
        for (PhilosopherEvent e : events) {
            if (e.type() == EventType.REQUEST_BROADCAST) {
                messages += Long.parseLong(e.details().getOrDefault("messages", "1"));
            } else if (e.type() == EventType.TOKEN_SENT) {
                messages++;
            }
        }
        return new Report(events.size(), meals, violations.size(),
                violations.stream().limit(10).map(v -> "fourchette " + v.fork() + " : " + v.first() + " / " + v.second()).toList(),
                waits.stream().mapToLong(Long::longValue).average().orElse(0),
                waits.stream().mapToLong(Long::longValue).max().orElse(0),
                InvariantChecker.jainIndex(meals.values()), totalMeals == 0 ? 0 : (double) messages / totalMeals);
    }

    public static Report analyze(Path traceJson) throws IOException {
        List<PhilosopherEvent> events = JsonMapper.builder().build().readValue(Files.readString(traceJson),
                new TypeReference<List<PhilosopherEvent>>() { });
        return analyze(events);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            System.err.println("usage : TraceAnalyzer <trace.json>");
            System.exit(2);
        }
        Report r = analyze(Path.of(args[0]));
        System.out.printf("événements=%d repas=%s%nviolations de sûreté=%d %s%nattente moyenne=%.0f ms, max=%d ms%nJain=%.4f, messages/repas=%.1f%n",
                r.events(), r.meals(), r.violations(), r.violationDetails(), r.avgWaitMs(), r.maxWaitMs(), r.jain(), r.messagesPerMeal());
        System.exit(r.violations() == 0 ? 0 : 1);
    }

}
