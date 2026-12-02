# Observabilité (métriques, logs, traces)

## Définition
Comprendre un système en marche à partir de ses signaux.

## Intuition
Métriques (quoi), logs (pourquoi), traces (où).

## Dans notre projet
`MetricsEventPublisher`, Actuator/Prometheus, Grafana provisionné, logs JSON + MDC.

## Fonctionnement interne (grandes lignes)
Compteurs, histogrammes (quantiles), scrape Prometheus, MDC par message.

## Alternatives
OpenTelemetry + Jaeger/Zipkin (non fait).

## Limites
Pas de traçage distribué.

## Auto-évaluation
1. Pourquoi un histogramme plutôt qu'une moyenne ?
2. À quoi sert le MDC ?
3. Que scrape Prometheus ?
