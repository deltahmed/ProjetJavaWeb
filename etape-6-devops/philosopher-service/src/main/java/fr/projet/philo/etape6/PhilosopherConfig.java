package fr.projet.philo.etape6;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventPublisher;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.KafkaEventPublisher;
import io.micrometer.core.instrument.MeterRegistry;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import fr.projet.philo.etape6.node.HttpTransport;
import fr.projet.philo.etape6.node.ProtocolNode;
import fr.projet.philo.etape6.protocol.AttributionStrategy;
import java.time.Clock;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PhilosopherConfig {

    /** Événements vers le moniteur : HTTP (étapes 1-5) ou Kafka (étape 6), derrière la même interface EventPublisher. */
    @Bean(destroyMethod = "close")
    AutoCloseable rawPublisher(PhilosopherProperties p) {
        return "kafka".equals(p.events()) ? new KafkaEventPublisher(p.kafkaBootstrap())
                : new HttpEventPublisher(p.monitorUrl(), 10_000);
    }

    @Bean
    MetricsEventPublisher publisher(PhilosopherProperties p, AutoCloseable rawPublisher, MeterRegistry registry) {
        return new MetricsEventPublisher((EventPublisher) rawPublisher, registry, p.id());
    }

    @Bean
    EventEmitter emitter(PhilosopherProperties p, MetricsEventPublisher publisher) {
        return new EventEmitter(p.id(), new LamportClock(), publisher, Clock.systemUTC());
    }

    @Bean(destroyMethod = "close")
    HttpTransport transport(PhilosopherProperties p) {
        return new HttpTransport(p.index(), p.peers(), p.maxRetries());
    }

    @Bean(destroyMethod = "close")
    ProtocolNode protocolNode(PhilosopherProperties p, HttpTransport transport, EventEmitter emitter,
                              MetricsEventPublisher metrics) {
        RandomGenerator random = new java.util.Random(p.seed() * 31 + p.index());
        ProtocolNode node = new ProtocolNode(p.index(), p.total(), transport, emitter,
                AttributionStrategy.byName(p.strategy()), random, p.retransmitMs());
        node.onRetransmission(metrics::retransmission);
        return node;
    }

    @Bean
    Philosopher philosopher(PhilosopherProperties p, EventEmitter emitter, ProtocolNode node) {
        Durations durations = new Durations(p.minThinkMs(), p.maxThinkMs(), p.minEatMs(), p.maxEatMs());
        return new Philosopher(p.id(), emitter, new TokenForkAccess(node), new java.util.Random(p.seed() + p.index()),
                Sleeper.REAL, durations);
    }
}
