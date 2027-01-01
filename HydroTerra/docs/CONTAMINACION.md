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
