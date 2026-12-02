# make tp1 ... make tp5 : lance chaque TP avec Docker seul.  make down : tout arreter.
.PHONY: tp1 tp2 tp2-philo tp2-philo-naif tp2-philo-ordonne tp3 tp3-groupes tp3-philo tp3-philo-distribue tp4 tp5 tp5-lent down projet
tp1 tp2 tp2-philo tp3 tp3-groupes tp3-philo tp3-philo-distribue tp4 tp5 tp5-lent down:
	./scripts/tp.sh $@
tp2-philo-naif:    ; ./scripts/tp.sh tp2-philo-distribue naif
tp2-philo-ordonne: ; ./scripts/tp.sh tp2-philo-distribue ordonne
# Le projet « dîner des philosophes » (racine du dépôt, ..) : make projet ETAPE=4
ETAPE ?= 4
projet: ; $(MAKE) -C .. etape$(ETAPE)
