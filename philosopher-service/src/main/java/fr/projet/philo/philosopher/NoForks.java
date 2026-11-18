package fr.projet.philo.philosopher;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Étape 1 : philosophes gâtés, aucune fourchette à attendre. Mode par défaut. */
@Component
@ConditionalOnProperty(name = "philosopher.mode", havingValue = "none", matchIfMissing = true)
public class NoForks implements ForkAccess {
    @Override
    public void acquire() {
    }

    @Override
    public void release() {
    }
}
