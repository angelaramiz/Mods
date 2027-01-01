# Cadena del convertidor Bessemer (H12-F2)

`H12-F2` no añade recetas de `erosionflow:scaffold` ni recetas de
supervivencia que adelanten H11-F2 (sílice), H12-F1 (placas de acero) o
H9/H12 (arrabio). Todos los bloques nuevos son solo creativo mientras no
exista su producción; el arrabio se carga con cucharón o por la capability de
fluidos de la boca.

Patrón fijo 5×5×4 (controlador en 0,0,0):

- Carcasa: `riveted_steel_plate` (placas de acero remachadas).
- Revestimiento obligatorio: 31 × `silica_bricks` (ladrillo de sílice nivel 2).
- Base: `bessemer_air_box` + 2 × `bessemer_tuyere`; soplador vecino
  `steam_blower` que consume vapor (`erosionflow:steam`) de caldera o tanque.
- Carga superior: `bessemer_mouth` (cucharón `casting_ladle` con
  `erosionflow:molten_pig_iron` o capability `IFluidHandler`).
- Controlador: `bessemer_controller`; válvula lateral `bessemer_valve`
  (clic o redstone) → `casting_channel` → `mold_*` o cucharón.
- Escoria: `bessemer_slag_outlet`, más arriba que la válvula, expulsa ítems
  `erosionflow:slag`.
- Revestimiento con vida de campaña (grietas 0..2, agotado y revestido con
  `silica_bricks`).
