package fr.projet.philo.etape34;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import java.time.Clock;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.CuratorFrameworkFactory;
import org.apache.curator.retry.ExponentialBackoffRetry;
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
    CuratorFramework curator(PhilosopherProperties p) {
        CuratorFramework client = CuratorFrameworkFactory.builder().connectString(p.zkConnect())
                .sessionTimeoutMs(p.sessionTimeoutMs()).connectionTimeoutMs(5000)
                .retryPolicy(new ExponentialBackoffRetry(200, 10)).build();
        client.start();
        return client;
    }

    @Bean
    ZkForkAccess forkAccess(PhilosopherProperties p, CuratorFramework client, EventEmitter emitter) {
        return new ZkForkAccess(client, emitter, p.total(), p.index(), AttributionStrategy.byName(p.strategy()),
                new java.util.Random(p.seed() * 31 + p.index()), p.lockMode(), p.lockTimeoutMs());
    }

    @Bean
    Philosopher philosopher(PhilosopherProperties p, EventEmitter emitter, ZkForkAccess access) {
        return new Philosopher(p.id(), emitter, access, new java.util.Random(p.seed() + p.index()), Sleeper.REAL,
                new Durations(p.minThinkMs(), p.maxThinkMs(), p.minEatMs(), p.maxEatMs()));
    }
}
