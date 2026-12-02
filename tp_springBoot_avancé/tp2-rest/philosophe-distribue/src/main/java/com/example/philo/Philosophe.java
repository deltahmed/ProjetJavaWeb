package com.example.philo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Random;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Version DISTRIBUEE : plus de superviseur. Le philosophe i HEBERGE la fourchette i (un Semaphore a 1 permis)
 * et la prete a ses voisins par REST. Pour manger il lui faut les fourchettes i (locale) et (i+1)%N
 * (hebergee par son voisin de droite, atteint en REST).
 *
 * MODE (variable d'environnement) :
 *   naif     : chacun prend d'abord SA fourchette puis celle du voisin  -> INTERBLOCAGE possible (cycle).
 *   ordonne  : chacun prend d'abord la fourchette de plus PETIT numero  -> pas de cycle, pas d'interblocage
 *              (hierarchie des ressources de Dijkstra). Le philosophe N-1 prend 0 puis N-1.
 */
@Component
@RestController
public class Philosophe implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(Philosophe.class);

    private final int id;
    private final int n;
    private final List<String> pairs;          // URL de tous les philosophes, indexees par numero
    private final String mode;
    private final long pauseMs;                // pause entre les deux fourchettes (rend l'interblocage reproductible)
    private final long timeoutMs;
    private final Semaphore maFourchette = new Semaphore(1, true);   // true = FIFO : equite entre demandeurs
    private final RestTemplate rest;
    private final Random random = new Random();

    public Philosophe(@Value("${philo.id}") int id, @Value("${philo.nombre}") int n,
                      @Value("${philo.pairs}") List<String> pairs, @Value("${philo.mode}") String mode,
                      @Value("${philo.pause-ms}") long pauseMs, @Value("${philo.timeout-ms}") long timeoutMs) {
        this.id = id;
        this.n = n;
        this.pairs = pairs;
        this.mode = mode;
        this.pauseMs = pauseMs;
        this.timeoutMs = timeoutMs;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(2000);
        f.setReadTimeout((int) timeoutMs + 2000);
        this.rest = new RestTemplate(f);
    }

    // ----------------- API REST : prêter / reprendre MA fourchette -----------------

    /** Un voisin demande ma fourchette : bloque jusqu'a timeout ; 200 si accordee, 409 sinon. */
    @PostMapping("/fourchette/prendre")
    public org.springframework.http.ResponseEntity<String> prendre() throws InterruptedException {
        return maFourchette.tryAcquire(timeoutMs, TimeUnit.MILLISECONDS)
                ? org.springframework.http.ResponseEntity.ok("OK")
                : org.springframework.http.ResponseEntity.status(409).body("occupee");
    }

    @PostMapping("/fourchette/rendre")
    public String rendre() {
        maFourchette.release();
        return "OK";
    }

    // ----------------- cycle de vie -----------------

    @Override
    public void run(String... args) {
        new Thread(this::vivre, "philosophe-" + id).start();   // ne bloque pas le demarrage du serveur web
    }

    private boolean prendreFourchette(int k) throws InterruptedException {
        if (k == id) {
            return maFourchette.tryAcquire(timeoutMs, TimeUnit.MILLISECONDS);
        }
        try {
            return "OK".equals(rest.postForObject(pairs.get(k) + "/fourchette/prendre", null, String.class));
        } catch (Exception e) {
            return false;   // 409 (timeout cote voisin) ou voisin injoignable
        }
    }

    private void rendreFourchette(int k) {
        if (k == id) {
            maFourchette.release();
        } else {
            try {
                rest.postForObject(pairs.get(k) + "/fourchette/rendre", null, String.class);
            } catch (Exception e) {
                log.warn("Philosophe {} : impossible de rendre la fourchette {} : {}", id, k, e.toString());
            }
        }
    }

    private void vivre() {
        try {
            Thread.sleep(3000);   // laisse le temps aux autres conteneurs de demarrer
            int droite = (id + 1) % n;
            int premiere = mode.equals("ordonne") ? Math.min(id, droite) : id;
            int seconde = premiere == id ? droite : id;

            log.info("Philosophe {} : REFLECHIR", id);
            Thread.sleep(300 + random.nextInt(500));

            while (true) {
                log.info("Philosophe {} : ATTENDRE (mode {}, fourchette {} puis {})", id, mode, premiere, seconde);
                if (!prendreFourchette(premiere)) {
                    log.warn("Philosophe {} : echec fourchette {} -> reessaie", id, premiere);
                    Thread.sleep(200 + random.nextInt(800));      // delai aleatoire : evite les collisions repetees (famine/livelock)
                    continue;
                }
                Thread.sleep(pauseMs);
                if (!prendreFourchette(seconde)) {
                    log.warn("Philosophe {} : TIMEOUT (interblocage ou simple attente) : tient {} mais n obtient pas {} en {} ms -> rend {} et recommence",
                            id, premiere, seconde, timeoutMs, premiere);
                    rendreFourchette(premiere);
                    Thread.sleep(200 + random.nextInt(800));
                    continue;
                }
                log.info("Philosophe {} : MANGER (fourchettes {} et {})", id, premiere, seconde);
                Thread.sleep(1000);
                rendreFourchette(seconde);
                rendreFourchette(premiere);
                log.info("Philosophe {} : FIN (se retire, mais sa fourchette reste prêtable à ses voisins)", id);
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
