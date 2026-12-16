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
        CACHE.clear();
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
