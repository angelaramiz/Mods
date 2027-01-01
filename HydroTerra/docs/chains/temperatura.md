# Cadena térmica y refractarios (H3)

Recetas de crafteo de la cadena de temperatura. Las recetas de proceso
(`erosionflow:scaffold`) existentes no cambian.

## Fuelle manual (H3-F3)

| Receta | Entrada | Salida |
|---|---|---|
| `bellows` | 6 tablones (cualquier `minecraft:planks`) + 1 cuero, patrón PPP/·L·/PPP | 1 `erosionflow:bellows` |

El fuelle inyecta aire forzado 100 ticks (configurable) al hacer clic derecho;
sube carbón vegetal, carbón mineral y coque a su máximo con aire forzado.
No usa energía animal.

## Ladrillos refractarios (H3-F3)

`erosionflow:fire_clay_bricks` (nivel 1, arcilla refractaria),
`erosionflow:silica_bricks` (nivel 2, sílice) y
`erosionflow:magnesia_bricks` (nivel 3, magnesita/dolomita) están
**disponibles solo en creativo** en H3: no tienen receta de supervivencia
para no saltar la progresión de las eras. Cada nivel requerirá un horno
hecho con el nivel anterior (H9/H11) y el Bessemer requerirá sílice (H12).

## Crisol y moldes (H3-F7)

| Receta | Entrada | Salida |
|---|---|---|
| `crucible` | 7 bolas de arcilla, patrón C·C/C·C/CCC | 1 `erosionflow:crucible` |
| `refractory_crucible` | 1 crisol + 8 ladrillos de arcilla refractaria, patrón B·B/BCB/BBB | 1 `erosionflow:refractory_crucible` |
| `mold_ingot` | 8 bolas de arcilla en anillo | 1 `erosionflow:mold_ingot` |
| `mold_plate` | 6 bolas de arcilla en dos filas | 1 `erosionflow:mold_plate` |
| `mold_block` | 8 terracotas en anillo | 1 `erosionflow:mold_block` |

Las láminas nuevas (`gold_plate`, `aluminum_plate`, `bronze_plate`,
`brass_plate`, `steel_plate`, `tin_plate`, `lead_plate`, `zinc_plate`,
`silver_plate`) y el aluminio (`aluminum_ingot`, `aluminum_block`) se
obtienen por colada en moldes o están en creativo; **no hay receta desde
bauxita** para el aluminio (su obtención es por electrólisis, en otra era).

## Forja y protección (H3-F8)

| Receta | Entrada | Salida |
|---|---|---|
| `hammer` | 3 lingotes de hierro + 2 palos (III/S·S) | 1 `erosionflow:hammer` |
| `tongs` | 5 lingotes de hierro (I·I/·I·/I·I) | 1 `erosionflow:tongs` |
| `gloves` | 6 cueros (L·L/LLL/L·L) | 1 `erosionflow:gloves` |
| `steel_sword` | 2 lingotes de acero + palo | 1 `erosionflow:steel_sword` |

El temple (agua) y revenido del acero son procesos térmicos, no recetas de
crafteo; las ventanas de forja y reglas están en `docs/TEMPERATURA.md`.


## Prendas de protección radiante (H3-F9)

| Receta | Entrada | Salida |
|---|---|---|
| `leather_apron` | 7 cueros (L·L/LLL/LLL) | 1 `erosionflow:leather_apron` (25 %) |
| `insulated_suit` | 3 lanas + 3 cueros (WLW/L·L/WLW) | 1 `erosionflow:insulated_suit` (50 %) |
| `thermal_suit` | 8 láminas de acero + 1 equipo aislado | 1 `erosionflow:thermal_suit` (80 %) |
