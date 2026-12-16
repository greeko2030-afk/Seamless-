package aaa.refabriced.geometry;

import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.function.Supplier;

/**
 * Wraps a full-cube block model. For blocks that are "smoothable" every quad corner is moved to a smooth
 * iso-surface of the 2x2x2 cells around that corner. A corner's result depends only on world data around
 * the corner, so neighbouring blocks always agree on it -> no cracks, no seams.
 */
public class SmoothedModel extends ForwardingBakedModel {
    private static final float EPS = 1.0e-3f;

    public SmoothedModel(BakedModel wrapped) {
        this.wrapped = wrapped;
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockRenderView view, BlockState state, BlockPos pos, Supplier<Random> rnd, RenderContext ctx) {
        if (!SmoothBlocks.isSmoothable(state)) {
            super.emitBlockQuads(view, state, pos, rnd, ctx);
            return;
        }
        final float[][] corner = computeCorners(view, pos); // [8][6]: dx,dy,dz, nx,ny,nz  (index = cx + 2*cy + 4*cz)
        ctx.pushTransform(q -> {
            for (int i = 0; i < 4; i++) {
                int cx = snap(q.x(i)), cy = snap(q.y(i)), cz = snap(q.z(i));
                if (cx < 0 || cy < 0 || cz < 0) continue; // not a cube corner (slab etc.) -> leave alone
                float[] c = corner[cx + 2 * cy + 4 * cz];
                if (c == null) continue;
                q.pos(i, q.x(i) + c[0], q.y(i) + c[1], q.z(i) + c[2]);
                q.normal(i, c[3], c[4], c[5]);
            }
            return true;
        });
        super.emitBlockQuads(view, state, pos, rnd, ctx);
        ctx.popTransform();
    }

    private static int snap(float v) {
        if (Math.abs(v) < EPS) return 0;
        if (Math.abs(v - 1f) < EPS) return 1;
        return -1;
    }

    private static float[][] computeCorners(BlockRenderView view, BlockPos origin) {
        boolean[] solid = new boolean[27];
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dz = -1; dz <= 1; dz++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++) {
                    m.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    solid[(dx + 1) + 3 * (dy + 1) + 9 * (dz + 1)] = SmoothBlocks.isSmoothable(view.getBlockState(m));
                }

        GeometryConfig cfg = GeometryConfig.INSTANCE;
        float[][] out = new float[8][];
        for (int cz = 0; cz < 2; cz++)
            for (int cy = 0; cy < 2; cy++)
                for (int cx = 0; cx < 2; cx++) {
                    int n = 0;
                    float sx = 0, sy = 0, sz = 0;
                    // the 8 cells sharing this corner: offsets (cx-1..cx, cy-1..cy, cz-1..cz)
                    for (int oz = cz - 1; oz <= cz; oz++)
                        for (int oy = cy - 1; oy <= cy; oy++)
                            for (int ox = cx - 1; ox <= cx; ox++) {
                                if (!solid[(ox + 1) + 3 * (oy + 1) + 9 * (oz + 1)]) continue;
                                n++;
                                // vector from corner to the centre of that cell
                                sx += (ox + 0.5f) - cx;
                                sy += (oy + 0.5f) - cy;
                                sz += (oz + 0.5f) - cz;
                            }
                    if (n == 0 || n == 8) continue; // fully inside or outside: nothing to smooth
                    float len = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
                    float gx = 0, gy = 1, gz = 0; // direction towards solid
                    if (len > 1e-4f) { gx = sx / len; gy = sy / len; gz = sz / len; }
                    float f = n / 8f;                       // blurred density at the corner
                    float amount = (0.5f - f) * cfg.strength; // >0 convex (pull in), <0 concave (push out)
                    amount = Math.max(-0.5f, Math.min(0.5f, amount));
                    float dx = gx * amount, dy = gy * amount, dz = gz * amount;

                    // deterministic jitter from world-space corner position (same for every block sharing it)
                    int wx = origin.getX() + cx, wy = origin.getY() + cy, wz = origin.getZ() + cz;
                    float r = cfg.roughness;
                    dx += hash(wx, wy, wz, 1) * r;
                    dy += hash(wx, wy, wz, 2) * r;
                    dz += hash(wx, wy, wz, 3) * r;

                    // low-frequency smooth noise: gentle rolling hills instead of only random jitter
                    if (cfg.hillAmplitude > 0f) {
                        float hs = Math.max(1f, cfg.hillScale);
                        float nx = wx / hs, ny = wy / hs, nz = wz / hs;
                        dx += smoothNoise(nx, ny, nz, 11) * cfg.hillAmplitude * 0.5f;
                        dy += smoothNoise(nx, ny, nz, 12) * cfg.hillAmplitude;
                        dz += smoothNoise(nx, ny, nz, 13) * cfg.hillAmplitude * 0.5f;
                    }

                    out[cx + 2 * cy + 4 * cz] = new float[]{dx, dy, dz, -gx, -gy, -gz}; // normal points to air
                }
        return out;
    }

    /** Trilinear value noise with smoothstep, result in [-1, 1]. Depends only on the position. */
    private static float smoothNoise(float x, float y, float z, int salt) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        float fx = x - x0, fy = y - y0, fz = z - z0;
        float u = fx * fx * (3f - 2f * fx), v = fy * fy * (3f - 2f * fy), w = fz * fz * (3f - 2f * fz);
        float c000 = hash(x0, y0, z0, salt),         c100 = hash(x0 + 1, y0, z0, salt);
        float c010 = hash(x0, y0 + 1, z0, salt),     c110 = hash(x0 + 1, y0 + 1, z0, salt);
        float c001 = hash(x0, y0, z0 + 1, salt),     c101 = hash(x0 + 1, y0, z0 + 1, salt);
        float c011 = hash(x0, y0 + 1, z0 + 1, salt), c111 = hash(x0 + 1, y0 + 1, z0 + 1, salt);
        float a = c000 + (c100 - c000) * u, b = c010 + (c110 - c010) * u;
        float c = c001 + (c101 - c001) * u, d = c011 + (c111 - c011) * u;
        float e = a + (b - a) * v, f = c + (d - c) * v;
        return e + (f - e) * w;
    }

    /** Returns a stable pseudo-random value in [-1, 1]. */
    private static float hash(int x, int y, int z, int salt) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791 ^ salt * 1274126177;
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        return ((h & 0xFFFF) / 32767.5f) - 1f;
    }
}
