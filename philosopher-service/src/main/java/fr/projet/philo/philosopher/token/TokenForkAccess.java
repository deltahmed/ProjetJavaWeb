package fr.projet.philo.philosopher.token;

import fr.projet.philo.common.LamportClock;
import fr.projet.philo.philosopher.ForkAccess;
import fr.projet.philo.philosopher.PhilosopherProperties;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** ÉTAPE 4 : accès aux fourchettes par le protocole de jetons, sans aucun superviseur central. */
@Component
@ConditionalOnProperty(name = "philosopher.mode", havingValue = "token")
public class TokenForkAccess implements ForkAccess, DisposableBean {

    private final TokenNode node;
    private final HttpTransport transport;
    private final PhilosopherProperties props;
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor();
    private final Random random = new Random();

    public TokenForkAccess(PhilosopherProperties props, LamportClock clock) {
        this.props = props;
        this.transport = new HttpTransport(props.peers());
        this.node = new TokenNode(props.id(), props.total(), transport, clock);
        ticker.scheduleWithFixedDelay(node::retransmit, props.retransmitMs(), props.retransmitMs(), TimeUnit.MILLISECONDS);
    }

    public TokenNode node() {
        return node;
    }

    @Override
    public void acquire() throws InterruptedException {
        int x;
        int y;
        if ("random".equals(props.pairRule())) { // deux fourchettes quelconques
            x = random.nextInt(props.total());
            do {
                y = random.nextInt(props.total());
            } while (y == x);
        } else {                                  // anneau : la mienne et celle du voisin
            x = props.firstFork();
            y = props.secondFork();
        }
        node.acquire(x, y);
    }

    @Override
    public void release() {
        node.release();
    }

    @Override
    public void destroy() {
        ticker.shutdownNow();
        transport.close();
    }
}
