package fr.projet.philo.etape2.philosopher;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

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

    @Bean
    Philosopher philosopher(PhilosopherProperties p, EventEmitter emitter) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(2000);
        RestClient supervisor = RestClient.builder().baseUrl(p.supervisorUrl()).requestFactory(factory).build();
        NaiveSupervisorForkAccess forks = new NaiveSupervisorForkAccess(supervisor, emitter, p.id(), p.leftFork(),
                p.rightFork(), p.delayBetweenForksMs(), p.pollMs(), Sleeper.REAL);
        Durations durations = new Durations(p.minThinkMs(), p.maxThinkMs(), p.minEatMs(), p.maxEatMs());
        return new Philosopher(p.id(), emitter, forks, new java.util.Random(p.seed() * 31 + p.id().hashCode()),
                Sleeper.REAL, durations);
    }
}
