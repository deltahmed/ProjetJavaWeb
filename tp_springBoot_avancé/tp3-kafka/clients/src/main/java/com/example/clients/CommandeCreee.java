package com.example.clients;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

// Chaque microservice possede SA copie du contrat d'evenement (pas de bibliotheque partagee obligatoire).
// @JsonIgnoreProperties : on ignore les champs ajoutes plus tard par le producteur (evolution compatible).
@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandeCreee(
        @JsonProperty("commande_id") Long commandeId,
        @JsonProperty("client_id") Long clientId,
        @JsonProperty("produit") String produit,
        @JsonProperty("montant") Double montant,
        @JsonProperty("date_commande") LocalDate dateCommande
) {
}
