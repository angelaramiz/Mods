# Convertidor Bessemer fijo (H12-F2)

> **H3-F15/F18**: capacidad de carga **81 pepitas = 1,296 mB**; sangrado
> **16 mB = 1 pepita por tick** (se usa 16 mB; el balance no requiere 32 mB).
> El NBT nuevo guarda `CargaPepitas`, `AceroPendientePepitas` y
> `MetalPerdidoPepitas`; una partida vieja con `CargaMb` se migra con aviso.
> El sangrado mueve pepitas enteras y descuenta exactamente esas pepitas.

Este documento describe **H12-F2**. Es un multibloque **fijo** de placas de
acero remachadas con revestimiento refractario obligatorio de **ladrillo de
sílice** (nivel 2). Solo el renderizador del controlador anima una rotación
estética (estilo Create); **ningún bloque real se mueve, gira ni se vuelca**.
Se apoya en H3 (motor térmico, moldes, `RevestimientoHorno`), H6
(`ApiEmisiones`), H18 (`ValidadorEstructura`, controladores, eras) y H3-F11
(`casting_channel`, `DestinoFundido`, `Cucharón de colada`).

## Sustitutos mínimos y fases futuras

| Necesidad de H12-F2 | Sustituto mínimo actual | Fase futura que lo sustituye |
|---|---|---|
| Ladrillo de sílice nivel 2 | `erosionflow:silica_bricks` (bloque existente de H3, solo creativo) como revestimiento obligatorio, 31 bloques por convertidor | **H11-F2** (producción y receta; no se añade receta de supervivencia) |
| Placas de acero remachadas | Bloque `erosionflow:riveted_steel_plate` (textura propia 32×32, solo creativo) para la carcasa | **H12-F1** (producción de placas de acero; sin receta que adelante el hito) |
| Controlador de estructura | Controlador propio `erosionflow:bessemer_controller` que extiende `ValidadorEstructura` de H18-F5 | **H2-F3** (controlador general de multibloques) |
| Arrabio líquido | API `Arrabio` / fluido Forge `erosionflow:molten_pig_iron` (sin ficha en el datapack H1 para no alterar su tabla de 16), punto de fusión 1,150 °C, disponible en creativo (cucharón de muestra) y por comando de operador `/erosionflow cucharon llenar pig_iron` o `/erosionflow arrabio llenar <pos> <mb>` | **H9 / H12** (alto horno de arrabio) |
| Cucharón | Ítem `erosionflow:casting_ladle` de H3-F11 con NBT (material, mB, °C, estado); también hay cucharones de muestra de arrabio y acero en creativo | H12/H9 (cucharón definitivo) |
| Soplador a vapor | Bloque `erosionflow:steam_blower` mínimo que consume **vapor** de una caldera `ScaffoldBoilerBlockEntity` adyacente o de un tanque/puerto con `IFluidHandler` que contenga `erosionflow:steam`. Sin energía animal ni combustible | **H11** (máquina de vapor completa); para pruebas, `/erosionflow vapor llenar <pos> <mb>` llena un tanque con vapor |
| Revestimiento con vida de campaña | `BessemerLogica` reutiliza el patrón de `RevestimientoHorno` de H18: grietas 0/1/2, aviso por Jade/humo, agotado a las 12 coladas por defecto y revestido de nuevo con clic derecho con `erosionflow:silica_bricks` | **H19** (motor general de mantenimiento) |
| Tuberías refractarias | **Excluido**: H16-F2 pertenece solo al add-on LinePipes × ErosionFlow. La salida del Bessemer va a canales de colada de ErosionFlow, moldes o cucharones. ErosionFlow base tiene **0 referencias a LinePipes** | H16 (add-on aparte) |

H3-F11/H12-F2 **no implementan** H2, H7, H8, H9, H11, el resto de H12 ni
H19. Los andamios existentes y las estructuras de marcos de cobre de H18
siguen funcionando sin cambios.

## Estructura fija (5×5×4)

Coordenadas locales con el controlador en `(0,0,0)`, `x` a la derecha (según
`facing`), `y` arriba y `z` hacia el fondo (detrás de la fachada):

- **Carcasa exterior (placas de acero remachadas, `riveted_steel_plate`)**:
  los 16 bloques del perímetro de cada capa `y=0..3`, salvo:
  - `(0,0,0)` → **controlador** `bessemer_controller` (fachada = `facing`)
  - `(-2,0,2)` → **caja de aire** `bessemer_air_box` (lado izquierdo, base)
  - `(2,1,4)` → **válvula de sangrado** `bessemer_valve` (esquina derecha-trasera, `y=1`)
  - `(0,2,4)` → **salida de escoria** `bessemer_slag_outlet` (fondo, `y=2`,
    **más arriba** que la válvula de acero en `y=1`)
- **Revestimiento interior obligatorio de sílice (`silica_bricks`)**: **31**
  bloques:
  - `y=0`: los 7 bloques interiores del anillo 3×3 (x=-1..1, z=1..3) salvo
    las 2 **toberas** `bessemer_tuyere` en `(-1,0,2)` y `(1,0,2)`
  - `y=1,2,3`: el anillo interior 3×3 (8 bloques por capa)
- **Boca superior** `bessemer_mouth` en `(0,3,2)`: carga de arrabio por
  arriba con cucharón y **capability de fluidos de Forge** (`IFluidHandler`).
- **Hueco interior** (aire) en `(0,1,2)` y `(0,2,2)`.
- **Soplador a vapor** (`steam_blower`): no es bloque estructural fijo; se
  coloca adyacente a la caja de aire (`(-3,0,2)` en local) y se comprueba al
  soplar. Sin soplador o sin vapor no hay soplado.

Total: 98 bloques requeridos (31 de sílice) + 2 huecos de aire. La validación
es pura (`BessemerEstructura.validar` → `ValidadorEstructura.validarBessemer`)
y se dispara al colocar/romper bloques cercanos (`ControladorBessemer`,
eventos `EntityPlaceEvent`/`BreakEvent`), al colocar el controlador y al
cargar el bloque; nunca escanea el mundo en cada tick. Si falta sílice o se
sustituye por otro bloque (por ejemplo `fire_clay_bricks`, nivel 1, que
**no** sustituye a la sílice), el resultado es `Motivo.SILICE` con el bloque
hallado, el esperado y sus coordenadas; otros errores son `Motivo.PATRON`.
El controlador y Jade muestran el bloque y el motivo exactos.

## Carga por la boca superior

- **Cucharón**: clic derecho con `casting_ladle` lleno de arrabio en la boca
  (`bessemer_mouth`) o en el controlador. Solo se acepta `pig_iron` líquido y
  caliente: si la temperatura es inferior a su punto de fusión (**1,150 °C**)
  se rechaza y no se procesa. El arrabio de muestra sale a 1,300 °C.
- **Capability de fluidos de Forge**: `BessemerMouthBlockEntity` implementa
  `IFluidHandler` y solo acepta `erosionflow:molten_pig_iron`; la temperatura
  se lee del NBT térmico del `FluidStack` (si no trae, 1,300 °C). Cualquier
  tubería o tanque estándar de Forge puede cargar por la boca sin depender de
  LinePipes. `/erosionflow arrabio llenar <pos> <mb>` usa esta capability
  para pruebas en vivo.
- Capacidad por colada: **1,000 mB** (`bessemerCapacidadMb`). No se carga
  otra colada mientras se sopla o mientras hay acero pendiente de sangrar.

## Base: toberas, caja de aire y soplador a vapor

- La base lleva 2 toberas (`bessemer_tuyere`) y la caja de aire
  (`bessemer_air_box`). El soplador a vapor (`steam_blower`) adyacente a la
  caja de aire consume vapor: **1 mB/tick** de soplado (`bessemerVaporPorTick`)
  de una caldera `ScaffoldBoilerBlockEntity` vecina o de un `IFluidHandler`
  adyacente con `erosionflow:steam`. No usa energía animal ni fuelle.
- **Sin combustible**: no usa combustible externo; la oxidación del carbono del arrabio calienta el
  baño desde la temperatura de carga hasta **~1,600 °C** con el modelo de H3
  (`BessemerLogica.temperaturaBano`, constante de 150 ticks, tope 1,600 °C,
  tobera/horno). No hay ninguna fuente de calor externa en el proceso.
- Si falta soplador o vapor, el arrabio espera cargado sin iniciar el
  soplado; si se corta el vapor durante el soplado, la colada se evalúa con
  los ticks soplados hasta ese momento (puede quedar frágil o degradada).

## Soplado, llama y resultados

- Duración óptima: **400 ticks** (20 s con `multiplicadorTiempo = 1`), con
  ventana de "en su punto" de **360–440 ticks** (±10 %). El avance escala con
  el multiplicador global `multiplicadorTiempo` de H3 como el resto de
  procesos térmicos; las pruebas y la medición de rendimiento se hicieron a
  tiempo normal (`multiplicadorTiempo = 1`).
- **Llama sobre la boca** (propiedad `llama` del controlador 0..3 + lámina
  emisiva `bessemer_flame.png` y partículas; sin mover bloques):
  - `1`: soplado, llama alta azul-blanca;
  - `2`: acero **listo**, la llama baja y se vuelve naranja pequeña;
  - `3`: soplado excesivo, llama roja alta con humo;
  - `0`: sin llama.
- **Resultados** (`BessemerLogica.evaluar`):
  - **En su punto** (360–440 ticks): acero líquido íntegro, estado
    `en_su_punto`.
  - **Soplado detenido antes de tiempo** (< 360 ticks): acero **frágil**
    (`fragil`), conserva el metal; se muestra en Jade y en el tooltip del
    producto (`EstadoAcero` viaja por cucharón, canal, molde y láminas/lingotes).
  - **Soplado excesivo** (> 440 ticks): se quema el hierro; por cada tick de
    exceso se pierde 0,05 % del metal (tope 25 %, documentado). El acero
    restante queda **degradado** (`degradado`) y la escoria aumenta (3 ítems
    de escoria en vez de 2).
- El soplado se puede detener antes con clic derecho en el controlador con
  mano vacía (o cortando el vapor). El estado se muestra en Jade (baño,
  carbono %, ticks, llama, acero pendiente, revestimiento) y en el chat.

## Salidas: válvula de acero, canal y escoria

- **Válvula de sangrado lateral** (`bessemer_valve`, en `(2,1,4)`, esquina derecha-trasera, `y=1`):
  se abre con **clic derecho** (propiedad `abierta`) o con **redstone**
  (`hasNeighborSignal`, propiedad `senal` para el modelo). Con acero pendiente
  y estructura válida, deriva acero a `bessemerCaudalSangradoMb` = **25 mB por
  tick** (500 mB/s) hacia el bloque en la dirección `facing` de la válvula:
  - **canal de colada** `casting_channel` (H3-F11) vía `DestinoFundido`, o
  - **molde abierto** (`mold_ingot`, `mold_plate`, `mold_block`, `mold_bar`), o
  - **cucharón**: clic derecho en la válvula con `casting_ladle` vacío recoge
    acero con su temperatura y estado.
- El acero sale a **≤ 1,500 °C** (`temperaturaSangrado`), dentro del límite
  de 1,500 °C del revestimiento nivel 1 del canal, aunque el baño llegue a
  ~1,600 °C durante el soplado.
- **Escoria**: sale por la salida separada **más arriba** (`y=2` frente a
  `y=1` del acero), al terminar el sangrado. Forma elegida: **ítems de
  escoria existentes** (`erosionflow:slag`, 2 ítems por colada, 3 si hubo
  soplado excesivo) expulsados al exterior de la salida (`posSalidaEscoriaExterior`)
  con humo y partículas; se pueden recoger. El bloque `slag_block` de H3 sigue
  existiendo.
- La emisión del soplado es **moderada** y pasa siempre por
  `ApiEmisiones.emitirTasa(...)`: 2 CO2, 1 vapor, 2 CO y 1 polvo por segundo de
  soplado (un puff cada 20 ticks). Un contador persistido garantiza que cada
  intervalo se registre **una sola vez** aunque el bloque se recargue o se
  procese dos veces en el mismo tick. Nunca se escribe directo en
  `AtmosphereStorage`.

## Animación de giro (solo renderizador)

El renderizador del **controlador** (`BessemerRenderer`) dibuja un recipiente
pequeño girando sobre la boca del convertidor durante la carga o la colada
(`animTicks`), además de la llama sobre la boca. Es solo una animación visual:
los bloques reales del multibloque (carcasa, sílice, boca, válvula, salida)
son bloques normales que **nunca se mueven, giran ni se vuelcan**, y no existe
ningún motor de física.

## Vida de campaña del revestimiento de sílice

- Reutiliza el patrón de `RevestimientoHorno` de H18: cada colada terminada
  incrementa el desgaste (`BessemerLogica.trasColada`). Con
  `bessemerVidaColadas = 12` por defecto:
  - 0–5 coladas: grietas 0;
  - 6–9 coladas: grietas 1 (≥ 50 %, aviso visual en el controlador y humo);
  - 10–11 coladas: grietas 2 (≥ 80 %, muy agrietado);
  - 12 coladas: **revestimiento agotado**; el convertidor no sopla ni carga
    hasta revestirlo (Jade lo indica en rojo).
- **Revestir de nuevo**: clic derecho en el controlador con ladrillo de
  sílice (`erosionflow:silica_bricks`); consume 1 bloque (salvo creativo) y
  restaura el revestimiento a 0 grietas / campaña completa. No se implementa
  el motor general de H19.

## Era del Acero y comandos de prueba

- El Bessemer corresponde a la **Era del Acero** (`Era.ACERO`, API de eras de
  H18). En supervivencia, cargar con cucharón, abrir la válvula o interactuar
  con la boca exige `Era.ACERO`; en **creativo** se puede probar siempre y en
  supervivencia el operador puede fijarla con `/erosionflow era fijar acero`.
  Jade muestra el aviso de era si falta. No se añaden recetas de supervivencia
  que salten la progresión (ni del convertidor ni de la sílice ni de las
  placas ni del arrabio).
- Comandos de operador (pruebas/capturas; mensajes con componentes
  traducibles): `/erosionflow cucharon llenar [material]`,
  `/erosionflow arrabio llenar <pos> <mb>`,
  `/erosionflow vapor llenar <pos> <mb>`, `/erosionflow canales verter <pos> <material> <mb>`,
  `/erosionflow canales`, `/erosionflow era fijar <era>`, y
  `/erosionflow rendimiento` (añade canales activos y convertidores activos).

## Rendimiento: solo activos

- Un convertidor **detenido** (sin soplar y sin metal) no tickea trabajo: la
  primera guarda del tick comprueba `BessemerLogica.debeTickear(soplando,
  cargaMb, aceroPendienteMb)` y sale; `saveAdditional` no escribe datos
  activos si `tieneDatosActivos()` es falso (no deja NBT `Bessemer`), y no
  entra en el registro de activos (`ControladorBessemer.activos`). Solo los
  canales con metal líquido entran en `CanalColadaRed` y se procesan por
  intervalos (`canalIntervaloTicks = 8`); los canales vacíos y los taponados
  no se procesan.
- `BessemerControllerBlockEntity` procesa por pasos de
  `bessemerIntervaloTicks = 5` ticks, escalonados por posición, y solo
  mientras está activo. La validación estructural solo ocurre al cambiar
  bloques cercanos o al cargar, no en cada tick.
- Medición en vivo (a tiempo normal `multiplicadorTiempo = 1`, 60 s, con 20
  convertidores Bessemer activos + 100 bloques de canal de colada con metal y
  la carga de H18): ver registros y capturas de la entrega; TPS promedio y
  mínimo y MSPT promedio y máximo se adjuntan en `docs/ENTREGA_H12F2.md` de la
  entrega. Línea base y bajo carga obtenidas con `/erosionflow rendimiento`.
- Pruebas JUnit: `BessemerTest` (estructura con sílice, sin sílice y con
  ladrillo nivel 1; carga por cucharón y capability; sin vapor/sin soplador;
  en su punto, excesivo y detenido antes; válvula con clic y redstone, acero
  al canal conservando mB; escoria más alta; ningún bloque se mueve; erosión
  por colada, aviso y revestido nuevo; emisiones una sola vez; era; solo
  activos) y `RecursosH12F2Test` (modelos, texturas 32×32, botín, traducciones
  y documentación). `IndependenceTest` sigue comprobando 0 referencias a
  LinePipes y `RecipeDocsTest` sigue en verde.
