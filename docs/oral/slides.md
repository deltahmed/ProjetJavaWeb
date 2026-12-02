---
marp: true
theme: default
paginate: true
---
# Le dîner des philosophes en microservices
De la course au protocole distribué — 20 min

---
# Plan
1. Problème · 2. Naïf et ses failles · 3. Section critique · 4. Protocole à jetons · 5. ZooKeeper · 6. Tests · 7. Master-Worker · 8. DevOps · 9. Limites

---
# Étape 1 — Gâtés
- Aucun partage : tous mangent ensemble
- Horloge de Lamport locale : a → b ⇒ L(a) < L(b), pas l'inverse
- Ordre (lamport,id) : sans valeur causale entre philosophes

---
# Étape 2 — Superviseur naïf
![h:300](secours/interblocage.png)
- HashMap non synchronisée, vérifier puis écrire
- 7 failles : interblocage, TOCTOU, vol, famine, panne, SPOF, mémoire

---
# Coffman
Exclusion mutuelle · Détention et attente · Pas de préemption · Attente circulaire
→ paire atomique casse « détention et attente »

---
# Étape 3 — Section critique
- sans-verrou : alerte de sûreté (TOCTOU)
- avec-verrou : 0 violation sur 200 × 200 threads
- équitable : FIFO ⇒ pas de famine
- Limite : un verrou = une JVM

---
# Étape 4 — Jetons (cœur)
- Un jeton versionné par fourchette, aucun superviseur
- Priorité (ts,id), acquisition dans l'ordre croissant
- Moteur pur (état, entrée) → (état, effets) + acteur mono-thread

---
# Preuves (esquisses)
- Sûreté : retrait avant envoi, version croissante, jeton verrouillé
- Pas d'interblocage : ordre des ressources
- Équité : ordre total (ts,id)
- 14,3 messages/repas · Jain 0,9986

---
# Transfert fiable
```
TOKEN(v) → ACK perdu → retransmission même msgId → doublon ignoré
```
Perte d'un jeton si le détenteur meurt : limite assumée

---
# Étape 5 — ZooKeeper
- znodes éphémères séquentiels, FIFO, session ⇒ libération auto
- Réélection du leader : service continu
- Fencing token ; piège de la session expirée

---
# Comparaison jetons / ZK
| | Jetons | ZK |
|---|---|---|
| Repas /60 s | 336 | 298 |
| Panne philosophe | jeton perdu | libération auto |

---
# Étape 6 — Tests
Concurrence · WireMock · Toxiproxy · réseau simulé · traces
Les tests montrent la présence de bogues, pas leur absence → TLA+

---
# Étape 7 — Master-Worker
- Partition par hachage (CSR), relance, spéculation, idempotence
- BFS BSP : super-étapes = distance
- Mesure : distribution **non rentable** pour des degrés (Amdahl, JSON)

---
# Étape 8 — DevOps
Kafka KRaft · Prometheus/Grafana · logs JSON · Kubernetes (StatefulSet) · CI

---
# Limites honnêtes
Jeton perdu · état volatil · pas de preuve formelle · K8s/CI non exécutés ici

---
# Merci — questions
