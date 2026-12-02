package com.example.clients;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RestController
public class CommandeListener {

    private static final Logger log = LoggerFactory.getLogger(CommandeListener.class);

    // "Base de donnees" de clients du TP
    private static final Map<Long, String> NOMS = Map.of(
            1L, "Alice", 2L, "Bob", 3L, "Chloe", 4L, "David");

    // client_id -> nombre total de commandes
    private final Map<Long, AtomicInteger> commandesParClient = new ConcurrentHashMap<>();

    // groupId lu depuis application.yml (${GROUP_ID:clients-group}) : on peut le changer
    // au lancement pour la question 1.8 sans toucher au code.
    @KafkaListener(topics = "commandes-creees", groupId = "${spring.kafka.consumer.group-id}")
    public void onCommande(ConsumerRecord<String, CommandeCreee> record) {
        CommandeCreee c = record.value();
        String nom = NOMS.getOrDefault(c.clientId(), "client inconnu");
        int total = commandesParClient
                .computeIfAbsent(c.clientId(), k -> new AtomicInteger())
                .incrementAndGet();

        log.info("[partition={} offset={}] Client #{} ({}) a commande {} pour {} EUR (commande {})",
                record.partition(), record.offset(),
                c.clientId(), nom, c.produit(), c.montant(), c.commandeId());
        log.info("Total des commandes par client : {}", commandesParClient);
        log.info("   -> client #{} : {} commande(s) au total", c.clientId(), total);
    }

    @GetMapping("/clients/stats")
    public Map<Long, AtomicInteger> stats() {
        return commandesParClient;
    }
}
