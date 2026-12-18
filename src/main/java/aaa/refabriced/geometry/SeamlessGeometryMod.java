package aaa.refabriced.geometry;

import aaa.refabriced.geometry.worldgen.RiverBoulderFeature;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;

/** Common (server) side: river boulders in new chunks. */
public class SeamlessGeometryMod implements ModInitializer {
    public static final String ID = "aaa_seamless_geometry";

    @Override
    public void onInitialize() {
        Registry.register(Registries.FEATURE, Identifier.of(ID, "river_boulder"), new RiverBoulderFeature());

        // boulders in and beside rivers (many) and sparsely in forests and jungles
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_RIVER), GenerationStep.Feature.LOCAL_MODIFICATIONS,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(ID, "river_boulder")));
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_FOREST).or(BiomeSelectors.tag(BiomeTags.IS_JUNGLE)),
                GenerationStep.Feature.LOCAL_MODIFICATIONS,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(ID, "bank_boulder")));
    }
}
