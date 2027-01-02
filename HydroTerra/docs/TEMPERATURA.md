# Motor de temperatura (H3)

ErosionFlow usa un **motor de temperatura real** con fórmulas analíticas
simples y tiempos de juego simples. No es una simulación física completa y no
hay tick por ítem ni por bloque frío.

## Reglas generales

- La temperatura se mide en **°C**.
- La ausencia de datos significa **temperatura ambiente = 20 °C**.
- **Datos por bloque y solo en bloques activos** (decisión de Angel): solo se
  guarda temperatura para bloques por encima del ambiente. Al volver a 20 °C la
  entrada se elimina del registro activo y del NBT.
- La temperatura de ítems en cofres se calcula de forma analítica al
  consultarlos; no se tickea cada ítem.
- La tabla de materiales activa (H1, recargable por datapack con `/reload`) es
  la única fuente de `puntoFusionC`, `puntoFusionMaxC`, `capacidadCalorifica` y
  `conduccionTermica`. El motor no duplica esos valores.

## Unidades en pepitas (H3-F15)

Por dentro el metal fundido se cuenta en **pepitas enteras**: 1 pepita = 16 mB,
1 lingote = 9 pepitas = 144 mB, 1 bloque = 81 pepitas = 1,296 mB, crisol =
162 pepitas = 2,592 mB. Canal, cucharón y Bessemer tienen capacidad de 81
pepitas. El jugador sigue viendo mB (pepitas × 16). Los datos antiguos en mB
se truncan hacia abajo a pepita entera (1,000 mB → 62 pepitas = 992 mB; nunca
crean metal) y el truncamiento queda registrado en el log.

## Unidades y masa (Forge)

| Forma | Masa equivalente |
|---|---:|
| Lingote (`LINGOTE`) | 144 mB |
| Lámina (`LAMINA`) | 144 mB |
| Bloque (`BLOQUE`) | 1,296 mB (9 lingotes) |
| Por defecto (polvo, mena, otros bloques) | 144 mB en ítem / 1,296 mB en bloque |

Coherente con las recetas reversibles 9 ↔ 1 de H1.

## Fórmulas (H3-F1)

Enfriamiento hacia el ambiente:

```
T(t) = Tamb + (T0 − Tamb) · e^(−t / τ)        Tamb = 20 °C
```

Calentamiento hacia una fuente de temperatura `Ts`:

```
T(t) = Ts + (T0 − Ts) · e^(−t / τ)            (nunca supera Ts; si Ts ≤ T0 no calienta)
```

La constante de tiempo crece con la masa y la capacidad calorífica:

```
τ = τ_ref · (masa_mB / 144) · (cp / 0.449) / multiplicadorTiempo
τ_ref = 1800 / ln((1500 − 20) / (50 − 20)) ≈ 461.7 ticks
```

Calibración con `multiplicadorTiempo = 1`:

- Lingote de hierro (cp 0.449, 144 mB) desde 1,500 °C tarda **90 s de juego
  (1,800 ticks)** en alcanzar la temperatura segura de **50 °C**.
- Un bloque de hierro (1,296 mB, 9× masa) tiene τ 9× mayor y tarda claramente
  más (~13.5 min) en enfriarse hasta 50 °C.
- En **agua** la constante se multiplica por 0.03: el mismo lingote pasa de
  1,500 °C a 50 °C en ~54 ticks (2.7 s) y genera partículas de vapor.

### Multiplicador global de tiempo

`erosionflow-server.toml`:

```toml
[erosionflow]
    multiplicadorTiempo = 1.0   # 1 = normal; 2 = procesos al doble de velocidad (mitad de duración)
```

Rango válido `[0.01, 1000.0]`; cualquier valor no finito o ≤ 0 se normaliza a
1. Aplica al calentamiento, al enfriamiento y a los procesos térmicos de las
fases siguientes. Cambiarlo no produce valores inválidos: las lecturas usan
siempre la fórmula acotada al ambiente y a la fuente.

## Persistencia y apilado

- **ItemStack**: claves `efTempC` (double) y `efTempTick` (long) en el
  `CompoundTag` del ítem. Al llegar al ambiente se borran ambas y, si el tag
  queda vacío, se elimina (`setTag(null)`), de modo que los ítems equivalentes
  vuelven a apilarse. Las recetas normales ignoran el NBT de temperatura
  (no cambia el id del ítem).
- **BlockEntity**: los BlockEntity térmicos implementan `TermicaBlockEntity` y
  guardan la misma pareja de claves en su NBT (p. ej. el tanque básico de
  fluidos). El resto de bloques usa el mapa disperso.
- **Fluidos**: `FluidStack` lleva `efTempC`/`efTempTick` en su tag; se
  conserva al pasar por tanques (incluido `BasicFluidTankBlockEntity`) y al
  serializar/deserializar el mundo. Los tags ajenos no se tocan.
- **Colocar/romper**: colocar un bloque desde un ítem caliente copia su
  temperatura al bloque; romperlo devuelve el ítem con la temperatura que
  tenía el bloque en ese instante.
- **Agua**: un ítem suelto o en la mano dentro de agua se enfría con
  `τ · 0.03` y emite vapor; el cambio de mena a escoria/lavado (H3-F6) tiene
  prioridad cuando corresponda.

## Comandos

```text
/erosionflow temperatura                 # ítem en la mano y bloque mirado
/erosionflow temperatura mano            # temperatura del ítem en mano
/erosionflow temperatura bloque          # temperatura del bloque mirado
/erosionflow temp ...                    # alias de los anteriores
/erosionflow temperatura set <C>         # solo operador (permiso 2): ítem en mano y bloque mirado
/erosionflow temperatura set item <C>
/erosionflow temperatura set bloque <C>
/erosionflow temperatura set bloque <x> <y> <z> <C>
```

La consulta funciona para cualquier jugador; fijar temperaturas requiere
permiso de operador (nivel 2). Los bloques fríos sin datos responden 20 °C.

## Español de México

`assets/erosionflow/lang/es_mx.json` es una copia exacta de `es_es.json` y se
mantiene sincronizada en todas las fases; la prueba `IdiomaEsMxTest` falla si
difieren y el jar empaqueta ambos.

## Tooltip, estados y Jade (H3-F2)

Estados (`EstadoTermico`), con palabra y color:

| Estado | Rango | Clave | Color |
|---|---|---|---|
| Frío | ≤ 50 °C | `estado.erosionflow.frio` | azul |
| Tibio | 50–150 °C | `estado.erosionflow.tibio` | verde |
| Caliente | 150 °C – umbral de rojo | `estado.erosionflow.caliente` | ámbar |
| Al rojo | umbral de rojo – punto de fusión | `estado.erosionflow.al_rojo` | naranja |
| Fundido | ≥ `puntoFusionMaxC` | `estado.erosionflow.fundido` | amarillo |

El umbral de rojo genérico es 525 °C; en metales que funden antes se ajusta
para que los estados sigan siendo coherentes: es `0.75 × puntoFusionC`
(mínimo 151 °C), p. ej. estaño 174 °C, plomo 245 °C, zinc 315 °C. Las
aleaciones con rango (bronce, latón, acero) pasan a **fundido** al completar
`puntoFusionMaxC`.

- **Tooltip de ítem** (funciona sin Jade): todo ítem con temperatura superior
  al ambiente muestra «Temperatura: 1,120 °C · al rojo» en gris con la palabra
  del estado en su color. La temperatura se calcula al vuelo con
  `ClientMaterialCache` (tabla sincronizada del servidor).
- **Jade**: muestra la línea de temperatura en bloques (incluidos los que no
  tienen BlockEntity mediante `HeatSync`), BlockEntities, lava (curva por
  profundidad `TemperaturaLava`) y fluidos en tanques (temperatura del
  `FluidStack`). En máquinas que implementan `MaquinaTermica` añade
  «Máx.: X °C · Objetivo: Y °C». El mod arranca y funciona sin Jade: la
  integración vive solo en `compat/jade/` y se descubre por anotación.
- **HeatSync** (canal `erosionflow:main`, protocolo 6): cada 20 ticks envía a
  cada jugador solo las entradas activas del mapa disperso en un radio de 64
  bloques (máx. ±48 en Y). Los bloques fríos no viajan.

## Fuentes de calor y aislamiento (H3-F3)

| Fuente | Máximo por defecto | Con aire forzado |
|---|---:|---:|
| Fogata encendida | 600 °C | 600 °C (el fuelle no la sube) |
| Carbón vegetal | 900 °C | 1,150 °C (permite fundir cobre a 1,085 °C) |
| Carbón mineral | 1,200 °C | 1,350 °C |
| Coque (`erosionflow:coke` / `medium_coke_pile`) | 1,400 °C | 1,650 °C (acero/hierro) |
| Lava | curva por profundidad de `TemperaturaLava` (1,200 → 2,000 °C) | — |

- Una fogata apagada, un horno sin combustible o cualquier fuente apagada
  deja de calentar (temperatura ambiente). `FuelTiers` sigue mapeando
  carbón vegetal / carbón / coque sin cambiar el comportamiento de las
  máquinas existentes.
- **Fuelle manual** (`erosionflow:bellows`, disponible en creativo y con
  receta de planchas + cuero): clic derecho inyecta aire forzado durante
  100 ticks (`fuelleDuracionTicks`, 100–1,200). Las fuentes adyacentes usan
  su máximo con aire forzado. No usa energía animal y expone
  `AireForzado.activar(...)` para engancharlo después a manivela/rueda de agua.
- **Tres niveles de ladrillo refractario** como aislamiento:

| Nivel | Bloque | Material asociado | Uso máximo | Pérdida (antes de sobrecalentar) |
|---|---|---|---:|---:|
| 1 | `erosionflow:fire_clay_bricks` | `fire_clay` | 1,500 °C | 0.65 |
| 2 | `erosionflow:silica_bricks` | `fire_brick` (sílice) | 1,700 °C | 0.45 |
| 3 | `erosionflow:magnesia_bricks` | `fire_brick` (magnesita/dolomita) | 2,000 °C | 0.25 |
| — | sin aislamiento | — | — | 1.00 |

  La temperatura de uso es distinta del punto de fusión del material (H1:
  `fire_brick` funde a 1,650–1,800 °C, pero el nivel 1 se usa hasta 1,500 °C).
  Por encima de su uso el revestimiento conserva menos calor (el factor de
  pérdida sube hacia 1.0), avisa y publica `EventoCicloCalor` para el
  mantenimiento de H19; no se implementa H19 aquí. Cada nivel reduce más la
  pérdida y **el aislamiento nunca sube el máximo de la fuente**. Los tres
  bloques quedan en creativo **sin recetas de supervivencia** para no saltar
  la progresión (cada nivel requerirá un horno del nivel anterior y Bessemer
  sílice, H9/H11/H12).
- Configurables en `erosionflow-server.toml`: `fuenteFogataC`,
  `fuenteCarbonVegetalC`, `fuenteCarbonVegetalFuelleC`, `fuenteCarbonMineralC`,
  `fuenteCarbonMineralFuelleC`, `fuenteCoqueC`, `fuenteCoqueAireForzadoC`,
  `lavaTempSuperficie`, `lavaTempBedrock`, `lavaAlturaSuperficie`,
  `lavaAlturaBedrock`, `lavaExponente`, `aislamientoNivel1UsoC`,
  `aislamientoNivel2UsoC`, `aislamientoNivel3UsoC`,
  `aislamientoPerdidaSin`, `aislamientoPerdidaNivel1`,
  `aislamientoPerdidaNivel2`, `aislamientoPerdidaNivel3`,
  `fuelleDuracionTicks`.
- Comandos: `/erosionflow fuentes` (máximos de cada fuente con/sin aire
  forzado), `/erosionflow aislamiento` (comparativa de pérdida de los tres
  niveles) y `/erosionflow lava <y>` (temperatura de la lava a esa altura).
  La curva de lava se aplica igual en cualquier dimensión por defecto; puede
  ajustarse por configuración.

## Conducción y radiación limitadas (H3-F4)

- **Mapa de calor disperso por chunk**: `MapaCalor` (SavedData por dimensión)
  guarda solo las entradas de bloques activos (> ambiente) en un mapa
  `posición → {TempC, Tick, MaterialId, MasaMb}` y mantiene un índice
  transitorio chunk → posiciones activas. No es una rejilla de todo el chunk:
  los bloques fríos no existen en el registro. Al volver al ambiente la
  entrada se elimina y el índice también.
- **Conducción**: entre los 6 vecinos directos, con coeficiente
  `min(0.25, 0.002·√(kA·kB))` por intervalo (k = `conduccionTermica` de la
  tabla activa de H1; `K_LAVA = 1.7` como referencia de la fuente). El cobre
  conduce más que el hierro y el hierro más que el ladrillo refractario. La
  transferencia conserva la suma de temperaturas, nunca cruza el sentido
  caliente→frío y se acota a `[ambiente, temperaturaMaximaMotorC]`.
- **Radiación**: radio máximo 3 bloques (`radioRadiacion`) y atenuación 1/d²;
  se bloquea con muros sólidos (`isSolidRender` en la línea entre centros) y
  solo afecta a bloques ya activos (no recorre el mundo). `saltosConduccion`
  limita la propagación a vecinos nuevos por paso (por defecto 2).
- **Actualización por intervalos**: `intervaloCalorTicks` (por defecto 10
  ticks); solo se procesan las entradas activas cargadas (`isLoaded`), nunca
  se carga un chunk para propagar calor. Al colocar lava o un bloque junto a
  ella, `CalorEventos` activa solo los vecinos afectados (6 direcciones).
  Se puede desactivar con `radioRadiacion = 0`.
- Configurables en `erosionflow-server.toml`: `intervaloCalorTicks` (1–200),
  `radioRadiacion` (0–8), `saltosConduccion` (0–8), `coefConduccion`,
  `coefRadiacion` y `tempMaximaMotorC` (límite global del motor).
- El ticker mide su coste (`MotorCalor.msPromedio()`) para el comando de
  rendimiento de H3-F10.

## Bloques del mundo (H3-F5)

- Los bloques de metal ya elaborado asociados en H1 (vanilla: hierro, cobre,
  oro; ErosionFlow: estaño, plomo, zinc, plata, bronce, latón, acero; y
  aluminio desde H3-F7) se calientan junto a la lava por la conducción de
  H3-F4 y se enfrían al quitarla.
- **Aspecto por estado**: capa emisiva superpuesta en el renderizado del
  cliente (`RenderCalorMetal`, etapa `AFTER_TRANSLUCENT_BLOCKS`) con texturas
  32×32 propias: `metal_overlay_tibio.png`, `metal_overlay_caliente.png`,
  `metal_overlay_al_rojo.png`, `metal_overlay_fundido.png`. Frío no lleva capa.
  No se añaden propiedades ni estados de bloque ni datos permanentes a los
  bloques fríos: solo se dibuja sobre las entradas activas que llegan por
  `HeatSync` y la textura cambia únicamente al cambiar el rango visual.
- **Daño por contacto** (cada 20 ticks, sobre la posición de la entidad y el
  bloque bajo sus pies; consulta O(1) al mapa disperso):

| Estado | Daño por segundo (PV) |
|---|---:|
| Frío (≤ 50 °C) | 0 |
| Tibio | 1 |
| Caliente | 2 |
| Al rojo | 4 |
| Fundido | 6 |

  No daña a jugadores en creativo ni en espectador, ni a entidades inmunes al
  fuego (p. ej. blazes, wither, entidades del Nether inmunes). `DañoTermicoEventos`
  solo evalúa entidades vivas en servidor, sin recorrer bloques del mundo.

## Lava por profundidad y contacto (H3-F6)

### Curva única por profundidad

```text
x = limitar((alturaSuperficie − y) / (alturaSuperficie − alturaBedrock), 0, 1)
T = tempSuperficie + (tempBedrock − tempSuperficie) · x^exponente
```

Por defecto: 1,200 °C en y ≥ 63, ~1,245 °C en y = 0, 1,538.2 °C en
y = −40 (alcanza el punto de fusión del hierro), 1,524.9 °C en y = −39 (por
debajo del hierro) y 2,000 °C en y ≤ −64. La misma fórmula aplica por
defecto en cualquier dimensión (incluido el Nether); las dos temperaturas,
las dos alturas y el exponente son configurables (`lavaTempSuperficie`,
`lavaTempBedrock`, `lavaAlturaSuperficie`, `lavaAlturaBedrock`,
`lavaExponente`) y se sanean si son inválidos. `/erosionflow lava <y>`
consulta la temperatura a una altura.

### Reglas de contacto

| Material en contacto con lava | Resultado |
|---|---|
| Mena (`FormaMaterial.MENA`), incluidos minerales crudos y bloques de mena | **Escoria** (`erosionflow:slag` / `erosionflow:slag_block`), nunca metal, a cualquier profundidad |
| Metal ya elaborado (`LINGOTE`, `LÁMINA`, `BLOQUE` de `METAL_ELABORADO`) | Se **funde** solo si la lava alcanza `puntoFusionMaxC` (para rangos, completo al máximo; p. ej. acero 1,510 °C). Si no, se calienta y se conserva sin perderse |
| Polvos de mena/concentrados y ganga (`iron_powder`, `copper_powder`, `tin_powder`, `bauxite_powder`, `silver_powder`, `lead_powder`, `zinc_powder`, `nickel_powder`, `cobalt_powder`, `magnesium_powder`, `impure_gold_powder`, `small_uranium_oxide_pile`, `stone_dust`, `mineral_dust`, `deep_mineral_dust`) | **Escoria**; ninguno da metal |
| Polvos carbonosos (`coal_powder`, `coke`, `medium_coke_pile`) | Se **queman**, sin metal |
| Sal (`salt`) | Se disuelve/evapora, sin metal |
| Piedra, arcilla, refractarios, escoria | Sin conversión metálica (la escoria no puede volver a mena ni fundirse para metal) |

Comprobaciones concretas por profundidad:

- Hierro: a y = −40 y por debajo la lava (≥1,538.23 °C) funde el bloque; a
  y = −39 o en superficie (1,200 °C) el bloque de hierro se calienta pero no
  se funde.
- Cobre: funde ya en lava de superficie (1,200 °C ≥ 1,085 °C).

### Conservación y funcionamiento en el mundo

- Bloques metálicos: al fundirse in situ pasan a bloque de fluido
  `erosionflow:molten_<metal>` (1,296 mB = 1 bloque), sin duplicar ni perder.
- Ítems metálicos sueltos (lingote/lámina, 144 mB): al fundirse se conservan
  como `erosionflow:molten_drop` con NBT `MaterialId` y `MasaMb`; en H3-F7 se
  vierten al crisol como metal fundido. Si un bloque-ítem se funde y hay sitio
  se coloca el fluido; si no, se conserva como gota.
- Los ítems que aún no funden (p. ej. hierro en lava de superficie) se
  calientan (NBT de temperatura) y se empujan a un hueco de aire sobre la
  lava en vez de ser destruidos por la quema vanilla. La conversión se hace
  una sola vez, en el tick START del servidor antes de la destrucción vanilla.
- Los items en lava no se convierten a escombros: el procesado recorre solo
  el conjunto de `ItemEntity` relevantes ya rastreado (material asociado o
  temperatura), nunca todos los ítems del mundo.
- Se añade `/erosionflow lava <y>` (H3-F3) y los fluidos `molten_*` quedan
  registrados con texturas 32×32 propias; su enfriamiento/solidificación,
  ignición de inflamables y moldeo se completan en H3-F7.

## Crisol, metal fundido y moldes (H3-F7)

### Crisol

- `erosionflow:crucible` (crisol de terracota, uso máximo 1,100 °C por
  defecto): funde metales de bajo punto de fusión (estaño, plomo, zinc,
  aluminio, plata, oro, cobre, bronce/latón), no hierro (1,538 °C) ni acero
  (1,510 °C).
- `erosionflow:refractory_crucible` (crisol refractario, uso máximo 2,000 °C):
  permite fundir hierro/acero y cualquier metal de la tabla. Ambos están en
  creativo; el refractario se fabrica con un crisol + ladrillos de arcilla
  refractaria (disponibles en creativo en H3, sin saltar progresión).
- Capacidad 2,592 mB (2 bloques / 18 lingotes). Se calienta por la fuente
  debajo (fogata encendida 600 °C, fuego 600 °C, lava por `TemperaturaLava`,
  magma 600 °C) o con combustible sólido cargado con clic derecho
  (`charcoal`, `coal`, `coke`, `medium_coke_pile`; 2,400 ticks por unidad).
  El aire forzado de un fuelle adyacente (`AireForzado`) sube el máximo del
  combustible (coque 1,400 → 1,650 °C; carbón 1,200 → 1,350; vegetal 900 →
  1,150), nunca el de la fogata. Calentamiento/enfriamiento simple con
  τ=40 ticks configurable y multiplicador global.
- Clic derecho con lingote/lámina/bloque de metal ya elaborado lo carga
  entero (hasta la capacidad); al alcanzar exactamente `puntoFusionMaxC`
  pasa a fundido. La **mena, crudos y polvos se rechazan** sin consumirse y
  nunca producen metal en el crisol. Clic derecho con una `molten_drop`
  añade su metal/mB. Clic derecho con vacío + agachado vierte un bloque
  (1,296 mB) en la cara apuntada si hay sitio.
- **Aleaciones** (`CrisolLogica` + `Aleaciones.evaluar` de H1-F3): mezclar
  metales ya elaborados en proporción válida (p. ej. 9 partes de cobre +
  1 de estaño = bronce; 3 cobre + 1 zinc = latón) convierte todo el
  contenido a la aleación conservando los mB; una proporción inválida se
  rechaza sin consumir ni destruir el contenido. El acero no se fabrica en
  el crisol de H3 (requiere su cadena/era).
- Al romper el crisol se devuelve el contenido exacto: bloques (1,296 mB),
  lingotes (144 mB) y, si sobra fracción, una `molten_drop` con esos mB.

### Metal fundido en el mundo

- Fluidos `erosionflow:molten_<metal>` para cobre, estaño, plomo, zinc,
  plata, oro, hierro, aluminio, bronce, latón y acero, con texturas 32×32
  propias, tinte, luz y flujo limitado (distancia 2, tick 10). Se enfrían
  de forma analítica: arrancan en `fusionMaxC + 150 °C` (configurable) y se
  solidifican al bajar de `fusionC` (τ=600 ticks configurable × multiplicador).
  El bloque fuente se convierte en el bloque sólido correspondiente
  (vanilla `iron_block`/`copper_block`/`gold_block`, propios para el resto).
  Las celdas de flujo no-fuente (nivel de llenado 1–8) **no desaparecen**: al
  solidificar o retirarse sueltan pepitas equivalentes a su nivel de llenado
  (`erosionflow:metal_nugget` con `MaterialId` en NBT, 1–8 pepitas, 16 mB cada
  una) para que el metal no se pierda en silencio (adenda H3-F15; el modelo
  completo de pepitas llega en H3-F15–H3-F19). El nivel de llenado es la
  cantidad de fluido Forge (`getAmount`); el `level` legado del bloque es
  inverso: `level` 1..7 → 7..1 pepitas y `level` 8..15 (cayendo) → 8..1.
  **Conservación exacta (fix ronda 1)**: cada fuente vale 81 pepitas (1,296 mB)
  y cada celda de flujo **cobra su coste a la(s) fuente(s) conectada(s)** al
  crearse; si no hay masa suficiente el flujo no se crea (líquido finito). Al
  retirarse o solidificar, la celda devuelve exactamente las pepitas que cobró.
  Una fuente sin flujo conserva 81 y solidifica como bloque completo; si cedió
  masa (1–80 restantes) no da bloque: suelta esas pepitas. En el derrame plano
  natural (4 celdas level 2 × 6 + 8 level 4 × 4 + 12 level 6 × 2 = 80), la
  fuente queda con 81 − 80 = 1 pepita → total recuperado 80 + 1 = 81 pepitas
  exactas. También se conserva al cortar/retirar flujo, en caída vertical y con
  varias fuentes conectadas (`MasaFundido` + `FundidosActivos`).
- Mientras están activos prenden bloques inflamables cercanos (tablones,
  troncos, hojas, lana, alfombras, escaleras/losas/vallas/puertas/trampillas
  de madera, estandartes) colocando fuego encima.
- Registro disperso `FundidosActivos`: solo se tickean los bloques de metal
  fundido colocados, no todo el mundo.

### Moldes

- `erosionflow:mold_ingot` (144 mB → 1 lingote), `erosionflow:mold_plate`
  (144 mB → 1 lámina) y `erosionflow:mold_block` (1,296 mB → 1 bloque).
- Clic derecho en el molde con mano vacía vierte desde un crisol adyacente
  con metal fundido (hasta llenar la capacidad; no mezcla metales distintos).
  El molde enfría (τ=60 ticks configurable) y al solidificar guarda la pieza,
  que se dibuja sobre el molde; clic derecho la recoge. Al romper el molde se
  devuelve la pieza o el metal equivalente sin pérdida.
- Cantidades conservadas: 144 mB = 1 lingote = 1 lámina; 1,296 mB = 1 bloque;
  las láminas nuevas existen para los 11 metales (`erosionflow:<metal>_plate`
  además de `iron_plate` y `copper_plate`) y el aluminio tiene lingote,
  lámina y bloque sin ninguna vía desde la bauxita (solo creativo/colada).
- Recetas: crisol (7 bolas de arcilla), crisol refractario (crisol + 8
  ladrillos de arcilla refractaria), moldes (arcilla/terracota); ver
  `docs/chains/temperatura.md`.

## Forja, temple y quemaduras (H3-F8)

- **Forja manual** (`ForgeEventos`): martillo en la mano principal + lingote
  de metal ya elaborado caliente en la otra mano sobre un yunque vanilla
  (clic derecho) convierte 1 lingote en 1 lámina del mismo metal, conserva
  su temperatura, gasta 1 de durabilidad del martillo y suena el yunque.
  Si la temperatura está fuera de la ventana se rechaza con mensaje claro y
  **no se consume** el lingote. Ventanas por defecto: hierro 800–1,250 °C;
  acero 800–1,200 °C; resto de metales `[0.52 × fusionMax, 0.81 × fusionMax]`
  (p. ej. cobre 564–879 °C, estaño 121–188 °C, oro 553–862 °C), documentadas
  y calculadas en `VentanaForja`.
- **Tratamiento del acero** (`TratamientoAcero`, NBT `efTratamiento`):
  - Temple: acero a 800–900 °C y enfriado rápidamente en agua -> `templado`
    (+2 daño en espada de acero, multiplicador de durabilidad 0.8, más
    frágil). Templar fuera de rango deja sin tratar (`ninguno`).
  - Revenido: recalentar un `templado` de 20 °C subiendo hasta 200–400 °C
    -> `revenido` (+1 daño, durabilidad ×1.2). Enfriar no da revenido.
  - Recalentar por encima de 900 °C elimina el tratamiento.
  - La espada de acero (`erosionflow:steel_sword`) muestra tratamiento y
    efecto en tooltip; el comando `/erosionflow temp set item` aplica
    correctamente temple/revenido/sobrecalentamiento al cambiar la
    temperatura de un acero en mano.
- **Quemaduras al sostener**: un ítem a más de 50 °C en la mano quema al
  jugador cada segundo (1/2/3/4 PV/s según estado). Las **tenazas**
  (`erosionflow:tongs`, en la otra mano) o los **guantes**
  (`erosionflow:gloves`, en el inventario) protegen por completo; ambos
  pierden 1 de durabilidad por segundo de uso real. Creativo/espectador no
  reciben daño. Se documenta cómo se equipan (otra mano / inventario).
- Recetas: martillo (3 hierro + 2 palos), tenazas (5 hierro), guantes
  (6 cuero), espada de acero (2 lingotes de acero + palo).

## Calor radiante y protección (H3-F9)

- **Daño radiante** (`RadiacionEventos`, cada 20 ticks, solo alrededor de
  jugadores y fuentes activas): lava (`TemperaturaLava`), metal fundido activo
  (`FundidosActivos`), boca de horno encendido (horno, ahumador, alto horno,
  fogata: 600 °C) y crisol caliente. Fórmula simple reutilizando el modelo de
  atenuación de H3-F4: `base = (T − 150)/300 · 1/d²`, radio máximo 4 bloques,
  con tope común de **4 PV/s** aunque haya varias fuentes cercanas.
- **Muros**: un muro sólido normal bloquea la radiación; los tres niveles de
  ladrillo refractario la reducen: nivel 1 a 25 %, nivel 2 a 10 %, nivel 3 la
  bloquea por completo (0 %). Raycast desde los ojos del jugador al centro de
  la fuente.
- **Prendas** (se equipan/retiran con clic derecho, sin ocupar ranuras de
  armadura; se guarda la prenda activa en datos persistentes del jugador):

| Prenda | Ítem | Reducción |
|---|---|---:|
| Delantal de cuero | `erosionflow:leather_apron` | 25 % |
| Equipo aislado | `erosionflow:insulated_suit` | 50 % |
| Traje térmico | `erosionflow:thermal_suit` | 80 % |

- **Excepciones**: creativo, espectador y resistencia al fuego de Minecraft
  (poción/efecto) no reciben daño; la ropa no rompe ranuras de armadura.
- Recetas: delantal (7 cueros), equipo aislado (lana + cuero), traje térmico
  (8 láminas de acero + equipo aislado). Documentadas en
  `docs/chains/temperatura.md`.


## Rendimiento (H3-F10)

- **Datos solo de activos**: `MapaCalor` mantiene solo bloques por encima del
  ambiente en el registro activo; al enfriarse, romperse o descargarse su
  chunk salen del registro activo (los de chunk descargado pasan a una lista
  inactiva persistida y solo se restauran al cargar el chunk si siguen
  calientes; si ya enfriaron se descartan). `BlockEntity` térmicos (crisol,
  moldes) devuelven al principio si no tienen contenido/combustible/calor, y
  solo los bloqueados `TermicaBlockEntity` guardan datos.
- **Ítems en cofres**: solo se guarda NBT en el `ItemStack` (muestra y tick);
  no hay tick por ítem. El enfriamiento se calcula de forma analítica al
  consultar el ítem; los ítems calientes en barriles/cofres no se recorren.
- **Sin simulación física completa**: conducción/radiación son aproximaciones
  acotadas por intervalo (H3-F4) y el resto son fórmulas exponenciales.
  Sin voxels ni mini-bloques.
- **Comandos de operador**:
  - `/erosionflow rendimiento`: TPS, MSPT promedio/máximo reciente, bloques
    activos, inactivos en chunks descargados, metal fundido activo y coste
    del motor térmico (ms/paso).
  - `/erosionflow rendimiento cargar [bloques] [pilas]` (por defecto 500 y
    1000): coloca bloques de metal calientes y pilas calientes en barriles
    dentro de chunks cargados para la prueba de carga.
  - `/erosionflow rendimiento limpiar`: retira la carga de prueba.
  - `/erosionflow rendimiento medir <segundos>`: mide durante N segundos y
    publica TPS promedio/mínimo, MSPT promedio/máximo, bloques activos y
    coste del motor en chat y en el log del servidor.
- **Medición en vivo** (cliente/servidor integrado Forge 1.20.1, mundo plano,
  carga sostenida un minuto): véase el informe de entrega y las capturas
  `H3-F10-*.png`; cifras reales registradas por `medir`.

## Ajustes de H6-F0

- **Fuelle sin oclusión**: `BellowsBlock` declara `noOcclusion()` para que su modelo
  transparente no dibuje un parche de cielo debajo del bloque.
- **Estados traducibles en comandos**: `/erosionflow lava`, `/erosionflow temperatura mano`
  (y `temperatura bloque`) envían el estado térmico como componente traducible
  (`estado.erosionflow.al_rojo` → «al rojo» / «red-hot»), conservando argumentos,
  colores y permisos. Claves `comando.erosionflow.*` en `en_us`, `es_es` y `es_mx`.

## Flujo finito en pepitas (H3-F16)

- No hay fuentes infinitas de metal fundido: cada celda activa guarda un
  entero de 0 a 81 pepitas (1 pepita = 16 mB).
- Primero gravedad: el metal baja en pepitas enteras hasta llenar 81 en la
  celda de abajo (`FlujoMetal` / `FundidosActivos`). Nunca sube.
- Después iguala con los vecinos laterales en pasos de 1 pepita, solo si la
  diferencia es de al menos 2 pepitas; así la igualación no oscila.
- Dos metales distintos no comparten celda ni se atraviesan: se separan.
- La suma de pepitas se conserva en cada paso salvo lo que entra o sale por
  una máquina (canal/molde). Al retirar una celda o romper el bloque se
  recuperan piezas canónicas (bloque/lingotes/pepitas) sin perder masa.
- El agua y la lava siguen siendo fluidos vanilla; los voxels 3×3×9 y el
  flujo finito aplican solo al metal líquido.

## Viscosidad, enfriamiento y solidificación (H3-F17 + adenda)

- La viscosidad depende de la temperatura (`MetalFundido.viscosidad`) y del
  metal: `MetalFundido.FACTORES_VISCOSIDAD` da el factor de fluidez propio
  (cobre 1.20, oro 1.15, ... hierro 0.97, acero 0.90; 1.0 por defecto). Con
  `x = (tempC - fusionC) * factor / 150` la viscosidad normalizada va de 0 en
  el solidus a 1 en flujo pleno; a igual ΔT sobre fusión cobre y oro son más
  fluidos que hierro y acero. La gravedad mueve menos pepitas por paso al
  enfriarse y se detiene al solidificar; la igualación lateral sigue en pasos
  de 1 pepita.
- Al solidificar: **81 pepitas → bloque**; **9–80 pepitas → plancha parcial**
  recuperable de altura `pepitas / 81`; **1–8 pepitas → salpicadura/pedazos**
  de metal (capa fina con textura de costra y 3×3 voxels visibles) que al
  romperse suelta **1 pepita por pepita**. Un bloque parcial no usa
  BlockEntity ni NBT: la cuenta vive en la propiedad `pepitas` del
  blockstate (1..80) y los pedazos quedan marcados con `Costra`.
- La plancha y la salpicadura heredan la temperatura del fundido en
  `MapaCalor`; al romperse sueltan drops sólidos sin `efTempC`/`efTempTick`
  (solo material + `Costra`), de modo que las pepitas/lingotes del mismo
  metal se apilan y un derrame de 81 pepitas en 41 bloques parciales se
  recoge en 2 pilas (64 + 17) sin desbordar los 36 slots. Las piezas
  calientes creadas por API (`crearPiezas`/`crearPiezasCostra`) conservan su
  NBT térmico.
- Dos metales distintos solo se mezclan si existe receta de aleación
  (`Aleaciones`/`CrisolLogica`) y ambos siguen líquidos (`MezclaMetal`). Si
  no, se separan sin compartir celda.
- El color del metal líquido recorre la escala de H3-F12 (blanco-amarillo →
  naranja → rojo cereza → costra sólida). Las texturas nuevas son 32×32.
- Conservación: un derrame de 81 pepitas que se enfría y se rompe entrega
  exactamente 81 pepitas (bloque + planchas + salpicaduras, sin cascarilla
  hasta H3-F20).

## Integración con la colada (H3-F18)

- Canales, moldes, cucharón, crisol y Bessemer cuentan en pepitas enteras.
- Molde de lingote/lámina/barra: exactamente **9 pepitas**; molde de bloque:
  exactamente **81**. El sobrante al verter permanece en el cucharón, canal o
  crisol; nunca se crea metal.
- Cucharón ↔ canal, cucharón ↔ molde, cucharón ↔ crisol y válvula del
  Bessemer ↔ cucharón conservan la cuenta al verter y recoger.
- El sangrado del Bessemer mueve **1 pepita (16 mB) por tick** (5 pepitas por
  paso de 5 ticks) y descuenta exactamente las pepitas aceptadas por el
  destino (canal/molde). Se usa 16 mB porque el balance del Bessemer no exige
  32 mB.
- Un derrame al suelo se reparte en celdas y al enfriarse forma bloque,
  plancha o salpicadura según la cuenta; al romperlo todo se recupera la masa
  exacta (hasta la cascarilla de H3-F20 cuando exista).
- Las entradas nuevas de fluido en mB se convierten truncando a pepitas
  enteras (nunca se acepta más de lo ofrecido); los datos guardados antiguos
  también se migran truncando hacia abajo (1,000 mB → 62 pepitas = 992 mB)
  con aviso en el log, sin crear metal.

## Rendimiento y texturas 32×32 (H3-F19)

- Simulación solo del conjunto activo (`FundidosActivos`): nunca se recorre
  el mundo entero. Presupuesto por tick configurable (`metalCeldasPorTick`,
  128 por defecto): se procesa un lote rotatorio y el resto pasa al siguiente
  tick sin perder turno. Las métricas se ven con `/erosionflow metal estado`
  y `/erosionflow rendimiento`.
- Una celda quieta (sin movimiento posible) **duerme**; despierta si cambia un
  vecino (`MoltenMetalBlock.updateShape/neighborChanged` → `despertarVecinos`).
- Tope de celdas activas por chunk (`metalMaxCeldasPorChunk`, 128 por defecto):
  al llegar al tope el metal **espera en el origen** en vez de crear celdas
  nuevas; la gravedad hacia celdas existentes sigue funcionando.
- Texturas nuevas 32×32: `metal_animada.png` (metal fundido animado por UV y
  teñido con la escala H3-F12, con borde por voxel) y `metal_costra.png`
  (costra rugosa para salpicaduras/pedazos y bordes). El modelo del metal
  líquido es el 3×3×9 real (9 capas × 3×3 pepitas) en el juego.
- Render optimizado (fix ronda 1): geometría precomputada para pepitas 1..81
  en `GeometriaMetalFundido`, sin alocaciones por frame; cada bloque de capas
  completas 3×3×N se dibuja como un prisma de 6 caras con UV repetida
  (`metal_animada.png` con GL_REPEAT), solo la capa superior incompleta usa
  vóxeles sueltos, y se omiten las caras laterales tapadas por celdas
  vecinas con capas suficientes. La segunda pasada aditiva usa la misma
  geometría fusionada y con culling.
- Medición de referencia: 200 celdas activas a 20 TPS / MSPT bajo presupuesto
  en la entrega de la fase (servidor dedicado, `multiplicadorTiempo=1`).

## Oxidación en caliente y cascarilla (H3-F20)

- **Unidades y datos.** La oxidación es un valor 0–100 % por bloque/celda
  caliente. En bloques sólidos vive en el almacén disperso
  `OxidacionMundo` (`erosionflow_oxidacion`): solo existen entradas de
  bloques con oxidación > 0 o con déficit de masa; no hay rejilla de chunk ni
  datos para bloques limpios. Las celdas de metal líquido la guardan en su
  `MoltenMetalBlockEntity` (`Oxidacion`) mientras están activas; los moldes
  en `MoldBlockEntity`; los ítems en NBT (`efOxidacion`).
- **Cinética.** Ley parabólica aproximada: con `x = oxidacion/100` se acumula
  `x² += velocidad · max(0, (T - umbralC)/300) · dt` y
  `oxidacion = 100·√x²` saturada a 100 %. Solo avanza si hay aire en al
  menos una cara (`OxidacionMundo.expuestoAire`) y no está bajo agua
  (`OxidacionMundo.bajoAgua`); tapado por todas las caras o sumergido no
  oxida. La velocidad crece con la temperatura (hierro 1,200 °C más rápido
  que 700 °C; a 500 °C no oxida; oro con velocidad 0 nunca).
- **Enfriamiento en agua.** Los bloques activos bajo agua usan
  `tau · 0.03` (`ModeloTemperatura.FACTOR_TAU_AGUA`) en `MapaCalor`/
  `MotorCalor`; las celdas fundidas y los ítems en agua hacen lo mismo y no
  acumulan oxidación mientras estén mojados.
- **Dónde corre.** En el mismo paso térmico y solo sobre datos activos:
  `MotorCalor.tick` para bloques activos (cada `intervaloCalorTicks`),
  `FundidosActivos.tick` para celdas de metal líquido (cada tick),
  `MoldBlockEntity.tick` para metal en molde y `TemperaturaEventos` para
  ítems calientes sueltos/en inventario. No se recorre el mundo ni bloques
  fríos.
- **Herencia al solidificar.** Al solidificar una celda (bloque, plancha o
  salpicadura) el sólido recibe el mismo % y el déficit de masa; al fundirse
  un bloque oxidado su dato pasa a la celda fundida. Los lingotes/láminas/
  barras/bloques de molde heredan el % en el ítem (`efOxidacion`) y siguen
  oxidándose si salen calientes al aire.
- **Conservación de masa (contabilidad exacta).** La pérdida máxima es
  configurable (`oxidacionPerdidaMaximaPct`, 3 % por defecto a 100 %). Se
  redondea a milibuckets enteros y cada ítem de cascarilla vale exactamente
  **1 mB** de metal consumido. Para una masa nominal `M` (bloque 1,296 mB,
  lingote/lámina 144 mB, pepita 16 mB), un déficit base `B` de ciclos ya
  limpiados y oxidación `o`:
  `perdidaTotal = B + round((M - B) · fraccionMax · o/100)`.
  Al limpiar se sueltan `perdidaTotal - B` ítems de cascarilla (el ciclo
  actual), el bloque/ítem queda limpio con `B' = perdidaTotal` y su masa
  restante es `M - B'`: `masaRestante + totalCascarilla = M` siempre. El
  déficit se conserva en la entrada del bloque o en NBT del ítem
  (`efPerdidaMb`, `efPerdidaBaseMb`). A 100 % un bloque pierde 39 mB
  (3.009 % de 1,296 mB) y un lingote 4 mB (2.78 % de 144 mB).
  - `iron`/`steel` → `cascarilla_hierro` (al horno o alto horno da
    `minecraft:iron_nugget`: carga de mineral de alta ley).
  - `copper`/`bronze`/`brass` → `oxido_cobre`.
  - `tin`/`lead`/`zinc`/`aluminum`/`silver` → `cascarilla_metal`.
  - `gold` no genera cascarilla.
- **Limpieza.** Con martillo (`erosionflow:hammer`, martillos de cobre/bronce)
  o cualquier herramienta (`TieredItem`) en clic izquierdo/derecho sobre un
  bloque oxidado frío o tibio (≤150 °C; si está más caliente avisa y no
  limpia) se desprende la cascarilla: el bloque vuelve a su textura limpia y
  suelta los ítems de la masa perdida. En H3-F20 no existe prensa/martinete
  en el mod, así que el martillo/herramienta cubre ese requisito; si se
  añade una máquina de prensado puede llamar a `OxidacionMundo.limpiar`.
  Los ítems oxidados se limpian en mesa de trabajo con la receta dinámica
  `erosionflow:limpieza` (ítem oxidado + lima/martillo; la herramienta no se
  consume y en el hueco del metal quedan las cascarillas) o en la mano con
  clic derecho llevando una herramienta en la otra mano. La lima simple
  (`erosionflow:lima`) se craftea con lingote de hierro + palo.
- **Visual, sync y tooltips.** Textura 32×32 `metal_oxido.png` (escamas y
  grietas grises teñidas con el color del material) dibujada por
  `RenderOxidoMetal` como capa superpuesta; la opacidad crece con el %
  (`cobertura = 0.18 + 0.82·(ox/100)^0.55`) y se dibuja después del brillo
  térmico H3-F12 para que ambos convivan mientras el metal siga caliente.
  `OxidacionSync` (canal 7) envía solo las entradas oxidadas cercanas cada
  20 ticks; `ClientOxidacionCache` las usa el render. Tooltip de ítem y Jade
  muestran `Oxidación: X % · cascarilla` (`tooltip.erosionflow.oxidacion` y
  `jade.erosionflow.oxidacion`; es_mx = es_es).
- **Pruebas y medición.** Suite `H3F20OxidacionTest` (cinética, umbrales,
  oro, agua/tapado, conservación de masa, NBT, receta de mesa, recursos).
  Medición en vivo (servidor dedicado, `multiplicadorTiempo=1`, 200 bloques
  de hierro nuevos a 1,200 °C oxidándose + 9 bloques activos de escenas =
  209 activos): **TPS 20.00 (mín 19.92), MSPT promedio 12.99 ms, motor
  térmico 110 ms acumulados en 10 s**. Persistencia verificada tras
  `save-all` + reinicio: mismo 16.61 % y déficit 6 mB en el bloque de prueba.

### Fix ronda 1 H3-F20: Jade y carga de chunks con metal fundido

- **Jade.** `TemperaturaJade.appendServerData` escribe `Oxidacion` desde
  `OxidacionMundo` siempre que el valor sea > 0, sin depender de que la
  temperatura sea "interesante" (un bloque oxidado frío también la muestra).
  Jade solo invoca proveedores de datos de servidor en bloques con
  `BlockEntity`, así que el tooltip (`appendTooltip`) usa además
  `ClientOxidacionCache` (sincronizado cada 20 ticks) como respaldo para
  bloques simples como hierro/cobre/oro. `OxidacionJade` concentra la regla
  pura: 0, negativos o no finitos nunca escriben/muestran la línea; el oro,
  que nunca oxida, nunca la muestra. Localización existente
  `Oxidación: X % · cascarilla` (es_mx = es_es).
- **Carga de chunks sin consultar el nivel.** `FundidosActivos.registrarCargada`
  ya no llama a `sl.getBlockState(pos)` (durante la deserialización del chunk
  el chunk aún no está en el mapa y esa consulta recursaba la carga hasta
  colgar el servidor por watchdog). Se registra usando solo los datos ya
  disponibles de la celda (`Material`/`materialId` y `Pepitas` > 0) con
  `celdaCargable`, de forma idempotente entre `MoltenMetalBlockEntity.setLevel`
  y `FundidosActivos.onChunkLoad`; `onChunkLoad` usa el `BlockState` de la
  sección y el BlockEntity del propio chunk, y la validación del bloque en el
  mundo queda para `FundidosActivos.tick` (ya con el chunk cargado).
  `MoltenMetalBlockEntity` guarda `Material` en NBT (compatible hacia atrás:
  en saves viejos usa el `BlockState` recibido por el constructor), y
  `load`/`materialId` ya no consultan `getBlockState()`.
