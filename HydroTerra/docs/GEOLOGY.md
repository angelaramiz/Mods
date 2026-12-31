# Piedra y tierra: quimica real de extraccion

Datos de referencia para disenar cadenas de ErosionFlow / Create: New Horizon.
No es un indice de recetas: es la quimica real de la que salen las recetas.

Regla general: **la tierra es una mezcla** (concentraciones bajas, mucho coste por
poco producto); **la piedra es un mineral concreto** (quimica limpia y rendimiento
alto). Los metales comunes deben venir de menas, no de `dirt`.

---

## 1. Tierra (suelo)

### Composicion tipica de la fraccion mineral

- Cuarzo: SiO2
- Feldespatos: KAlSi3O8, NaAlSi3O8, CaAl2Si2O8
- Micas: biotita K(Mg,Fe)3AlSi3O10(OH)2, moscovita
- Arcillas: caolinita Al2Si2O5(OH)4, montmorilonita, ilita
- Oxidos de hierro: hematita Fe2O3, goethita FeOOH, magnetita Fe3O4
- Carbonatos: calcita CaCO3, dolomita CaMg(CO3)2
- Apatito: Ca5(PO4)3(F,Cl,OH)
- Minerales pesados: circón ZrSiO4, rutilo TiO2, ilmenita FeTiO3, monazita (REE, Th)
- Materia organica (humus), agua y sales solubles (K, Na, Ca, Mg, nitratos, cloruros)

### Extraibles reales

| Producto | Fraccion | Proceso | Uso |
|---|---|---|---|
| Arcilla / caolin | fina | lavado + sedimentacion | ceramica, porcelana, carga de papel, refractario |
| Arena de silice | gruesa | lavado y cribado | vidrio, arena de fundicion |
| Oxidos de hierro (ocre) | goethita/hematita | lavado | pigmento, mena pobre |
| Potasa K2CO3 | cenizas y sales | lixiviacion + evaporacion | fertilizante, jabon, vidrio |
| Salitre KNO3 | nitrificacion de estiercol + ceniza | lixiviado y cristalizacion | polvora, fertilizante (historico) |
| Acidos humicos | materia organica | extraccion alcalina (NaOH) | agricultura, quelantes |
| Carbon vegetal, alquitran, syngas | materia organica | pirolisis 400-600 C | combustible, quimica |
| Tierras raras (REE) | arcillas de adsorcion ionica | lixiviacion con (NH4)2SO4 | imanes, fosforos, catalisis |
| Litio | arcillas hectoíticas | tostacion + lixiviacion acida | baterias |
| Fosfatos | apatito del suelo | ataque con acido sulfurico | fertilizante |

### Reacciones clave

Nitrificacion historica del salitre:

```
materia organica + O2  ->  NO3- (bacterias)
2 K+ + 2 NO3-          ->  2 KNO3
```

Lixiviacion de REE de arcillas de adsorcion ionica (via industrial real):

```
arcilla-REE + (NH4)2SO4  ->  REE2(SO4)3 (disolucion) + arcilla-NH4
REE2(SO4)3 + 6 NaOH      ->  2 REE(OH)3 + 3 Na2SO4
```

Aviso de diseno: el suelo tiene 1-5 % de hierro. Sacar metal de `dirt` exige
molienda, separacion magnetica y fundicion: mucho coste para poco metal. Que la
tierra de **arcilla, silice, sales, humus y REE**, no metales comunes.

---

## 2. Piedra

| Roca | Especie | Producto principal | Reaccion |
|---|---|---|---|
| Caliza / marmol | CaCO3 | cal viva | `CaCO3 -> CaO + CO2` (900-1000 C) |
| Cal viva | CaO | cal apagada / mortero | `CaO + H2O -> Ca(OH)2`; `Ca(OH)2 + CO2 -> CaCO3` |
| Cal viva + coque | CaO + C | carburo calcico -> acetileno | `CaO + 3C -> CaC2 + CO` (arco, ~2000 C); `CaC2 + 2H2O -> C2H2 + Ca(OH)2` |
| Caliza + arcilla | clinker | cemento portland | calcinacion a 1450 C |
| Arena / cuarcita | SiO2 | silicio, SiC, vidrio | `SiO2 + 2C -> Si + 2CO`; `SiO2 + 3C -> SiC + 2CO` |
| Yeso | CaSO4·2H2O | yeso cocido, acido sulfurico | `CaSO4·2H2O -> CaSO4·0.5H2O + 1.5 H2O` (150 C); `CaSO4 + C -> CaO + SO2` |
| Sal gema | NaCl | cloro, sosa, sodio | cloro-alcali `2NaCl + 2H2O -> 2NaOH + Cl2 + H2`; Solvay `NaCl + NH3 + CO2 + H2O -> NaHCO3 + NH4Cl` |
| Fosfato | Ca5(PO4)3F | acido fosforico + yeso | `Ca5(PO4)3F + 5H2SO4 -> 3H3PO4 + 5CaSO4 + HF` |
| Bauxita | Al2O3·nH2O | alúmina -> aluminio | Bayer + Hall-Heroult; galio como subproducto del licor |
| Hematita / magnetita | Fe2O3 / Fe3O4 | hierro | `Fe2O3 + 3CO -> 2Fe + 3CO2` |
| Basalto | silicatos | lana mineral, fibra, fundicion | fusion 1400-1500 C |
| Granito / arenas pesadas | circón, ilmenita, rutilo, monacita | Zr, Ti, REE, Th | separacion gravimetrica y magnetica |
| Esquisto bituminoso | kerogeno | aceite de esquisto | pirolisis 400-500 C |
| Pizarra grafitica | C | grafito | flotacion + purificacion |
| Pegmatita (espodumena) | LiAlSi2O6 | litio | tostacion + lixiviacion |

### Meteorizacion mejorada (enlaza con la atmosfera del mod)

Piedra basaltica molida esparcida en el suelo captura CO2 a escala de campo:

```
CaSiO3 + 2 CO2 + H2O  ->  Ca2+ + 2 HCO3- + SiO2
```

Efecto: consume CO2, sube el pH del suelo y libera silice. Es una tecnica real de
captura de carbono (enhanced weathering), no ficcion.

---

## 3. Cadenas prioritarias para el pack

Ordenadas por lo que aportan y lo que encajan con lo ya montado:

1. **Caliza -> cal -> mortero/cemento** (horno + CO2 como subproducto; alimenta la quimica de gases).
2. **Caliza + coque -> carburo -> acetileno** (necesita EBF/arco; salto de tier).
3. **Arena -> silicio -> obleas/circuitos** (carbotermico, mucho EU).
4. **Arcilla + acido sulfurico -> sulfato de aluminio -> alúmina** (ruta alternativa al aluminio, mas cara que bauxita).
5. **Sal gema -> cloro-alcali** (NaOH, Cl2, H2: base de la quimica organica).
6. **Suelo + lixiviacion -> salitre/potasa** (temprano: polvora y fertilizante).
7. **Arcilla REE + sulfato amonico -> tierras raras** (endgame; da sentido a "tierra").
8. **Basalto molido -> meteorizacion mejorada -> CO2 capturado** (engancha con AtmosphereTicker).

Lo que no hacer: metales comunes desde `dirt`. El suelo da arcilla, silice, sales,
humus y REE; los metales vienen de menas.

---

## 4. Notas de implementacion

- Molienda: `create:crushing` o macerador GT para piedra -> grava -> arena -> polvo.
- Calcinacion: horno/EBF con salida de CO2 (ya hay gases en el mod).
- Lixiviacion: cuba/mixer + acido, luego centrifuga o evaporador.
- Separacion de arenas pesadas: centrifuga con subproductos por probabilidad.
- Todo con guarda de existencia de item/fluido y sin regalar productos: el coste
  energetico y los reactivos son la barrera, no la probabilidad.
