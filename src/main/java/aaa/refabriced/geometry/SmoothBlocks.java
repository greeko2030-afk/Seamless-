package aaa.refabriced.geometry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class SmoothBlocks {
    private static volatile Set<Block> blocks;
    private static volatile List<TagKey<Block>> tags;
    private static final Map<BlockState, Boolean> CACHE = new ConcurrentHashMap<>();
    private static final Map<BlockState, Boolean> SOFT_CACHE = new ConcurrentHashMap<>();
    private static volatile Set<Block> softBlocks;
    private static volatile List<TagKey<Block>> softTags;

    private SmoothBlocks() {}

    public static void reload() {
        Set<Block> b = new HashSet<>();
        for (String s : GeometryConfig.INSTANCE.blocks) {
            Identifier id = Identifier.tryParse(s);
            if (id != null && Registries.BLOCK.containsId(id)) b.add(Registries.BLOCK.get(id));
        }
        List<TagKey<Block>> t = new ArrayList<>();
        for (String s : GeometryConfig.INSTANCE.tags) {
            Identifier id = Identifier.tryParse(s);
            if (id != null) t.add(TagKey.of(RegistryKeys.BLOCK, id));
        }
        blocks = b;
        tags = t;
        Set<Block> sb = new HashSet<>();
        for (String s : GeometryConfig.INSTANCE.softBlocks) {
            Identifier id = Identifier.tryParse(s);
            if (id != null && Registries.BLOCK.containsId(id)) sb.add(Registries.BLOCK.get(id));
        }
        List<TagKey<Block>> st = new ArrayList<>();
        for (String s : GeometryConfig.INSTANCE.softTags) {
            Identifier id = Identifier.tryParse(s);
            if (id != null) st.add(TagKey.of(RegistryKeys.BLOCK, id));
        }
        softBlocks = sb;
        softTags = st;
        CACHE.clear();
        SOFT_CACHE.clear();
    }

    /** Soft ground: sand, gravel, clay, mud, dirt ... smoothed more strongly. */
    public static boolean isSoft(BlockState state) {
        Boolean c = SOFT_CACHE.get(state);
        if (c != null) return c;
        if (softBlocks == null) reload();
        boolean r = softBlocks.contains(state.getBlock());
        if (!r) for (TagKey<Block> t : softTags) if (state.isIn(t)) { r = true; break; }
        SOFT_CACHE.put(state, r);
        return r;
    }

    public static boolean isSmoothable(BlockState state) {
        Boolean c = CACHE.get(state);
        if (c != null) return c;
        if (blocks == null) reload();
        boolean r = blocks.contains(state.getBlock());
        if (!r) for (TagKey<Block> t : tags) if (state.isIn(t)) { r = true; break; }
        CACHE.put(state, r);
        return r;
    }

    /** Solid for the density field: smoothable terrain plus any other opaque full block (walls, buildings). */
    public static boolean isSolidForDensity(BlockState state) {
        return isSmoothable(state) || state.isOpaque();
    }
}
