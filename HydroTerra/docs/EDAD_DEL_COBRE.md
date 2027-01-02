# Edad del Cobre (H18)

La Edad del Cobre (Calcolítico) va entre la Edad de Piedra y la Edad del
Bronce. Este documento recoge las decisiones de H18-F1, H18-F2, H18-F4 y
H18-F5, los equivalentes vanilla usados mientras H7/H2 no existen y los
sustitutos mínimos detrás de APIs propias para que H7, H2 y H1-F6 los
reemplacen sin rehacer H18. H18-F3 (tuberías de cobre de LinePipes) queda
excluida: pertenece solo al add-on H16 y ErosionFlow base no tiene ninguna
referencia a LinePipes.

## Equivalentes vanilla y sustitutos mínimos

| Necesidad de H18 | Mientras H7/H2/H1-F6 no existen | API / sustituto mínimo | Fase futura que lo sustituye |
|---|---|---|---|
| Arcilla, terracota y ladrillo | `minecraft:clay_ball`, `minecraft:terracotta`, `minecraft:brick`, `minecraft:terracotta` | Recetas de la era usan solo estos ítems vanilla | H7-F5 (cerámica) |
| Pico y hacha de piedra iniciales | `minecraft:stone_pickaxe`, `minecraft:stone_axe` | Las menas expuestas se minan con pico de piedra vanilla | H7 (herramientas de piedra propias) |
| Consumo de combustible | `minecraft:charcoal`, `minecraft:coal`, `erosionflow:coke` | `FuentesCalor` de H3 (`charcoal`=900 °C sin aire, 1,150 °C con fuelle) | H7/H8 amplían combustibles |
| Fuelle manual | bloque `erosionflow:bellows` de H3 + `AireForzado` | `AireForzado.enVecindad` (100 ticks configurables) | H8 permite el mismo horno hasta 1,150 °C |
| Cerámica / moldes | `erosionflow:mold_ingot`, `mold_plate`, `mold_block` (H3) y `mold_bar` (H18-F2) | `FuenteFundido` + `MoldBlockEntity` (H3) | H7-F5 (moldes de cerámica propios) |
| Marcos de madera / estructuras | Controlador mínimo `erosionflow:frame_controller` + API `LimitesEstructura` / `ValidadorEstructura` | Tier `MADERA` definido solo como dato de prueba; marco de cobre real en `erosionflow:copper_frame` | H2 (controlador y multibloque) y H7-F7 (marco de madera) |
| Vetas de menas | `GeneracionVetas` propia, cobre (malaquita en caliza y cobre nativo en basalto) y desde H1-F6 las demás menas agrupadas por distrito | API `Rocas` + `GeneracionVetas` + `ChunkEvent` de generación única | H1-F6 (ampliada: resto de menas, roca anfitriona, indicadores y sin menas vanilla dispersas; ver `docs/VETAS_H1F6.md`) |
| Fractura por fuego | Regla mínima `FracturaFuego` (solo roca común y mena de cobre o estaño expuesta; estado fijo + vapor/humo) | `FracturaFuego.puedeFracturar` / `aplicar` | H7-F6 |
| Desafilar / afilar | Eventos de uso real + bloque `erosionflow:whetstone` + pedernal | `FiloHerramienta` | H19 (mantenimiento general) |
| Revestimiento del horno | Ciclos reales de calor + arcilla (`minecraft:clay_ball`) | `RevestimientoHorno` | H19 (motor de mantenimiento) |
| Herramientas de bronce | Set mínimo de bronce solo en pestaña creativa (sin receta) | `AtributosHerramientas` / `TierCobre` / `TierBronce` | H8 (producción de bronce) |
| Casiterita | Mena de estaño documentada en el cuaderno de rocas (granito); H1-F6 ya la genera en vetas agrupadas | `Rocas` + `GeneracionVetas` (H1-F6) | H8 (proceso de estaño) |

## H18-F1 — Fundición de cobre nativo y malaquita

### Era por jugador

- `Era`: `PIEDRA → COBRE → BRONCE → HIERRO → PREINDUSTRIAL → INDUSTRIAL →
  ACERO → ELECTRICA → PETROQUIMICA → MODERNA`.
- Se guarda **solo la era** por jugador en `erosionflow_eras` (SavedData en el
  mundo principal) y se sincroniza al cliente con `EraSync` (canal 8).
- La Edad del Cobre se desbloquea al obtener el primer cobre del horno de
  arcilla: al interactuar con el horno que ya produjo cobre fundido.
- Las recetas previas (pila de carbonización, horno de arcilla y fuelle) no
  exigen era, para evitar un bloqueo circular.
- Comandos: `/erosionflow era` y `/erosionflow era fijar <era>` (permiso 2).

### Pila o fosa de carbonización (`erosionflow:carbonization_pile`)

- Convierte hasta 4 troncos (`#minecraft:logs`) en `minecraft:charcoal` 1:1.
- Duración base: **24,000 ticks** (1 día de Minecraft, 20 min) con
  `multiplicadorTiempo = 1`; respeta el multiplicador global (`24000 / mult`).
- **Sin tick continuo**: el avance se calcula con `gameTime` al consultar o
  cargar el bloque. Mientras el chunk está descargado, el tiempo de juego del
  mundo sigue avanzando, así que la pila madura sola; al cargar se resuelve de
  golpe. Con el servidor apagado no transcurre tiempo.
- Estados visuales: vacía (`estado=0`), cargando (`estado=1`) y lista
  (`estado=2`). Se cobra con clic derecho vacío.
- Emite humo una sola vez al completarse mediante `ApiEmisiones.emitirTasa`
  (perfil de carbonización moderado, ~18 CO2 + 10 vapor + 4 CO + 3 polvo + 2
  SO2). No está en `RegistroEmisores`: no se duplica la emisión.
- La receta existente `log_to_charcoal` de la coquera de H3 se conserva.

### Horno de arcilla (`erosionflow:clay_kiln`)

- Horno cerrado con propiedades `encendido` y `agrietado` (0–2). Solo tickea
  mientras `encendido=true`; apagado no guarda datos activos ni tickea.
- Aire forzado: `AireForzado` (fuelle manual `erosionflow:bellows` en la
  vecindad). Con candela de carbón vegetal (`FuentesCalor`):
  - sin fuelle: 900 °C → **no** alcanza 1,085 °C, no funde.
  - con fuelle: 1,150 °C de fuente; el horno de la Edad del Cobre está
    limitado en uso a **1,085 °C** (`hornoArcillaMaxCobreC`), y la condición
    práctica de fusión tiene 1 °C de tolerancia (`alcanzaFusion`) porque la
    curva es asintótica. Se muestra ~1,085 °C. Documentado.
- Desde la Edad del Bronce el mismo horno podrá usar
  `hornoArcillaMaxBronceC = 1,150 °C` (H8 lo habilita; H18 deja el límite y
  la API listos). El punto de fusión del cobre sale de la tabla activa de H1
  (`copper`, 1,085 °C, incluido datapack).
- Conserva el calor mejor que una fuente abierta: al apagarse enfría con
  `tau * hornoArcillaAislamiento` (60 × 2.2 = 132 ticks) frente a τ=60 del
  crisol abierto.
- Carga manual (sin GUI, sin capabilities de inventario → sin tolvas):
  - Clic con mineral de cobre (cobre nativo o malaquita con grado): entrada
    hasta 8 piezas. Mezclar minerales distintos se rechaza.
  - Clic con combustible (`charcoal`/`coal`/`coke`): +1,200 ticks. Si hay
    malaquita cargada, un clic con `minecraft:charcoal` carga además 1
    carbono reductor (hasta 8) gastando **un segundo carbón vegetal** en
    supervivencia. La malaquita **consume 1 carbón reductor por pieza** además
    del combustible; sin carbono reductor no se reduce.
  - Clic con `minecraft:clay_ball`: repara 4 ciclos de desgaste del
    revestimiento.
  - Clic con mano vacía: muestra estado y desbloquea la Edad del Cobre si ya
    se produjo cobre.
- Cobre nativo: se funde directamente. Malaquita: reducción con carbón.
  Otras menas (hierro, mena vanilla, polvos): rechazadas.
- Rendimiento por grado (conservando fracciones de 72 mB):
  pobre = 72 mB, normal = 144 mB, rico = 216 mB. Capacidad de fundido 2,592 mB.
- El resultado es `erosionflow:molten_copper` (fluido de H3) y se vierte
  manualmente a los moldes abiertos de H3 (clic en el molde junto al horno o
  al crisol adyacente; `FuenteFundido`). El molde enfría y solidifica
  conservando los mB (ver F2).
- **Lava**: la malaquita (como toda mena) y el cobre nativo (`METAL_NATIVO`)
  se convierten en escoria; nunca dan cobre por atajo. El crisol de H3 sigue
  rechazando mena y metal nativo.
- **Contaminación**: mientras está encendido emite 1 vez por segundo
  `EmisionesH18.tasaHorno` vía `ApiEmisiones.emitirTasa` (perfil carbón
  vegetal × factor de crisol 0.5, moderado). No se registra en
  `RegistroEmisores`, por lo que no se cuenta dos veces.
- **Vida de campaña del revestimiento**: se desgasta solo en ciclos reales
  de calor (cruzar de <300 °C a ≥700 °C cuenta 1 ciclo; no por tick).
  `revestimientoMaxCiclos = 16`. Grietas visibles al 50 % (nivel 1) y 80 %
  (nivel 2) del desgaste, con textura diferente y humo periódico; se repara
  con arcilla (`minecraft:clay_ball`, +4 ciclos por bola). El horno nunca se
  rompe ni cae.

## H18-F2 — Colada y herramientas de cobre

### Moldes abiertos y solidificación

- Se reutilizan los moldes de H3 (`mold_ingot`, `mold_plate`, `mold_block`) y
  se añade `erosionflow:mold_bar` (arcilla cocida, 144 mB → 1 barra de cobre).
- El jugador vierte manualmente desde el horno de arcilla o el crisol
  adyacente (`FuenteFundido`); `ColadaLogica` conserva exactamente los mB
  (capacidades 144 / 144 / 1,296 mB). La pieza se solidifica cuando la
  temperatura del molde baja del punto de fusión mínimo de la tabla H1
  (cobre 1,085 °C). Al llenarse, el molde produce la pieza y se recoge con
  clic derecho; puede dejarse enfriar antes de recogerla, por lo que no hace
  falta hierro ni tenazas.
- El molde de barra da `erosionflow:copper_bar` para cobre (y cae al lingote
  para otros metales).
- El martillo de cobre (`copper_hammer`) sustituye al de acero en
  `ForgeEventos` para forjar cobre en caliente en la ventana **564–879 °C**
  (0.52–0.81 de 1,085 °C en `VentanaForja`). El martillo y las tenazas de H3
  siguen exigiendo hierro; la vía sin hierro es dejar enfriar las piezas en el
  molde antes de recogerlas.

### Herramientas de cobre y bronce

- Herramientas de cobre: `copper_pickaxe`, `copper_axe`, `copper_shovel`,
  `copper_hoe`, `copper_hammer`. Se fabrican **manualmente** en mesa de
  crafteo desde lingotes de cobre (`minecraft:copper_ingot`) y palos.
- El bronce mínimo (`bronze_pickaxe`, `bronze_axe`, `bronze_shovel`,
  `bronze_hoe`, `bronze_hammer`) se registra **solo en creativo**, sin
  receta; su producción pertenece a H8.
- `AtributosHerramientas` es la fuente única de durabilidad, velocidad, daño
  y nivel. El cobre es más blando que el bronce en todos los tipos:

| Herramienta | Durabilidad cobre / bronce | Velocidad cobre / bronce | Daño cobre / bronce |
|---|---:|---:|---:|
| Pico | 110 / 180 | 3.0 / 5.5 | 1.0 / 2.0 |
| Hacha | 110 / 180 | 3.6 / 6.0 | 4.0 / 5.5 |
| Pala | 110 / 180 | 3.5 / 5.5 | 1.5 / 2.5 |
| Azada | 110 / 180 | 2.8 / 4.2 | 1.0 / 2.0 |
| Martillo | 90 / 150 | 2.0 / 3.0 | 2.0 / 3.0 |

- El pico de cobre es lento (3.0, por debajo del pico de bronce 5.5) y rompe
  un bloque normal por acción; sirve para pozos y zanjas poco profundos.

### Filo: desafilado por uso y afilado

- Las herramientas de cobre y bronce llevan `efFilo` en NBT (0–100; ausente =
  100). Cada bloque roto con la herramienta en la mano principal resta **4**
  puntos (`HerramientasCobreEventos` sobre `BlockEvent.BreakEvent`). El paso
  del tiempo no cambia el filo.
- Multiplicador de velocidad de minado según el filo: ≥75 → 1.0; ≥40 → 0.8;
  >0 → 0.6; 0 → 0.5. Las herramientas de cobre usan su velocidad de
  `AtributosHerramientas` por ese multiplicador.
- **Afilado**: clic derecho con la herramienta sobre `erosionflow:whetstone`
  (piedra de afilar: 2 `minecraft:cobblestone` + 1 `minecraft:flint`).
  Devuelve +40 de filo (tope 100), no afila si ya está al máximo, cuesta 1 de
  durabilidad y **no repara** la durabilidad restante. El filo se puede
  volver a perder con el uso, así que afilar no elimina el desgaste.

### Solo fabricación manual

- Todas las recetas de H18 son `minecraft:crafting_shaped` / `shapeless` en
  mesa de crafteo; ninguna `erosionflow:scaffold` ni de horno automático.
- La pila, el horno de arcilla, los moldes y la piedra de afilar no exponen
  `IItemHandler`/capabilities de inventario: las tolvas no pueden cargar ni
  vaciar nada. Hay una prueba que lo comprueba.

## H18-F4 — Minería de cobre

### Vetas finitas y poco profundas con roca anfitriona

- `GeneracionVetas` (pura, determinista por semilla y chunk) + `ApiVetas`
  (API mínima con proveedores por mineral; H18 registra solo `"cobre"` para
  que H1-F6 añada las demás menas).
- Se genera **como máximo una veta de cobre por chunk** (≈40 % de los chunks;
  el chunk del punto de aparición siempre lleva una garantizada para poder
  empezar en supervivencia). Cada veta tiene 8–13 celdas de mena y una
  envoltura de roca anfitriona; es finita y no se regenera al extraerla.
- **Roca anfitriona**: la malaquita aparece en `erosionflow:limestone`
  (caliza, bloque nuevo 32×32) y el cobre nativo en `minecraft:basalt`
  (basalto vanilla). La generación sustituye la roca común del subsuelo que
  rodea la veta por la roca anfitriona cuando hace falta.
- `VetasMundo` escucha `ChunkEvent.Load` y solo actúa si
  `isNewChunk() == true` (chunks nuevos), un tick después de la carga. Nunca
  modifica de golpe chunks ya generados de mundos existentes ni al extraer.
- **Grados**: `malachite_ore` y `native_copper_ore` tienen la propiedad
  `grado` (`pobre`, `normal`, `rico`), visible en tres texturas/modelos
  distintos. Al minar sueltan 1 pieza del mismo grado: 72 / 144 / 216 mB de
  cobre equivalente (el rico rinde el triple que el pobre).
- **Manchas verdes de malaquita** (`erosionflow:malachite_stain`): 4–7
  bloques agrupados en la superficie, en un radio de 3 del centro de la veta,
  sustituyendo el suelo superficial (`grass_block`, `dirt`, `stone`, `sand`,
  `gravel`, `terracotta`, `limestone`). H1-F6 añade manchas y fragmentos de
  mena para todos los minerales, agrupados y de colores claros. Son bloques
  normales sin tick ni datos; guían hasta la veta subterránea poco profunda (a
  3–4 bloques bajo la superficie).
- **Sin derrumbes**: todos los bloques de veta, roca anfitriona y manchas son
  bloques normales de Minecraft (sin `FallingBlock`, sin voxels, sin
  BlockEntity ni datos por bloque). Ninguna piedra común suelta metal: la
  piedra (`minecraft:stone`) es estéril en el cuaderno y no hay receta que
  convierta piedra común en metal.
- **Cobre vanilla y menas dispersas**: H18-F4 dejaba intacta la generación
  vanilla; desde H1-F6 los features del bioma con menas dispersas se retiran de
  forma configurable (`eliminarMenasVanilla=true` por defecto, ver
  `docs/VETAS_H1F6.md`). El bloque e ítem de cobre vanilla
  (`minecraft:copper_ore`, `deepslate_copper_ore`, `raw_copper`) y su fundición
  en horno vanilla siguen existiendo, pero no se generan de forma dispersa en
  mundos nuevos: las vetas agrupadas de ErosionFlow (malaquita en caliza,
  cobre nativo en basalto, casiterita en granito y el resto del mapeo H1-F6)
  son la fuente mineral. La config permite volver atrás para comparar.
- **Primer cobre sin herramientas de cobre**: las menas están a poca
  profundidad bajo las manchas y se pueden minar con un pico de piedra
  vanilla (`needs_stone_tool` para las menas; la caliza/basalto con pico de
  piedra). Ese primer mineral se funde en el horno de arcilla de H18-F1 con
  carbón vegetal de la pila, sin necesitar hierro ni pico de cobre. El pico
  de cobre es lento (velocidad 3.0, H18-F2) y rompe un bloque normal por
  acción; sirve para abrir pozos y zanjas poco profundos, nunca pozos
  automáticos.

### Cuaderno de rocas (`erosionflow:rock_notebook`)

- Se fabrica manualmente: 1 `minecraft:book` + 1 `minecraft:copper_ingot`.
- Al usarlo sobre un bloque informa de esa roca si la reconoce, leyendo la
  misma definición `Rocas` que usa la generación de vetas:
  - **Caliza** (`erosionflow:limestone`): malaquita (pobre, normal o rica).
  - **Basalto** (`minecraft:basalt`): cobre nativo (pobre, normal o rico).
  - **Granito** (`minecraft:granite`): casiterita (H1-F6 ya la genera en vetas agrupadas; su proceso metalúrgico pertenece a H8).
  - **Piedra común**: roca estéril, no contiene minerales metálicos.
  - También reconoce las propias menas (con su grado) y la mancha superficial.
- Un bloque desconocido (p. ej. obsidiana) responde que el cuaderno no lo
  reconoce.

### Fractura por fuego (regla mínima)

- `FracturaFuego` es solo la regla mínima para H7-F6: `puedeFracturar` solo
  acepta **roca común** (piedra, adoquín, pizarra, andesita, diorita, granito,
  toba, calcita, basalto, caliza) o **mena de cobre o estaño expuesta**
  (malaquita, cobre nativo, copper_ore vanilla, ids de estaño/casiterita), y
  exige que el bloque tenga un vecino de aire/fuego. `aplicar` deja el bloque
  en el estado fijo `erosionflow:fractured_rock` y registra vapor (STEAM) y
  humo mineral (DUST) con `ApiEmisiones.emitir`.

## H18-F5 — Marcos de cobre

### Bloque y fabricación manual

- `erosionflow:copper_frame`: bloque normal de Minecraft (cubo completo, sin
  BlockEntity, sin tick y sin datos por bloque fríos), textura de bloque y de
  objeto 32×32 de cobre fundido y martillado a mano con ensambles y remaches
  de cobre, sin placas metálicas industriales.
- Fabricación **solo manual** (mesa de crafteo), en la cadena de la era:
  1. Fundir cobre ya elaborado en el horno de arcilla de H18-F1 (cobre nativo
     o malaquita reducida con carbón y fuelle manual) y verterlo en el molde
     abierto `erosionflow:mold_bar` para obtener `erosionflow:copper_bar`
     (144 mB por barra).
  2. `erosionflow:copper_rivet`: 1 `copper_bar` → 4 remaches.
  3. `erosionflow:copper_frame`: 3 `copper_bar` + 4 `copper_rivet` → 1 marco.
     Total: 3 barras + 1 barra en remaches = **4 barras = 4 lingotes de cobre**
     (576 mB), sin pérdida. No acepta mena, mineral crudo ni cobre en bruto.
- La receta del marco se desbloquea en la **Edad del Cobre**: si se intenta
  fabricar antes, `RecetaMarcoCobreEventos` retira el marco y devuelve las 3
  barras y los 4 remaches con un mensaje traducible (`ErasJugador` de F1).
- `erosionflow:frame_controller` (controlador mínimo de H2-F3): 1
  `minecraft:copper_ingot` + 4 `minecraft:cobblestone`, manual.

### Límites configurables y tiers

- Valores por defecto en `EFConfig` (`erosionflow-server.toml`):
  `marcoAlturaMax = 10` bloques de altura, `marcoCargaMax = 64` bloques de
  carga contando todos los bloques de la torre o multibloque,
  `marcoTempMaxC = 300` °C en sus marcos.
- `LimitesEstructura` define los tiers: `MADERA` (dato mínimo de API para
  H7-F7/H2: 6 de altura, 24 de carga, 150 °C) y `COBRE` (los configurables).
  En una estructura con marcos de distintos tiers se aplican los límites del
  **tier más bajo** (`LimitesEstructura.combinar`).
- **Qué cuenta como estructura**: los marcos de cobre conectados en 6
  direcciones; la **carga** son todos los bloques no vacíos apilados
  directamente sobre cada columna de marcos hasta el primer hueco (los
  bloques laterales sueltos no cuentan; el controlador no cuenta); la
  **altura** va de la Y mínima de los marcos a la Y máxima de todo lo que
  forma la estructura (marcos + carga); la **carga total** es marcos + bloques
  de carga. La validación pura está en `ValidadorEstructura`.
- **Validación**: el controlador (`ControladoresMarco` + `FrameControllerBlockEntity`)
  valida al cambiar la estructura (colocar/romper bloques cerca, con cola
  diferida al siguiente tick) y cuando un marco cruza el umbral de 300 °C
  (o se funde). No escanea el mundo en cada tick. En el límite exacto (10 de
  altura, 64 bloques, 300 °C) la estructura es válida; por encima (11, 65,
  >300) es inválida indicando el bloque y el motivo, tanto en el chat del
  controlador como en Jade. La propiedad `valido` del controlador cambia su
  modelo (indicador de malaquita verde / arcilla roja). Los bloques sólidos
  no se mueven al quedar inválida la estructura.
- Los andamios existentes (`ScaffoldControllerBlockEntity`, `ScaffoldPattern`)
  no se tocan y siguen funcionando, incluidos los de mundos guardados.

### Temperatura, Jade e ítem

- El marco está asociado en H1 al cobre con forma `MARCO`: masa 576 mB (4
  lingotes), conduce el calor muy rápido (401 W/(m·K)) y dureza 3.0. Su
  temperatura la lleva el motor de H3 en `MapaCalor` (solo mientras está por
  encima del ambiente); un marco frío no guarda entrada activa ni tiene
  BlockEntity/tick.
- Al alcanzar **1,085 °C** (punto de fusión activo del cobre en H1) el marco
  se funde según H3-F7: se retira el bloque y suelta una gota
  `erosionflow:molten_drop` de 576 mB de cobre, conservando la cantidad.
- `TemperaturaJade` muestra temperatura y límites del marco (`jade.erosionflow.marco_limites`).
  `EstructuraJade` muestra en el controlador si la estructura es válida o el
  motivo exacto, el bloque que falla con sus coordenadas, altura/carga y
  temperatura máxima frente a sus límites.
- `ItemMarcoCobre` muestra en el tooltip del objeto los límites del marco y
  su punto de fusión/masa de cobre; `TemperaturaTooltip` añade la temperatura
  actual si el objeto no está a temperatura ambiente.

### Rendimiento

- `BancoCarga.cargarH18` + `/erosionflow rendimiento cargar_h18` crean la
  carga de prueba: 100 hornos de arcilla activos con fuelle, 100 pilas de
  carbonización cargadas, 30 torres de marcos de cobre (5 de alto + controlador)
  y 49 chunks contaminados alrededor del jugador. `/erosionflow rendimiento
  limpiar` la elimina. Los hornos apagados no tickean y los marcos fríos no
  guardan datos ni tickean (`ClayKilnBlockEntity.debeTickear`,
  `tieneDatosActivos`, `MapaCalor` sin entrada a 20 °C).


## Medición real de rendimiento (H18-F5)

Entorno de prueba: cliente/servidor integrado Forge 1.20.1 en mundo plano,
65 s por medición con `/erosionflow rendimiento medir 65`, configuración por
defecto (`multiplicadorTiempo = 1`), carga creada con
`/erosionflow rendimiento cargar_h18` (100 hornos de arcilla activos con
fuelle, 100 pilas de carbonización cargadas, 30 torres de marcos de 5 bloques
+ controlador, 49 chunks contaminados).

| Medición | TPS promedio | TPS mínimo | MSPT promedio | MSPT máximo | Bloques activos | Chunks contaminados |
|---|---:|---:|---:|---:|---:|---:|
| Línea base (sin carga H18) | 20.00 | 19.84 | 9.23 ms | 55 ms | 0 | 0 |
| Bajo carga H18 | 20.00 | 19.90 | 9.65 ms | 29 ms | 100 | 589 |

El servidor se mantiene a 20 TPS sin caída notable (+0.42 ms de MSPT medio);
solo los 100 hornos encendidos aparecen como bloques activos en el mapa
térmico (los marcos fríos y las pilas no guardan datos activos ni tickean).
