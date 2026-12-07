package fr.projet.philo.etape33;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import fr.projet.philo.etape33.node.HttpTransport;
import fr.projet.philo.etape33.node.ProtocolNode;
import fr.projet.philo.etape33.protocol.AttributionStrategy;
import java.time.Clock;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PhilosopherConfig {

    @Bean(destroyMethod = "close")
    HttpEventPublisher publisher(PhilosopherProperties p) {
        return new HttpEventPublisher(p.monitorUrl(), 10_000);
    }

    @Bean
    EventEmitter emitter(PhilosopherProperties p, HttpEventPublisher publisher) {
        return new EventEmitter(p.id(), new LamportClock(), publisher, Clock.systemUTC());
    }

    @Bean(destroyMethod = "close")
    HttpTransport transport(PhilosopherProperties p) {
        return new HttpTransport(p.index(), p.peers(), p.maxRetries());
    }

    @Bean(destroyMethod = "close")
    ProtocolNode protocolNode(PhilosopherProperties p, HttpTransport transport, EventEmitter emitter) {
        RandomGenerator random = new java.util.Random(p.seed() * 31 + p.index());
        return new ProtocolNode(p.index(), p.total(), transport, emitter, AttributionStrategy.byName(p.strategy()), random,
                p.retransmitMs());
    }

    @Bean
    Philosopher philosopher(PhilosopherProperties p, EventEmitter emitter, ProtocolNode node) {
        Durations durations = new Durations(p.minThinkMs(), p.maxThinkMs(), p.minEatMs(), p.maxEatMs());
        return new Philosopher(p.id(), emitter, new TokenForkAccess(node), new java.util.Random(p.seed() + p.index()),
                Sleeper.REAL, durations);
    }
}
