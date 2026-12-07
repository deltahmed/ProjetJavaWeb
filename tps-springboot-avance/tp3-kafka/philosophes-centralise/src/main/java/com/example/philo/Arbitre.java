package com.example.philo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.LinkedList;

@Component
public class Arbitre {

    private static final Logger log = LoggerFactory.getLogger(Arbitre.class);

    private final KafkaTemplate<String, String> kafka;
    private final int n;
    private final boolean[] fourchetteLibre;
    private final LinkedList<Integer> enAttente = new LinkedList<>();

    public Arbitre(KafkaTemplate<String, String> kafka, @Value("${philo.nombre:5}") int n) {
        this.kafka = kafka;
        this.n = n;
        this.fourchetteLibre = new boolean[n];
        java.util.Arrays.fill(fourchetteLibre, true);
    }

    // Un seul thread consommateur (concurrency=1 par defaut) : les methodes ne sont jamais
    // executees en parallele pour ce listener, mais on garde synchronized par securite.
    @KafkaListener(topics = PhilosophesApplication.DEMANDES, groupId = "arbitre")
    public synchronized void onMessage(String message) {
        String[] p = message.split(":");
        int i = Integer.parseInt(p[0]);

        if (p[1].equals("DEMANDE")) {
            enAttente.addLast(i);
        } else if (p[1].equals("LIBERATION")) {
            fourchetteLibre[gauche(i)] = true;
            fourchetteLibre[droite(i)] = true;
            log.info("Arbitre : philosophe {} libere ses fourchettes {} et {}", i, gauche(i), droite(i));
        }
        accorderCeQuiPeutL_Etre();
    }

    // Parcourt la file dans l'ordre d'arrivee et accorde chaque demande dont les 2 fourchettes sont libres.
    private void accorderCeQuiPeutL_Etre() {
        Iterator<Integer> it = enAttente.iterator();
        while (it.hasNext()) {
            int i = it.next();
            if (fourchetteLibre[gauche(i)] && fourchetteLibre[droite(i)]) {
                fourchetteLibre[gauche(i)] = false;
                fourchetteLibre[droite(i)] = false;
                it.remove();
                log.info("Arbitre : autorise le philosophe {} (fourchettes {} et {})", i, gauche(i), droite(i));
                kafka.send(PhilosophesApplication.AUTORISATIONS, String.valueOf(i), String.valueOf(i));
            }
        }
    }

    private int gauche(int i) { return i; }
    private int droite(int i) { return (i + 1) % n; }
}
