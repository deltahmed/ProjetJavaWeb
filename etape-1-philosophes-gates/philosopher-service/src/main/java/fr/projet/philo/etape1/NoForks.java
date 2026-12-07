package fr.projet.philo.etape1;

import fr.projet.philo.commun.ForkAccess;
import java.util.List;

/**
 * Philosophes « gâtés » : chacun a ses propres couverts, il n'y a AUCUNE ressource partagée. {@code acquire} rend
 * la main immédiatement : plusieurs philosophes mangent donc en même temps, sans coordination.
 */
public class NoForks implements ForkAccess {
    @Override
    public void acquire() {
    }

    @Override
    public List<Integer> forks() {
        return List.of();
    }

    @Override
    public void release() {
    }
}
