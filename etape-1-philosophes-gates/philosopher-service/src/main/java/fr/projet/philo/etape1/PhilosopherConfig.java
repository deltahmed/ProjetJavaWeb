package fr.projet.philo.etape1;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import java.time.Clock;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Assemble le philosophe en injectant horloge physique, aléatoire à graine, attente et publication. */
@Configuration
public class PhilosopherConfig {

    @Bean(destroyMethod = "close")
    HttpEventPublisher publisher(PhilosopherProperties p) {
        return new HttpEventPublisher(p.monitorUrl(), 10_000);
    }

    @Bean
    Philosopher philosopher(PhilosopherProperties p, HttpEventPublisher publisher) {
        EventEmitter emitter = new EventEmitter(p.id(), new LamportClock(), publisher, Clock.systemUTC());
        // La graine est mélangée à l'id : deux philosophes avec la même graine globale n'ont pas la même suite de durées.
        RandomGenerator random = new java.util.Random(p.seed() * 31 + p.id().hashCode());
        Durations durations = new Durations(p.minThinkMs(), p.maxThinkMs(), p.minEatMs(), p.maxEatMs());
        return new Philosopher(p.id(), emitter, new NoForks(), random, Sleeper.REAL, durations);
    }
}
