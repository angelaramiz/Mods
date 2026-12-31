# Línea superficie (piedra -> minerales)

Precursor: piedra común.

```
piedra --trituradora 200--> roca + polvo de piedra (25%)
roca --trituradora 200--> grava + polvo de piedra (25%)
ladrillos de piedra labrados --trituradora 200--> grava + polvo de piedra (25%)

grava --centrifugadora 200--> BASE SIEMPRE:
    - bola de arcilla 25% (gravel_to_clay)
    - polvo mineral 25% (gravel_to_mineral)
    - pedernal 50% (gravel_to_flint)

polvo de minerales --lavadora 250t + 250 agua--> polvos + 250 agua sucia:
  hierro 35% | cobre 30% | estaño 25% | bauxita 20% | magnesio 20% | oro impuro 8% | cuarzo 25%
polvo de hierro/cobre --horno vainilla 200t--> lingote
```

Reciclaje: 4 polvo de piedra --compactadora--> roca (compress_stone_dust).
Prensado: 2 lingote hierro/cobre --compactadora 200--> lámina
(press_iron_plate, press_copper_plate).
Ver [water.md](water.md) para el agua sucia y [rules.md](rules.md) por
qué la grava común nunca da polvo mineral profundo.

Recetas: stone_to_cobblestone, cobblestone_to_gravel,
chiseled_to_gravel, gravel_to_dust, gravel_to_sand, gravel_to_clay,
gravel_to_mineral, gravel_to_flint, compress_stone_dust,
compress_sand, press_iron_plate, press_copper_plate, wash_iron,
wash_copper, wash_tin, wash_bauxite, wash_magnesium,
wash_impure_gold, wash_quartz.
