package fr.projet.philo.etape2.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import fr.projet.philo.etape2.supervisor.SupervisorApplication;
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
 * Intégration bout en bout de l'étape 2 : moniteur + superviseur naïf + 5 philosophes naïfs (dans la même JVM,
 * ports aléatoires). Avec un délai de 300 ms entre les deux fourchettes et peu de réflexion, tous prennent leur gauche
 * puis attendent leur droite : le moniteur doit signaler l'INTERBLOCAGE (cycle dans le graphe d'attente).
 */
@Tag("integration")
class DeadlockIT {

    @Test
    void lesCinqPhilosophesNaifsFinissentParSInterbloquerEtLeMoniteurLeDetecte() throws Exception {
        try (ConfigurableApplicationContext monitor = new SpringApplicationBuilder(MonitorApplication.class)
                .run(java.util.stream.Stream.of("server.port=0").map(x -> "--" + x).toArray(String[]::new));
             ConfigurableApplicationContext supervisor = new SpringApplicationBuilder(SupervisorApplication.class)
                     .run(java.util.stream.Stream.of("server.port=0", "supervisor.race-window-ms=0").map(x -> "--" + x).toArray(String[]::new))) {
            String monitorUrl = "http://localhost:" + monitor.getEnvironment().getProperty("local.server.port");
            String supervisorUrl = "http://localhost:" + supervisor.getEnvironment().getProperty("local.server.port");
            List<Thread> threads = new ArrayList<>();
            List<HttpEventPublisher> publishers = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                String id = "P" + i;
                HttpEventPublisher pub = new HttpEventPublisher(monitorUrl, 1000);
                publishers.add(pub);
                EventEmitter emitter = new EventEmitter(id, new LamportClock(), pub, Clock.systemUTC());
                NaiveSupervisorForkAccess access = new NaiveSupervisorForkAccess(RestClient.create(supervisorUrl), emitter,
                        id, i, (i + 1) % 5, 300, 20, Sleeper.REAL);
                Philosopher p = new Philosopher(id, emitter, access, new Random(i), Sleeper.REAL, new Durations(1, 5, 5, 10));
                threads.add(Thread.ofVirtual().start(() -> {
                    try {
                        p.runForever();
                    } catch (InterruptedException ignored) {
                    }
                }));
            }
            RestClient client = RestClient.create(monitorUrl);
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                View view = client.get().uri("/api/view").retrieve().body(View.class);
                assertThat(view.alerts()).anyMatch(a -> a.type().equals("DEADLOCK"));
            });
            threads.forEach(Thread::interrupt);
            publishers.forEach(HttpEventPublisher::close);
        }
    }
}
