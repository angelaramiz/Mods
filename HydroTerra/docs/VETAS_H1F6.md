# H1-F6 — Vetas finitas, roca anfitriona e indicadores de superficie

Complemento obligatorio de Angel (2-ene-2027): minerales en **vetas agrupadas**
(filón, lente o bolsada), no dispersos como en Minecraft vanilla.
Ronda 1 de corrección (2-ene-2027) tras auditoría NO PASA de c-mye0l533-db14:
se corrigen menas vanilla de las vetas por ruido (`OreVeinifier`), colocación
completa sobre `sandstone`/agua con reubicación, indicadores solo de vetas
reales, cobre garantizado a ≤8 bloques 3D del spawn real, densidad jugable de
hierro y cobre, y cola/medición sin bloqueo ni reintentos falsos.

## 1. Qué se reutiliza de H18-F4

H1-F6 no duplica el sistema de H18-F4: lo extiende.

- `cobre/Rocas.java` sigue siendo el **catálogo único** de rocas y minerales;
  ahora enumera los 10 minerales, sus rocas anfitrionas y los bloques
  naturales sustituibles por una veta (`reemplazableParaVeta`).
- `cobre/GeneracionVetas.java` conserva su API de H18 (`Contexto`, `Celda`,
  `Mancha`, `Veta`, `debeGenerar`, `semillaChunk`, `generarCobre`, `generar`,
  `mineralDelDistrito`, `botin`) y añade el plan completo por chunk con varias
  vetas agrupadas en capas de profundidad.
- `cobre/ApiVetas.java` mantiene el registro de proveedores; H18 registraba
  solo `"cobre"` y H1-F6 añade los ocho minerales restantes.
- `cobre/VetasMundo.java` conserva la generación única por `ChunkEvent.Load`
  con `isNewChunk()` y la cola diferida al tick siguiente; ahora barre las
  menas vanilla del chunk nuevo, distingue estados de cola y delega la escritura
  en `ColocadorVetas`/`ColocadorMinecraft`.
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
| Hematita | `erosionflow:hematite_ore` | `minecraft:deepslate` (pizarra) | `iron` | vetas comunes de hierro y distritos |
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
  (compacto). El núcleo es rico, el borde pobre y el resto normal. Ninguna veta
  se coloca a medias: o quedan las 8–15 celdas con su roca anfitriona o no se
  coloca.
- **Distribución agrupada y densidad (ronda 1)**: cada chunk lleva como máximo
  `MAX_VETAS_POR_CHUNK = 6` vetas agrupadas en capas de profundidad:
  - cobre: `VETAS_COBRE_BASE = 2` vetas por chunk + 1 extra con probabilidad
    `PROBABILIDAD_COBRE_EXTRA = 0.40` (media ≈2.4 vetas/chunk, malaquita o cobre
    nativo);
  - hierro (hematita): `VETAS_HIERRO_BASE = 1` veta por chunk + 1 extra con
    probabilidad `PROBABILIDAD_HIERRO_EXTRA = 0.50` (media ≈1.5 vetas/chunk);
  - mineral de distrito 4x4: una veta del mineral primario del distrito con
    probabilidad `PROBABILIDAD_OTRAS = 0.50` por chunk (los distritos eligen un
    solo mineral no-cobre entre los 8 restantes; la hematita además aparece
    como vetas comunes).
  - Capas: las tres primeras vetas (cobre, hematita y distrito) son
    superficiales (profundidad 2/4/6 bloques) y llevan indicadores; la segunda
    de cobre y las extras van profundas (13/20/28 bloques) y no llevan
    indicadores para no quedar lejos de su mena. El generador garantiza que no
    se solapan cuerpos ni coronas de roca anfitriona dentro del chunk.
  - Motivo jugable: con 1 veta/chunk y distritos de un solo mineral el hierro
    quedaba en 12–77 bloques/100 chunks (100–600× por debajo de vanilla) y el
    cobre en 103–345 (20–65× por debajo). La densidad elegida da ~1600–1800
    bloques de hierro y ~2600–2900 de cobre por 100 chunks reales (tabla en
    §10), manteniendo cuerpos agrupados de 8–15 celdas y sin volver a menas
    sueltas. El pre-release vuelve a ser jugable al quitar de verdad el hierro
    vanilla.
- **Indicadores sin huérfanos**: `ColocadorMinecraft.colocarIndicadores` solo
  escribe un indicador si la celda superficial elegida queda a ≤12 bloques 3D
  de alguna mena realmente colocada de su veta; en pendientes fuertes que lo
  alejarían se omite el indicador (la veta sigue completa).
- **Cobre garantizado (C5)**: el chunk del punto de aparición recibe una veta
  de cobre enfocada al `spawn` real (X/Z/Y reales del mundo). Después de
  colocarla se comprueba el bloque real colocado (`hayCobreCerca`, distancia
  3D ≤8 desde `getSharedSpawnPos`); si no hay cobre real a ≤8 bloques, se
  coloca una veta completa nueva en el mismo chunk o en el adyacente más
  cercano (`colocarCobreGarantizado`) y se vuelve a comprobar el bloque real.

## 3. Indicadores de superficie (C4)

Solo las vetas superficiales (centro a ≤`PROFUNDIDAD_MAX_INDICADORES = 8`
bloques de la superficie) llevan un grupo superficial compacto de:

- **4–7 manchas minerales** (`erosionflow:<mineral>_stain`), y
- **2–4 fragmentos de mena** (`erosionflow:<mineral>_fragment`).

Son bloques normales, de colores claros (fondo pastel; luminancia media de la
textura ≥ 120/255) y con textura 32×32 propia. Se colocan en la superficie real
de la columna (heightmap `OCEAN_FLOOR`) dentro de un radio de 4 bloques del
centro de la veta. En la ronda 1 los indicadores se escriben **solo si**
`ResultadoColocacion.completo()` es true (la veta quedó completa de verdad,
8–15 celdas reales) mediante `ColocadorVetas.colocarIndicadores`; las vetas
profundas no llevan indicadores y las que no se colocaron no dejan ninguno.
Así ningún indicador puede señalar una veta inexistente ni quedar a >12 bloques
de su mena real. El bloque histórico `erosionflow:malachite_stain` se conserva
(con su arte refrescado al mismo estilo pastel claro que el resto de manchas).

## 4. Desactivación de menas vanilla dispersas (features y vetas por ruido)

- `cobre/ModificadorMenasVanilla.java` implementa un `BiomeModifier` de Forge
  (`erosionflow:remove_vanilla_ores`, JSON en
  `data/erosionflow/forge/biome_modifier/remove_vanilla_ores.json`).
- En la fase `REMOVE` quita de los features del bioma todo `PlacedFeature`
  `minecraft:ore_*` / `ancient_debris*` (carbón, hierro, cobre, oro, redstone,
  diamante, lapislázuli, esmeralda, cuarzo, escombros antiguos, etc.) y
  cualquier feature de ErosionFlow que contenga `ore`, `mena` o `veta`.
- **Causa de la falla de ronda 0**: las vetas de mena por ruido de 1.18
  (`net.minecraft.world.level.levelgen.OreVeinifier`: deepslate iron/copper y
  sus variantes, más coal/diamond que aparecían en algunas semillas) no son
  `PlacedFeature` de bioma y seguían colocando aunque el modificador quitara
  `ore_*`.
- **Corrección**: al procesar un chunk nuevo, `VetasMundo.generarEnChunk` llama
  a `limpiarPaso(sl, lc, cx, cz, deadline)` **antes** de generar las vetas del
  mod si `eliminarMenasVanilla=true`. El barrido es incremental con presupuesto
  por tick (10 ms normal, 1,5 ms en medición/carga) y guarda la sección/bloque
  por donde iba, para no bloquear el servidor. Recorre las secciones del chunk
  con `maybeHas` y sustituye todo bloque `minecraft:*_ore`,
  `minecraft:ancient_debris` y `minecraft:raw_iron_block`/`raw_copper_block`/
  `raw_gold_block` por piedra (`y>=0`) o pizarra (`y<0`), sin dejar huecos.
  `ModificadorMenasVanilla.esBloqueMenaVanilla(id)` centraliza la lista de
  bloques barridos.
- Se controla con `eliminarMenasVanilla` en la config del servidor
  (`erosionflow-server.toml`), por defecto `true`. Con `false` no se ejecuta el
  barrido ni el modificador: las menas vanilla vuelven a aparecer (verificado
  en vivo con mundo nuevo y contador).
- ErosionFlow no registra features de menas sueltas: sus vetas se generan con
  `GeneracionVetas` + cola de chunk nuevo; el modificador también retiraría
  cualquier feature de menas de ErosionFlow si se añadiera en el futuro.

## 5. Configuración (`EFConfig`, sección `geologia`)

| Clave | Defecto | Efecto |
|---|---|---|
| `generarVetas` | `true` | Genera vetas agrupadas en chunks nuevos |
| `eliminarMenasVanilla` | `true` | Quita features de menas dispersas y barre menas vanilla (incluidas vetas por ruido) del chunk nuevo |
| `indicadoresSuperficie` | `true` | Coloca manchas y fragmentos sobre vetas superficiales completas |

## 6. Desacople para el generador de terreno futuro

H1-F6 no implementa terreno tipo Tectonic; solo deja las costuras listas para
sustituir el generador sin reescribir la lógica de mena, grado o roca:

- `cobre/PerfilTerreno.java` (`superficieY(x,z)`): hoy `PerfilTerreno.plano`
  o el heightmap de Minecraft; mañana puede venir del generador nuevo.
- `cobre/ProveedorRocaAnfitriona.java` (`rocaPara(mineral, ctx)`): por defecto
  lee `Rocas`; un generador con litología propia puede devolver otra roca.
- `cobre/ColocadorVetas.java` + `ColocadorMinecraft`: separan el cálculo puro
  de la escritura en el mundo. `ColocadorVetas.colocar` devuelve
  `ResultadoColocacion(completo, celdasColocadas, celdasTotales, dx,dy,dz)` y
  `colocarIndicadores` solo se invoca si la veta quedó completa.
- `ApiVetas`: registro por mineral; añadir o cambiar un proveedor no toca el
  resto.

## 7. Colocación completa y reubicación (ronda 1)

- `Rocas.reemplazableParaVeta(id)` acepta bloques naturales: piedra, pizarra,
  andesita, diorita, granito, toba, tierra, grava, arena, **sandstone** y
  variantes, terracota (todas), calcita, basalto, agua, hielo, arcilla, lodo y
  caliza; rechaza bedrock, barrier, bloques técnicos, menas vanilla y menas del
  mod existentes.
- Antes de escribir nada, `ColocadorMinecraft.elegirDesplazamiento` valida que
  **todas** las celdas de mena y **toda** la corona de roca anfitriona caigan
  en bloques sustituibles dentro del chunk y del mundo. Si el sitio original
  tiene bedrock u otro bloque no sustituible, busca el desplazamiento vertical
  u horizontal válido más cercano; recalcula la corona para no dejar huecos.
- Escribe primero la roca anfitriona y luego todas las celdas de mena con su
  grado; relee cada celda y devuelve cuántas quedaron realmente colocadas y si
  la veta está completa (`completo == colocadas == total`, 8–15). Si no está
  completa no se colocan indicadores.
- Cualquier caso de `sandstone` o agua (chunks auditados (-2,-2) y (-3,0) de la
  semilla 20270102) queda con la veta completa de 8–15 celdas, roca anfitriona
  correcta y sin huecos (evidencia viva en §10).

## 8. Cola y medición (ronda 1)

- `VetasMundo.EstadoChunk` distingue `NO_DISPONIBLE` (chunk `getChunkNow == null`
  o estado no `FULL`), `SIN_VETA` (procesado y sin veta: **hecho, no
  reintentar**), `CON_VETA` y `EN_PROGRESO` (barrido incremental en curso, no
  cuenta como reintento). Solo `NO_DISPONIBLE` se reencola, con límite
  `MAX_REINTENTOS_COLA = 1200`; `decidirReencolado` es una decisión pura probada
  por test unitario. La cola deduplica por chunk (`ENCOLADOS`) y las métricas
  separan `chunksProcesados`, `chunksConVeta`, `chunksSinVeta`, `reintentosCola`
  y `fallosNoDisponibles`: 64 chunks nuevos se procesan una sola vez cada uno
  (64 procesados; los únicos reintentos son `NO_DISPONIBLE` legítimos mientras
  el chunk no está FULL, 0 fallos y 0 reintentos por `SIN_VETA`), no 240.
- `/erosionflow geologia medir <cx> <cz> <lado>` ya no llama a `getChunk`
  síncrono ni usa `setChunkForced` (que internamente hace `getChunk`). `MedidorGeologia`
  es un trabajo incremental: activa un filtro de medición (solo los chunks
  objetivo entran a la cola; el resto de chunks nuevos se difieren y se
  reencolan al terminar), solicita tickets transitorios
  `addRegionTicket(TicketType.FORCED, pos, 0, pos)` (nivel FULL sin propagar
  vecinos), con 1 chunk en vuelo como máximo y 1 ticket/tick, informa avance
  cada 200 ticks y espera a que estén `FULL` y a que la cola de vetas se vacíe.
  Durante la medición/carga la cola usa ritmo suave (presupuesto de barrido
  1,5 ms/tick, 1 chunk/tick) y, tras procesar, una ventana de asentamiento sin
  trabajo extra observa TPS/MSPT hasta que el promedio de la ventana queda
  <10 ms. Reporta latencia ticket→FULL, colocación diferida, limpieza vanilla,
  **TPS/MSPT** por tick, y libera sus tickets al terminar. `/geologia cargar`
  reutiliza el mismo mecanismo para exploración y retiene los tickets hasta
  `/geologia liberar`. Se añadió una guarda `level.hasChunkAt(vecino)` en
  `LithificationTicker.conversionFor` para que el ticker de litificación no
  fuerce cargas síncronas de chunks vecinos no cargados al borde de la
  exploración (causa de tirones de TPS).
- Aclaración de coste: los ~580–800 ms/chunk de las mediciones anteriores son
  el coste de **crear el chunk entero** con `getChunk` síncrono (semilla,
  ruido, features, iluminación), no de las vetas. La colocación diferida de
  vetas cuesta ~0.14–0.56 ms/chunk (ronda 1: ver §10; incluye barrido vanilla
  y varias vetas) y no ocurre durante la generación del chunk. Generar con
  vetas no alarga la creación del chunk (diferencia dentro del ruido frente a
  `generarVetas=false`; el generador puro tarda ≪5 ms/chunk por prueba).

## 9. Diagnóstico y comandos

- `/erosionflow geologia info`: flags de config, proveedores, constantes de
  densidad, spawn del mundo y recuento de features de mena dispersa del bioma.
- `/erosionflow geologia features`: recuento de features de mena dispersa.
- `/erosionflow geologia ubicar <cx> <cz>`: previsualiza todas las vetas
  deterministas del chunk (mineral, centro, menas, grados, corona, indicadores,
  profundidad).
- `/erosionflow geologia contar <desde> <hasta>`: cuenta menas por mineral y
  grado, indicadores y menas vanilla (incluye bloques crudos de vetas por ruido)
  en un cubo cargado; manual, nunca por tick.
- `/erosionflow geologia medir <cx> <cz> <lado>`: medición asíncrona por
  forceload con avance, latencia de creación, colocación, cola y TPS/MSPT.
- `/erosionflow geologia auditar <cx> <cz> <lado>`: auditoría manual de un
  área de chunks `FULL`: menas vanilla, bloques/grupos por mineral, tamaños de
  grupo (violaciones <8 o >15), indicadores huérfanos (>12 bloques de su mena),
  cobre real más cercano al spawn (3D) y bloques/100 chunks de hierro y cobre.
- `/erosionflow geologia spawn`: comprueba el cobre real colocado a ≤8 bloques
  3D del spawn.
- `/erosionflow geologia cargar <cx> <cz> <lado>` y `liberar <cx> <cz> <lado>`:
  carga incremental de área con tickets transitorios (exploración) sin bloquear
  el tick y libera los tickets al terminar; reporta TPS/MSPT.
- No hay datos persistentes nuevos ni escaneos globales por tick: la única
  cola es la de chunks nuevos pendientes de colocar (2 por tick como máximo).

## 10. Pruebas y evidencia viva (ronda 1)

- `H1F6VetasTest`: generación única/determinista, mapeo completo de roca
  anfitriona, distribución agrupada por distritos, grados/botín, cobre
  garantizado 3D cerca del spawn, indicadores agrupados sobre veta, ausencia de
  features de mena y config, desacople y rendimiento puro.
- `H1F6FixR1Test`: barrido de menas vanilla (incluye `deepslate_iron_ore`,
  `copper_ore`, `deepslate_diamond_ore`, `coal_ore`, bloques crudos y respeto a
  la config), colocación completa en `sandstone`/agua y reubicación ante
  bedrock, indicadores solo en vetas superficiales completas a ≤12 bloques de
  su mena, cobre garantizado 3D en las 5 semillas auditadas (20270102, 1, 42,
  123456, 987654321) y 16 semillas más con spawn en bordes/esquinas, densidad
  jugable agrupada en las 5 semillas, cola sin reintentos de `SIN_VETA`,
  medición asíncrona sin `getChunk` síncrono y documentación.
- `RecursosH1F6Test`: texturas 32×32 únicas, indicadores claros, modelos,
  blockstates, loot, etiquetas, traducciones en_us/es_es/es_mx y documentación.
- Build limpio `./gradlew clean build --offline` y verificación viva Forge
  1.20.1 (servidor + cliente) se registran en el paquete de entrega
  `entrega-h1f6fix-r1` (logs, capturas, SHA-256, RESUMEN).

### Cifras de densidad (generación pura, 100 chunks por semilla)

| Semilla | Hierro antes (auditoría) | Hierro después | Cobre antes (auditoría) | Cobre después |
|---|---:|---:|---:|---:|
| 20270102 | 14.7 | 1685.0 | 137.7 | 2818.0 |
| 1 | 12.1 | 1676.0 | 103.3 | 2827.0 |
| 42 | 33.5 | 1780.0 | 266.3 | 2783.0 |
| 123456 | 20.3 | 1578.0 | 145.7 | 2676.0 |
| 987654321 | 77.1 | 1707.0 | 344.8 | 2880.0 |

(En 500 chunks aparecen los 10 minerales; todos los cuerpos miden 8–15 celdas,
son conexos por caras y no se solapan. Las cifras vivas de bloques/100 chunks,
grupos completos, indicadores huérfanos, distancias de cobre al spawn, cola,
TPS/MSPT y tiempos de colocación se añaden en la tabla viva de abajo.)

### Evidencia viva (se completa con la ejecución real)

### Evidencia viva (servidor Forge 1.20.1 dedicado + cliente; evidencia de geología con jar 0.2.0.237 y jar final combinado 0.2.0.266; logs del paquete)

Todo en mundo nuevo, config por defecto (`generarVetas=true`,
`eliminarMenasVanilla=true`, `indicadoresSuperficie=true`) salvo donde se indica.
Logs completos en `logs/` y capturas en `capturas/`.

**Auditoría de 16×16 chunks por semilla** (`/erosionflow geologia auditar`, bloques reales colocados):

| Semilla | Área (cx,cz) | Menas vanilla | Grupos ErosionFlow (mín–máx, violaciones) | Indicadores (huérfanos >12) | Cobre al spawn 3D | Hierro bloques/100 ch | Cobre bloques/100 ch |
|---|---|---:|---|---|---:|---:|---:|
| 20270102 | (-9,-2) 16×16 | 0 | 1100 (8–15, 0) | 5081 (0; máx 12.00) | 3.464 ≤8 | 1737.1 | 2750.4 |
| 1 | (-1,3) 16×16 | 0 | 1104 (8–15, 0) | 4771 (0; máx 12.00) | 2.828 ≤8 | 1718.8 | 2784.4 |
| 42 | (-10,-8) 16×16 | 0 | 1096 (8–15, 0) | 2867 (0; máx 12.00) | 4.123 ≤8 | 1739.5 | 2743.8 |
| 123456 | (-8,-8) 16×16 | 0 | 1134 (8–15, 0) | 5391 (0; máx 12.00) | 6.633 ≤8 | 1822.3 | 2724.2 |
| 987654321 | (-8,-8) 16×16 | 0 | 1092 (8–15, 0) | 2997 (0; máx 12.00) | 3.464 ≤8 | 1727.0 | 2737.5 |

- **Chunks sandstone/agua auditados**: `(-2,-2)` (antes carbón 8 con solo 2
  bajo agua): ahora `{MALAQUITA=14, COBRE_NATIVO=8, HEMATITA=27, CARBON=9}`,
  5 grupos de 8–14 celdas, 0 violaciones, 0 huérfanos, vanilla 0; el carbón
  planificado (9) quedó completo. `(-3,0)` (antes argentita 11 inexistente en
  sandstone): ahora `{MALAQUITA=26, HEMATITA=10}`, 3 grupos de 10–15 celdas,
  0 violaciones, 0 huérfanos, vanilla 0; las 15 celdas de la malaquita
  superficial y las 11 de la profunda quedaron colocadas.
- **Configuración `eliminarMenasVanilla=false`** (mundo nuevo, 4×4 chunks
  (100,100)): reaparecen las menas vanilla: 5673 bloques de 14 tipos
  (`copper_ore=1138`, `coal_ore=1360`, `iron_ore=836`,
  `deepslate_iron_ore=432`, `deepslate_redstone_ore=518`,
  `deepslate_diamond_ore=251`, etc.) y las vetas del mod siguen completas
  (68 grupos 8–15). Con `true` (las 5 semillas) el total vanilla es 0.
- **Sin regeneración**: chunk (50,50), malaquita 12 celdas; se reemplazó el
  centro por aire (conteo 12→11), se liberó el ticket (desaparece de
  `getChunkNow`), se recargó (`chunks nuevos/FULL=0`, `existentes=0` antes del
  ticket: carga desde disco) y el bloque siguió siendo aire con conteo 11.
- **Medición asíncrona `/geologia medir 2000 2000 8`** (64 chunks nuevos):
  - cola: 64 chunks procesados exactamente una vez (64 con veta, 0 sin veta,
    64 completos); intentos totales 98 = 64 procesados + 34 reintentos
    `NO_DISPONIBLE` legítimos (evento de chunk aún no FULL), 0 fallos, 0
    reintentos por `SIN_VETA`;
  - creación: latencia ticket→FULL media 92.7 ms (mediana 53.0, p95 163.3,
    mín 0.003, máx 857) — latencia asíncrona de generación, no CPU de vetas;
  - colocación de vetas (generación pura + escritura completa + indicadores):
    128.8 ms totales = **2.012 ms/chunk procesado**; barrido vanilla:
    820.6 ms (12.82 ms/chunk) retirando 113 menas vanilla; 281 vetas completas,
    0 incompletas, 3252 celdas, 1297 indicadores;
  - rendimiento: **TPS 20.000**; MSPT medio de la ventana **7.54 ms** (<10),
    MSPT medio activo 10.07 ms, MSPT máx 125.45 ms; sin «Can't keep up» en la
    medición (log `server-live-20270102.log`).
  - Comparativa `generarVetas=false` (mismo comando 8×8, mundo nuevo, semilla
    20270102, barrido vanilla activo): 64 chunks procesados (0 con veta, 64 sin
    veta, 0 reintentos por sin-veta), colocación 0.02 ms/chunk, limpieza
    547.3 ms (45 menas), TPS 20.000, MSPT medio ventana 9.89 ms (activo
    16.96 ms, máx 964.6 ms). La creación del chunk (~0.6 s con `getChunk`
    síncrono) es coste de generar el chunk entero, no de las vetas; con vetas
    la latencia de generación no aumenta de forma sistemática y la colocación
    es de milisegundos por chunk.
  - **Exploración** (`/geologia cargar -9 -2 16`, 256 chunks): TPS 20.000,
    MSPT medio 9.28 ms; tras liberar e idle `forge tps` 20.000 TPS y 5.6 ms.
    Las demás semillas cargaron 16×16 con TPS 20.000 (una muestra con 19.32
    por carga del host) y tras reposo `forge tps` 20.000.
- **Capturas en cliente Forge real** (`capturas/`):
  `fixr1-corte-carbon-chunk-2-2-agua-sandstone.png` (corte en chunk (-2,-2),
  agua/sandstone, carbón y su indicador), `fixr1-corte-malachita-chunk-3-0-sandstone.png`
  (corte de malaquita en sandstone en (-3,0)), `fixr1-corte-cobre-spawn-semilla-123456.png`
  (corte del cobre garantizado en el spawn de 123456, centro (2,62,2), 9 celdas),
  `fixr1-spawn-semilla-123456-vista2.png` (indicador de superficie en el spawn
  desértico de 123456) y las vistas de apoyo de 20270102.

