# Combustibles, coquería, caldera y fundidora

```
tronco --coquera 400t--> carbón vegetal + 250 creosota (log_to_charcoal)
carbón --coquera 400t--> coque + 500 creosota (coal_to_coke)
polvo de carbón --coquera 400t--> pila mediana de coque + 300 creosota (coal_dust_to_coke)

caldera por ciclo (400t): 1 sólido + 250 agua --> 250 vapor
  (10 microcuotas de 25 cada 40t de quemado; sin hueco se ventea y la quemada sigue)

calor fundidora: sin combustible x1 | creosota 100 mb x1.33
  | carbón vegetal x1.5 | carbón/coque x2
arena --fundidora 300t--> vidrio (sand_to_glass)
polvo de oro impuro --fundidora 300t--> lingote de oro
  (impure_gold_to_gold: copelación; el agua regia queda para el tier de la sal)
```

La creosota es combustible de fundidora (no se embotella: solo
tanques/pipes). El vapor hoy se almacena y transporta; su consumo en
máquinas es fase futura. Ver [rules.md](rules.md).

Recetas: log_to_charcoal, coal_to_coke, coal_dust_to_coke,
sand_to_glass, impure_gold_to_gold.
