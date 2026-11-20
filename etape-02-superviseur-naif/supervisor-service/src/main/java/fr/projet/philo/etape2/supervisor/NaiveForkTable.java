package fr.projet.philo.etape2.supervisor;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * État des fourchettes du superviseur NAÏF. Tout y est volontairement défectueux (c'est l'objet de l'étape 2) :
 * <ul>
 *   <li>une {@link HashMap} ORDINAIRE, non synchronisée, accédée par plusieurs threads du serveur web : ni atomicité,
 *       ni visibilité garanties (modèle mémoire Java : aucun <i>happens-before</i> entre deux threads) ;</li>
 *   <li>{@code acquire} fait « vérifier puis écrire » sans atomicité (TOCTOU) ; la fenêtre entre les deux est
 *       élargie par {@code supervisor.race-window-ms} pour rendre la course reproductible ;</li>
 *   <li>{@code release} ne vérifie pas QUI libère : n'importe qui peut voler une fourchette ;</li>
 *   <li>aucun bail (lease) : une fourchette détenue par un philosophe en panne est perdue pour toujours ;</li>
 *   <li>aucune file d'attente : aucune équité, la famine est possible.</li>
 * </ul>
 * Le superviseur ne vérifie pas non plus que le philosophe détient l'autre fourchette : aucun contrôle global.
 */
@Component
public class NaiveForkTable {

    /** fourchette → identifiant du détenteur (absente = libre). Volontairement non thread-safe. */
    private final Map<Integer, String> owners = new HashMap<>();
    private final long raceWindowMs;

    public NaiveForkTable(@Value("${supervisor.race-window-ms:0}") long raceWindowMs) {
        this.raceWindowMs = raceWindowMs;
    }

    public boolean isAvailable(int fork) {
        return !owners.containsKey(fork);
    }

    /** Vérifier PUIS écrire, sans atomicité : deux threads peuvent tous deux voir « libre » et tous deux « réussir ». */
    public boolean acquire(int fork, String philosopherId) {
        if (!owners.containsKey(fork)) {          // 1. vérifier
            pauseRaceWindow();                    //    (un autre thread peut passer ici)
            owners.put(fork, philosopherId);      // 2. écrire
            return true;
        }
        return false;
    }

    /** Libère sans contrôler le détenteur (faille : libération par un non-détenteur). */
    public void release(int fork, String philosopherId) {
        owners.remove(fork);
    }

    /** Copie triée de l'état, pour l'API. */
    public Map<Integer, String> snapshot() {
        return new TreeMap<>(owners);
    }

    private void pauseRaceWindow() {
        if (raceWindowMs > 0) {
            try {
                Thread.sleep(raceWindowMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
