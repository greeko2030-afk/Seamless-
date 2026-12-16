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
import java.util.Set;

public final class SmoothBlocks {
    private static Set<Block> blocks;
    private static List<TagKey<Block>> tags;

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
    }

    public static boolean isSmoothable(BlockState state) {
        if (blocks == null) reload();
        if (blocks.contains(state.getBlock())) return true;
        for (TagKey<Block> t : tags) if (state.isIn(t)) return true;
        return false;
    }
}
