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
