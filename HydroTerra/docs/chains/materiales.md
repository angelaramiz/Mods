# Formas de material (metalurgia básica)

Recetas de crafteo que convierten las formas metálicas entre lingotes y
bloques. No hay atajos desde mena ni polvo: obtener el metal a partir de la
mena o del polvo requiere el proceso correspondiente (lavado/fundición), no
una receta de crafteo.

## Estaño, plomo, zinc y plata (H1-F2)

Cada metal tiene polvo (existente), lingote y bloque propios:

| Metal | Lingote | Bloque | Polvo existente |
|---|---|---|---|
| Estaño | `erosionflow:tin_ingot` | `erosionflow:tin_block` | `erosionflow:tin_powder` |
| Plomo | `erosionflow:lead_ingot` | `erosionflow:lead_block` | `erosionflow:lead_powder` |
| Zinc | `erosionflow:zinc_ingot` | `erosionflow:zinc_block` | `erosionflow:zinc_powder` |
| Plata | `erosionflow:silver_ingot` | `erosionflow:silver_block` | `erosionflow:silver_powder` |

Recetas reversibles 9 lingotes ↔ 1 bloque (únicas recetas de crafteo de
estos metales):

```
9 x tin_ingot    --crafteo 3x3--> 1 x tin_block      (tin_block_from_ingots)
1 x tin_block    --crafteo shapeless--> 9 x tin_ingot (tin_ingots_from_block)
9 x lead_ingot   --crafteo 3x3--> 1 x lead_block     (lead_block_from_ingots)
1 x lead_block   --crafteo shapeless--> 9 x lead_ingot (lead_ingots_from_block)
9 x zinc_ingot   --crafteo 3x3--> 1 x zinc_block     (zinc_block_from_ingots)
1 x zinc_block   --crafteo shapeless--> 9 x zinc_ingot (zinc_ingots_from_block)
9 x silver_ingot --crafteo 3x3--> 1 x silver_block   (silver_block_from_ingots)
1 x silver_block --crafteo shapeless--> 9 x silver_ingot (silver_ingots_from_block)
```

Etiquetas Forge: `forge:ingots/<metal>`, `forge:storage_blocks/<metal>` y sus
etiquetas padre `forge:ingots` y `forge:storage_blocks` (ítems y bloques).
Tabla de botín: cada bloque se rompe y suelta su propio ítem. Los bloques
usan `MapColor.METAL`, dureza 5.0 y sonido metálico.

Ver [MATERIALES.md](../MATERIALES.md) para la tabla de propiedades y las
asociaciones de cada forma con su material.
