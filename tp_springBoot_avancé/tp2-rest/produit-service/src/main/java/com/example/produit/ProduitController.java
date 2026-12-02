package com.example.produit;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/produits")
public class ProduitController {

    // "Base de donnees" en memoire. ConcurrentHashMap : plusieurs requetes (threads) en parallele.
    private final Map<Long, Produit> produits = new ConcurrentHashMap<>(Map.of(
            1L, new Produit(1, "Ordinateur", 1200),
            2L, new Produit(2, "Souris", 25),
            3L, new Produit(3, "Clavier", 60)));

    // GET /produits/1  ->  {"id":1,"nom":"Ordinateur","prix":1200.0}   ou 404
    @GetMapping("/{id}")
    public ResponseEntity<Produit> parId(@PathVariable long id) {
        Produit p = produits.get(id);
        return p != null ? ResponseEntity.ok(p) : ResponseEntity.notFound().build();
    }

    // POST /produits  avec un corps JSON : cree un produit (201 Created)
    @PostMapping
    public ResponseEntity<Produit> creer(@RequestBody Produit produit) {
        produits.put(produit.id(), produit);
        return ResponseEntity.status(HttpStatus.CREATED).body(produit);
    }
}
