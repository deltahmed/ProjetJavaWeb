package fr.projet.philo.monitor;

import fr.projet.philo.commun.PhilosopherEvent;
import java.util.List;
import java.util.Map;

/** Vue complète envoyée au tableau de bord. Tout est calculé côté serveur à partir des événements. */
public record View(String etape, String variante, long serverTimeMillis, List<PhilosopherView> philosophers,
                   List<ForkView> forks, List<TokenView> tokens, Stats stats, List<Alert> alerts,
                   List<PhilosopherEvent> journal, Map<String, List<Segment>> timeline) {

    public record PhilosopherView(String id, String state, long lamport, long meals, long waitingMillis) {
    }

    /** holder = null si la fourchette est libre. */
    public record ForkView(int id, String holder) {
    }

    /** state = HELD (détenu), TRANSIT (en cours de transfert). */
    public record TokenView(int fork, String holder, long version, String state) {
    }

    public record Stats(long events, long meals, Map<String, Long> mealsByPhilosopher, double avgWaitMillis,
                        long maxWaitMillis, double jainIndex, double messagesPerMeal) {
    }

    /** type = SAFETY ou DEADLOCK. */
    public record Alert(String type, String message) {
    }

    /** Intervalle d'un état d'un philosophe (pour la frise chronologique), en ms depuis l'epoch. */
    public record Segment(String state, long startMillis, long endMillis) {
    }
}
