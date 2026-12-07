package fr.projet.philo.etape3.supervisor;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * VARIANTE « sans-verrou » : la paire est acquise en une seule REQUÊTE, mais pas en une seule opération ATOMIQUE.
 * « Vérifier que les deux sont libres » puis « réserver les deux » sont séparés par une fenêtre de course : deux
 * philosophes voisins peuvent chacun voir la fourchette commune libre, et tous deux être servis. C'est une violation
 * de l'exclusion mutuelle (sûreté), observable sur le dashboard comme alerte SAFETY.
 */
@Component
@Profile("sans-verrou")
public class UnsafeForkTable implements ForkTable {

    private final Map<Integer, String> owners = new HashMap<>();   // volontairement non synchronisée
    private final int n;
    private final long raceWindowMs;

    public UnsafeForkTable(@Value("${supervisor.forks:5}") int n, @Value("${supervisor.race-window-ms:5}") long raceWindowMs) {
        this.n = n;
        this.raceWindowMs = raceWindowMs;
    }

    @Override
    public boolean acquirePair(String philosopherId) {
        int a = ForkTable.indexOf(philosopherId);
        int b = (a + 1) % n;
        if (!owners.containsKey(a) && !owners.containsKey(b)) {   // 1. vérifier
            pause();                                              //    fenêtre de course
            owners.put(a, philosopherId);                         // 2. réserver
            owners.put(b, philosopherId);
            return true;
        }
        return false;
    }

    @Override
    public void releasePair(String philosopherId) {
        int a = ForkTable.indexOf(philosopherId);
        owners.remove(a, philosopherId);
        owners.remove((a + 1) % n, philosopherId);
    }

    @Override
    public Map<Integer, String> snapshot() {
        return new TreeMap<>(owners);
    }

    @Override
    public int size() {
        return n;
    }

    private void pause() {
        if (raceWindowMs > 0) {
            try {
                Thread.sleep(raceWindowMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
