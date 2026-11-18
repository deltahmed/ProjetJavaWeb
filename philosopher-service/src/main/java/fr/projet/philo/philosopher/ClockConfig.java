package fr.projet.philo.philosopher;

import fr.projet.philo.common.LamportClock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Une seule horloge de Lamport par philosophe, partagée entre ses événements HUNGRY/EATING/DONE et le protocole. */
@Configuration
public class ClockConfig {
    @Bean
    LamportClock lamportClock() {
        return new LamportClock();
    }
}
