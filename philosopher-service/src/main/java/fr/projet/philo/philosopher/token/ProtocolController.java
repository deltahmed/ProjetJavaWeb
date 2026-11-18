package fr.projet.philo.philosopher.token;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Points d'entrée HTTP du protocole : réception des demandes et des jetons, observation. */
@RestController
@ConditionalOnProperty(name = "philosopher.mode", havingValue = "token")
public class ProtocolController {

    private final TokenForkAccess access;

    public ProtocolController(TokenForkAccess access) {
        this.access = access;
    }

    /** Répond 200 une fois la demande mémorisée. */
    @PostMapping("/protocol/request")
    public void request(@RequestBody RequestMsg message) {
        access.node().onRequest(message);
    }

    /** Répond 200 une fois le jeton pris en compte (ou reconnu comme doublon) : c'est l'accusé de réception. */
    @PostMapping("/protocol/token")
    public void token(@RequestBody TokenMsg message) {
        access.node().onToken(message);
    }

    @GetMapping("/protocol/state")
    public NodeState state() {
        return access.node().snapshot();
    }

    @GetMapping("/protocol/trace")
    public List<String> trace() {
        return access.node().trace();
    }
}
