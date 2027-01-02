# H1-F6 — Vetas finitas, roca anfitriona e indicadores de superficie

Complemento obligatorio de Angel (2-ene-2027): minerales en **vetas agrupadas**
(filón, lente o bolsada), no dispersos como en Minecraft vanilla.

## 1. Qué se reutiliza de H18-F4

H1-F6 no duplica el sistema de H18-F4: lo extiende.

- `cobre/Rocas.java` sigue siendo el **catálogo único** de rocas y minerales;
  ahora enumera los 10 minerales y sus rocas anfitrionas.
- `cobre/GeneracionVetas.java` conserva su API de H18 (`Contexto`, `Celda`,
  `Mancha`, `Veta`, `debeGenerar`, `semillaChunk`, `generarCobre`, `botin`) y
  añade la generación de los demás minerales y las formas de cuerpo.
- `cobre/ApiVetas.java` mantiene el registro de proveedores; H18 registraba
  solo `"cobre"` y H1-F6 añade los ocho minerales restantes.
- `cobre/VetasMundo.java` conserva la generación única por `ChunkEvent.Load`
  con `isNewChunk()` y la cola diferida al tick siguiente; ahora delega la
  escritura en `ColocadorVetas`/`ColocadorMinecraft`.
- `blocks/OreCobreBlock.java` se conserva como subclase de
  `blocks/OreMineralBlock.java`; `OreCobreBlock.GRADO` es el mismo estado de
  bloque que usan todas las menas.
- `Grado` (pobre 72 mB / normal 144 mB / rico 216 mB), los seis ítems de cobre
  existentes, `malachite_stain`, la caliza, el cuaderno de rocas y
  `FracturaFuego` no cambian de id ni de comportamiento.

## 2. Mapeo de menas, grados y rocas anfitrionas

Cada mena aparece **solo** en su roca anfitriona. La generación sustituye la
roca común del subsuelo que envuelve la veta por esa roca anfitriona (bloques
normales de Minecraft), de modo que el cuerpo queda siempre ligado a ella.

| Mineral (`Rocas.Mineral`) | Id de mena | Roca anfitriona | Material | Dónde aparece |
|---|---|---|---|---|
| Malaquita | `erosionflow:malachite_ore` | `erosionflow:limestone` (caliza) | `copper` | vetas de cobre |
| Cobre nativo | `erosionflow:native_copper_ore` | `minecraft:basalt` (basalto) | `copper` | vetas de cobre |
| Casiterita | `erosionflow:cassiterite_ore` | `minecraft:granite` (granito) | `tin` | distritos no-cobre |
| Hematita | `erosionflow:hematite_ore` | `minecraft:deepslate` (pizarra) | `iron` | distritos no-cobre |
| Carbón mineral | `erosionflow:coal_ore` | `minecraft:andesite` (andesita) | `carbon` | distritos no-cobre |
| Oro | `erosionflow:gold_ore` | `minecraft:diorite` (diorita) | `gold` | distritos no-cobre |
| Galena | `erosionflow:galena_ore` | `minecraft:calcite` (calcita) | `lead` | distritos no-cobre |
| Esfalerita | `erosionflow:sphalerite_ore` | `minecraft:tuff` (toba) | `zinc` | distritos no-cobre |
| Argentita | `erosionflow:argentite_ore` | `minecraft:calcite` (calcita) | `silver` | distritos no-cobre |
| Bauxita | `erosionflow:bauxite_ore` | `minecraft:tuff` (toba) | `aluminum` | distritos no-cobre |

La piedra común (`minecraft:stone`) es estéril y no aloja ninguna mena.

- **Grado**: estado `grado` del bloque (`pobre`, `normal`, `rico`). Al minar
  suelta una pieza del mismo grado (`erosionflow:<mineral>_<grado>`, 72/144/216
  mB de metal equivalente). No hay voxels, mini-bloques ni BlockEntity.
- **Formas**: cada veta es un cuerpo continuo y denso de 8–15 celdas de mena
  (conectado por caras): `FILON` (alargado), `LENTE` (achatado) o `BOLSADA`
  (compacto). El núcleo es rico, el borde pobre y el resto normal.
- **Distribución agrupada**: el cobre conserva la probabilidad de H18 (40 %
  de chunks; chunk de aparición garantizado). Los demás minerales se agrupan
  por **distritos** de 4×4 chunks (64×64 bloques): el distrito elige un mineral
  primario y solo los chunks de ese distrito dentro de la ventana de
  probabilidad (25 %) pueden generar una veta suya. Entre vetas queda roca
  estéril; como máximo hay **una veta por chunk** entre todos los proveedores.
- **Cobre garantizado (C5)**: el chunk del punto de aparición siempre recibe
  una veta de malaquita o cobre nativo centrada a menos de 8 bloques del spawn
  (`Contexto.garantizada` + foco real del spawn).

## 3. Indicadores de superficie (C4)

Cada veta lleva un grupo superficial compacto de:

- **4–7 manchas minerales** (`erosionflow:<mineral>_stain`), y
- **2–4 fragmentos de mena** (`erosionflow:<mineral>_fragment`).

Son bloques normales, de colores claros (fondo pastel; luminancia media de la
textura ≥ 120/255) y con textura 32×32 propia. Se colocan en la superficie real
de la columna (heightmap) dentro de un radio de 4 bloques del centro de la
veta; la veta está justo debajo (3–4 bloques bajo la superficie), así que cada
indicador señala una veta real y nunca aparece en un chunk sin veta. El bloque
histórico `erosionflow:malachite_stain` se conserva (con su arte refrescado al
mismo estilo pastel claro que el resto de manchas).

## 4. Desactivación de menas vanilla dispersas

- `cobre/ModificadorMenasVanilla.java` implementa un `BiomeModifier` de Forge
  (`erosionflow:remove_vanilla_ores`, JSON en
  `data/erosionflow/forge/biome_modifier/remove_vanilla_ores.json`).
- En la fase `REMOVE` quita de los features del bioma todo `PlacedFeature`
  `minecraft:ore_*` / `ancient_debris*` (carbón, hierro, cobre, oro, redstone,
  diamante, lapislázuli, esmeralda, cuarzo, escombros antiguos, etc.) y
  cualquier feature de ErosionFlow que contenga `ore`, `mena` o `veta`.
- Se controla con `eliminarMenasVanilla` en la config del servidor
  (`erosionflow-server.toml`), por defecto `true`. Con `false` vuelven los
  features vanilla (útil para comparar/medir).
- ErosionFlow no registra features de menas sueltas: sus vetas se generan con
  `GeneracionVetas` + cola de chunk nuevo; el modificador también retiraría
  cualquier feature de menas de ErosionFlow si se añadiera en el futuro.
- El bloque `minecraft:copper_ore` y sus equivalentes siguen existiendo como
  bloques vanilla, pero no se generan de forma dispersa en mundos nuevos con la
  config por defecto.

## 5. Configuración (`EFConfig`, sección `geologia`)

| Clave | Defecto | Efecto |
|---|---|---|
| `generarVetas` | `true` | Genera vetas agrupadas en chunks nuevos |
| `eliminarMenasVanilla` | `true` | Quita features de menas dispersas de los biomas |
| `indicadoresSuperficie` | `true` | Coloca manchas y fragmentos sobre las vetas |

## 6. Desacople para el generador de terreno futuro

H1-F6 no implementa terreno tipo Tectonic; solo deja las costuras listas para
sustituir el generador sin reescribir la lógica de mena, grado o roca:

- `cobre/PerfilTerreno.java` (`superficieY(x,z)`): hoy `PerfilTerreno.plano`
  o el heightmap de Minecraft; mañana puede venir del generador nuevo.
- `cobre/ProveedorRocaAnfitriona.java` (`rocaPara(mineral, ctx)`): por defecto
  lee `Rocas`; un generador con litología propia puede devolver otra roca.
- `cobre/ColocadorVetas.java` + `ColocadorMinecraft`: separan el cálculo puro
  de la escritura en el mundo. `VetasMundo` solo gestiona el evento de chunk
  nuevo y la cola; `GeneracionVetas` no importa clases de Minecraft.
- `ApiVetas`: registro por mineral; añadir o cambiar un proveedor no toca el
  resto.

## 7. Diagnóstico y comandos

- `/erosionflow geologia info`: flags de config, proveedores y recuento de
  features de mena dispersa en el bioma actual (debe ser 0 con la config por
  defecto).
- `/erosionflow geologia features`: recuento de features de mena dispersa del
  bioma actual.
- `/erosionflow geologia ubicar <cx> <cz>`: previsualiza (sin colocar) las
  vetas deterministas del chunk con la semilla del mundo.
- `/erosionflow geologia contar <desde> <hasta>`: cuenta menas por mineral y
  grado, indicadores, y menas vanilla dispersas en un cubo cargado (solo
  diagnóstico manual; nunca por tick).
- `/erosionflow geologia medir <cx> <cz> <lado>`: genera `lado×lado` chunks
  nuevos y reporta ms/chunk de creación (media, mediana, p95, min, max), coste
  de colocación de vetas y coste total.
- No hay datos persistentes nuevos ni escaneos globales por tick: la única
  cola es la de chunks nuevos pendientes de colocar (2 por tick como máximo).

## 8. Pruebas

- `H1F6VetasTest`: generación única/determinista, mapeo completo de roca
  anfitriona, distribución agrupada y estéril, conectividad del cuerpo,
  distritos, grados/botín, cobre garantizado cerca del spawn, indicadores
  agrupados que apuntan a la veta, ausencia de menas vanilla dispersas
  (matcher + recurso del modificador), desacople de terreno/roca y rendimiento
  de la generación pura.
- `RecursosH1F6Test`: texturas 32×32 únicas, indicadores claros, modelos,
  blockstates, loot, etiquetas, traducciones en_us/es_es/es_mx y documentación.
- Verificación en juego real (cliente Forge 1.20.1) y medición por chunk en
  mundo nuevo quedan registradas en el paquete de entrega de la tarea.

## 9. Medición real en mundo nuevo (jar 0.2.0.236)

Servidor Forge 1.20.1 dedicado, mundo nuevo con semilla 20270102, tres áreas
nuevas de 4×4 chunks por configuración (48 chunks nuevos por configuración),
`/erosionflow geologia medir <cx> <cz> 4`:

| Config | Creación de chunk (media de las 3 áreas) | Mediana | Colocación de vetas (total por área) | Coste añadido por chunk nuevo |
|---|---:|---:|---:|---:|
| A: `generarVetas=true`, `eliminarMenasVanilla=true` | 766.67 ms | 696.64 ms | 2.4 / 19.8 / 4.7 ms | +0.15 / +1.24 / +0.29 ms (media +0.56 ms; ≤0.14 %) |
| B: `generarVetas=false`, `eliminarMenasVanilla=true` | 806.27 ms | 783.95 ms | 0 ms | 0 ms |

La diferencia de creación entre A y B queda dentro del ruido del host (A fue
incluso algo más rápida en esta muestra); la colocación diferida de vetas
cuesta menos de 1 ms por chunk nuevo y nunca ocurre durante la creación del
chunk (cola de 2 chunks/tick). El generador puro tarda mucho menos de 5 ms por
chunk (prueba `generacionPuraEsRapida`).

Configuración de menas dispersas comprobada en vivo con mundo nuevo:

- A/B (`eliminarMenasVanilla=true`): bioma plains 21 features, taiga 22
  features, 0 features de mena dispersa; escaneo de 4×4 chunks (757,760
  bloques) → 0 menas vanilla. En A, la misma zona de 4×4 chunks mostró 3 vetas
  agrupadas de ErosionFlow (malaquita 14, cobre nativo 33, esfalerita 32
  bloques) con sus indicadores y 0 menas dispersas.
- C (`eliminarMenasVanilla=false`, para comparar): plains 45 features con 24
  features de mena dispersa; escaneo de 2×2 chunks → 13 tipos de mena vanilla
  (p. ej. `copper_ore=253`, `iron_ore=184`, `coal_ore=168`). El interruptor
  funciona en ambos sentidos.

Verificación en cliente Forge 1.20.1 (capturas en el paquete de entrega):

- Indicadores superficiales agrupados en 5 escenas (malaquita cerca del spawn,
  hematita, casiterita, cobre nativo y galena), con manchas y fragmentos de
  colores claros sobre la veta real.
- 5 cortes de terreno mostrando la veta con su roca anfitriona: malaquita en
  caliza, hematita en pizarra, casiterita en granito, cobre nativo en basalto y
  galena en calcita.
- Generación única: se reemplazó una mena de malaquita por aire (conteo 12→11),
  se descargó el chunk (forceload fuera + viaje al Nether) y al recargarlo el
  bloque siguió siendo aire y el conteo siguió en 11; no se regeneró.
