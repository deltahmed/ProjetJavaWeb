package com.example.commandes;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

/**
 * Evenement publie dans le topic "commandes-creees".
 * JSON produit, par exemple :
 * {"commande_id":10,"client_id":2,"produit":"PC","montant":1200,"date_commande":"2026-10-23"}
 *
 * "date_commande" est ajoute par rapport a l'exemple du sujet : il est necessaire a la question 1.7
 * (chiffre d'affaires par mois).
 */
public record CommandeCreee(
        @JsonProperty("commande_id") Long commandeId,
        @JsonProperty("client_id") Long clientId,
        @JsonProperty("produit") String produit,
        @JsonProperty("montant") Double montant,
        @JsonProperty("date_commande") LocalDate dateCommande
) {
}
