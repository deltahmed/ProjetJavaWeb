package com.example.produit;

/** Un produit : {"id":1,"nom":"Ordinateur","prix":1200}. Un record Java = classe immuable + getters + JSON. */
public record Produit(long id, String nom, double prix) {
}
