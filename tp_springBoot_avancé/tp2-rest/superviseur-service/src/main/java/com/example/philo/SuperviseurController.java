package com.example.philo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * SUPERVISEUR centralise : il possede l'etat des N fourchettes.
 * Les philosophes l'appellent en REST :
 *   POST /demander/{i}  : BLOQUE jusqu'a ce que les fourchettes i et (i+1)%N soient libres, puis les reserve.
 *   POST /liberer/{i}   : rend les deux fourchettes.
 *   POST /fin/{i}       : le philosophe se retire ; quand tous ont fini, l'ordre de service est affiche.
 *
 * Toute la logique est dans des methodes synchronized (un seul verrou) : verifier + reserver est atomique.
 * Les deux fourchettes sont accordees d'un coup (tout ou rien) : la condition de Coffman
 * "detention et attente" est cassee, donc pas d'interblocage.
 */
@RestController
public class SuperviseurController {

    private static final Logger log = LoggerFactory.getLogger(SuperviseurController.class);

    private final int n;
    private final boolean[] occupee;
    private final List<Integer> ordreDeService = new ArrayList<>();
    private int termines = 0;

    public SuperviseurController(@Value("${philo.nombre:5}") int n) {
        this.n = n;
        this.occupee = new boolean[n];
    }

    @PostMapping("/demander/{i}")
    public synchronized String demander(@PathVariable int i) throws InterruptedException {
        // wait()/notifyAll() : attente passive sur le moniteur de l'objet (pas de boucle active).
        while (occupee[i] || occupee[(i + 1) % n]) {
            wait();
        }
        occupee[i] = true;
        occupee[(i + 1) % n] = true;
        ordreDeService.add(i);
        log.info("Philosophe {} SERVI (fourchettes {} et {})", i, i, (i + 1) % n);
        return "OK";
    }

    @PostMapping("/liberer/{i}")
    public synchronized String liberer(@PathVariable int i) {
        occupee[i] = false;
        occupee[(i + 1) % n] = false;
        notifyAll();   // reveille les philosophes en attente : ils re-testent leur condition
        return "OK";
    }

    @PostMapping("/fin/{i}")
    public synchronized String fin(@PathVariable int i) {
        termines++;
        log.info("Philosophe {} a termine ({}/{})", i, termines, n);
        if (termines == n) {
            log.info("=== TOUS ONT MANGE. Ordre dans lequel les philosophes ont ete servis : {} ===", ordreDeService);
        }
        return "OK";
    }

    @GetMapping("/ordre")
    public synchronized List<Integer> ordre() {
        return new ArrayList<>(ordreDeService);
    }
}
