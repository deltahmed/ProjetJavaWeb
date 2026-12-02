package fr.projet.philo.etape3.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import fr.projet.philo.etape3.supervisor.SupervisorApplication;
import fr.projet.philo.monitor.MonitorApplication;
import fr.projet.philo.monitor.View;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.client.RestClient;

/**
 * Intégration bout en bout, variante AVEC verrou : 5 philosophes, un superviseur, un moniteur. Tout le monde mange,
 * le moniteur ne signale ni violation de sûreté ni interblocage.
 */
@Tag("integration")
class PairVariantsIT {

    private View run(String profile, int seconds) throws Exception {
        try (ConfigurableApplicationContext monitor = new SpringApplicationBuilder(MonitorApplication.class)
                .run(java.util.stream.Stream.of("server.port=0").map(x -> "--" + x).toArray(String[]::new));
             ConfigurableApplicationContext supervisor = new SpringApplicationBuilder(SupervisorApplication.class)
                     .profiles(profile).run(java.util.stream.Stream.of("server.port=0", "supervisor.race-window-ms=2").map(x -> "--" + x).toArray(String[]::new))) {
            String monitorUrl = "http://localhost:" + monitor.getEnvironment().getProperty("local.server.port");
            String supervisorUrl = "http://localhost:" + supervisor.getEnvironment().getProperty("local.server.port");
            List<Thread> threads = new ArrayList<>();
            List<HttpEventPublisher> publishers = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                String id = "P" + i;
                HttpEventPublisher pub = new HttpEventPublisher(monitorUrl, 5000);
                publishers.add(pub);
                EventEmitter emitter = new EventEmitter(id, new LamportClock(), pub, Clock.systemUTC());
                PairForkAccess access = new PairForkAccess(RestClient.create(supervisorUrl), emitter, id, i, (i + 1) % 5, 5,
                        Sleeper.REAL);
                Philosopher p = new Philosopher(id, emitter, access, new Random(i), Sleeper.REAL, new Durations(1, 10, 10, 30));
                threads.add(Thread.ofVirtual().start(() -> {
                    try {
                        p.runForever();
                    } catch (InterruptedException ignored) {
                    }
                }));
            }
            RestClient client = RestClient.create(monitorUrl);
            await().atMost(Duration.ofSeconds(seconds)).until(() ->
                    client.get().uri("/api/view").retrieve().body(View.class).stats().meals() >= 60);
            View view = client.get().uri("/api/view").retrieve().body(View.class);
            threads.forEach(Thread::interrupt);
            publishers.forEach(HttpEventPublisher::close);
            return view;
        }
    }

    @Test
    void avecVerrouToutLeMondeMangeSansAlerte() throws Exception {
        View view = run("avec-verrou", 60);
        assertThat(view.alerts()).isEmpty();
        assertThat(view.stats().mealsByPhilosopher()).hasSize(5);
    }

    @Test
    void equitableToutLeMondeMangeSansAlerte() throws Exception {
        View view = run("avec-verrou-equitable", 60);
        assertThat(view.alerts()).isEmpty();
        assertThat(view.stats().mealsByPhilosopher()).hasSize(5);
        assertThat(view.stats().jainIndex()).isGreaterThan(0.8);
    }
}
