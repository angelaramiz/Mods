# ErosionFlow — Motor de contaminación (H6)

Documento vivo del hito H6. Cada fase añade su sección; los valores son los
predeterminados y se pueden ajustar en `EFConfig` cuando la fase lo indica.

## Reglas generales

- La contaminación es **moderada y por chunk**: `AtmosphereStorage` guarda un
  arreglo de 9 gases por chunk y dimensión, solo para chunks con algún valor
  distinto de cero. El tope por gas es `AtmosphereSim.CAP` (10,000).
- Los datos por bloque solo existen en bloques activos (block entities
  encendidas o procesando); nunca se guarda temperatura/emisión de bloques
  apagados.
- Sin voxels ni mini-bloques; sin energía animal. El mantenimiento real es el
  pilar central del mod, pero su motor es H19 y no se implementa en H6.
- Todos los ajustes generales respetan `erosionflow.enableAtmosphere` y
  `erosionflow.contaminationScale` (0 desactiva la emisión/simulación; 1 normal).

## H6-F1 — Emisión por proceso

### Gases

`AtmosGas` conserva los índices estables de CO2(0), CH4(1), N2O(2), SO2(3),
HFC(4), SF6(5) y vapor(6), y añade al final **CO(7)** y **polvo(8)**. CO y polvo
se representan solo con partículas de chunk (no tienen capas ni bloques de gas);
el vapor y los demás gases conservan sus capas 32×32.

`AtmosphereStorage.load` migra los mundos guardados: los arreglos de 3 y 4 gases
de las eras antiguas se mapean como antes, y los de **7 gases** (H3) se conservan
añadiendo ceros para CO y polvo (7 → 9). Nunca se pierde información.

### Tasas por combustible y temperatura

El cálculo vive en un solo lugar: `com.angel.erosionflow.atmos.Emisiones`.
Perfil base (unidades/s de combustión continua, antes de temperatura y proceso):

| Perfil | CO2 | SO2 | CO | Polvo | Notas |
|---|---:|---:|---:|---:|---|
| Carbón mineral | 18 | 5 | 4 | 8 | bastante polvo y SO2 por su azufre |
| Carbón vegetal | 14 | 1 | 3 | 3 | menos SO2 y polvo |
| Coque | 20 | 2 | 2 | 1 | menos polvo/ceniza, sigue emitiendo CO2 |
| Creosota | 10 | 1 | 2 | 0 | residuo líquido |
| Madera (fogata) | 4 | 0 | 1 | 1 | fuente temprana pequeña |
| Almas (fogata de almas) | 2 | 4 | 1 | 1 | azufre |

- La temperatura real (de `TemperaturaMundo` y `FuentesCalor`) multiplica las
  emisiones entre **0.75** (300 °C) y **1.25** (1,600 °C o más): aumento limitado.
- El CO se multiplica por 1.6 por debajo de 700 °C, 1.0 entre 700 y 1,000 °C y
  0.6 por encima; el aire forzado (`AireForzado`, fuelle o alto horno) reduce el
  CO al **35 %**.
- Cada proceso aplica un factor acotado: horno ×1.0, alto horno ×1.25, ahumador
  ×0.8, caldera ×0.85, crisol ×0.5, fundidora ×0.35, fogata ×1.0.
- Un crisol calentado solo por lava no tiene combustible propio y **no emite**
  gases de combustión. Las fogatas emiten una cantidad pequeña.
- La coquería emite gas de coquería (CH4 + CO2 + CO + algo de polvo) mientras
  procesa.

### Emisores registrados (sin recorrer bloques inactivos)

`RegistroEmisores` mantiene un registro activo por dimensión y chunk
(`RegistroActivos`, testeable sin mundo):

- Se **registra** un emisor cuando se enciende: horno/alto horno/ahumador
  vanilla con `lit=true`, caldera con `BurnTicks > 0`, fundidora/coquera con
  trabajo activo, crisol con `CombustibleRestante > 0` y su combustible,
  fogata encendida. Los eventos de cambio de bloque (`NeighborNotifyEvent`) y
  los propios avisos de las máquinas mantienen el registro al día.
- Se **retira** al apagarse, romperse (`BreakEvent`) o descargarse el chunk
  (`ChunkEvent.Unload`).
- Al **cargar** un chunk (`ChunkEvent.Load`) se restaura con un único escaneo de
  block entities del chunk. `AtmosphereTicker` solo recorre la lista de
  emisores activos del chunk; los chunks limpios sin emisores ni fuentes
  estáticas no se procesan (`AtmosphereTicker.debeProcesar`).
- Las máquinas usan el combustible realmente consumido cuando lo conocen:
  la caldera guarda `FuelId`, la fundidora guarda su último combustible
  resuelto, el crisol guarda `CombustibleId`. Los hornos vanilla usan el
  combustible presente en su ranura de combustible (si está vacía se asume
  carbón mineral).
- No hay doble conteo: se eliminaron los `add` directos de la caldera, la
  fundidora y la coquera al almacén; todo sale de `RegistroEmisores` /
  `ApiEmisiones`.

### API para procesos futuros

```java
ApiEmisiones.emitir(level, pos, AtmosGas.CO2, cantidad); // (nivel, posición, tipo, cantidad)
ApiEmisiones.emitirTasa(level, pos, Emisiones.Tasa.deArreglo(...));
```

H4, el humo de leña y la fractura por fuego de H7-F6 pueden usar esta entrada
sin duplicar emisiones. Respeta `enableAtmosphere` y `contaminationScale`.

### Comandos y Jade

- `/erosionflow contaminacion` muestra el nivel del chunk actual con desglose de
  los 9 gases, tier, gas dominante, emisores activos en el chunk y en la
  dimensión y la emisión total por segundo. `/erosionflow air` sigue disponible
  (ahora con CO y polvo).
- Jade muestra «Emite: …» con las tasas por segundo de un emisor activo
  (`compat/jade/EmisionesJade`).

### Pruebas

`EmisionesTest`, `RegistroEmisoresTest`, `AtmosphereStorageTest` (migración de 3,
4 y 7 gases), `AtmosGasTest` (índices 7 y 8), `JadeTextTest` y
`AtmosphereGatesTest`.

## H6-F2 — Acumulación, viento y recuperación

### Viento por dimensión

`com.angel.erosionflow.atmos.Viento` define dirección (ángulo en radianes;
0° = +X/Este, 90° = +Z/Sur) y fuerza 0..1. Sin viento fijado es determinista
a partir de la semilla de la dimensión y el tick de juego (`Viento.para`):
el ángulo gira muy despacio (~4 días por vuelta) con una oscilación suave y la
fuerza varía entre 0.25 y 0.85, siempre de forma gradual. El viento fijado por
un operador se guarda en `AtmosphereStorage` (`vientoFijo/angulo/fuerza`).

- `/erosionflow viento` muestra dirección (grados y cardinal), fuerza y si es
  automático o fijado.
- `/erosionflow viento fijar <grados> <fuerza>` (permiso 2) lo fija para las
  pruebas y `/erosionflow viento quitar` (permiso 2) vuelve al automático.

### Dispersión con viento (`AtmosphereSim`)

`windWeights(angulo, fuerza)` reparte pesos entre los 4 vecinos {+X, -X, +Z, -Z}:
la dirección del viento recibe la mayor parte, los dos lados una parte menor
(20 % de peso lateral cada uno antes de normalizar) y el sentido contrario
al viento no recibe arrastre; al bajar la fuerza se mezcla con una difusión
isotrópica (25 % por vecino) para conservar la difusión pequeña en calma.
`transferenciasConViento` suma gradiente (3 % del excedente × peso) y arrastre
(5 % de la masa propia × fuerza × peso por paso) y:

- solo transfiere entre chunks cargados (`ChunkTracker` + `getChunkNow`); si el
  vecino está descargado no se le envía nada y **no se crea entrada ni se carga
  el chunk**;
- conserva la masa al transferir entre chunks cargados;
- respeta el tope `CAP` del vecino (si está lleno no acepta más y la masa se
  queda en el origen).

### Recuperación natural

`AtmosphereSim.recuperar` aplica por paso (≈1 s por chunk) una tasa lenta con
paso fraccionario estocástico; las tasas están en `RECUP_*`:

| Gas | Tasa/s | Notas |
|---|---:|---|
| CO2 | 0.000128 | un chunk a 10,000 se limpia en ~3 días de Minecraft |
| CH4 | 0.00016 | |
| N2O | 0.00014 | |
| SO2 | 0.000085 | resiste más que el CO2 |
| HFC | 0.00010 | |
| SF6 | 0.00005 | el más estable |
| CO | 0.000115 | |
| Polvo | 0.004 | se deposita antes que todos los gases |
| Vapor | 0.005 | condensa rápido |

- La lluvia añade `RECUP_LLUVIA = 0.0004` por segundo a todos los gases.
- Los árboles cercanos añaden hasta `RECUP_ARBOLES = 0.00005`; se calcula con
  un muestreo de 4 columnas con heightmap (hojas/troncos), sin recorrer bloques.
- Sin valores negativos; cuando todos los gases llegan a cero,
  `AtmosphereStorage.shift` elimina la entrada del chunk (`hasAny` falso,
  `totalChunks` baja).
- Al descargar un chunk se guarda su último tick (`ultimoTick`, persistido en
  NBT); al volver a cargarlo `AtmosphereTicker.alCargarChunk` aplica
  `recuperarTiempo` (exponencial determinista, en seco) por los segundos
  transcurridos. Los chunks descargados no se simulan continuamente.

### Procesado y sincronización

- `AtmosphereTicker.tickChunk` solo procesa chunks con emisores activos,
  contaminación o fuentes estáticas conocidas (`debeProcesar`); el resto se
  omite (`chunksOmitidos`). Los chunk con emisores activos o contaminación
  marcan `marcarTick`.
- `Net.syncAir` guarda por jugador el último estado enviado de cada chunk:
  solo manda chunks contaminados cercanos (radio 3) cuyo valor cambió
  (`SincronizacionAire.cambioRelevante`); al quedar limpio envía una entrada en
  ceros para apagar la niebla y reutiliza `ClientAirCache`. No reenvía estados
  idénticos.

### Pruebas

`VientoTest`, `DispersionVientoTest` (dos direcciones, conservación, tope y
vecino descargado), `RecuperacionTest` (días de Minecraft, polvo antes que
gases, lluvia/árboles, offline y eliminación de la entrada) y
`SincronizacionAireTest`.

## H6-F3 — Chimeneas y filtros

### Chimeneas apilables

Bloques normales (sin BlockEntity, sin voxels) que se apilan verticalmente:

| Bloque | Era | Ladrillo/receta | Factor de dispersión |
|---|---|---|---:|
| `chimney_brick` | H9 Edad del Hierro | 7 `minecraft:brick` → 2 | 1.00 |
| `chimney_fire_clay` | H10 Preindustrial | 7 `fire_clay_bricks` → 2 | 1.15 |
| `chimney_silica` | H11 1.ª Revolución Industrial | 7 `silica_bricks` → 2 | 1.25 |
| `chimney_magnesia` | H12 2.ª Revolución Industrial | 7 `magnesia_bricks` → 2 | 1.35 |

- La chimenea se conecta al emisor colocándola **encima** o **junto a él**
  (prioridad encima; si no, vecinos horizontales). `ConexionHumos` recorre la
  pila de chimeneas y filtros, eleva el punto de emisión a la boca superior
  (`boca`) y guarda la conexión en caché; la caché se invalida con una versión
  por dimensión cuando cambian bloques (`NeighborNotifyEvent`, `BreakEvent`,
  carga/descarga de chunk), nunca se recalcula cada tick.
- Altura máxima configurable: `erosionflow.chimeneaAlturaMax` (32 por defecto;
  1..64). Si hay más bloques de chimenea que el máximo, la salida se considera
  obstruida. Si la boca está tapada por un bloque sólido o fluido, el emisor
  emite **como si no tuviera chimenea** (contaminación local completa) y Jade
  avisa «¡Salida obstruida!».
- La chimenea **no elimina** contaminación: `Humos.repartir` conserva
  exactamente la masa de cada gas. La fracción dispersada es
  `min(0.80, 0.04 × factor_variante × altura)` y se reparte entre
  `1 + min(4, altura/8)` chunks a favor del viento (dirección de rejilla de 8
  rumbos según el viento actual), con pesos decrecientes; el resto queda en el
  chunk local. Cuanto más alta es la chimenea, menor es la contaminación
  local con la misma fuente y el mismo tiempo.
- Si un chunk de dispersión no está cargado, su parte se queda en el chunk
  local (no se crean entradas en chunks descargados). El humo visible de las
  columnas (`growEmissionLayers`) sale por la boca superior de la chimenea.
- La chimenea no duplica emisión: cada emisor activo se procesa una sola vez
  por paso en `AtmosphereTicker.tickChunk` y su tasa pasa una sola vez por
  filtros y reparto. Jade muestra «Chimenea: N bloques de altura».

### Filtros

| Bloque | Era | Capacidad | Polvo | CO | SO2 | Receta |
|---|---|---:|---:|---:|---:|---|
| `filter_ash` | H10 Preindustrial | 240 | 85 % | 25 % | 20 % | 6 `steel_ingot` + 2 `charcoal` + 1 `coke` |
| `filter_sulfur` | H11 1.ª Revolución Industrial | 300 | 60 % | 40 % | 85 % | 4 `steel_plate` + 4 `steel_ingot` + 1 `coke` |

- Los filtros se instalan en la pila: encima del emisor, entre el emisor y la
  chimenea o encima de la chimenea. El gas pasa por los filtros de abajo hacia
  arriba antes de dispersarse; cada uno captura solo polvo, CO y SO2 (el CO2 y
  el resto de gases no se capturan). La captura consume capacidad; si se llena,
  deja de capturar y el gas restante pasa igual (reduce la contaminación total
  mientras tiene capacidad).
- Ambos filtros son de una era posterior a la chimenea de ladrillo (H10/H11 >
  H9) y sus recetas exigen acero; las chimeneas refractarias usan los tres
  niveles de ladrillo de H3 sin recetas que entreguen ladrillos gratis.
- Subproductos al retirar con clic derecho: `erosionflow:slag` (escoria/ceniza)
  = `polvo_capturado / 80` y `erosionflow:sulfur_residue` (residuo de azufre) =
  `so2_capturado / 30`. No hay bucle de recursos: la escoria no vuelve a metal
  y el residuo de azufre es un subproducto sin receta de retorno. Al llenarse
  el filtro avisa en Jade («Lleno: clic derecho para retirar subproductos») y
  emite señal de comparador (0..15 según carga) hasta que el jugador lo vacía.
- Solo los filtros que han capturado algo guardan datos en NBT
  (`FiltroBlockEntity.saveAdditional` no escribe nada si está vacío).
- `compat/jade/HumosJade` muestra altura/obstrucción de chimeneas y
  carga/capacidad/lleno de filtros.

### Pruebas

`HumosTest` (alturas, conservación, viento, obstrucción), `FiltrosTest`
(captura de cada filtro, capacidad, subproductos, eras) y
`RecursosH6F3Test` (modelos, texturas 32×32, loot, traducciones, recetas y
`docs/chains/contaminacion.md`).

## H6-F4 — Efectos

### Nivel general del chunk

El nivel general es la **mayor concentración entre los gases dañinos** (todos
menos el vapor de agua; incluye CO2, CH4, N2O, SO2, HFC, SF6, CO y polvo):

- **Limpio**: `< 400` (`umbralContaminacionBajo`).
- **Bajo**: `>= 400` y `< 1,800` → neblina visible y hojas pardas.
- **Alto**: `>= 1,800` (`umbralContaminacionAlto`) → lluvia ácida (si además
  llueve de verdad) y daño al respirar.

El vapor nunca cuenta como contaminación dañina.

### Efectos

- **Neblina** (`SmogClientEvents`): se reutiliza la niebla existente pero con
  `Efectos.factorNeblina`: 0 en aire limpio, 0.25–0.60 en contaminación baja y
  0.60–1.0 en alta, multiplicada por `intensidadNeblina`. El color lo pone el
  gas dañino dominante (sin vapor).
- **Hojas pardas** (`ColoresHojas`): tinte visual por chunk en el cliente
  (`RegisterColorHandlersEvent.Block`) que mezcla el color de follaje original
  hacia `#9C6B2F` según el nivel (25 % en el umbral bajo hasta 90 % en alto,
  por `intensidadHojas`). No reemplaza ni destruye bloques; cuando el aire se
  limpia el color vuelve exactamente al original.
- **Lluvia ácida** (`AtmosphereTicker.acidRainConConfig`): solo con nivel alto,
  lluvia real y `efectoLluviaAcida`; ya no empieza a 400 (umbral viejo de H3
  actualizado en `acidRainAttempts` y `acidRainWears` a 1800). Por chunk y paso
  respeta el presupuesto `presupuestoBloquesLluvia` (2 intentos por defecto):
  - daña cultivos expuestos (`CropBlock`/`StemBlock`, reduce edad y puede
    romperlos) con `probabilidadCultivo` (0.35) si `efectoDanioCultivos`;
  - degrada algunos bloques expuestos (suelo/roca por `CorrosionRule`/
    `AcidChain.next`, con probabilidad 1/4 por intento) si `efectoDanioBloques`;
  - nunca toca bloques con BlockEntity (contenedores, máquinas) ni bloques del
    propio mod; solo actúa donde `canSeeSky` (los refugios con techo protegen);
  - siembra charcos/film ácido con probabilidad baja reutilizando `seedAcid`.
  La cadena antigua de corrosión/ácido se aplica una sola vez por este método
  unificado (no hay doble aplicación); `AcidRainClient` solo pinta la lluvia
  verde cuando `Efectos.hayLluviaAcida` es cierto.
- **Daño al respirar** (`applyAirEffects`): con nivel alto, jugador en
  supervivencia/aventura y sin máscara, `danioJugador` (1.0 = medio corazón)
  cada `intervaloDanioJugadorTicks` (100 ticks = 5 s): daño moderado, no mata
  en pocos segundos. Creativo y espectador son inmunes. El daño usa la fuente
  mágica del juego.
- **Máscara antigás** (`erosionflow:mask`): se equipa en la ranura de la cabeza
  (casco) y protege del daño por aire contaminado mientras `mascaraProtege`
  esté activo; el tooltip lo indica. No protege del calor ni de otros daños.
  Receta: 3 cueros + 2 carbones vegetales (sin forma).
- **Coordinación con efectos antiguos**: los efectos de hambre/náusea (tiers
  4500/8000) y los de bichos siguen disponibles pero bajo
  `efectoAireAdicional` y el interruptor general; la lluvia ácida antigua ya
  no se ejecuta aparte. Todo se apaga con `efectosContaminacion=false`.

### Configuración (`EFConfig`, sección `contaminacion_efectos`)

| Clave | Defecto | Uso |
|---|---:|---|
| `contaminationScale` | 1.0 | multiplicador general de contaminación (0 desactiva emisión/simulación) |
| `efectosContaminacion` | true | interruptor general de efectos |
| `efectoNeblina` | true | neblina |
| `efectoHojasPardas` | true | tinte pardo de hojas |
| `efectoLluviaAcida` | true | lluvia ácida (visual y daño) |
| `efectoDanioCultivos` | true | daño a cultivos |
| `efectoDanioBloques` | true | daño a bloques expuestos |
| `efectoDanioJugador` | true | daño al respirar |
| `efectoAireAdicional` | true | hambre/náusea y efectos de bichos en tiers altos |
| `mascaraProtege` | true | la máscara anula el daño por aire |
| `umbralContaminacionBajo` | 400 | umbral de contaminación baja |
| `umbralContaminacionAlto` | 1800 | umbral de contaminación alta |
| `intensidadNeblina` | 1.0 | 0..3 |
| `intensidadHojas` | 1.0 | 0..1 |
| `danioJugador` | 1.0 | daño por golpe (medio corazón) |
| `intervaloDanioJugadorTicks` | 100 | ticks entre golpes |
| `presupuestoBloquesLluvia` | 2 | intentos por chunk y paso |
| `probabilidadCultivo` | 0.35 | probabilidad de dañar cultivo por intento |
| `multiplicadorRecuperacion` | 1.0 | 0 desactiva la recuperación natural |
| `chimeneaAlturaMax` | 32 | altura máxima de chimenea (H6-F3) |

Los valores visuales (interruptores, umbrales e intensidades de neblina/hojas)
se sincronizan al cliente con `EfectosSync` al entrar al mundo.

### Rendimiento

`/erosionflow rendimiento` muestra además chunks contaminados, emisores activos
y el coste del motor de contaminación (ms/paso promedio, último paso, pasos,
chunks procesados y omitidos). `MetricasServidor` reinicia las métricas de
ambos motores al iniciar `/erosionflow rendimiento medir <s>` y escribe en el
log y el chat TPS promedio/mínimo, MSPT promedio/máximo, bloques activos,
métricas térmicas y de contaminación.

Pruebas: `EfectosTest` (umbrales, configurabilidad, niebla, hojas, lluvia con y
sin lluvia, alta/baja, daño con/sin máscara, creativo inmune, sincronización),
`AtmosphereGatesTest` (umbral alto 1,800), `RecursosH6F4Test` y la prueba de
que chunks limpios y emisores apagados no se procesan.

### Medición real de TPS y MSPT (cliente Forge 1.20.1 en vivo, 65 s por tramo)

Escenario (`/erosionflow rendimiento medir 65`): 100 emisores activos
(fogatas encendidas con chimenea de ladrillo y filtro de ceniza/azufre
alternados) repartidos en 4 chunks, 56 chunks sembrados con contaminación
moderada que se dispersan hasta 636 chunks contaminados, y carga de H3 de
500 bloques calientes + 1,000 pilas calientes en barriles (500 bloques activos
en el mapa disperso). Registro en `logs/benchmark-tps-mspt.txt`.

| Tramo (65 s) | TPS prom | TPS mín | MSPT prom | MSPT máx | Chunks contaminados | Emisores activos | Motor contaminación (acum / pasos) |
|---|---:|---:|---:|---:|---:|---:|---:|
| Línea base | 20.00 | 19.96 | 4.77 ms | 30 ms | 0 | 0 | 0.000 ms / 0 pasos (45,656 chunks omitidos) |
| Bajo carga | 20.00 | 19.98 | 5.56 ms | 24 ms | 636 | 100 | 435.899 ms / 34,981 pasos (0.0125 ms/paso prom; último 0.006 ms) |

El servidor se mantiene en 20 TPS sin caída notable; el motor de contaminación
consume ~0.436 s repartidos en 65 s (≈0.0125 ms por paso de chunk procesado)
frente a 535 ms acumulados del motor térmico de H3 en el mismo tramo. Capturas
en vivo: `H6-F4-rendimiento-base.png`, `H6-F4-rendimiento-carga-activa.png`,
`H6-F4-rendimiento-bajo-carga.png`, `H6-F4-rendimiento-tras-limpiar.png`.
