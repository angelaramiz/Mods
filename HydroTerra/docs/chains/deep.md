# Línea profunda (pizarra -> minerales profundos)

Precursor: pizarra profunda. Cada piedra, sus porcentajes y sus
minerales: no se mezcla con la línea superficie.

```
pizarra --trituradora 200--> pizarra labrada 
pizarra labrada --trituradora 200--> grava profunda + polvo de piedra profunda (25%)
grava profunda --centrífuga 200--> polvo mineral profundo + polvo de piedra (25%)
  (centrifuge_deep_gravel) + lotería espejo de la común:
  bola de arcilla 25% (deep_gravel_to_clay),
  polvo mineral profundo 25% (deep_gravel_to_mineral),
  pedernal 50% (deep_gravel_to_flint)

polvo mineral profundo --lavadora 250t + 250 agua--> polvos + 250 agua sucia:
  plata 22% | plomo 25% | zinc 28% | níquel 18% | cobalto 15% | carbón 30% | oro impuro 16% | amatista 20% | redstone 25% | pila pequeña de oxido de uranio 4%  
```

Reciclaje: 4 polvo piedra profunda --compactadora--> pizarra labrada 
(compress_mineral_dust). Ver [rules.md](rules.md) para la regla de
no-mezcla y [water.md](water.md) para el agua sucia.

Recetas: compress_deepslate, deepslate_to_cobbled, deepslate_to_gravel,
centrifuge_deep_gravel, centrifuge_gravel, deep_gravel_to_clay,
deep_gravel_to_mineral, deep_gravel_to_flint, compress_mineral_dust,
wash_silver, wash_lead, wash_zinc, wash_nickel, wash_cobalt,
wash_coal, wash_deep_gold, wash_amethyst, wash_redstone,
wash_uranium.
