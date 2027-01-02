# Canales de colada y gravedad solo para líquidos (H3-F11)

> **H3-F15**: unidades en pepitas (1 pepita = 16 mB; 1 lingote = 9; 1 bloque
> = 81 = 1,296 mB). Capacidad del canal: 81 pepitas (1,296 mB). Caudal: 15
> pepitas (240 mB) cada 8 ticks. Migración de NBT antiguo en mB truncando
> hacia abajo (1,000 mB → 62 pepitas = 992 mB), sin crear metal y con aviso
> registrado. Ver también `docs/TEMPERATURA.md`.

Este documento describe la fase **H3-F11**. La gravedad en ErosionFlow se
aplica **solo a líquidos** dentro de canales de colada (y a los fluidos
normales de Minecraft). **No existe un motor general de gravedad o física
para bloques**: ningún bloque sólido cae, se derrumba, gira ni se mueve, y no
hay bloques que caen nuevos.

## Canal de colada (`erosionflow:casting_channel`)

- Bloque normal abierto con forma de artesa, **revestido de ladrillo de
  arcilla refractaria de nivel 1** (`erosionflow:fire_clay_bricks`, H3-F3; su
  producción en supervivencia llega con H9-F2). El propio bloque del canal es
  el revestimiento: no hace falta colocar ladrillos aparte.
- Tiene **orientación** (`facing`, hacia dónde baja) y **conexión** con los
  canales vecinos del mismo nivel (propiedades `norte`, `este`, `sur`,
  `oeste`, calculadas al colocar y al cambiar los vecinos).
- Un canal colocado **un bloque más abajo** que el anterior forma la
  pendiente: el metal avanza hacia el bloque de abajo (primero el de abajo en
  la dirección del canal, luego los laterales más bajos) y, si no hay salida
  más baja, hacia el canal de enfrente al mismo nivel. **Nunca sube por sí
  solo**.
- **Límite térmico del nivel 1: unos 1,500 °C** (`Aislamiento` nivel 1,
  configurable con `aislamientoNivel1UsoC`). El metal que llega por encima de
  ese límite se rechaza (`CanalColadaLogica.aceptaTemperatura`): el canal no
  lo atraviesa como si nada. Un bloque común (piedra, tierra, etc.) **no es
  un canal**: el metal no lo atraviesa ni lo usa de conducto; solo los
  canales, los moldes abiertos y los cucharones reciben metal.
- **Datos por bloque solo mientras está activo**: el `CanalColadaBlockEntity`
  guarda material, la cuenta entera en **pepitas** (0..81), temperatura,
  estado del acero y tapón. Capacidad por defecto: **81 pepitas = 1,296 mB
  por bloque de canal** (`canalCapacidadMb`); una partida anterior en mB se
  migra truncando hacia abajo a pepita entera (1,000 mB → 62 pepitas = 992 mB)
  con aviso en el log, nunca creando metal. Al vaciarse se
  eliminan los datos (también del NBT): un canal vacío no guarda datos activos.
- **Procesamiento por intervalos y solo activos**: `CanalColadaRed` mantiene
  un registro disperso de los canales que tienen metal líquido en movimiento;
  cada `canalIntervaloTicks` (8 ticks por defecto) mueve hasta 15 pepitas
  (`canalCaudalMb` = 240 mB) por canal activo y enfría con el motor de H3
  (`canalTauTicks`, 1,200 ticks por defecto, multiplicado por
  `multiplicadorTiempo`). Si no queda metal en movimiento, el canal sale del
  registro y no se sigue procesando. Los canales vacíos y los taponados no
  se procesan.
- **Solidificación y tapón**: el metal conserva su temperatura y se enfría
  según H3. Si baja de su punto de solidificación (`fusionC` de la tabla de
  materiales H1; para el arrabio sustituto, 1,150 °C), se solidifica dentro
  del canal, lo marca con `tapon=true` y lo **tapa**. El jugador retira el
  tapón con clic derecho y recupera el metal solidificado sin perderlo
  (lingotes/láminas/bloques o gota con la masa exacta; en acero conserva su
  estado). Romper el canal también devuelve el metal. El evento queda como
  base para el mantenimiento de H19; H19 no se implementa aquí.

## Salidas, moldes y cucharones

- El metal puede entrar al canal con el **cucharón de colada**
  (`erosionflow:casting_ladle`, ítem de 1,000 mB con temperatura y estado),
  desde el convertidor Bessemer (H12-F2) o mediante la API
  `CanalColadaBlockEntity.recibirFundido(...)` / `DestinoFundido`.
- El canal entrega a **moldes abiertos** (`erosionflow:mold_ingot`,
  `mold_plate`, `mold_block`, `mold_bar`) y a **cucharones** conservando los
  mB; los moldes reciben con `MoldBlockEntity.recibirFundido(...)` y luego
  enfrían y solidifican como en H3/H18-F2.
- El cucharón también recoge metal de un canal (clic derecho con el cucharón
  vacío) y lo vierte en otro canal, en un molde adyacente o en la boca del
  Bessemer.

## Relación con el flujo de metal fundido de H3-F7

- El metal fundido de H3-F7 (`erosionflow:molten_*`, `MoltenMetalBlock`)
  sigue existiendo fuera de los canales con el flujo vanilla de fluidos
  (`slopeFindDistance=2`, `levelDecreasePerBlock=2`, `tickRate=10`) y su
  enfriamiento/solidificación en `FundidosActivos`. No se cambió su física ni
  la de otros fluidos.
- **Diferencia con el canal**: el canal es un bloque de artesa con
  BlockEntity que guarda **mB por bloque** (1000 mB), solo transporta hacia
  abajo/adelante, tiene límite térmico de nivel 1 (1,500 °C), no se puede
  colocar en el mundo como fluido y forma tapones recuperables. El fluido de
  H3-F7 ocupa bloques de fluido del mundo y solidifica en el bloque de metal.

## Capturas y pruebas

- `CanalesColadaTest` prueba: flujo hacia abajo por una pendiente y que no
  sube, llegada a molde y cucharón conservando mB, solidificación y tapón
  recuperable, bloques sólidos que no se mueven, canales vacíos sin datos
  activos en NBT ni en el registro, límite de 1,500 °C, y recursos (modelo,
  textura 32×32, traducciones, botín). `IndependenceTest` sigue sin
  referencias a LinePipes y `RecipeDocsTest` en verde.
- Capturas en vivo: metal corriendo por un canal con pendiente hasta un
  molde, canal tapado por metal solidificado y el mismo tras retirar el tapón
  (ver `docs/ENTREGA_H3F11.md` en la entrega del hito).

## Sustitutos mínimos de H3-F11

| Necesidad | Sustituto actual | Fase futura que lo sustituye |
|---|---|---|
| Ladrillo de arcilla refractaria nivel 1 | `erosionflow:fire_clay_bricks` (solo creativo) como revestimiento del canal | H9-F2 (producción) |
| Receta del canal | Sin receta de supervivencia; creativo y `/erosionflow` | H9-F2 |
| Cucharón | Ítem `erosionflow:casting_ladle` con NBT (material, mB, °C, estado) | Cucharón definitivo de H12/H9 |
| Molde de colada | `MoldBlockEntity` de H3 con `DestinoFundido` | H2/H7 moldes propios |
| Mantenimiento del tapón | Retiro manual con recuperación de metal | H19 |
