# Code Deletion Log

## [2026-10-13] Refactor Session (Mods / ErosionFlow, Forge 1.20.1)

Nota: la raíz del proyecto NO es un repositorio git — no se crearon commits;
todos los cambios quedan como diff en disco. Herramientas Node (knip/depcheck/ts-prune)
no aplican: es un proyecto Java/Gradle, el análisis se hizo con escaneo estático propio
(referencias de clases, métodos, campos, imports y recursos, main + test).

### Unused Files Deleted
- `blocks/ConcentrationBlock.java` — Replaced by: `blocks/GasConcentrationBlock.java`
  (versión real en producción, con `LEVEL` 1-4, fusión, erosión de sulfuro y bloques
  por gas en `EFBlocks`; la clase antigua no tenía ni blockstate ni registro — cero referencias).

### Unused Methods Removed
- `recipe/ErosionFlowRecipe.findFor(level, container, moduleId)` — sin llamadas;
  todos los módulos usan `findAllFor` (el pick es aleatorio entre recetas compatibles).
- `multiblock/SingleStackContainer.getOutput()` / `setOutput(ItemStack)` — sin llamadas;
  el slot 1 de salida nunca se escribe (las recetas solo consultan la entrada).
- `multiblock/ScaffoldFluidPortBlockEntity.space()` — sin llamadas; los módulos usan
  `spaceIn` (reparto multi-puerto) y los puertos `stored()`/`capacity()`.

### Unused Imports Removed (7)
- `blocks/BasicFluidTankBlock.java` — `com.angel.erosionflow.registry.EFBlockEntities`
- `blocks/EFBlocks.java` — `net.minecraft.world.level.block.SoundType`, `...state.BlockBehaviour`
- `blocks/ScaffoldFluidPortBlock.java` — `com.angel.erosionflow.registry.EFBlockEntities`
- `client/SmogClientEvents.java` — `com.angel.erosionflow.atmos.AtmosGas`
- `compat/jade/ErosionFlowJadePlugin.java` — `net.minecraft.world.level.block.AbstractFurnaceBlock`
- `fluid/BucketExchange.java` — `net.minecraft.world.phys.BlockHitResult`
- `multiblock/ScaffoldSmelterBlockEntity.java` — `net.minecraft.world.level.material.Fluids`

### Duplicate Code Consolidated
- 8 bloques módulo (trituradora, fundidora, lavadora, centrífuga, coquera, compactadora,
  caldera, bomba de aire) eran copy-paste de ~42-45 líneas que solo variaban en
  `MapColor` + clase/tipo de BlockEntity → nueva base abstracta
  `blocks/ScaffoldModuleBlock.java` (constructor de propiedades, `newBlockEntity`,
  ticker de revalidación cada 20 ticks, `getRenderShape` = MODEL).
  Cada subclase queda en ~24 líneas (color + `beType()` + `makeEntity()`).
- `ScaffoldControllerBlock` NO se consolidó: su BlockEntity no hereda de
  `ScaffoldModuleBlockEntity` y sus propiedades difieren (STONE, strength 3.5F).

### Reviewed, Not Removed (falsos positivos / decisión de conservar)
- `client/ClientSetup.java`, `client/SmogClientEvents.java`,
  `compat/jade/ErosionFlowJadePlugin.java`, `compat/jei/ErosionFlowJeiPlugin.java` —
  sin referencias de código, pero descubiertos por anotación
  (`@Mod.EventBusSubscriber`, `@WailaPlugin`, `@JeiPlugin`).
- `registry/EFCreativeTabs.EROSIONFLOW` (RegistryObject sin usos) — se conserva:
  la constante documenta el objeto registrado y el registro real lo hace `TABS`.
- Ganchos package-private usados solo por tests (`TickGate`, `Stoichiometry`,
  `computeChance`, ticker de 4 args, `firstFreeLane`, helpers de puertos/fluido) —
  intencionales, cubiertos por la suite JUnit.

### Resources Audited (sin cambios)
- Modelos `models/item/*` de bloques: NO son huérfanos (lookup convencional de
  BlockItem, verificado por `ItemResourceTest`).
- Blockstates ↔ bloques registrados en `EFBlocks`: mapeo 1:1 exacto.
- Texturas: todas referenciadas por algún modelo.

### Impact
- Archivos borrados: 1
- Métodos eliminados: 4 (`findFor`, `getOutput`, `setOutput`, `space`)
- Imports eliminados: 8 (en 7 archivos)
- Líneas eliminadas: ~370 (≈56 del archivo borrado + ~26 de métodos + ~250 de
  boilerplate consolidado en 8 bloques + 8 imports)
- Archivos añadidos: 1 (`blocks/ScaffoldModuleBlock.java`, base abstracta)

### Testing
- `.\gradlew.bat test` (229 tests JUnit4 + JaCoCo): PASS antes y después del cambio
- `.\gradlew.bat build`: PASS (compilación completa ForgeGradle)
- Sin repositorio git disponible: no se hizo smoke test en `runClient` (queda pendiente manual)
