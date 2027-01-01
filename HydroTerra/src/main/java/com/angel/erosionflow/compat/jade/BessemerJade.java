package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.bessemer.BessemerEstructura;
import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.bessemer.ControladorBessemer;
import com.angel.erosionflow.cobre.EstadoAcero;
import com.angel.erosionflow.edad.ErasJugador;
import com.angel.erosionflow.multiblock.BessemerControllerBlockEntity;
import com.angel.erosionflow.multiblock.SteamBlowerBlockEntity;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade del controlador Bessemer (H12-F2): validez, bloque/motivo, soplado, revestimiento. */
public class BessemerJade implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final BessemerJade INSTANCE = new BessemerJade();

    private BessemerJade() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "bessemer");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        if (!(be instanceof BessemerControllerBlockEntity c)) return;
        if (!c.validado() && accessor.getLevel() instanceof ServerLevel sl) {
            ControladorBessemer.validarYActualizar(sl, accessor.getPosition());
        }
        tag.putBoolean("Valida", c.valida());
        tag.putString("Motivo", c.motivo());
        tag.putBoolean("FalloSilice", c.falloSilice());
        tag.putInt("FalloX", c.falloX());
        tag.putInt("FalloY", c.falloY());
        tag.putInt("FalloZ", c.falloZ());
        tag.putString("FalloBloque", c.falloBloqueKey());
        tag.putString("Esperado", c.esperadoKey());
        tag.putInt("SiliceOk", c.siliceOk());
        tag.putInt("SiliceTotal", c.siliceTotal());
        tag.putBoolean("Soplando", c.soplando());
        tag.putInt("Ticks", c.ticksSoplado());
        tag.putInt("Llama", c.llama());
        tag.putDouble("CargaMb", c.cargaMb());
        tag.putDouble("AceroPendienteMb", c.aceroPendienteMb());
        tag.putDouble("TempC", c.temperaturaC());
        tag.putDouble("CarbonoPct", c.carbonoPct());
        tag.putString("EstadoAcero", c.estadoAcero());
        tag.putInt("Usados", c.usadosRevestimiento());
        tag.putInt("VidaMax", c.vidaMaxima());
        tag.putInt("Grietas", c.grietas());
        tag.putBoolean("Agotado", c.revestimientoAgotado());
        if (accessor.getLevel() instanceof ServerLevel sl) {
            SteamBlowerBlockEntity soplador = SteamBlowerBlockEntity.buscar(sl,
                    BessemerEstructura.posCajaAire(accessor.getPosition(), c.fachada()));
            tag.putBoolean("TieneSoplador", soplador != null);
            tag.putBoolean("TieneVapor", soplador != null && soplador.disponible(sl, 1));
            tag.putBoolean("ValvulaAbierta",
                    com.angel.erosionflow.blocks.BessemerValveBlock.estaAbierta(sl,
                            BessemerEstructura.posValvula(accessor.getPosition(), c.fachada())));
        }
        ServerPlayer sp = accessor.getPlayer() instanceof ServerPlayer p ? p : null;
        boolean permite = sp == null || BessemerLogica.eraPermite(ErasJugador.eraDe(sp), sp.isCreative());
        tag.putBoolean("PermiteEra", permite);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        if (!tag.contains("VidaMax")) return;
        boolean valida = tag.getBoolean("Valida");
        if (!valida) {
            String motivo = tag.getString("Motivo");
            String fallo = tag.getString("FalloBloque");
            String esperado = tag.getString("Esperado");
            int x = tag.getInt("FalloX"), y = tag.getInt("FalloY"), z = tag.getInt("FalloZ");
            if ("silice".equals(motivo)) {
                tooltip.add(Component.translatable("jade.erosionflow.bessemer_invalido_silice",
                        ControladorBessemer.nombreBloque(fallo), x, y, z,
                        ControladorBessemer.nombreBloque(esperado),
                        tag.getInt("SiliceOk"), tag.getInt("SiliceTotal")).withStyle(ChatFormatting.RED));
            } else {
                tooltip.add(Component.translatable("jade.erosionflow.bessemer_invalido_patron",
                        ControladorBessemer.nombreBloque(fallo), x, y, z,
                        ControladorBessemer.nombreBloque(esperado)).withStyle(ChatFormatting.RED));
            }
            return;
        }
        tooltip.add(Component.translatable("jade.erosionflow.bessemer_valido",
                tag.getInt("SiliceOk"), tag.getInt("SiliceTotal")).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("jade.erosionflow.bessemer_temperatura",
                ModeloTemperatura.formatearCelsius(tag.getDouble("TempC")),
                String.format(java.util.Locale.ROOT, "%.2f", tag.getDouble("CarbonoPct")))
                .withStyle(ChatFormatting.GOLD));
        double carga = tag.getDouble("CargaMb");
        double acero = tag.getDouble("AceroPendienteMb");
        if (tag.getBoolean("Soplando")) {
            tooltip.add(Component.translatable("jade.erosionflow.bessemer_soplando",
                    tag.getInt("Ticks"), BessemerLogica.DURACION_OPTIMA_TICKS,
                    tag.getInt("Llama")).withStyle(ChatFormatting.AQUA));
        } else if (acero > 1e-6) {
            tooltip.add(Component.translatable("jade.erosionflow.bessemer_listo",
                    Math.round(acero),
                    Component.translatable(EstadoAcero.claveTraduccion(tag.getString("EstadoAcero"))),
                    tag.getBoolean("ValvulaAbierta") ? Component.translatable("jade.erosionflow.bessemer_valvula_abierta")
                            : Component.translatable("jade.erosionflow.bessemer_valvula_cerrada"))
                    .withStyle(ChatFormatting.YELLOW));
        } else if (carga > 1e-6) {
            tooltip.add(Component.translatable("jade.erosionflow.bessemer_esperando",
                    Math.round(carga)).withStyle(ChatFormatting.GRAY));
            if (!tag.getBoolean("TieneSoplador")) {
                tooltip.add(Component.translatable("jade.erosionflow.bessemer_sin_soplador").withStyle(ChatFormatting.RED));
            } else if (!tag.getBoolean("TieneVapor")) {
                tooltip.add(Component.translatable("jade.erosionflow.bessemer_sin_vapor").withStyle(ChatFormatting.RED));
            }
        } else {
            tooltip.add(Component.translatable("jade.erosionflow.bessemer_vacio").withStyle(ChatFormatting.GRAY));
        }
        int usados = tag.getInt("Usados"), vida = tag.getInt("VidaMax");
        net.minecraft.network.chat.MutableComponent rev = Component.translatable("jade.erosionflow.bessemer_revestimiento",
                Math.max(0, vida - usados), vida, tag.getInt("Grietas"));
        ChatFormatting colorRev = tag.getBoolean("Agotado") ? ChatFormatting.RED : ChatFormatting.GRAY;
        tooltip.add(rev.withStyle(colorRev));
        if (tag.getBoolean("Agotado")) {
            tooltip.add(Component.translatable("jade.erosionflow.bessemer_revestimiento_agotado")
                    .withStyle(ChatFormatting.RED));
        }
        if (!tag.getBoolean("PermiteEra")) {
            tooltip.add(Component.translatable("jade.erosionflow.bessemer_era")
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }
}
