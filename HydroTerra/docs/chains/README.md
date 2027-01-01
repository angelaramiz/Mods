# Rutas de procesamiento (verdad de diseño)

Un fichero por ruta. El datapack (`data/erosionflow/recipes/`) es la
verdad ejecutable; estos ficheros son la verdad legible. El test
`RecipeDocsTest` obliga a que toda receta `erosionflow:scaffold`
aparezca nombrada aquí: si añades una receta y no la documentas,
el build falla.

- [surface.md](surface.md): línea superficie (piedra -> minerales).
- [deep.md](deep.md): línea profunda (pizarra -> minerales profundos).
- [fuel.md](fuel.md): combustibles, coquería, caldera y fundidora.
- [water.md](water.md): circuito cerrado del agua.
- [rules.md](rules.md): reglas que cruzan todas las rutas.
- [materiales.md](materiales.md): formas de material (lingotes ↔ bloques).
- [aleaciones.md](aleaciones.md): aleaciones por composición (bronce, latón, acero).

## Cómo modificar una ruta

1. Edita/añade el JSON en `data/erosionflow/recipes/`.
2. Actualiza `RecipeChainTest` (clava la teoría: módulo, chances, fluidos).
3. Nombra la receta en su fichero de ruta (o el build falla por `RecipeDocsTest`).
4. `gradlew.bat build` + self-test si toca máquinas.

## Convenciones

- Tiempos en ticks (20 tps). Chances sobre 10000.
- `->` es transformación; `+` es subproducto (con su chance).
- Máquinas en minúscula: trituradora, centrífuga, lavadora,
  fundidora, coquera, compactadora, caldera.
