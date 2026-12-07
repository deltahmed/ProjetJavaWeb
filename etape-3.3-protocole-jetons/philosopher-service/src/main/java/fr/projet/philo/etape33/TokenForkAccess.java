package fr.projet.philo.etape33;

import fr.projet.philo.commun.ForkAccess;
import fr.projet.philo.etape33.node.ProtocolNode;
import java.util.List;

/** ÉTAPE 4 : les fourchettes s'obtiennent par le protocole de jetons, sans aucun superviseur central. */
public class TokenForkAccess implements ForkAccess {

    private final ProtocolNode node;

    public TokenForkAccess(ProtocolNode node) {
        this.node = node;
    }

    @Override
    public void acquire() throws InterruptedException {
        node.acquire();
    }

    @Override
    public List<Integer> forks() {
        return node.forks();
    }

    @Override
    public void release() {
        node.release();
    }
}
