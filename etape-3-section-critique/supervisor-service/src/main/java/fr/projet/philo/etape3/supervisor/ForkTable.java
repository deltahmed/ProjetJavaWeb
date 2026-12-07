package fr.projet.philo.etape3.supervisor;

import java.util.Map;

/**
 * Table des fourchettes du superviseur. Le philosophe Pi a besoin de la paire {Fi, F(i+1) mod N}, réservée ou refusée
 * EN UNE SEULE OPÉRATION : c'est ce qui casse la condition « détention et attente » de Coffman, donc l'interblocage.
 * <p>
 * Trois implémentations, choisies par profil Spring :
 * {@code sans-verrou} (course), {@code avec-verrou} (section critique), {@code avec-verrou-equitable} (FIFO, sans famine).
 */
public interface ForkTable {

    /** @return true si la paire du philosophe est désormais réservée pour lui, false si elle est refusée. */
    boolean acquirePair(String philosopherId);

    /** Libère la paire du philosophe (sans effet sur une fourchette qu'il ne détient pas : pas de vol). */
    void releasePair(String philosopherId);

    /** Copie de l'état : fourchette → détenteur. */
    Map<Integer, String> snapshot();

    /** Nombre N de fourchettes. */
    int size();

    /**
     * INVARIANT DE SÛRETÉ vérifié par les tests : une fourchette a au plus un détenteur (garanti par la structure
     * de la table) ET la paire d'un philosophe est détenue en entier ou pas du tout. Lève {@link IllegalStateException}
     * si violé.
     */
    default void checkInvariants() {
        Map<Integer, String> owners = snapshot();
        int n = size();
        for (Map.Entry<Integer, String> e : owners.entrySet()) {
            int i = indexOf(e.getValue());
            int a = i;
            int b = (i + 1) % n;
            if (!e.getValue().equals(owners.get(a)) || !e.getValue().equals(owners.get(b))) {
                throw new IllegalStateException("Paire incohérente pour " + e.getValue() + " : " + owners);
            }
        }
    }

    /** « P3 » → 3. */
    static int indexOf(String philosopherId) {
        return Integer.parseInt(philosopherId.substring(1));
    }
}
