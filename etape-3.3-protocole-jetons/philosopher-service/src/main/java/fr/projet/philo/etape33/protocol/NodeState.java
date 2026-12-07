package fr.projet.philo.etape33.protocol;

import java.util.Map;
import java.util.Set;

/**
 * État COMPLET et IMMUTABLE d'un nœud. Le moteur est une fonction pure {@code (NodeState, Input) → (NodeState, Effect*)}.
 *
 * @param held      jetons détenus : fourchette → (version, dernières demandes servies)
 * @param versions  plus grande version vue de chaque jeton, détenu ou non (filtre les doublons et versions périmées)
 * @param served    dernier état connu des demandes servies, par fourchette (copié du dernier jeton vu)
 * @param inTransit jetons envoyés et non encore acquittés (à retransmettre)
 * @param locked    jetons que je garde pour mon repas : je ne les cède JAMAIS
 * @param pending   demandes mémorisées : fourchette → (demandeur → horodatage)
 */
public record NodeState(int id, int n, long lamport, Phase phase, long ts, int seq, int a, int b, int stage,
                        Map<Integer, TokenInfo> held, Map<Integer, Long> versions,
                        Map<Integer, Map<Integer, Long>> served, Map<Integer, Transit> inTransit,
                        Set<Integer> locked, Map<Integer, Map<Integer, Long>> pending,
                        long requestsSent, long tokensSent, long ignored, long meals) {

    public enum Phase { IDLE, WAITING, EATING }

    public record TokenInfo(long version, Map<Integer, Long> lastServed) {
    }

    public record Transit(int to, long version, Map<Integer, Long> lastServed) {
    }

    /** Au départ, Pi détient le jeton de SA fourchette Fi (version 0). */
    public static NodeState initial(int id, int n) {
        return new NodeState(id, n, 0, Phase.IDLE, 0, 0, -1, -1, 0,
                Map.of(id, new TokenInfo(0, Map.of())), Map.of(id, 0L), Map.of(), Map.of(), Set.of(), Map.of(),
                0, 0, 0, 0);
    }

    public NodeState withLamport(long value) {
        return new NodeState(id, n, value, phase, ts, seq, a, b, stage, held, versions, served, inTransit, locked, pending,
                requestsSent, tokensSent, ignored, meals);
    }

    /** Nombre de demandes mémorisées par fourchette : mesure la contention pour {@link AttributionStrategy}. */
    public Map<Integer, Integer> demand() {
        Map<Integer, Integer> d = new java.util.TreeMap<>();
        pending.forEach((fork, byRequester) -> d.put(fork, byRequester.size()));
        return d;
    }

    /**
     * INVARIANTS de sûreté d'un nœud (vérifiés par les tests après chaque pas) :
     * un jeton est détenu OU en transit, jamais les deux ; un jeton verrouillé est détenu ; qui mange détient et
     * verrouille ses deux jetons ; la version d'un jeton détenu est la plus grande vue.
     */
    public void checkInvariants() {
        for (int k : held.keySet()) {
            check(!inTransit.containsKey(k), "jeton " + k + " à la fois détenu et en transit");
            check(held.get(k).version() == versions.getOrDefault(k, -1L), "version incohérente pour " + k);
        }
        for (int k : locked) {
            check(held.containsKey(k), "jeton verrouillé mais non détenu : " + k);
        }
        if (phase == Phase.EATING) {
            check(locked.contains(a) && locked.contains(b), "mange sans détenir ses deux jetons");
        }
    }

    private void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("P" + id + " : " + message + " — " + this);
        }
    }
}
