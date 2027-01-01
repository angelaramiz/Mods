# Cadena de canales de colada (H3-F11)

Documento de la cadena de procesos. `H3-F11` no añade recetas de
`erosionflow:scaffold`; el canal de colada (`casting_channel`) se fabrica
solo en creativo mientras no exista la producción de `fire_clay_bricks`
(H9-F2). El cucharón `casting_ladle` también es solo creativo.

- `casting_channel` (canal de colada, 1,000 mB por bloque) transporta metal
  fundido hacia abajo o al frente; límite nivel 1 (1,500 °C).
- Recibe de la válvula del convertidor Bessemer (H12-F2,
  `bessemer_valve`), del cucharón (`casting_ladle`) y de la API
  `CanalColadaBlockEntity.recibirFundido`.
- Entrega en moldes abiertos (`mold_ingot`, `mold_plate`, `mold_block`,
  `mold_bar`) y en el cucharón; al enfriarse forma un tapón recuperable.
