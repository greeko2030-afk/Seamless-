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
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("AAA Seamless Geometry");
    private static boolean done;

    @Override
    public void onInitialize() {
        init();
    }

    /**
     * Registers the worldgen feature. Safe to call more than once and from the client entrypoint as well, so the
     * feature exists even if the main entrypoint is missing from fabric.mod.json (the datapack JSON needs it at world load).
     */
    public static synchronized void init() {
        if (done) return;
        done = true;

        Identifier id = Identifier.of(ID, "river_boulder");
        if (!Registries.FEATURE.containsId(id)) {
            Registry.register(Registries.FEATURE, id, new RiverBoulderFeature());
        }

        // boulders in and beside rivers (many) and sparsely in forests and jungles
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_RIVER), GenerationStep.Feature.LOCAL_MODIFICATIONS,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(ID, "river_boulder")));
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_FOREST).or(BiomeSelectors.tag(BiomeTags.IS_JUNGLE)),
                GenerationStep.Feature.LOCAL_MODIFICATIONS,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(ID, "bank_boulder")));
        LOG.info("river boulder feature registered ({})", id);
    }
}
