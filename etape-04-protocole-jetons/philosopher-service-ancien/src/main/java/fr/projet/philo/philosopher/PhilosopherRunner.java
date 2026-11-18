package fr.projet.philo.philosopher;

import fr.projet.philo.common.LamportClock;
import java.util.Random;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Crée le philosophe et fait tourner sa boucle sur un thread dédié, arrêté à la fermeture de l'application. */
@Component
public class PhilosopherRunner implements ApplicationRunner, DisposableBean {

    private final Philosopher philosopher;
    private final boolean autostart;
    private Thread thread;

    public PhilosopherRunner(PhilosopherProperties props, EventSink sink, ForkAccess forks, LamportClock clock) {
        this.philosopher = new Philosopher(props.id(), sink, new Random(), Thread::sleep,
                props.thinkMaxMs(), props.eatMaxMs(), forks, clock);
        this.autostart = props.autostart();
    }

    public Philosopher philosopher() {
        return philosopher;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!autostart) {
            return;
        }
        thread = new Thread(() -> {
            try {
                philosopher.runForever();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "philosopher-" + philosopher.id());
        thread.start();
    }

    @Override
    public void destroy() {
        if (thread != null) {
            thread.interrupt();
        }
    }
}
