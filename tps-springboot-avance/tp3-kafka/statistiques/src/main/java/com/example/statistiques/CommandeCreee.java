package com.example.statistiques;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandeCreee(
        @JsonProperty("commande_id") Long commandeId,
        @JsonProperty("client_id") Long clientId,
        @JsonProperty("produit") String produit,
        @JsonProperty("montant") Double montant,
        @JsonProperty("date_commande") LocalDate dateCommande
) {
}
