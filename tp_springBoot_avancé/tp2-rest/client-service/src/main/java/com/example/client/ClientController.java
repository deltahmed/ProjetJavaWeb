package com.example.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

@RestController
public class ClientController {

    private final RestTemplate restTemplate;
    private final String produitUrl;

    // URL de produit-service : http://localhost:8080 en local, http://produit-service:8080 sous Docker
    public ClientController(RestTemplate restTemplate, @Value("${produit.url:http://localhost:8080}") String produitUrl) {
        this.restTemplate = restTemplate;
        this.produitUrl = produitUrl;
    }

    // GET /client/produit/1 -> appelle GET {produitUrl}/produits/1 puis renvoie sa reponse.
    // Si produit-service est arrete : ResourceAccessException (Connection refused) -> HTTP 500.
    @GetMapping("/client/produit/{id}")
    public Object produit(@PathVariable long id) {
        return restTemplate.getForObject(produitUrl + "/produits/" + id, Object.class);
    }
}
