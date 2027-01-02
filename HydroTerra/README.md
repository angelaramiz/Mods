# ErosionFlow (Forge 1.20.1)

**Modid:** `erosionflow` — **Versión:** `0.2.0.x` (ver `version.properties`: `modVersion.buildNumber`; hoy `0.2.0.60`).
**Última actualización de este README:** 2026-10-14. Si cambias código, actualiza este archivo a la vez.

Mod standalone de erosión / sedimentación / gases + multibloques de andamio estilo cadena mineral
(sin dependencias: solo Forge + Minecraft; Jade y JEI solo como `compileOnly` opcional).

- Java 17 obligatorio, Forge `1.20.1-47.3.0`, mappings oficiales `1.20.1`, Gradle 8.7 (wrapper), ForgeGradle `6.0.+`.
- Clase principal: `src/main/java/com/angel/erosionflow/ErosionFlow.java` (`@Mod`, registra bloques, ítems,
  BlockEntities, fluidos, tab creativa, recetas `erosionflow:scaffold`, config SERVER y red).
- Tests: JUnit `4.13.2` + JaCoCo `0.8.11` (`test { finalizedBy jacocoTestReport }`).
- Sin lint, typecheck ni CI: `build` es la verificación completa.

## Requisitos

- JDK 17 (toolchain en `build.gradle`).
- Windows + PowerShell (los comandos usan `gradlew.bat`; no hay script shell).
- `org.gradle.parallel=false` en `gradle.properties` es intencional: no actives builds en paralelo (rompe ForgeGradle 6).
- `JavaCompile` fuerza UTF-8: mantén la codificación (hay comentarios en español).

## Cómo compilar / ejecutar (PowerShell, desde `HydroTerra/`)

```powershell
cd HydroTerra
.\gradlew.bat build      # compilación completa (autoincrementa buildNumber en version.properties)
.\gradlew.bat test       # tests JUnit + reporte JaCoCo en build/reports/jacoco/test/html
.\gradlew.bat runClient   # cliente de prueba (mundo/config en run/client)
.\gradlew.bat runServer   # servidor de prueba (mundo/config en run/server)
```

- `runClient` / `runServer` usan directorios separados `run/client` vs `run/server`: el estado no se comparte.
- `run/`, `build/`, `.gradle/` se generan y están en `.gitignore`: no los commitees nunca.
- Al copiar el jar a mano a una instancia, **borra los `ErosionFlow-*.jar` viejos**: los nombres llevan versión
  distinta y el loader los carga duplicados y crashea.
- Versionado: `mods.toml` usa el placeholder `${version}` expandido por `processResources` desde
  `version.properties`. Cada `build` empaqueta la versión actual y deja `+1` listo. Para subir versión:
  `bumpMajor` / `bumpMinor` / `bumpPatch` (resetean el contador).

## Regla de independencia (importante)

El mod **NO depende de otros mods**. Solo Forge + Minecraft en `src/main/resources/META-INF/mods.toml`.
Únicas excepciones:

- Jade (`libs/jade-1.20.1-forge-11.13.3.jar`) y JEI (`libs/jei-1.20.1-forge-15.56.0.205.jar`) como `compileOnly`
  (jars copiados de la instancia local, no de Maven; no se empaquetan).
- Todo su uso vive aislado en `compat/jade/` y `compat/jei/`, descubierto por `@WailaPlugin` / `@JeiPlugin`;
  sin ellos esas clases jamás se cargan. Nunca referencies clases `client.*` desde código común
  (revienta el servidor dedicado; la red usa `DistExecutor`).
- `IndependenceTest` lo verifica en cada build: falla si aparece otra dependencia o un import ajeno fuera de `compat/`.

## Arquitectura (resumen)

```text
events/CommonEvents (bus FORGE, Phase.END, solo ServerLevel)
 ├─ util/ChunkTracker ── Set<ChunkPos> por dimensión (ChunkEvent.Load/Unload)
 ├─ lith/LithificationTicker ── 16 columnas/chunk/tick, tope 4 conversiones, cuenta en LithificationChunkStorage
 └─ atmos/AtmosphereTicker ── emisores + fuentes estáticas + difusión, guarda en AtmosphereStorage
        └─ net/Net (protocolo "2") ── sync AirSync cada 100 ticks, 7x7 chunks no nulos ── client/ClientAirCache (15 s)
```

Directorios clave (`src/main/java/com/angel/erosionflow/`):

- `materiales/` — tabla común de materiales (fusión, capacidad calorífica, conducción, dureza), asociaciones mena / metal ya elaborado, aleaciones por composición, recarga desde datapack (`data/erosionflow/materiales/*.json`) y consultas `/erosionflow materiales`, `/erosionflow aleacion(es)`. Ver [docs/MATERIALES.md](docs/MATERIALES.md).
- `atmos/` — gases, simulación pura, ticker, storage, fuentes estáticas.
- `lith/` — `TickGate` + `sampleIndices` (puro, sin Minecraft) / `LithificationRule` (arena↔arenisca pura) / ticker + storage.
- `sediment/` — `SedimentAPI`: `isAcidic` / `isCementing` (`Holder<Fluid>` y `FluidState`).
- `multiblock/` + `blocks/` — multibloque andamio, módulos, puertos, tanque, bomba.
- `recipe/` — tipo `erosionflow:scaffold` (`ErosionFlowRecipe` + Serializer + `EFRecipes` + `SingleStackContainer`).
- `registry/` — `EFBlocks` (vía `blocks/`), `EFItems`, `EFBlockEntities`, `EFFluids`, `EFCreativeTabs`.
- `fluid/` — `DirtyWaterType`, `CreosoteOilType`, `BucketTank`, `BucketExchange`.
- `corrode/` — corrosión de sulfuro (`CorrosionRule` pura + `CorrosionHelper`).
- `chem/` — `Stoichiometry` (masa molar, `chanceForByproduct`, `roll`; puro, sin Minecraft).
- `compat/jade/`, `compat/jei/` — integraciones opcionales aisladas.
- `client/` — `ClientAirCache`, `ClientSetup`, `SmogClientEvents` (niebla por tiers).
- `config/` — `EFConfig` (SERVER). `events/` — `CommonEvents`. `net/` — `Net` + `AirSync`. `util/` — `ChunkTracker`.

## Sistemas

### Litificación (arena ↔ arenisca)

- `CommonEvents.onWorldTick` solo corre en `Phase.END`, lado servidor, e itera `ChunkTracker.getLoaded(dimensión)`.
- `LithificationTicker.tickChunk`: tras `TickGate.shouldTickForChunk` muestrea 16 columnas/chunk/tick
  (superficie vía heightmap `MOTION_BLOCKING`), aplica `LithificationRule` con tope de 4 conversiones/chunk/tick.
- `LithificationRule` es pura: cementante + arena → arenisca; ácido + arenisca → arena.
  La adyacencia al fluido (`FluidState` en 6 direcciones) la comprueba el ticker, no la regla.
- Fluidos por tags (datapack, editar JSON no Java):
  `data/erosionflow/tags/fluids/acidic_fluids.json` (lava + lava fluyente),
  `data/erosionflow/tags/fluids/cementing_fluids.json` (agua + agua fluyente).
- Efectos de la atmósfera: sulfuro ≥ 400 permite erosionar sin lava; humo ≥ 1800 (tier 2) litifica sin agua;
  polvo ≥ 400 / 1800 suma +1 / +2 al tope de conversiones.

### Atmósfera (4 gases, por chunk, tope 10000)

Gases (`atmos/AtmosGas`): `SMOKE` (humo), `SULFUR` (sulfuro), `DUST` (polvo), `STEAM` (vapor, neutro, decae 2 %/paso).
Tiers (`atmos/AtmosphereSim`, espejo Smog/PotR): 400 / 1800 / 4500 / 8000, tope 10000 por gas y chunk.
Difusión 3 % a 4 vecinos + decaimiento (humo 1 %, sulfuro 0,1 %, polvo 0,3 %, vapor 2 %) + lluvia lava humo/polvo.

Emisores (`atmos/AtmosphereTicker`, por segundo y block entity): horno 12 humo + 2 polvo, alto horno 24 humo +
6 sulfuro + 2 polvo, hoguera 3 humo + 1 polvo, hoguera de almas 4 sulfuro. Columnas visibles: horno/ahumador → humo,
alto horno → sulfuro, hoguera → polvo, hoguera de almas → sulfuro. Fuentes estáticas (muestreo 8/chunk/s):
magma → sulfuro, fuego → humo, fuego de almas → sulfuro, contacto lava-agua → humo + sulfuro; picar piedra
levanta polvo (`StaticSources`, en `onBlockBreak`). Columnas suben (tope `atmosphereRiseMaxY`), compactan a
concentración con 8 capas + tier ≥ 2, y se derriten en tier 0. Romper un bloque de gas **gasta** la polución
del chunk (modelo spend: capas × 100, concentración × 400 por nivel). Partículas de servidor con tope 1/2/4/6 por tier.
Sin trabajo en aire limpio. Niebla de cliente por tiers discretos (`SmogClientEvents`), sin geometría custom.

Storage: `AtmosphereStorage` (SavedData por dimensión, clave `erosionflow_atmosphere`; arrays de 4 con migración
que rellena vapor 0 en mundos viejos). Red: protocolo `"2"`, sync cada 100 ticks, 7×7 chunks no nulos por jugador.

### Multibloque andamio v3 "tolvas de piedra" (Forge puro, sin GTCEu)

Validación pura en `multiblock/ScaffoldPattern` (3×3×3 basic sobre ids; `validateMid` 5×5×3):

- y0: anillo de andamio + recogida al centro (tolva vanilla **o** embudo de salida).
- y1: anillo con controlador en el **centro de una** de las 4 caras (exactamente uno) + módulo al centro
  (el centro define la máquina: trituradora, fundidora, lavadora, centrífuga, coque).
  El resto del anillo admite **puertos de fluido** embebidos (estilo hatch; esquinas incluidas), nunca en y0/y2.
- y2: anillo + embudo de entrada al centro (buffer 2 slots, `ITEM_HANDLER` por todas las caras, tira 1/s de arriba).
- Tier por material del andamio: soporte primitivo = 1, hierro = 2, diamante = 3 (la roca pelada ya no es tier).
- Mid: mismo núcleo + anillo exterior, segunda salida al este en y0, controlador en cara exterior (apuntable);
  misma velocidad por ítem pero **2 lanes en paralelo + con subproductos** (basic = 1 ítem limpio, sin subproductos).

Módulos (`ScaffoldModuleBlockEntity`, base abstracta): aspiración (del buffer con prioridad), job/progreso/cooldown,
depósito abajo por capability `ITEM_HANDLER` lado UP (tolva, embudo de salida, cofre o buffer de pipe; fallback
escupe si no hay nada o está lleno), multi-ítem: reparte a **todos** los `ITEM_HANDLER` del 5×3×5 salvo el embudo
de entrada; el subproducto sólido va **solo** a inventarios secundarios (nunca contamina la línea principal).
Invariante: al terminar se limpia el job (un ítem = una cocción). NBT `Job0/Progress0/Job1/Progress1` (migra el
formato viejo de 1 lane). La lavadora consume 250 mb de los puertos de entrada al aceptar el job y pausa
(conservando job + progreso) si entre todas las salidas no hay hueco. Sin GUI: entrada = lanzar ítems a la boca
(o clic derecho con el ítem en el embudo), salida = clic derecho en la tolva.

### Recetas `erosionflow:scaffold` (38 JSON en `data/erosionflow/recipes/`)

- **23 de proceso** (`type: erosionflow:scaffold`): trituradora / fundidora / lavadora / centrífuga / coque.
  Campos: `ingredient`, `result`, `byproduct` (opcional), `duration` (ticks/tier), `consume`, `module` (id del módulo
  dueño; sin campo = trituradora), `resultChance` 0–10000 (defecto 10000; el módulo tira `Stoichiometry.roll` y
  puede no dar resultado), `mainMoles`/`byproductMoles` (chance estequiométrica del subproducto; byproduct sin
  moles exige `chance` explícito), `fluidInput` / `byproductFluid` (`{"fluid": id, "amount": mb}`).
  Los 11 `wash_*` consumen 250 mb de agua y sueltan 250 mb de agua sucia (12 lavados por tanque de puerto lleno).
  Pick aleatorio entre recetas del módulo + **multi-yield**: al terminar se tiran además todas las demás
  compatibles con el input (lo esperado por lavado ≈ 1,4 polvos en superficie).
- **13 shaped** (`minecraft:crafting_shaped`): andamios/embudos/controlador/módulos/puertos/tanque/bomba baratos tier 1.
- **2 de fundición vainilla** (`minecraft:smelting`, 200 t, 0,7 xp): `smelt_iron`, `smelt_copper`.

Cadena mineral: línea superficie (labrada → grava → polvo de piedra → lavado: hierro 3500, cobre 3000, estaño 2500,
bauxita 2000, magnesio 2000, oro impuro 1200) y línea profunda (pizarra → grava → polvo mineral → lavado:
plata 2200, plomo 2500, zinc 2800, níquel 1800, cobalto 1500, carbón 3000). Carbón también en trituradora.
Subproducto polvo de piedra (2500, 4:1) en `chiseled_to_gravel`, `deepslate_to_gravel`, `centrifuge_gravel`.
Coque: `coal_to_coke` / `coal_dust_to_coke` (400 t, coque + 500 mb creosota), `log_to_charcoal` (tag `minecraft:logs` →
carbón vegetal + 250 mb creosota); el coke oven ventea vapor mientras trabaja.

Ejemplo real (`wash_iron.json`):

```json
{
  "type": "erosionflow:scaffold",
  "ingredient": { "item": "erosionflow:stone_dust" },
  "result": { "item": "erosionflow:iron_powder", "count": 1 },
  "duration": 250,
  "module": "erosionflow:scaffold_washer",
  "fluidInput": { "fluid": "minecraft:water", "amount": 250 },
  "byproductFluid": { "fluid": "erosionflow:dirty_water", "amount": 250 },
  "resultChance": 3500
}
```

### Bloques / ítems / fluidos

Bloques (21 en `blocks/EFBlocks.java`): 4 capas de gas (`smoke/sulfur/dust/steam_layer`, `LAYERS` 1–8) +
4 concentraciones (`*_concentration`, `LEVEL` 1–4) + controlador, 5 módulos
(`scaffold_crusher/smelter/washer/centrifuge/coke_oven`), embudo de entrada, embudo de salida,
soporte primitivo, puerto de entrada, puerto de salida, tanque básico, bomba.

Ítems (15 en `registry/EFItems.java`): `stone_dust`, `mineral_dust`, `coal_powder`, `coke`,
`iron/copper/tin/bauxite/magnesium/impure_gold` (línea superficie),
`silver/lead/zinc/nickel/cobalt_powder` (línea profunda). Cada uno con textura propia 32×32 en
`assets/erosionflow/textures/item/<id>.png` + modelo + lang ES/EN (lo clava `ItemResourceTest`).

Fluidos (`registry/EFFluids.java`): `dirty_water` (+ fluyente) y `creosote_oil` (+ fluyente).
**Solo viven en tanques/pipes** (sin bloque ni cubo). Puertos: tanque 3000 mb, `FLUID_HANDLER` solo por la cara
de entrada/salida, `use()` con cubetas vía `FluidUtil` (agua/lava sí; agua sucia no tiene cubeta).
Tanque básico 50000 mb (pasivo, capability por todas las caras); bomba con buffer 4000 mb (empuja abajo y recoge
1 fuente del 3×3×2 de debajo cada segundo; con lagos 2×2 vainilla genera agua infinita: mecánica vainilla).

Pestaña creativa propia (`registry/EFCreativeTabs.java`, icono = controlador). Sin inyección en tabs vainilla.

### Corrosión de sulfuro

`corrode/CorrosionRule` (pura: stone → cobblestone → gravel → sand; deepslate → cobbled_deepslate;
sandstone → sand; la arena es terminal) + `CorrosionHelper` (elige 1 de 6 vecinos). Solo corroe con gas de
sulfuro real tocando el bloque (humo y polvo no corroen): capas con prob 1/4 por tick propio, concentraciones
con prob `1/((5-LEVEL)*2)` (más nivel, más frecuente).

### Compatibilidad opcional (Jade / JEI)

- **Jade** (`compat/jade/`): `ErosionFlowJadePlugin` (`@WailaPlugin`) + `AirTooltip` (aire del chunk, cero paquetes)
  + `MachineTooltip` (`IBlockComponentProvider` + `IServerDataProvider`: formed/tier/running + receta en curso,
  progreso y nivel basic/mid; progreso pintado en el controlador apuntable; puertos/tanque/bomba pintan fluido)
  + `JadeText` (textos puros testeables). Registro común por clase de BlockEntity + cliente por bloque.
- **JEI** (`compat/jei/`): `ErosionFlowJeiPlugin` (`@JeiPlugin`, solo-cliente) + `ScaffoldCategory`
  (`erosionflow:scaffold`: entrada + salida + subproducto con % en tooltip, duración; catalizadores los 5 módulos)
  + `StructureCategory`/`StructureDiagrams` (`erosionflow:structure`: esquemas basic/mid en texto + leyenda).
  Queda un warning en `getBackground()` (API for-removal de JEI 15.56, inevitable y funcional).

## Configuración (SERVER)

`config/EFConfig.java` (`ForgeConfigSpec`, tipo SERVER, sección `erosionflow`).
El valor distribuido vive en `src/main/resources/defaultconfigs/erosionflow-server.toml`.

| Clave | Tipo | Rango | Defecto | Qué hace |
|---|---|---|---|---|
| `lithificationTickInterval` | int | 1–1200 | 20 | Ticks entre procesos de litificación por chunk |
| `enableAtmosphere` | bool | — | `true` | Activa emisión, difusión y niebla de gases |
| `atmosphereRiseMaxY` | int | -64–320 | 250 | Altura Y máxima de subida del humo antes de disiparse |

Se autogenera `erosionflow-server.toml` al primer arranque por Forge.

## Comandos (en juego)

- `/erosionflow air` (permiso 0): aire del chunk propio — humo/sulfuro/polvo/vapor + tier + gas dominante.
- `/erosionflow air set <humo> <sulfuro> <polvo> <vapor>` (permiso 2): fija niveles 0–10000 (los 4 valores
  son obligatorios) para probar tiers sin esperar.
- `/erosionflow recipes` (permiso 0): lista las recetas `erosionflow:scaffold` cargadas; si sale 0, el datapack no cargó.

Implementación: `events/CommonEvents.java` (`onRegisterCommands`, `showAir`, `showRecipes`).

## Geología H1-F6 (vetas agrupadas, roca anfitriona e indicadores)

- Extiende la base de H18-F4 (`Rocas`, `GeneracionVetas`, `ApiVetas`, `VetasMundo`,
  `OreCobreBlock`) a las 10 menas del catálogo: malaquita/caliza, cobre nativo/basalto,
  casiterita/granito, hematita/pizarra, carbón/andesita, oro/diorita, galena y
  argentita/calcita, esfalerita y bauxita/toba. El mapeo completo y la arquitectura
  desacoplada (`PerfilTerreno`, `ProveedorRocaAnfitriona`, `ColocadorVetas`) están en
  [docs/VETAS_H1F6.md](docs/VETAS_H1F6.md).
- Cada veta es un cuerpo continuo y denso de 8–15 bloques (filón, lente o bolsada) con
  grados `pobre`/`normal`/`rico` como estado del bloque (72/144/216 mB), envuelto por su
  roca anfitriona y colocado entero (se reubica si hay bedrock; sustituye sandstone/agua).
  Ronda 1: 2–3 vetas de cobre y 1–2 de hematita por chunk más minerales de distrito, en
  capas; solo las vetas superficiales y completas llevan indicadores agrupados (4–7
  manchas + 2–4 fragmentos claros, 32×32). Cobre garantizado a ≤8 bloques 3D del spawn real.
- `ModificadorMenasVanilla` (`erosionflow:remove_vanilla_ores`) quita los features de
  menas dispersas vanilla y, en chunks nuevos, un barrido retira también las menas de las
  vetas por ruido de 1.18 (`OreVeinifier`) y bloques crudos; configurable en `EFConfig`
  (`generarVetas`, `eliminarMenasVanilla`, `indicadoresSuperficie`, sección `geologia`).
- Diagnóstico: `/erosionflow geologia info|features|ubicar|contar|medir|auditar|spawn`
  (`contar`/`medir`/`auditar` solo manuales, con permiso 2; `medir` es asíncrono por
  forceload y reporta TPS/MSPT; nunca por tick).

## Estructura del repositorio

```text
Mods/
├─ AGENTS.md            # guía de agentes (fuente de arquitectura detallada)
└─ HydroTerra/          # único módulo Gradle (la raíz no compila)
   ├─ README.md         # este archivo
   ├─ build.gradle      # Forge 1.20.1-47.3.0, JUnit 4.13.2, JaCoCo 0.8.11, versionado auto
   ├─ gradle.properties # parallel=false intencional
   ├─ version.properties# modVersion.buildNumber
   ├─ libs/             # jars compileOnly: jade + jei (copiados de la instancia local)
   └─ src/
      ├─ main/java/com/angel/erosionflow/  # código (ver "Arquitectura")
      └─ main/resources/
         ├─ META-INF/mods.toml             # solo forge + minecraft
         ├─ defaultconfigs/erosionflow-server.toml
         ├─ data/erosionflow/recipes/ (38) + tags/fluids/ (acidic/cementing)
         └─ assets/erosionflow/ (blockstates, modelos, texturas, lang es_es/en_us)
```

## Tests

```powershell
cd HydroTerra
.\gradlew.bat test
```

- Los tests que toquen `Registries` / `TagKey` / `ResourceLocation` deben extender `BootstrapTest`
  (`src/test/.../BootstrapTest.java`: hace `Bootstrap.bootStrap()` con `SharedConstants.CHECK_DATA_FIXER_SCHEMA = false`;
  sin eso falla con `Not bootstrapped`). Instanciar `Block`s exige registro no congelado: solo predicados por
  reflexión (ver `SmogIntangibilityTest`). El parseo completo de `Ingredient` exige registros de datapack:
  por eso los tests del serializer usan Gson puro, no `fromJson`.
- Los positivos de tags (`isAcidic == true`) y `CommonEvents.onWorldTick` no son verificables sin juego:
  usa `runServer` + datapack.
