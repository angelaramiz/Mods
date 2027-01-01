package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.Efectos;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lluvia ácida VERDE. La textura azul vainilla está fija en el
 * LevelRenderer (sin hook Forge; reteñirla exigiría un mixin y el
 * proyecto no los usa), así que se atenúa a casi invisible
 * (rainLevel 0.03: alfa ~1%, el sonido sigue sonando) y se pinta
 * encima una lluvia verde con la misma matemática vainilla
 * (evento AFTER_WEATHER). Solo donde llueve ácido (cielo visto +
 * SO2 de erosión en el chunk); al salir, la azul vuelve sola.
 * La nieve no se toca (el gate exige precipitación RAIN).
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AcidRainClient {
    static final ResourceLocation ACID_RAIN =
            new ResourceLocation(ErosionFlow.MODID, "textures/environment/acid_rain.png");
    static final ResourceLocation BLUE_RAIN =
            new ResourceLocation(ErosionFlow.MODID, "textures/environment/rain_blue.png");
    static final ResourceLocation SNOW_FALL =
            new ResourceLocation(ErosionFlow.MODID, "textures/environment/snow_fall.png");
    /** Azul atenuado: streaks con alfa ~1% (invisibles), sonido intacto. */
    static final float MUTED_RAIN = 0.03F;
    static boolean acidHere = false;
    static boolean stageLogged = false;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            acidHere = false;
            return;
        }
        Efectos.Config cfg = EfectosCliente.config();
        boolean acid = level.isRainingAt(mc.player.blockPosition())
                && Efectos.hayLluviaAcida(
                        ClientAirCache.levels(new ChunkPos(mc.player.blockPosition())), true, cfg);
        acidHere = acid;
        if (acid) {
            level.setRainLevel(MUTED_RAIN);
        } else {
            // Incondicional (llueva o no): si la lluvia para, el 0.03 se
            // quedaba clavado (lluvia invisible + sonido fantasma).
            level.setRainLevel(level.isRaining() ? 1.0F : 0.0F);
        }
    }

    @SubscribeEvent
    public static void onAfterParticles(RenderLevelStageEvent event) {
        // AFTER_PARTICLES y no AFTER_WEATHER: en este Forge el stage de
        // clima no se dispara (verificado en log: sin errores y sin lluvia).
        // El velo azul atenuado (~1%) cae encima del verde: inapreciable.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || !acidHere) return;
        var mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        if (!stageLogged) {
            stageLogged = true;
            com.angel.erosionflow.ErosionFlow.LOGGER.warn("[erosionflow] lluvia verde dibujando");
        }
        renderAcidRain(level, event.getPartialTick());
    }

    /** Réplica de la lluvia vainilla por columna: verde donde el chunk
     * respira ácido, azul propia donde no (la azul vainilla va atenuada
     * al 3% y esta la repinta) y nieve propia en biomas fríos (si no,
     * con el atenuado las montañas vecinas pierden la nevada).
     * Así el panorama es consistente: cada columna llueve lo suyo. */
    static void renderAcidRain(ClientLevel level, float partialTick) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        double cx = camera.getPosition().x;
        double cy = camera.getPosition().y;
        double cz = camera.getPosition().z;
        int i = Mth.floor(cx);
        int j = Mth.floor(cy);
        int k = Mth.floor(cz);
        int l = Minecraft.useFancyGraphics() ? 10 : 5;
        long time = level.getGameTime();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        java.util.Map<ChunkPos, Boolean> acidByChunk = new java.util.HashMap<>();
        Efectos.Config cfg = EfectosCliente.config();
        int batch = 0;
        for (int j1 = k - l; j1 <= k + l; ++j1) {
            for (int k1 = i - l; k1 <= i + l; ++k1) {
                m.set(k1, cy, j1);
                Biome biome = level.getBiome(m).value();
                if (!biome.hasPrecipitation()) continue;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, k1, j1);
                int y0 = Math.max(j - l, top);
                int y1 = j + l;
                if (y0 >= y1) continue;
                RandomSource rand = RandomSource.create(
                        (long) (k1 * k1 * 3121 + k1 * 45238971 ^ j1 * j1 * 418711 + j1 * 13761));
                m.set(k1, y0, j1);
                Biome.Precipitation precip = biome.getPrecipitationAt(m);
                if (precip != Biome.Precipitation.RAIN && precip != Biome.Precipitation.SNOW) continue;
                boolean snowy = precip == Biome.Precipitation.SNOW;
                int want;
                if (snowy) {
                    want = 3;
                } else {
                    ChunkPos cp = new ChunkPos(k1 >> 4, j1 >> 4);
                    Boolean acid = acidByChunk.get(cp);
                    if (acid == null) {
                        acid = Efectos.hayLluviaAcida(ClientAirCache.levels(cp), true, cfg);
                        acidByChunk.put(cp, acid);
                    }
                    want = acid ? 1 : 2;
                }
                if (want != batch) {
                    if (batch != 0) tesselator.end();
                    RenderSystem.disableCull();
                    RenderSystem.enableBlend();
                    RenderSystem.enableDepthTest();
                    RenderSystem.depthMask(Minecraft.useShaderTransparency());
                    RenderSystem.setShader(GameRenderer::getParticleShader);
                    RenderSystem.setShaderTexture(0,
                            want == 1 ? ACID_RAIN : want == 2 ? BLUE_RAIN : SNOW_FALL);
                    buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                    batch = want;
                }
                if (snowy) {
                    drawSnowFlake(buf, level, rand, k1, j1, y0, y1, cx, cy, cz, l,
                            time, partialTick);
                    continue;
                }
                int i3 = (int) (time + k1 * k1 * 3121 + k1 * 45238971 + j1 * j1 * 418711 + j1 * 13761) & 31;
                float f2 = -((float) i3 + partialTick) / 32.0F * (3.0F + rand.nextFloat());
                double d2 = (double) k1 + 0.5D - cx;
                double d4 = (double) j1 + 0.5D - cz;
                float dist = (float) Math.sqrt(d2 * d2 + d4 * d4) / (float) l;
                float alpha = (1.0F - dist * dist) * 0.5F + 0.5F;
                m.set(k1, Math.max(top, j), j1);
                // La misma luz que la lluvia vainilla (si va a cero, el
                // shader multiplica x negro: así salían las vetas negras).
                int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, m);
                double ox = 0.12D;
                double oz = 0.12D;
                buf.vertex(k1 - cx - ox + 0.5D, y1 - cy, j1 - cz - oz + 0.5D)
                        .uv(0.0F, y0 * 0.25F + f2).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
                buf.vertex(k1 - cx + ox + 0.5D, y1 - cy, j1 - cz + oz + 0.5D)
                        .uv(1.0F, y0 * 0.25F + f2).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
                buf.vertex(k1 - cx + ox + 0.5D, y0 - cy, j1 - cz + oz + 0.5D)
                        .uv(1.0F, y1 * 0.25F + f2).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
                buf.vertex(k1 - cx - ox + 0.5D, y0 - cy, j1 - cz - oz + 0.5D)
                        .uv(0.0F, y1 * 0.25F + f2).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
            }
        }
        if (batch != 0) tesselator.end();
    }

    /** Copo estilo vainilla (deriva lenta f6/f7, alfa f9, luz realzada). */
    static void drawSnowFlake(com.mojang.blaze3d.vertex.BufferBuilder buf,
            ClientLevel level, RandomSource rand, int k1, int j1, int y0, int y1,
            double cx, double cy, double cz, int l, long time, float partialTick) {
        float ft = (float) time + partialTick;
        float f5 = -(((int) ft & 511) + partialTick) / 512.0F;
        float f6 = (float) (rand.nextDouble() + (double) ft * 0.01D * (double) rand.nextGaussian());
        float f7 = (float) (rand.nextDouble() + (double) (ft * rand.nextGaussian()) * 0.001D);
        double d3 = (double) k1 + 0.5D - cx;
        double d5 = (double) j1 + 0.5D - cz;
        float f8 = (float) Math.sqrt(d3 * d3 + d5 * d5) / (float) l;
        float alpha = (1.0F - f8 * f8) * 0.3F + 0.5F;
        BlockPos.MutableBlockPos m =
                new BlockPos.MutableBlockPos(k1, Math.max(y0, Mth.floor(cy)), j1);
        int k3 = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, m);
        int light = ((k3 >> 16 & 0xFFFF) * 3 + 240) / 4 << 16
                | ((k3 & 0xFFFF) * 3 + 240) / 4;
        double ox = 0.12D;
        double oz = 0.12D;
        buf.vertex(k1 - cx - ox + 0.5D, y1 - cy, j1 - cz - oz + 0.5D)
                .uv(0.0F + f6, y0 * 0.25F + f5 + f7).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
        buf.vertex(k1 - cx + ox + 0.5D, y1 - cy, j1 - cz + oz + 0.5D)
                .uv(1.0F + f6, y0 * 0.25F + f5 + f7).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
        buf.vertex(k1 - cx + ox + 0.5D, y0 - cy, j1 - cz + oz + 0.5D)
                .uv(1.0F + f6, y1 * 0.25F + f5 + f7).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
        buf.vertex(k1 - cx - ox + 0.5D, y0 - cy, j1 - cz - oz + 0.5D)
                .uv(0.0F + f6, y1 * 0.25F + f5 + f7).color(1.0F, 1.0F, 1.0F, alpha).uv2(light).endVertex();
    }
}
