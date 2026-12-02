package com.example.commandes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/commandes")
public class CommandeController {

    private static final Logger log = LoggerFactory.getLogger(CommandeController.class);

    private final KafkaTemplate<String, CommandeCreee> kafkaTemplate;
    private final AtomicLong sequence = new AtomicLong(0);

    public CommandeController(KafkaTemplate<String, CommandeCreee> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * POST /commandes
     * {"client_id": 2, "produit": "PC", "montant": 1200}
     * (commande_id et date_commande sont generes si absents)
     */
    @PostMapping
    public ResponseEntity<CommandeCreee> creer(@RequestBody CommandeCreee demande) {
        CommandeCreee commande = new CommandeCreee(
                demande.commandeId() != null ? demande.commandeId() : sequence.incrementAndGet(),
                demande.clientId(),
                demande.produit(),
                demande.montant(),
                demande.dateCommande() != null ? demande.dateCommande() : LocalDate.now()
        );

        // Cle = client_id : tous les evenements d'un meme client vont dans la meme partition,
        // donc ils sont consommes dans l'ordre ou ils ont ete produits.
        String cle = String.valueOf(commande.clientId());

        kafkaTemplate.send(CommandesApplication.TOPIC, cle, commande)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Echec d'envoi de la commande {}", commande.commandeId(), ex);
                    } else {
                        log.info("Commande {} publiee -> topic={} partition={} offset={}",
                                commande.commandeId(),
                                result.getRecordMetadata().topic(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });

        // 202 Accepted : la commande est acceptee, son traitement par les autres services est asynchrone.
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(commande);
    }
}
