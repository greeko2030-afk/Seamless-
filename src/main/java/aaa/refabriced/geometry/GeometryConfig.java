package aaa.refabriced.geometry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/aaa_seamless_geometry.json */
public class GeometryConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static GeometryConfig INSTANCE = new GeometryConfig();

    /** Writes diagnostic lines to logs/latest.log (search for "AAA Seamless"). */
    public boolean debug = true;

    /** How strongly corners are pulled to the smooth surface. 0 = vanilla cubes. ~1.2 = natural rocks/hills. */
    public float strength = 1.0f;
    /** Deterministic per-corner jitter (blocks) so terrain looks irregular like real ground. */
    /** Largest vertical corner move in blocks (0.5 lets a 1-block step meet in the middle = clean ramp). */
    public float maxShift = 0.5f;
    /** Side faces that become slopes get the top texture (grass on hills instead of striped dirt). */
    public boolean slopeTexture = true;
    /** A face counts as a slope when its normal points up at least this much (0.5 = 60 degrees from vertical). */
    public float slopeTextureMinNormalY = 0.5f;
    /** Finer lumps on top of the hills (blocks) and their size. */
    public float detailAmplitude = 0.10f;
    public float detailScale = 2.5f;
    public float roughness = 0.08f;
    /** Large smooth rolling-hill undulation of the surface, in blocks (0 = off). */
    public float hillAmplitude = 0.25f;
    /** Size of one hill feature in blocks. */
    public float hillScale = 7.0f;
    /** Block tags (e.g. "minecraft:dirt") that get smoothed. */
    public List<String> tags = new ArrayList<>(List.of(
            "minecraft:base_stone_overworld", "minecraft:dirt", "minecraft:sand",
            "minecraft:terracotta", "minecraft:nylium", "c:ores"));
    /** Individual blocks that get smoothed. Add Conquest Reforged natural blocks here. */
    public List<String> blocks = new ArrayList<>(List.of(
            "minecraft:gravel", "minecraft:clay", "minecraft:snow_block", "minecraft:red_sand",
            "minecraft:sandstone", "minecraft:red_sandstone", "minecraft:netherrack", "minecraft:end_stone",
            "minecraft:deepslate", "minecraft:tuff", "minecraft:calcite", "minecraft:dripstone_block"));

    public static void load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("aaa_seamless_geometry.json");
        try {
            if (Files.exists(p)) {
                GeometryConfig c = GSON.fromJson(Files.readString(p), GeometryConfig.class);
                if (c != null) INSTANCE = c;
            } else {
                Files.writeString(p, GSON.toJson(INSTANCE));
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[AAA Seamless Geometry] config error, using defaults: " + e);
        }
    }
}
