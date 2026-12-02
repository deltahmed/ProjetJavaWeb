package com.example.commande;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Version FINALE du TP (sections 5 a 10 combinees).
 *
 * Les etapes intermediaires du TP (version sans protection, fallback seul, retry seul...) sont
 * decrites dans le fichier RAPPORT.md avec le code correspondant.
 *
 * Ordre des aspects Resilience4j (de l'exterieur vers l'interieur) :
 *   Retry ( CircuitBreaker ( TimeLimiter ( appel HTTP ) ) )
 * C'est pour cela que le fallback est place sur @Retry (le plus externe) : s'il etait sur
 * @CircuitBreaker, l'exception serait transformee en "succes" (reponse de repli) AVANT que Retry
 * ne la voie, et il n'y aurait donc jamais de nouvelle tentative.
 */
@RestController
@RequestMapping("/commandes")
public class CommandeController {

    private static final Logger log = LoggerFactory.getLogger(CommandeController.class);

    private final RestTemplate restTemplate;
    // URL du service Client : localhost en local, http://service-client:8081 sous Docker (variable CLIENT_URL)
    private final String clientUrl;
    // @TimeLimiter ne fonctionne que sur un type asynchrone (CompletableFuture) : l'appel HTTP
    // bloquant est donc execute dans un pool dedie.
    private final ExecutorService executor = Executors.newFixedThreadPool(20);

    public CommandeController(RestTemplate restTemplate,
                              @org.springframework.beans.factory.annotation.Value("${client.url:http://localhost:8081}") String clientUrl) {
        this.restTemplate = restTemplate;
        this.clientUrl = clientUrl;
    }

    @GetMapping("/{id}")
    @Retry(name = "clientService", fallbackMethod = "clientFallback")
    @CircuitBreaker(name = "clientService")
    @TimeLimiter(name = "clientService")
    public CompletableFuture<String> getCommande(@PathVariable Long id) {
        return CompletableFuture.supplyAsync(() -> {
            log.info("Appel du service Client pour la commande {}", id);
            Client client = restTemplate.getForObject(
                    clientUrl + "/clients/1",
                    Client.class
            );
            return "Commande " + id + " pour le client " + client.nom();
        }, executor);
    }

    // Meme signature que la methode protegee + un parametre Throwable en dernier.
    public CompletableFuture<String> clientFallback(Long id, Throwable exception) {
        log.warn("Fallback declenche pour la commande {} : {}", id, exception.toString());
        return CompletableFuture.completedFuture(
                "Service Client indisponible. Commande " + id + " traitee en mode degrade.");
    }
}
