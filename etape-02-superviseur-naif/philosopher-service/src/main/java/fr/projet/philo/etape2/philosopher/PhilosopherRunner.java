package fr.projet.philo.etape2.philosopher;

import fr.projet.philo.commun.Philosopher;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Fait tourner la boucle du philosophe sur un thread dédié (virtuel), interrompu à l'arrêt de l'application. */
@Component
public class PhilosopherRunner implements ApplicationRunner, DisposableBean {

    private final Philosopher philosopher;
    private final boolean autostart;
    private Thread thread;

    public PhilosopherRunner(Philosopher philosopher, PhilosopherProperties props) {
        this.philosopher = philosopher;
        this.autostart = props.autostart();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!autostart) {
            return;
        }
        thread = Thread.ofVirtual().name("philosopher-" + philosopher.id()).start(() -> {
            try {
                philosopher.runForever();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    @Override
    public void destroy() {
        if (thread != null) {
            thread.interrupt();
        }
    }
}
