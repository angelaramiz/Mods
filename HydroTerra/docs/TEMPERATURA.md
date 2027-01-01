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
