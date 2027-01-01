# Aleaciones (H1-F3)

Aleaciones definidas por **composición**: materiales de entrada con sus
proporciones enteras mínimas, material de salida, cantidad (se conserva la
suma de partes) y temperatura de referencia. La producción jugable con
crisoles y hornos llegará en hitos posteriores; aquí quedan los datos, la
evaluación de mezclas y la consulta en el juego.

## Definiciones

| Aleación | Composición mínima | Salida | Temperatura |
|---|---|---|---|
| Bronce (`bronze`) | 9 cobre + 1 estaño | 10 bronce | 1,000 °C |
| Latón (`brass`) | 3 cobre + 1 zinc | 4 latón | 950 °C |
| Acero (`steel`) | 99 hierro + 1 carbono | 100 acero | 1,500 °C |

Reglas de evaluación (`Aleaciones.evaluar`):

- Una mezcla solo es válida si sus componentes son **exactamente** los de una
  aleación y cada cantidad es un múltiplo entero positivo (`k ≥ 1`) de la
  proporción mínima. La cantidad de salida es `k × partes mínimas` = suma de
  las partes de entrada (se conserva la cantidad).
- Se rechaza con motivo claro: mezcla vacía, cantidad no positiva, material
  desconocido, componente duplicado, componente faltante, componente extraño
  (sobran o no pertenecen a ninguna aleación) o proporción incorrecta.

## Consulta en el juego

```text
/erosionflow aleaciones
/erosionflow aleacion cobre:9 estaño:1      # válida -> 10× Bronce (1,000 °C)
/erosionflow aleacion cobre:9 estaño:2      # rechazada: proporción inválida
/erosionflow aleacion cobre:3 zinc:1        # válida -> 4× Latón (950 °C)
/erosionflow aleacion hierro:99 carbono:1   # válida -> 100× Acero (1,500 °C)
```

También se aceptan ids canónicos (`copper:9 tin:1`) y `=` en lugar de `:`.
La consulta no fabrica nada: solo evalúa la mezcla.

## Formas de las aleaciones

Lingote y bloque propios para mostrar el resultado, asociados en la tabla de
materiales como `LINGOTE`/`BLOQUE` (metal ya elaborado):

| Aleación | Lingote | Bloque | Recetas 9 ↔ 1 |
|---|---|---|---|
| Bronce | `erosionflow:bronze_ingot` | `erosionflow:bronze_block` | `bronze_block_from_ingots`, `bronze_ingots_from_block` |
| Latón | `erosionflow:brass_ingot` | `erosionflow:brass_block` | `brass_block_from_ingots`, `brass_ingots_from_block` |
| Acero | `erosionflow:steel_ingot` | `erosionflow:steel_block` | `steel_block_from_ingots`, `steel_ingots_from_block` |

Cada metal tiene además modelo, textura propia 16x16, traducciones en `en_us`
y `es_es`, tabla de botín y etiquetas Forge `forge:ingots/<aleación>` /
`forge:storage_blocks/<aleación>`. Las únicas recetas de crafteo que producen
estos lingotes son las de bloque → 9 lingotes; no hay atajos desde mena ni
polvo. No se añaden recetas de proceso `erosionflow:scaffold`: la fundición de
aleaciones pertenece a hitos posteriores.
