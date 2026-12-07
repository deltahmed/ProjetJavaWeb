package fr.projet.philo.etape33.web;

import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * Injection de pannes réseau pour les démonstrations : latence ajoutée et perte aléatoire des messages ENTRANTS.
 * Un message « perdu » reçoit un 503 : l'émetteur ne reçoit pas d'accusé et retransmettra (c'est exactement le cas
 * de la retransmission après perte). Aucune pause ni perte par défaut.
 */
@Component
public class FaultInjector {

    private volatile long latencyMs;
    private volatile double dropRate;

    public void latency(long ms) {
        this.latencyMs = Math.max(0, ms);
    }

    public void dropRate(double p) {
        this.dropRate = Math.min(1, Math.max(0, p));
    }

    public long latencyMs() {
        return latencyMs;
    }

    public double dropRate() {
        return dropRate;
    }

    /** @return false si le message doit être perdu. Applique la latence (thread virtuel : bloquer est peu coûteux). */
    public boolean admit() throws InterruptedException {
        if (latencyMs > 0) {
            Thread.sleep(latencyMs);
        }
        return dropRate <= 0 || ThreadLocalRandom.current().nextDouble() >= dropRate;
    }
}
