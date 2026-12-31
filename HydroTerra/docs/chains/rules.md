# Reglas que cruzan todas las rutas

1. **No-mezcla**: cada piedra, sus porcentajes y sus minerales.
   La grava común jamás da polvo mineral profundo; la profunda jamás
   da polvo de piedra como producto. (Excepción documentada: la
   lotería de la grava común puede soltar polvo mineral al 25%.)
2. **Mid con subproductos, basic limpio**: 1 lane sin subproductos
   en basic; 2 lanes + subproductos + multi-yield en mid.
3. **Sin hueco no hay fin**: con la salida (de fluido o sin hueco de
   reparto de ítems) la cocción pausa conservando job+progreso,
   salvo que el diseño diga lo contrario (el vapor sobrante de la
   caldera se ventea). El reparto a ítems prueba en orden: abajo,
   inventarios vecinos (cofres, tolvas... Y tuberías: exponen
   inventario y tragan como uno más, así alimentan tu red logística),
   y por la boca si no cabe en ningún lado.
4. **Un ítem = una cocción**: al terminar se limpia el job.
5. **Chances**: resultado 0-10000 (defecto 10000); subproducto por
   moles vía Stoichiometry.
6. **Los puertos ligan, no escanean**: celdas de cara + adosada,
   sin esquinas, sin radio.
7. **Contrato NBT**: identidad por fluido; el NBT se ignora/descarta.
8. **Desgaste**: +1 por cocción terminada (caldera por ciclo, bomba
   cada ~10 min limpiando); a 64 la máquina para hasta reparar con
   1 lingote de hierro/cobre (al embudo; a mano en la bomba).
9. **Lluvia ácida sin techo**: lloviendo + SO2 de erosión + cielo
   visto = +1 desgaste/óxido cada 20 s (módulos al mantenimiento;
   puertos/tanque/bomba propios a mitad de caudal hasta limpiar
   a mano con lingote). Techado = a salvo. La lluvia limpia no toca.
