package fr.projet.philo.etape33.web;

import fr.projet.philo.etape33.node.ProtocolNode;
import fr.projet.philo.etape33.protocol.Message;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Points d'entrée HTTP du protocole. Ils ne font qu'ENFILER le message dans l'acteur : la réponse 200 signifie
 * « reçu » (c'est l'accusé de réception d'un jeton), pas « traité ». Un message perdu par l'injecteur reçoit 503.
 */
@RestController
public class ProtocolController {

    private final ProtocolNode node;
    private final FaultInjector faults;

    public ProtocolController(ProtocolNode node, FaultInjector faults) {
        this.node = node;
        this.faults = faults;
    }

    @PostMapping("/protocol/request")
    public ResponseEntity<Void> request(@RequestBody Message.Request message) throws InterruptedException {
        return deliver(message);
    }

    @PostMapping("/protocol/token")
    public ResponseEntity<Void> token(@RequestBody Message.Token message) throws InterruptedException {
        return deliver(message);
    }

    @PostMapping("/protocol/release")
    public ResponseEntity<Void> release(@RequestBody Message.Release message) throws InterruptedException {
        return deliver(message);
    }

    private ResponseEntity<Void> deliver(Message message) throws InterruptedException {
        if (!faults.admit()) {
            return ResponseEntity.status(503).build();
        }
        node.receive(message);
        return ResponseEntity.ok().build();
    }
}
