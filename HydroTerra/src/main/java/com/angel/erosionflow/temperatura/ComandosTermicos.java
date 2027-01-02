package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Subcomandos térmicos de {@code /erosionflow} (H3-F1). */
public final class ComandosTermicos {

    private ComandosTermicos() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(construir("temperatura"));
        root.then(construir("temp"));
        // H3-F3: fuentes, aislamiento y curva de lava
        root.then(Commands.literal("fuentes")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrarFuentes(ctx.getSource())));
        root.then(Commands.literal("aislamiento")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrarAislamiento(ctx.getSource())));
        root.then(Commands.literal("rendimiento")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrarRendimiento(ctx.getSource()))
                .then(Commands.literal("cargar")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> cargarRendimiento(ctx.getSource(), 500, 1000))
                        .then(Commands.argument("bloques", IntegerArgumentType.integer(0, 5000))
                                .then(Commands.argument("pilas", IntegerArgumentType.integer(0, 5000))
                                        .executes(ctx -> cargarRendimiento(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "bloques"),
                                                IntegerArgumentType.getInteger(ctx, "pilas"))))))
                .then(Commands.literal("cargar_h18")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> cargarRendimientoH18(ctx.getSource())))
                .then(Commands.literal("limpiar")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> limpiarRendimiento(ctx.getSource())))
                .then(Commands.literal("medir")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("segundos", IntegerArgumentType.integer(5, 600))
                                .executes(ctx -> medirRendimiento(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "segundos"))))));
        root.then(Commands.literal("lava")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrarLavaActual(ctx.getSource()))
                .then(Commands.argument("y", IntegerArgumentType.integer(-64, 320))
                        .executes(ctx -> mostrarLava(ctx.getSource(),
                                IntegerArgumentType.getInteger(ctx, "y")))));
        // H3-F15..F19: celdas de metal líquido en pepitas (diagnóstico y pruebas en vivo)
        root.then(Commands.literal("metal")
                .requires(src -> src.hasPermission(0))
                .then(Commands.literal("estado").executes(ctx -> estadoMetal(ctx.getSource())))
                .then(Commands.literal("celda")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("material",
                                                com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .then(Commands.argument("pepitas", IntegerArgumentType.integer(1, 81))
                                                .then(Commands.argument("temp", DoubleArgumentType.doubleArg(20, 4000))
                                                        .executes(ctx -> ponerCelda(ctx)))))))
                .then(Commands.literal("contar")
                        .requires(src -> src.hasPermission(0))
                        .then(Commands.argument("desde", BlockPosArgument.blockPos())
                                .then(Commands.argument("hasta", BlockPosArgument.blockPos())
                                        .executes(ctx -> contarMetal(ctx))))));
        // H3-F20: inspección y ajuste de oxidación (diagnóstico/pruebas en vivo)
        root.then(Commands.literal("oxidacion")
                .requires(src -> src.hasPermission(0))
                .then(Commands.literal("estado")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> estadoOxidacion(ctx))))
                .then(Commands.literal("set")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("pct", DoubleArgumentType.doubleArg(0, 100))
                                        .executes(ctx -> fijarOxidacion(ctx))))));
    }

    private static int estadoOxidacion(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerLevel sl = ctx.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
            var mundo = com.angel.erosionflow.oxidacion.OxidacionMundo.get(sl);
            var d = mundo.datoCopia(pos);
            double ox = d == null ? 0.0 : d.oxidacion;
            int perdida = d == null ? 0 : d.perdidaMb;
            int base = d == null ? 0 : d.perdidaBaseMb;
            double temp = TemperaturaMundo.getTemperatura(sl, pos, sl.getGameTime());
            BlockState st = sl.getBlockState(pos);
            String mat = com.angel.erosionflow.materiales.Materiales.asociacionDe(
                    TemperaturaMundo.idBloque(st)).map(a -> a.materialId()).orElse("");
            envia(ctx.getSource(), String.format(java.util.Locale.ROOT,
                    "Oxidación en %d %d %d: %.2f %% · pérdida %d mB (base %d, cascarilla %d) · temp %.1f °C · material %s",
                    pos.getX(), pos.getY(), pos.getZ(), ox, perdida, base,
                    Math.max(0, perdida - base), temp, mat));
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Posición inválida"));
            return 0;
        }
    }

    private static int fijarOxidacion(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerLevel sl = ctx.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
            double pct = DoubleArgumentType.getDouble(ctx, "pct");
            BlockState st = sl.getBlockState(pos);
            double masa = TemperaturaMundo.masaDe(st);
            if (st.getBlock() instanceof com.angel.erosionflow.blocks.MetalParcialBlock pm) {
                masa = MetalPepitas.mb(st.getValue(com.angel.erosionflow.blocks.MetalParcialBlock.PEPITAS));
            }
            double frac = com.angel.erosionflow.oxidacion.OxidacionTermica.perdidaMaxima();
            var mundo = com.angel.erosionflow.oxidacion.OxidacionMundo.get(sl);
            var antes = mundo.datoCopia(pos);
            int base = antes == null ? 0 : antes.perdidaBaseMb;
            var d = mundo.actualizar(pos, pct, masa, frac);
            envia(ctx.getSource(), String.format(java.util.Locale.ROOT,
                    "Oxidación fijada en %d %d %d: %.2f %% · pérdida %d mB",
                    pos.getX(), pos.getY(), pos.getZ(), d == null ? 0.0 : d.oxidacion,
                    d == null ? 0 : d.perdidaMb));
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Posición inválida"));
            return 0;
        }
    }

    private static int contarMetal(CommandContext<CommandSourceStack> ctx) {
        try {
            BlockPos a = BlockPosArgument.getLoadedBlockPos(ctx, "desde");
            BlockPos b = BlockPosArgument.getLoadedBlockPos(ctx, "hasta");
            int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
            int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
            int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
            long volumen = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
            if (volumen > 20000) {
                ctx.getSource().sendFailure(Component.literal("Volumen demasiado grande (máx 20000)"));
                return 0;
            }
            ServerLevel sl = ctx.getSource().getLevel();
            int pepitas = 0, celdas = 0, parciales = 0, bloques = 0;
            java.util.Map<String, Integer> porMaterial = new java.util.TreeMap<>();
            for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
                BlockState st = sl.getBlockState(p);
                if (st.getBlock() instanceof com.angel.erosionflow.blocks.MoltenMetalBlock mm) {
                    int k = FundidosActivos.pepitas(sl, p);
                    if (k > 0) {
                        pepitas += k; celdas++;
                        porMaterial.merge(mm.materialId(), k, Integer::sum);
                    }
                } else if (st.getBlock() instanceof com.angel.erosionflow.blocks.MetalParcialBlock pm) {
                    int k = st.getValue(com.angel.erosionflow.blocks.MetalParcialBlock.PEPITAS);
                    pepitas += k; parciales++;
                    porMaterial.merge(pm.materialId(), k, Integer::sum);
                } else {
                    String id = TemperaturaMundo.idBloque(st);
                    var asoc = com.angel.erosionflow.materiales.Materiales.asociacionDe(id).orElse(null);
                    if (asoc != null && asoc.forma() == com.angel.erosionflow.materiales.FormaMaterial.BLOQUE
                            && FormasMetal.esMetal(asoc.materialId())
                            && id.equals(FormasMetal.idBloque(asoc.materialId()))) {
                        pepitas += MetalPepitas.PEPITAS_BLOQUE; bloques++;
                        porMaterial.merge(asoc.materialId(), MetalPepitas.PEPITAS_BLOQUE, Integer::sum);
                    }
                }
            }
            final int fp = pepitas, fc = celdas, fpar = parciales, fbl = bloques;
            final String detalle = porMaterial.isEmpty() ? "" : " · " + porMaterial;
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Metal en caja: " + fp + " pepitas (" + MetalPepitas.mb(fp) + " mB) · "
                            + fc + " celdas líquidas · " + fpar + " parciales · " + fbl + " bloques"
                            + detalle), false);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Caja inválida"));
            return 0;
        }
    }

    private static int ponerCelda(CommandContext<CommandSourceStack> ctx) {
        ServerLevel sl = ctx.getSource().getLevel();
        try {
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
            String mat = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "material");
            int p = IntegerArgumentType.getInteger(ctx, "pepitas");
            double temp = DoubleArgumentType.getDouble(ctx, "temp");
            var be = FundidosActivos.colocarCelda(sl, pos, mat, p, temp);
            if (be == null) {
                ctx.getSource().sendFailure(Component.literal("No se pudo crear la celda (material inválido)"));
                return 0;
            }
            ctx.getSource().sendSuccess(() -> Component.literal("Celda " + mat + " " + p
                    + " pepitas a " + ModeloTemperatura.formatearCelsius(temp) + " en "
                    + pos.getX() + "," + pos.getY() + "," + pos.getZ()), false);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Posición inválida"));
            return 0;
        }
    }

    private static int estadoMetal(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        envia(src, String.format(java.util.Locale.ROOT,
                "Metal líquido: %d activas · %d despiertas · %d dormidas · procesadas último tick %d · lote %d/%d · %.3f ms · tope/chunk %d",
                FundidosActivos.activos(sl), FundidosActivos.despiertas(sl), FundidosActivos.dormidas(sl),
                FundidosActivos.procesadasUltimoTick(sl), FundidosActivos.maxPresupuestoUsado(),
                FundidosActivos.maxCeldasPorTick(), (double) FundidosActivos.msUltimoTick(),
                FundidosActivos.maxCeldasPorChunk()));
        return 1;
    }

    private static void lineas(CommandSourceStack src, java.util.List<String> ls) {
        for (String l : ls) envia(src, l);
    }

    /** Línea traducible de {@code /erosionflow lava} (H6-F0): el estado viaja como componente. */
    public static Component componenteLava(int y) {
        double t = TemperaturaLava.temperatura(y);
        String celsius = ModeloTemperatura.formatearCelsius(t);
        return Component.translatable("comando.erosionflow.lava", y, celsius, celsius,
                FormatoTemperatura.estadoAbsoluto(t));
    }

    /** Línea traducible de ítem en mano (H6-F0): estado como componente traducible. */
    public static Component componenteItem(Component nombre, double tempC, String objetoId) {
        var material = ModeloTemperatura.materialDeObjeto(objetoId, com.angel.erosionflow.materiales.Materiales.tablaActiva());
        boolean liquido = objetoId != null && objetoId.startsWith("erosionflow:molten_");
        return Component.translatable("comando.erosionflow.mano", nombre,
                ModeloTemperatura.formatearCelsius(tempC),
                FormatoTemperatura.estado(tempC, material, liquido));
    }

    /** Línea traducible de bloque (mismo formato que las anteriores). */
    public static Component componenteBloque(BlockPos pos, Component nombreBloque, double tempC, String objetoId) {
        var material = ModeloTemperatura.materialDeObjeto(objetoId, com.angel.erosionflow.materiales.Materiales.tablaActiva());
        boolean liquido = objetoId != null && objetoId.startsWith("erosionflow:molten_");
        return Component.translatable("comando.erosionflow.bloque", pos.getX(), pos.getY(), pos.getZ(),
                nombreBloque, ModeloTemperatura.formatearCelsius(tempC),
                FormatoTemperatura.estado(tempC, material, liquido));
    }

    private static int mostrarFuentes(CommandSourceStack src) {
        FuentesCalor.Limites l = FuentesCalor.Limites.POR_DEFECTO;
        envia(src, "Fuentes de calor (máximo °C, H3-F3):");
        envia(src, "  Fogata encendida: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxFogata())
                + " °C (apagada: no calienta)");
        envia(src, "  Carbón vegetal: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxCarbonVegetal(false))
                + " °C · con fuelle: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxCarbonVegetal(true)) + " °C");
        envia(src, "  Carbón mineral: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxCarbonMineral(false))
                + " °C · con fuelle: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxCarbonMineral(true)) + " °C");
        envia(src, "  Coque: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxCoque(false))
                + " °C · con aire forzado: " + ModeloTemperatura.formatearCelsius(FuentesCalor.maxCoque(true)) + " °C");
        envia(src, "  Lava: " + ModeloTemperatura.formatearCelsius(TemperaturaLava.temperatura(63))
                + " °C en superficie (y>=63) → " + ModeloTemperatura.formatearCelsius(TemperaturaLava.temperatura(-40))
                + " °C en y=-40 → " + ModeloTemperatura.formatearCelsius(TemperaturaLava.temperatura(-64))
                + " °C en bedrock (y<=-64)");
        return 1;
    }

    private static int mostrarAislamiento(CommandSourceStack src) {
        Aislamiento.Parametros p = Aislamiento.activos();
        envia(src, "Aislamiento refractario (pérdida relativa; menor = retiene más):");
        envia(src, "  Sin aislamiento: pérdida " + pct(Aislamiento.perdidaBase(Aislamiento.Nivel.NINGUNO, p)));
        for (Aislamiento.Nivel n : new Aislamiento.Nivel[]{Aislamiento.Nivel.NIVEL_1, Aislamiento.Nivel.NIVEL_2, Aislamiento.Nivel.NIVEL_3}) {
            envia(src, "  " + n.name().replace("NIVEL_", "Nivel ") + " (" + n.bloqueId().replace("erosionflow:", "")
                    + "): uso hasta " + ModeloTemperatura.formatearCelsius(Aislamiento.temperaturaMaximaUso(n, p))
                    + " °C · pérdida " + pct(Aislamiento.perdidaBase(n, p))
                    + " (retiene " + pct(Aislamiento.retencion(n, p)) + " del calor que perdería sin aislamiento)");
        }
        envia(src, "  El aislamiento no sube el máximo de la fuente; por encima del uso avisa y pierde eficacia.");
        return 1;
    }

    private static String pct(double v) {
        return Math.round(v * 100.0) + "%";
    }

    private static int mostrarLavaActual(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            return mostrarLava(src, player.blockPosition().getY());
        } catch (CommandSyntaxException e) {
            return mostrarLava(src, 63);
        }
    }

    private static int mostrarLava(CommandSourceStack src, int y) {
        enviaComponente(src, componenteLava(y));
        return 1;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> construir(String nombre) {
        return Commands.literal(nombre)
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> consultarAmbos(ctx.getSource()))
                .then(Commands.literal("mano").executes(ctx -> consultarMano(ctx.getSource())))
                .then(Commands.literal("bloque").executes(ctx -> consultarBloque(ctx.getSource())))
                .then(Commands.literal("set")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                .executes(ctx -> fijarSimple(ctx,
                                        DoubleArgumentType.getDouble(ctx, "grados"))))
                        .then(Commands.literal("item")
                                .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                        .executes(ctx -> fijarItem(ctx,
                                                DoubleArgumentType.getDouble(ctx, "grados")))))
                        .then(Commands.literal("bloque")
                                .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                        .executes(ctx -> fijarBloqueMirado(ctx,
                                                DoubleArgumentType.getDouble(ctx, "grados"))))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                                .executes(ComandosTermicos::fijarBloquePos)))));
    }

    private static long ahora(CommandSourceStack src) {
        return src.getLevel().getGameTime();
    }

    private static double velocidad() {
        return EFConfig.velocidadTermica();
    }

    private static Component lineaItem(ItemStack stack, long ahora) {
        double t = Termica.leerTemperaturaItem(stack, ahora, velocidad());
        String id = Termica.idItem(stack);
        return componenteItem(stack.getHoverName(), t, id);
    }

    private static Component lineaBloque(ServerLevel sl, BlockPos pos, long ahora) {
        double t = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        String id = TemperaturaMundo.idBloque(sl.getBlockState(pos));
        return componenteBloque(pos, sl.getBlockState(pos).getBlock().getName(), t, id);
    }

    private static BlockPos bloqueMirado(ServerPlayer player) {
        BlockHitResult hit = (BlockHitResult) player.pick(6.0, 0.0F, false);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) return null;
        return hit.getBlockPos();
    }

    private static int consultarAmbos(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            ServerLevel sl = player.serverLevel();
            long ahora = ahora(src);
            enviaComponente(src, lineaItem(player.getMainHandItem(), ahora));
            BlockPos pos = bloqueMirado(player);
            if (pos != null) enviaComponente(src, lineaBloque(sl, pos, ahora));
            return 1;
        } catch (CommandSyntaxException e) {
            envia(src, "Este subcomando requiere un jugador; usa /erosionflow temperatura set bloque <x> <y> <z> <C>");
            return 0;
        }
    }

    private static int consultarMano(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            enviaComponente(src, lineaItem(player.getMainHandItem(), ahora(src)));
            return 1;
        } catch (CommandSyntaxException e) {
            envia(src, "Requiere un jugador");
            return 0;
        }
    }

    private static int consultarBloque(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            BlockPos pos = bloqueMirado(player);
            if (pos == null) {
                envia(src, "No estás mirando ningún bloque");
                return 0;
            }
            enviaComponente(src, lineaBloque(player.serverLevel(), pos, ahora(src)));
            return 1;
        } catch (CommandSyntaxException e) {
            envia(src, "Requiere un jugador");
            return 0;
        }
    }

    private static void fijarItemConTratamiento(ItemStack stack, double grados, long ahora) {
        double vel = velocidad();
        double anterior = Termica.leerTemperaturaItem(stack, ahora, vel);
        String matId = com.angel.erosionflow.materiales.Materiales
                .asociacionDe(Termica.idItem(stack)).map(a -> a.materialId()).orElse("");
        var tr = TratamientoAcero.leer(stack);
        Termica.escribirTemperaturaItem(stack, grados, ahora);
        var nuevo = TratamientoAcero.recalentar(matId, anterior, grados, tr);
        if (nuevo != tr) TratamientoAcero.escribir(stack, nuevo);
    }

    private static int fijarItem(CommandContext<CommandSourceStack> ctx, double grados) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            ItemStack stack = player.getMainHandItem();
            if (stack.isEmpty()) {
                envia(ctx.getSource(), "No tienes ningún ítem en la mano principal");
                return 0;
            }
            fijarItemConTratamiento(stack, grados, ahora(ctx.getSource()));
            envia(ctx.getSource(), "Temperatura fijada: " + ModeloTemperatura.formatearCelsius(
                    Math.max(ModeloTemperatura.AMBIENTE_C, grados)) + " °C en "
                    + stack.getHoverName().getString());
            return 1;
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), "Requiere un jugador");
            return 0;
        }
    }

    private static int fijarBloqueMirado(CommandContext<CommandSourceStack> ctx, double grados) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            BlockPos pos = bloqueMirado(player);
            if (pos == null) {
                envia(ctx.getSource(), "No estás mirando ningún bloque");
                return 0;
            }
            ServerLevel sl = player.serverLevel();
            double t = TemperaturaMundo.setTemperatura(sl, pos, grados, ahora(ctx.getSource()));
            envia(ctx.getSource(), "Temperatura fijada en bloque " + pos.getX() + " " + pos.getY()
                    + " " + pos.getZ() + ": " + ModeloTemperatura.formatearCelsius(t) + " °C");
            return 1;
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), "Requiere un jugador");
            return 0;
        }
    }

    private static int fijarBloquePos(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerLevel sl = ctx.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
            double grados = DoubleArgumentType.getDouble(ctx, "grados");
            double t = TemperaturaMundo.setTemperatura(sl, pos, grados, ahora(ctx.getSource()));
            envia(ctx.getSource(), "Temperatura fijada en bloque " + pos.getX() + " " + pos.getY()
                    + " " + pos.getZ() + ": " + ModeloTemperatura.formatearCelsius(t) + " °C");
            return 1;
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), e.getMessage());
            return 0;
        }
    }

    private static int fijarSimple(CommandContext<CommandSourceStack> ctx, double grados) {
        int hecho = 0;
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            if (!player.getMainHandItem().isEmpty()) {
                fijarItemConTratamiento(player.getMainHandItem(), grados, ahora(ctx.getSource()));
                hecho++;
            }
            BlockPos pos = bloqueMirado(player);
            if (pos != null) {
                TemperaturaMundo.setTemperatura(player.serverLevel(), pos, grados, ahora(ctx.getSource()));
                hecho++;
            }
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), "Requiere un jugador");
            return 0;
        }
        envia(ctx.getSource(), "Temperatura fijada a " + ModeloTemperatura.formatearCelsius(
                Math.max(ModeloTemperatura.AMBIENTE_C, grados)) + " °C (" + hecho + " objetivo/s)");
        return hecho > 0 ? 1 : 0;
    }

    private static int mostrarRendimiento(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        long activos = MapaCalor.get(sl).tamano();
        long inactivos = MapaCalor.get(sl).tamanoInactivas();
        double mspt = MetricasServidor.msptPromedio();
        long max = MetricasServidor.msptMaxReciente();
        double tps = MetricasServidor.tpsActual();
        envia(src, "Rendimiento ErosionFlow:");
        envia(src, String.format(java.util.Locale.ROOT,
                "  TPS: %.2f · MSPT: %.2f ms (máx reciente %d ms)", tps, mspt, max));
        envia(src, "  Bloques activos (mapa disperso): " + activos
                + " · inactivos en chunks descargados: " + inactivos);
        envia(src, "  Metal fundido activo: " + FundidosActivos.activos(sl)
                + " (despiertas " + FundidosActivos.despiertas(sl)
                + ", dormidas " + FundidosActivos.dormidas(sl)
                + ", último tick " + FundidosActivos.msUltimoTick() + " ms, lote "
                + FundidosActivos.maxPresupuestoUsado() + "/" + FundidosActivos.maxCeldasPorTick()
                + ", tope/chunk " + FundidosActivos.maxCeldasPorChunk() + ")"
                + " · Motor térmico: " + String.format(java.util.Locale.ROOT, "%.3f ms/paso prom (último %d ms, %d pasos)",
                        MotorCalor.msPromedio(), MotorCalor.msUltimoPaso(), MotorCalor.pasosEjecutados()));
        // H6-F4: métricas del motor de contaminación.
        long contaminados = 0;
        long emisores = 0;
        for (ServerLevel lvl : sl.getServer().getAllLevels()) {
            var atm = com.angel.erosionflow.atmos.AtmosphereStorage.existing(lvl);
            if (atm != null) contaminados += atm.totalChunks();
            emisores += com.angel.erosionflow.atmos.RegistroEmisores.totalActivos(lvl);
        }
        envia(src, "  Contaminación: chunks contaminados=" + contaminados
                + " · emisores activos=" + emisores);
        envia(src, String.format(java.util.Locale.ROOT,
                "  Motor de contaminación: %.4f ms/paso prom (último %.3f ms, %d pasos; chunks procesados %d, omitidos %d)",
                com.angel.erosionflow.atmos.AtmosphereTicker.msPromedio(),
                com.angel.erosionflow.atmos.AtmosphereTicker.msUltimoPaso(),
                com.angel.erosionflow.atmos.AtmosphereTicker.pasosEjecutados(),
                com.angel.erosionflow.atmos.AtmosphereTicker.chunksProcesados(),
                com.angel.erosionflow.atmos.AtmosphereTicker.chunksOmitidos()));
        envia(src, "  Ítems calientes en cofres: no se tickean (0 por tick; se calculan al consultarlos)");
        int[] h18 = BancoCarga.resumenH18(sl);
        enviaComponente(src, Component.translatable("comando.erosionflow.rendimiento_h18",
                h18[0], h18[1], h18[2], h18[3], h18[4]));
        enviaComponente(src, Component.translatable("comando.erosionflow.rendimiento_canales",
                com.angel.erosionflow.canales.CanalColadaRed.totalActivos()));
        enviaComponente(src, Component.translatable("comando.erosionflow.rendimiento_bessemer",
                com.angel.erosionflow.bessemer.ControladorBessemer.totalActivos()));
        if (MetricasServidor.midiendo()) envia(src, "  Medición en curso...");
        return 1;
    }

    private static int cargarRendimiento(CommandSourceStack src, int bloques, int pilas) {
        ServerLevel sl = src.getLevel();
        BlockPos centro;
        try {
            centro = src.getPlayerOrException().blockPosition();
        } catch (CommandSyntaxException e) {
            centro = BlockPos.ZERO;
        }
        int puestas = BancoCarga.cargar(sl, centro, bloques, pilas);
        envia(src, "Carga de prueba creada: " + bloques + " bloques calientes + " + pilas
                + " pilas calientes en barriles (" + puestas + " elementos); bloque activo=" 
                + MapaCalor.get(sl).tamano());
        return 1;
    }

    private static int cargarRendimientoH18(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        BlockPos centro;
        try {
            centro = src.getPlayerOrException().blockPosition();
        } catch (CommandSyntaxException e) {
            centro = BlockPos.ZERO;
        }
        int puestas = BancoCarga.cargarH18(sl, centro);
        int[] r = BancoCarga.resumenH18(sl);
        enviaComponente(src, Component.translatable("comando.erosionflow.rendimiento_cargar_h18",
                r[0], r[1], r[2], r[3], r[4], puestas, MapaCalor.get(sl).tamano()));
        return 1;
    }

    private static int limpiarRendimiento(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        BancoCarga.limpiar(sl);
        envia(src, "Carga de prueba eliminada; bloques activos=" + MapaCalor.get(sl).tamano());
        return 1;
    }

    private static int medirRendimiento(CommandSourceStack src, int segundos) {
        MetricasServidor.iniciarMedicion(src.getServer(), segundos);
        envia(src, "Midiendo rendimiento durante " + segundos + " s (resultado en chat y log)...");
        return 1;
    }

    private static void envia(CommandSourceStack src, String texto) {
        src.sendSuccess(() -> Component.literal(texto), false);
    }

    private static void enviaComponente(CommandSourceStack src, Component componente) {
        src.sendSuccess(() -> componente, false);
    }
}
