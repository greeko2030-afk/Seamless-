package aaa.refabriced.geometry.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.List;

/**
 * A rounded river boulder: 2-4 overlapping ellipsoids of natural stone, half sunk into the ground, with moss on
 * the exposed top. Together with Seamless Geometry's smoothing the blocky blob becomes a smooth boulder.
 */
public class RiverBoulderFeature extends Feature<DefaultFeatureConfig> {
    private static final Block[] ROCKS = {
            Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.ANDESITE, Blocks.GRANITE, Blocks.DIORITE, Blocks.TUFF};

    public RiverBoulderFeature() {
        super(DefaultFeatureConfig.CODEC);
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> ctx) {
        StructureWorldAccess w = ctx.getWorld();
        BlockPos origin = ctx.getOrigin();
        Random r = ctx.getRandom();

        // the placement gives the first free block above the ground; it must stand on something solid
        BlockState below = w.getBlockState(origin.down());
        if (below.isAir() || !below.getFluidState().isEmpty()) return false;

        BlockState rock = ROCKS[r.nextInt(ROCKS.length)].getDefaultState();
        int blobs = 2 + r.nextInt(3);
        float big = r.nextInt(4) == 0 ? 1.0f : 0.0f; // now and then a larger boulder
        List<BlockPos> placed = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();

        for (int i = 0; i < blobs; i++) {
            float rx = 1.2f + r.nextFloat() * (1.2f + big);
            float ry = 0.9f + r.nextFloat() * (0.9f + 0.6f * big);
            float rz = 1.2f + r.nextFloat() * (1.2f + big);
            int cx = origin.getX() + r.nextInt(3) - 1;
            int cy = origin.getY() + (int) (ry * 0.4f);     // centre slightly above ground: the lower part sinks in
            int cz = origin.getZ() + r.nextInt(3) - 1;
            int ex = MathHelper.ceil(rx), ey = MathHelper.ceil(ry), ez = MathHelper.ceil(rz);
            for (int dx = -ex; dx <= ex; dx++)
                for (int dy = -ey; dy <= ey; dy++)
                    for (int dz = -ez; dz <= ez; dz++) {
                        float d = dx * dx / (rx * rx) + dy * dy / (ry * ry) + dz * dz / (rz * rz);
                        if (d > 1.0f) continue;
                        m.set(cx + dx, cy + dy, cz + dz);
                        BlockState cur = w.getBlockState(m);
                        boolean free = cur.isAir() || cur.getFluidState().isIn(FluidTags.WATER) && cur.getBlock() instanceof net.minecraft.block.FluidBlock
                                || cur.isReplaceable();
                        if (!free) continue;
                        w.setBlockState(m, rock, Block.NOTIFY_LISTENERS);
                        placed.add(m.toImmutable());
                    }
        }
        // moss on the exposed top (above water only)
        for (BlockPos p : placed) {
            if (r.nextFloat() < 0.4f && w.getBlockState(p.up()).isAir()) {
                w.setBlockState(p, Blocks.MOSS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        return !placed.isEmpty();
    }
}
