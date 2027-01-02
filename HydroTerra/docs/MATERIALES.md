# Tabla de materiales (H1)

Base común de propiedades físicas que usarán los motores de temperatura (H3),
metalurgia y aleaciones. Vive en el paquete
`com.angel.erosionflow.materiales` y no depende de Minecraft: los tests la
verifican en JUnit puro.

## Unidades

| Propiedad | Clave en JSON | Unidad | Escala |
|---|---|---|---|
| Punto de fusión | `puntoFusionC` / `puntoFusionMaxC` | °C | Si es un intervalo (acero, bronce, rocas) mínimo y máximo; si es único, ambos iguales |
| Capacidad calorífica | `capacidadCalorifica` | J/(g·K) ≡ kJ/(kg·K) | Calor específico másico |
| Conducción térmica | `conduccionTermica` | W/(m·K) | Conductividad térmica |
| Dureza | `dureza` | Mohs | 0–10 |

Banderas sin unidad:

- `refractario`: aguanta temperaturas de horno/crisol sin deformarse.
- `aislante`: se usa como aislante térmico (arcilla refractaria, ladrillo
  refractario).

## Mena frente a metal ya elaborado

Cada material declara su `tipo`:

- `MENA`: mineral bruto (p. ej. bauxita). En H3, la mena en lava se convierte
  en **escoria** y **no** se funde como metal.
- `METAL_ELABORADO`: metal refinado o aleación (cobre, estaño, bronce, acero…).
  Es el único que se funde como metal.
- `NO_METAL`: piedra, arcilla, refractarios, carbono.

Los ítems y bloques existentes se asocian a un material y a una **forma**
(`AsociacionMaterial`), sin cambiar ningún identificador:

- `MENA`: `minecraft:iron_ore`, `minecraft:deepslate_iron_ore`,
  `minecraft:raw_iron`, `minecraft:copper_ore`, `minecraft:raw_copper`,
  `minecraft:gold_ore`, `minecraft:nether_gold_ore`, `minecraft:raw_gold`,
  `erosionflow:bauxite_powder` (mena de aluminio).
- `METAL_ELABORADO` (formas `LINGOTE`, `BLOQUE`, `LAMINA`): lingotes y bloques
  de vanilla (`iron_ingot`, `copper_block`, …), `erosionflow:iron_plate`,
  `erosionflow:copper_plate`.
- `POLVO`: `erosionflow:tin_powder`, `lead_powder`, `zinc_powder`,
  `silver_powder`, `iron_powder`, `copper_powder`, `stone_dust` y
  `impure_gold_powder` (concentrado que se afina antes de fundir).
- `NO_METAL`: piedra, adoquín, pizarra, arcilla, terracota, ladrillos,
  `erosionflow:coarse_gravel`.
- Formas elaboradas propias (H1-F2): `erosionflow:tin_ingot`,
  `lead_ingot`, `zinc_ingot`, `silver_ingot` (`LINGOTE`) y sus bloques
  `tin_block`, `lead_block`, `zinc_block`, `silver_block` (`BLOQUE`). Sus
  recetas reversibles 9 ↔ 1 están en [chains/materiales.md](chains/materiales.md).
- Formas de aleaciones (H1-F3): `bronze_ingot`/`bronze_block`,
  `brass_ingot`/`brass_block`, `steel_ingot`/`steel_block` (`LINGOTE` y
  `BLOQUE`). Composición y recetas en [chains/aleaciones.md](chains/aleaciones.md).

Las mezclas como `mineral_dust` o `deep_mineral_dust` no tienen material único
y no se asocian. `FormaMaterial#esMena()` y `FormaMaterial#fundible()` (o
`esMetalElaborado()`) encapsulan la regla para H3.

## Valores por defecto

| id | Nombre | Tipo | Fusión (°C) | cp J/(g·K) | k W/(m·K) | Dureza (Mohs) | Refractario | Aislante |
|---|---|---|---|---|---:|---:|---:|---|---|
| `stone` | Piedra | no metal | 1200–1300 | 0.84 | 1.7 | 6.0 | no | no |
| `clay` | Arcilla | no metal | 1150–1300 | 0.92 | 0.9 | 2.0 | sí | sí |
| `fire_clay` | Arcilla refractaria | no metal | 1600–1750 | 0.95 | 0.8 | 2.5 | sí | sí |
| `fire_brick` | Ladrillo refractario | no metal | 1650–1800 | 0.90 | 0.7 | 3.0 | sí | sí |
| `copper` | Cobre | metal ya elaborado | 1085 | 0.385 | 401 | 3.0 | no | no |
| `tin` | Estaño | metal ya elaborado | 232 | 0.228 | 66.8 | 1.5 | no | no |
| `lead` | Plomo | metal ya elaborado | 327 | 0.129 | 35.3 | 1.5 | no | no |
| `zinc` | Zinc | metal ya elaborado | 420 | 0.388 | 116 | 2.5 | no | no |
| `silver` | Plata | metal ya elaborado | 962 | 0.235 | 429 | 2.5 | no | no |
| `gold` | Oro | metal ya elaborado | 1064 | 0.129 | 318 | 2.5 | no | no |
| `iron` | Hierro | metal ya elaborado | 1538 | 0.449 | 80.4 | 4.0 | no | no |
| `aluminum` | Aluminio | metal ya elaborado | 660 | 0.897 | 237 | 2.5 | no | no |
| `bronze` | Bronce | metal ya elaborado | 913–1040 | 0.38 | 60 | 3.0 | no | no |
| `brass` | Latón | metal ya elaborado | 900–940 | 0.38 | 109 | 3.0 | no | no |
| `steel` | Acero | metal ya elaborado | 1370–1510 | 0.466 | 45 | 5.0 | no | no |
| `carbon` | Carbono | no metal | 3550 (sublimación) | 0.709 | 129 | 1.5 | sí | no |

Puntos de fusión de metales puros según referencia: estaño 232 °C, plomo
327 °C, zinc 420 °C, aluminio 660 °C, plata 962 °C, oro 1,064 °C, cobre
1,085 °C, acero 1,370–1,510 °C e hierro 1,538 °C. Los valores de rocas,
arcillas y aleaciones son rangos típicos documentados en las notas del material.

## Consulta en el juego

```text
/erosionflow materiales                 # lista los materiales cargados
/erosionflow materiales hierro          # acepta alias en español (con o sin tilde)
/erosionflow materiales iron            # o el id canónico
/erosionflow materiales arcilla refractaria
```

Salida de `/erosionflow materiales iron`:

```text
Material: Hierro [iron]
  Tipo: metal ya elaborado
  Punto de fusión: 1,538 °C
  Capacidad calorífica: 0.449 J/(g·K)
  Conducción térmica: 80.4 W/(m·K)
  Dureza: 4 Mohs
  Refractario: no · Aislante: no
  Notas: Hierro puro (Fe); funde a 1,538 °C.
```

Un material desconocido no lanza error: responde con
`Material desconocido: "…". Disponibles: …` y devuelve 0 sin romper nada.

## Ajustar por datapack (H1-F4)

La tabla activa se carga desde datapacks en
`data/<namespace>/materiales/<id>.json` mediante un recargador de Forge
(`MaterialReloadListener`), registrado en `AddReloadListenerEvent`. Los
valores por defecto del mod viven en `data/erosionflow/materiales/*.json`
dentro del jar, así que siempre hay una base válida; un datapack puede
sobrescribir un material existente (mismo `<id>`) o añadir uno nuevo.

Formato del fichero (un material por JSON):

| Campo | Tipo | Obligatorio | Descripción |
|---|---|---|---|
| `id` | texto | no | Si aparece, debe coincidir con el nombre del fichero (`iron.json` → `iron`) |
| `nombre` | texto | sí | Nombre legible (1–64 caracteres) |
| `puntoFusionC` | número | sí | Punto de fusión (0, 5000] °C |
| `puntoFusionMaxC` | número | no | Máximo del intervalo; por defecto igual a `puntoFusionC`; debe ser ≥ mínimo |
| `capacidadCalorifica` | número | sí | J/(g·K), (0, 10] |
| `conduccionTermica` | número | sí | W/(m·K), (0, 1000] |
| `dureza` | número | sí | Mohs, (0, 10] |
| `tipo` | texto | sí | `MENA`, `METAL_ELABORADO` o `NO_METAL` |
| `refractario` | booleano | no | Por defecto `false` |
| `aislante` | booleano | no | Por defecto `false` |
| `notas` | texto | no | Hasta 200 caracteres |

Ejemplo para subir el punto de fusión del hierro a 1,666 °C desde un
datapack (`data/midatapack/materiales/iron.json`): copia el JSON por
defecto de `data/erosionflow/materiales/iron.json` y cambia
`"puntoFusionC": 1666.0` y `"puntoFusionMaxC": 1666.0`.

Al recargar (`/reload` o al entrar al mundo):

- Se parte siempre de los valores por defecto del jar y se aplican los JSON
  encontrados en todos los datapacks (orden determinista por recurso).
- Un fichero inválido (JSON roto, campo ausente, tipo erróneo, valor fuera de
  rango, `id` que no coincide…) deja un error claro en el registro
  (`ErosionFlow materiales: <recurso>: <motivo>`) y **conserva el valor válido
  de la base**; si era un alta nueva inválida, no se añade. Nunca se lanza
  una excepción al servidor.
- La tabla activa se sustituye de forma atómica: las consultas del juego
  (`/erosionflow materiales`, `/erosionflow aleacion`) devuelven los datos
  nuevos sin recompilar.
- Tras la recarga (y al entrar un jugador) el servidor envía la tabla
  completa al cliente con `MaterialSync` (canal `erosionflow:main`,
  protocolo 5); el cliente la guarda en `ClientMaterialCache`.

Los tests de `CargadorMaterialesTest` cubren carga de valores por defecto
(los 16 JSON del jar reproducen la tabla base), sobrescritura, alta de un
material nuevo, datos inválidos variados y secuencia de recarga; los JSON
por defecto se generan con las mismas claves y unidades de esta tabla.

## Aleaciones por composición (H1-F3)

```text
/erosionflow aleaciones
/erosionflow aleacion cobre:9 estaño:1      # → 10× Bronce (1,000 °C)
/erosionflow aleacion cobre:9 estaño:2      # rechazada (proporción inválida)
```

Las definiciones (bronce 9:1, latón 3:1, acero 99:1), la evaluación de
mezclas y las recetas de sus formas están en
[chains/aleaciones.md](chains/aleaciones.md).

## Oxidación en caliente (H3-F20)

Cada material metálico declara un bloque opcional `oxidacion` en su JSON
(`data/erosionflow/materiales/<id>.json`):

```json
"oxidacion": { "umbralC": 570.0, "velocidad": 0.005, "color": "#2F3740" }
```

- `umbralC`: temperatura mínima (°C) a partir de la cual el metal empieza a
  oxidarse al aire. Por debajo no hay óxido.
- `velocidad`: coeficiente de la ley parabólica en fracción²/s (se multiplica
  por `(T - umbralC) / 300`, que crece con la temperatura).
- `color`: color `#RRGGBB` de la costra de óxido que se pinta sobre la
  textura del metal.

Un material sin bloque `oxidacion` (piedra, arcilla, refractarios, carbono) no
se oxida. La validación rechaza valores fuera de rango con error claro y
conserva el material previo. Valores por defecto:

| Metal | Umbral °C | Velocidad | Color de costra | Cascarilla recuperable |
|---|---:|---:|---|---|
| `iron` | 570 | 0.0050 | `#2F3740` (negro-gris azulado) | `cascarilla_hierro` |
| `steel` | 570 | 0.0045 | `#2C343D` (negro-gris azulado) | `cascarilla_hierro` |
| `copper` | 300 | 0.0070 | `#141416` (negro) | `oxido_cobre` |
| `bronze` | 320 | 0.0035 | `#2B2420` (más lento) | `oxido_cobre` |
| `brass` | 320 | 0.0030 | `#33291F` (más lento) | `oxido_cobre` |
| `tin` | 250 | 0.0050 | `#C9CCD0` (gris blanquecino) | `cascarilla_metal` |
| `lead` | 300 | 0.0040 | `#A9ADB2` (gris) | `cascarilla_metal` |
| `zinc` | 250 | 0.0045 | `#D7DCE1` (gris blanquecino) | `cascarilla_metal` |
| `aluminum` | 500 | 0.0001 (casi nula, capa pasiva) | `#B8BEC4` | `cascarilla_metal` |
| `silver` | 800 | 0.00005 (prácticamente no) | `#8A8D91` | `cascarilla_metal` |
| `gold` | 1064 | 0.0 (nunca) | `#3A3520` | — |

`Material#oxidacion()` expone esta tabla al modelo puro
(`com.angel.erosionflow.oxidacion.Oxidacion`) y al comando
`/erosionflow materiales <id>`, que muestra la línea `Oxidación: umbral … °C ·
velocidad … · color …` cuando está configurada.
