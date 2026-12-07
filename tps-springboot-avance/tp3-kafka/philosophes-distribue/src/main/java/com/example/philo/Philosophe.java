package com.example.philo;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Philosophes - version DISTRIBUEE avec Kafka (aucun arbitre).
 *
 * Le philosophe i est le PROPRIETAIRE de la fourchette i : il garde sa file d'attente FIFO.
 * Tout passe par deux topics (suffixes par RUN_ID pour ne pas rejouer d'anciens messages) :
 *   fourchettes-demandes-<run> , cle = numero de fourchette :  "REQUEST:<fourchette>:<philosophe>"  ou  "RELEASE:<fourchette>:<philosophe>"
 *   fourchettes-reponses-<run> , cle = philosophe          :  "GRANT:<fourchette>"
 *
 * Chaque philosophe a son PROPRE groupe de consommateurs => il recoit TOUS les messages (publication/abonnement)
 * et ne traite que ceux qui concernent sa fourchette (ou ses reponses).
 * Pour eviter l'interblocage on prend toujours la fourchette de plus PETIT numero d'abord (hierarchie des ressources).
 */
@Component
public class Philosophe implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(Philosophe.class);

    private final KafkaTemplate<String, String> kafka;
    private final int id;
    private final int n;
    private final int repas;
    private final String topicDemandes;
    private final String topicReponses;
    private final Random random = new Random();

    // --- etat de MA fourchette (je suis son proprietaire) ---
    private boolean occupee = false;
    private final Queue<Integer> file = new ArrayDeque<>();

    // --- reponses attendues : fourchette -> future ---
    private final Map<Integer, CompletableFuture<Void>> attentes = new ConcurrentHashMap<>();

    public Philosophe(KafkaTemplate<String, String> kafka,
                      @Value("${philo.id}") int id, @Value("${philo.nombre}") int n, @Value("${philo.repas}") int repas,
                      @Value("${philo.topic-demandes}") String topicDemandes,
                      @Value("${philo.topic-reponses}") String topicReponses) {
        this.kafka = kafka;
        this.id = id;
        this.n = n;
        this.repas = repas;
        this.topicDemandes = topicDemandes;
        this.topicReponses = topicReponses;
    }

    @Bean
    NewTopic demandes(@Value("${philo.topic-demandes}") String t) {
        return TopicBuilder.name(t).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic reponses(@Value("${philo.topic-reponses}") String t) {
        return TopicBuilder.name(t).partitions(3).replicas(1).build();
    }

    // ----------------- cote PROPRIETAIRE de la fourchette -----------------

    // groupId = philosophe-<id> : un groupe par philosophe => chacun recoit tous les messages.
    @KafkaListener(topics = "${philo.topic-demandes}", groupId = "philosophe-${philo.id}-${philo.run-id}")
    public synchronized void onDemande(String message) {
        String[] p = message.split(":");
        int fourchette = Integer.parseInt(p[1]);
        int demandeur = Integer.parseInt(p[2]);
        if (fourchette != id) return;                       // pas ma fourchette

        if (p[0].equals("REQUEST")) {
            if (!occupee) {
                occupee = true;
                accorder(demandeur);
            } else {
                file.add(demandeur);                        // FIFO : equite
                log.info("[fourchette {}] occupee : philosophe {} mis en file ({} en attente)", id, demandeur, file.size());
            }
        } else if (p[0].equals("RELEASE")) {
            Integer suivant = file.poll();
            if (suivant != null) accorder(suivant); else occupee = false;
        }
    }

    private void accorder(int demandeur) {
        log.info("[fourchette {}] accordee au philosophe {}", id, demandeur);
        kafka.send(topicReponses, String.valueOf(demandeur), "GRANT:" + id);
    }

    // ----------------- cote DEMANDEUR -----------------

    @KafkaListener(topics = "${philo.topic-reponses}", groupId = "philosophe-rep-${philo.id}-${philo.run-id}")
    public void onReponse(org.apache.kafka.clients.consumer.ConsumerRecord<String, String> record) {
        if (!record.key().equals(String.valueOf(id))) return;      // reponse destinee a un autre philosophe
        int fourchette = Integer.parseInt(record.value().split(":")[1]);
        CompletableFuture<Void> f = attentes.get(fourchette);
        if (f != null) f.complete(null);
    }

    private void prendre(int fourchette) throws Exception {
        CompletableFuture<Void> f = new CompletableFuture<>();
        attentes.put(fourchette, f);                                // enregistrer AVANT d'envoyer
        kafka.send(topicDemandes, String.valueOf(fourchette), "REQUEST:" + fourchette + ":" + id);
        f.get();
    }

    private void rendre(int fourchette) {
        kafka.send(topicDemandes, String.valueOf(fourchette), "RELEASE:" + fourchette + ":" + id);
        attentes.remove(fourchette);
    }

    @Override
    public void run(String... args) {
        new Thread(this::vivre, "philosophe-" + id).start();
    }

    private void vivre() {
        try {
            Thread.sleep(15000);   // attendre l'affectation des partitions des consommateurs (tous les conteneurs demarrent)
            int droite = (id + 1) % n;
            int premiere = Math.min(id, droite);
            int seconde = Math.max(id, droite);
            for (int r = 1; r <= repas; r++) {
                log.info("Philosophe {} : REFLECHIR", id);
                Thread.sleep(500 + random.nextInt(1500));
                log.info("Philosophe {} : A FAIM -> demande les fourchettes {} puis {}", id, premiere, seconde);
                prendre(premiere);
                prendre(seconde);
                log.info("Philosophe {} : MANGE (repas {}/{}) avec les fourchettes {} et {}", id, r, repas, premiere, seconde);
                Thread.sleep(1000 + random.nextInt(1000));
                rendre(seconde);
                rendre(premiere);
            }
            log.info("Philosophe {} : FIN (se retire ; sa fourchette reste a disposition)", id);
        } catch (Exception e) {
            log.error("Philosophe {} arrete : {}", id, e.toString());
        }
    }
}
