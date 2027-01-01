# Cadena de la Edad del Cobre (H18)

Recetas manuales (mesa de crafteo; ninguna usa las máquinas automáticas de
H1/H3/H6). La verdad ejecutable está en `data/erosionflow/recipes/`.

## H18-F1 — Fundición

- `carbonization_pile`: 2 troncos (`#minecraft:logs`) en la fila superior +
  2 `minecraft:dirt` debajo → 1 `erosionflow:carbonization_pile`.
  La pila convierte hasta 4 troncos en `minecraft:charcoal` (24,000 ticks
  base; `log_to_charcoal` de la coquera de H3 se conserva).
- `clay_kiln`: 8 `minecraft:brick` alrededor del centro vacío →
  1 `erosionflow:clay_kiln`.
- `bellows` (H3, sin hierro): 6 planchas + 1 cuero → fuelle manual para el
  aire forzado.
- Minerales: `native_copper_{pobre,normal,rico}` (cobre nativo) y
  `malachite_{pobre,normal,rico}` (malaquita). En H18-F1 se obtienen por
  comando/creativo; F4 los genera en vetas.
- Horno de arcilla: 1 cobre nativo → 72/144/216 mB de cobre fundido según
  grado. 1 malaquita + 1 `minecraft:charcoal` reductor → 72/144/216 mB.
  Combustible: `charcoal` (+1,200 ticks) con fuelle manual vecino.
- Colada: el cobre fundido del horno se vierte al molde abierto adyacente
  (H3 `mold_ingot`/`mold_plate`/`mold_block`); se solidifica al enfriar.

## H18-F2 — Colada y herramientas

- `mold_bar`: 8 `minecraft:clay_ball` alrededor del centro vacío →
  1 `erosionflow:mold_bar` (molde abierto para barras, 144 mB → 1 barra).
- Herramientas de cobre (manuales, mesa de crafteo, desde `minecraft:copper_ingot`
  obtenido de la colada): `copper_pickaxe`, `copper_axe`, `copper_shovel`,
  `copper_hoe`, `copper_hammer`.
- `whetstone`: 2 `minecraft:cobblestone` + 1 `minecraft:flint` →
  1 `erosionflow:whetstone` (afila herramientas de cobre con clic derecho).
- Herramientas de bronce: solo creativo (sin receta; H8 las produce).

## H18-F4 — Minería

- `rock_notebook`: 1 `minecraft:book` + 1 `minecraft:copper_ingot` →
  1 `erosionflow:rock_notebook`.
- Menas `malachite_ore` (en `limestone`) y `native_copper_ore` (en basalto
  vanilla): se minan con pico de piedra o de cobre; el grado es estado del
  bloque y suelta la pieza del mismo grado (1:1).
- `limestone`: roca anfitriona de la malaquita; `malachite_stain`: mancha
  verde superficial sin valor de mena.

## H18-F5 — Marcos de cobre

- `copper_bar`: se cuela en `mold_bar` (144 mB de cobre fundido → 1 barra).
- `copper_rivet`: 1 `erosionflow:copper_bar` → 4 `erosionflow:copper_rivet`.
- `copper_frame`: 3 `erosionflow:copper_bar` + 4 `erosionflow:copper_rivet`
  → 1 `erosionflow:copper_frame` (equivalente total: 4 barras = 4 lingotes
  de cobre, sin pérdida). Requiere Edad del Cobre; antes se rechaza.
- `frame_controller`: 1 `minecraft:copper_ingot` + 4 `minecraft:cobblestone`
  → 1 `erosionflow:frame_controller`.
