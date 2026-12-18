package aaa.refabriced.geometry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/aaa_seamless_geometry.json (old versions of this file are upgraded automatically, your block lists are kept). */
public class GeometryConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int CURRENT_VERSION = 4;
    public static GeometryConfig INSTANCE = new GeometryConfig();

    public int version = CURRENT_VERSION;

    /** Writes diagnostic lines to logs/latest.log (search for "AAA Seamless"). */
    public boolean debug = false;

    /** Multiplier for how far corners move to the smooth surface. 0 = vanilla cubes. */
    public float strength = 1.0f;
    /** Largest corner move towards the surface in blocks (0.5 lets a 1-block step meet in the middle = clean ramp). */
    public float maxShift = 0.5f;

    /** Fine random irregularity of every surface corner (blocks). */
    public float roughness = 0.04f;
    /** Slow rolling-hill undulation (blocks) and the size of one hill (blocks). 0 = off. */
    public float hillAmplitude = 0.15f;
    public float hillScale = 7.0f;
    /** Small lumps on top of the hills (blocks) and their size (blocks). 0 = off. */
    public float detailAmplitude = 0.06f;
    public float detailScale = 2.5f;

    /** Soft ground (riverbed, banks, dunes) is smoothed more: larger corner moves and gentler, broader undulation. */
    public float softMaxShift = 0.6f;
    public float softHillAmplitude = 0.30f;
    public float softHillScale = 5.0f;
    public List<String> softTags = new ArrayList<>(List.of("minecraft:sand"));
    public List<String> softBlocks = new ArrayList<>(List.of(
            "minecraft:gravel", "minecraft:clay", "minecraft:mud", "minecraft:moss_block", "minecraft:dirt",
            "minecraft:coarse_dirt", "minecraft:grass_block", "minecraft:podzol", "minecraft:rooted_dirt",
            "minecraft:red_sand", "minecraft:snow_block"));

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
                if (c != null && c.version >= CURRENT_VERSION) {
                    INSTANCE = c;
                } else {
                    // old config: take the new defaults but keep the user's block lists
                    GeometryConfig fresh = new GeometryConfig();
                    if (c != null && c.tags != null) fresh.tags = c.tags;
                    if (c != null && c.blocks != null) fresh.blocks = c.blocks;
                    INSTANCE = fresh;
                    Files.writeString(p, GSON.toJson(INSTANCE));
                }
            } else {
                Files.writeString(p, GSON.toJson(INSTANCE));
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[AAA Seamless Geometry] config error, using defaults: " + e);
        }
    }
}
