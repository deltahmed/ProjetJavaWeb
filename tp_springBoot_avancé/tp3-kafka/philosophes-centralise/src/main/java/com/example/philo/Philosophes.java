package com.example.philo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class Philosophes implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(Philosophes.class);

    private final KafkaTemplate<String, String> kafka;
    private final int n;
    private final Map<Integer, CompletableFuture<Void>> attentes = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public Philosophes(KafkaTemplate<String, String> kafka, @Value("${philo.nombre:5}") int n) {
        this.kafka = kafka;
        this.n = n;
    }

    // Reponse de l'arbitre : debloque le philosophe concerne.
    @KafkaListener(topics = PhilosophesApplication.AUTORISATIONS, groupId = "philosophes")
    public void onAutorisation(String message) {
        CompletableFuture<Void> f = attentes.get(Integer.parseInt(message));
        if (f != null) f.complete(null);
    }

    @Override
    public void run(String... args) {
        for (int i = 0; i < n; i++) {
            int id = i;
            Thread t = new Thread(() -> vivre(id), "philosophe-" + id);
            t.setDaemon(false);
            t.start();
        }
    }

    private void vivre(int i) {
        try {
            while (true) {
                log.info("Philosophe {} PENSE", i);
                Thread.sleep(500 + random.nextInt(1500));

                CompletableFuture<Void> attente = new CompletableFuture<>();
                attentes.put(i, attente);                      // enregistrer AVANT d'envoyer
                kafka.send(PhilosophesApplication.DEMANDES, "0", i + ":DEMANDE");
                log.info("Philosophe {} a FAIM (demande envoyee)", i);

                try {
                    // Timeout : si l'arbitre est indisponible ou trop lent, on ne reste pas bloque a vie
                    // (meme idee que le TimeLimiter du TP Resilience4j). Le message DEMANDE reste dans Kafka.
                    attente.get(30, TimeUnit.SECONDS);
                } catch (TimeoutException e) {
                    log.warn("Philosophe {} : pas de reponse de l'arbitre apres 30 s, il continue a attendre", i);
                    attente.get();
                }

                log.info("Philosophe {} MANGE", i);
                Thread.sleep(500 + random.nextInt(1000));
                kafka.send(PhilosophesApplication.DEMANDES, "0", i + ":LIBERATION");
                attentes.remove(i);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Philosophe {} arrete : {}", i, e.toString());
        }
    }
}
