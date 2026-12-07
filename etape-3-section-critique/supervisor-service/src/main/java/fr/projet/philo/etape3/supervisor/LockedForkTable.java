package fr.projet.philo.etape3.supervisor;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * VARIANTE « avec-verrou » : « vérifier » et « réserver » forment une SECTION CRITIQUE protégée par un
 * {@link ReentrantLock}. Un seul thread à la fois y entre ; la fenêtre de course disparaît (même si on la garde pour le
 * prouver). Le verrou donne aussi la visibilité mémoire (<i>happens-before</i> entre {@code unlock} et le {@code lock} suivant).
 * <p>
 * {@code tryLock} avec délai plutôt que {@code lock()} : un thread ne reste pas bloqué indéfiniment ; en cas d'échec la
 * demande est simplement refusée (le philosophe réessaiera).
 * <p>
 * Limite fondamentale : ce verrou ne vaut que DANS UNE SEULE JVM. Deux répliques du superviseur ont chacune leur
 * verrou et leur table : voir FailleDeuxRepliquesTest. D'où les étapes 3.3 et 3.4.
 */
@Component
@Profile("avec-verrou")
public class LockedForkTable implements ForkTable {

    private final Map<Integer, String> owners = new HashMap<>();   // protégée par `lock`
    private final ReentrantLock lock = new ReentrantLock();
    private final int n;
    private final long raceWindowMs;
    private final long lockTimeoutMs;

    public LockedForkTable(@Value("${supervisor.forks:5}") int n, @Value("${supervisor.race-window-ms:5}") long raceWindowMs,
                           @Value("${supervisor.lock-timeout-ms:1000}") long lockTimeoutMs) {
        this.n = n;
        this.raceWindowMs = raceWindowMs;
        this.lockTimeoutMs = lockTimeoutMs;
    }

    @Override
    public boolean acquirePair(String philosopherId) {
        int a = ForkTable.indexOf(philosopherId);
        int b = (a + 1) % n;
        if (!tryLock()) {
            return false;
        }
        try {   // ---- SECTION CRITIQUE : vérifier + réserver sont indivisibles ----
            if (philosopherId.equals(owners.get(a)) && philosopherId.equals(owners.get(b))) {
                return true;                                        // déjà détenue : idempotent
            }
            if (!owners.containsKey(a) && !owners.containsKey(b)) {
                pause();
                owners.put(a, philosopherId);
                owners.put(b, philosopherId);
                return true;
            }
            return false;
        } finally {
            lock.unlock();                                          // toujours rendu, même sur exception
        }
    }

    @Override
    public void releasePair(String philosopherId) {
        if (!tryLock()) {
            throw new IllegalStateException("verrou indisponible");
        }
        try {
            int a = ForkTable.indexOf(philosopherId);
            owners.remove(a, philosopherId);                        // ne retire que ce que le philosophe détient
            owners.remove((a + 1) % n, philosopherId);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Map<Integer, String> snapshot() {
        lock.lock();
        try {
            return new TreeMap<>(owners);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public int size() {
        return n;
    }

    private boolean tryLock() {
        try {
            return lock.tryLock(lockTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void pause() {
        if (raceWindowMs > 0) {
            try {
                Thread.sleep(raceWindowMs);   // dans la section critique : la course ne peut plus se produire
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
