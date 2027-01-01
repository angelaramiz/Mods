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
| Vetas de menas | `GeneracionVetas` propia, solo cobre (malaquita en caliza y cobre nativo en basalto) | API `Rocas` + `GeneracionVetas` + `ChunkEvent` de generación única | H1-F6 (demás menas, misma API) |
| Fractura por fuego | Regla mínima `FracturaFuego` (solo roca común y mena de cobre o estaño expuesta; estado fijo + vapor/humo) | `FracturaFuego.puedeFracturar` / `aplicar` | H7-F6 |
| Desafilar / afilar | Eventos de uso real + bloque `erosionflow:whetstone` + pedernal | `FiloHerramienta` | H19 (mantenimiento general) |
| Revestimiento del horno | Ciclos reales de calor + arcilla (`minecraft:clay_ball`) | `RevestimientoHorno` | H19 (motor de mantenimiento) |
| Herramientas de bronce | Set mínimo de bronce solo en pestaña creativa (sin receta) | `AtributosHerramientas` / `TierCobre` / `TierBronce` | H8 (producción de bronce) |
| Casiterita | Solo documentada en el cuaderno de rocas (granito) | `Rocas` | H8 (mena de estaño) |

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

(Se detalla en su fase: vetas de cobre con roca anfitriona, grados, manchas
de malaquita, pico de cobre y cuaderno de rocas.)

## H18-F5 — Marcos de cobre

(Se detalla en su fase: marco de cobre, fabricación manual y validación de
altura, carga y temperatura.)
