package com.example.statistiques;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RestController
public class StatistiquesService {

    private static final Logger log = LoggerFactory.getLogger(StatistiquesService.class);

    // produit -> nombre de commandes
    private final Map<String, AtomicInteger> commandesParProduit = new ConcurrentHashMap<>();
    // "2026-10" -> chiffre d'affaires
    private final Map<YearMonth, Double> caParMois = new ConcurrentHashMap<>();

    @KafkaListener(topics = "commandes-creees", groupId = "${spring.kafka.consumer.group-id}")
    public void onCommande(CommandeCreee c) {
        int n = commandesParProduit.computeIfAbsent(c.produit(), k -> new AtomicInteger()).incrementAndGet();
        YearMonth mois = YearMonth.from(c.dateCommande());
        double ca = caParMois.merge(mois, c.montant(), Double::sum);

        log.info("Produit '{}' : {} commande(s) | CA {} = {} EUR", c.produit(), n, mois, ca);
    }

    // GET /stats/produits  ->  {"PC":3,"Clavier":1}
    @GetMapping("/stats/produits")
    public Map<String, AtomicInteger> parProduit() {
        return commandesParProduit;
    }

    // GET /stats/ca  ->  {"2026-10":3750.0}
    @GetMapping("/stats/ca")
    public Map<String, Double> parMois() {
        Map<String, Double> out = new java.util.TreeMap<>();
        caParMois.forEach((m, v) -> out.put(m.toString(), v));
        return out;
    }
}
