package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.config.EFConfig;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraftforge.common.world.BiomeGenerationSettingsBuilder;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Modificador de bioma (H1-F6): quita de los features del bioma las menas
 * dispersas vanilla (cobre, hierro, oro, carbón, etc.) y cualquier feature de
 * menas equivalente de ErosionFlow. Se puede desactivar con
 * {@code eliminarMenasVanilla=false} en la config del servidor.
 */
public final class ModificadorMenasVanilla implements BiomeModifier {
    public static final String ID = "remove_vanilla_ores";

    public static final Codec<ModificadorMenasVanilla> CODEC =
            Codec.unit(ModificadorMenasVanilla::new);

    public static final DeferredRegister<Codec<? extends BiomeModifier>> SERIALIZADORES =
            DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, ErosionFlow.MODID);
    public static final RegistryObject<Codec<? extends BiomeModifier>> SERIALIZADOR =
            SERIALIZADORES.register(ID, () -> CODEC);

    public ModificadorMenasVanilla() {}

    public static boolean esMenaDispersa(ResourceLocation id) {
        if (id == null) return false;
        String ns = id.getNamespace();
        String path = id.getPath();
        if (ns.equals("minecraft")) {
            return path.startsWith("ore_") || path.startsWith("ancient_debris");
        }
        if (ns.equals(ErosionFlow.MODID)) {
            return path.contains("ore") || path.contains("mena") || path.contains("veta");
        }
        return false;
    }

    /**
     * Bloques de mena vanilla que pueden aparecer en un chunk nuevo, incluidos
     * los de las vetas por ruido de 1.18 (OreVeinifier): cualquier
     * {@code minecraft:*_ore}, escombros antiguos y bloques de mena cruda de
     * esas vetas. Se usa para barrer el chunk nuevo cuando
     * {@code eliminarMenasVanilla=true}.
     */
    public static boolean esBloqueMenaVanilla(String bloqueId) {
        if (bloqueId == null || !bloqueId.startsWith("minecraft:")) return false;
        String path = bloqueId.substring("minecraft:".length());
        if (path.endsWith("_ore")) return true;
        if (path.equals("ancient_debris")) return true;
        return path.equals("raw_iron_block") || path.equals("raw_copper_block")
                || path.equals("raw_gold_block");
    }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.REMOVE || !EFConfig.eliminarMenasVanilla()) return;
        BiomeGenerationSettingsBuilder gen = builder.getGenerationSettings();
        for (GenerationStep.Decoration step : GenerationStep.Decoration.values()) {
            gen.getFeatures(step).removeIf(ModificadorMenasVanilla::esFeatureMena);
        }
    }

    private static boolean esFeatureMena(Holder<PlacedFeature> holder) {
        return holder.unwrapKey().map((ResourceKey<PlacedFeature> k) -> esMenaDispersa(k.location()))
                .orElse(false);
    }

    @Override
    public Codec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
