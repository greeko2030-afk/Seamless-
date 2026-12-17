package aaa.refabriced.geometry;

import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.Direction;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Smooth terrain from a blurred density field. For every cube corner the density is sampled over the 4x4x4 cells
 * around it (weights 0.1 0.4 0.4 0.1 per axis, sum 1.0). Density 0.5 is the true surface. The corner is moved
 * vertically to where the blurred density crosses 0.5: flat ground does not move, a 1-block step becomes a ramp,
 * a staircase becomes a slope. The result depends only on world data around the corner, so neighbouring blocks
 * agree on it: no cracks, no seams.
 */
public class SmoothedModel extends ForwardingBakedModel {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("AAA Seamless Geometry");
    static final AtomicLong DEBUG_EMITS = new AtomicLong();   // smoothable blocks that reached the renderer
    static final AtomicLong DEBUG_MOVED = new AtomicLong();   // vertices that were actually displaced
    private static final float EPS = 1.0e-3f;
    private static final float[] W = {0.1f, 0.4f, 0.4f, 0.1f};
    private static final float[] OFF = {-1.5f, -0.5f, 0.5f, 1.5f};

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
        if (GeometryConfig.INSTANCE.debug) {
            long n = DEBUG_EMITS.incrementAndGet();
            if (n == 1 || n == 1000 || n == 100000 || n == 1000000)
                LOG.info("smoothing is running: {} smoothable blocks rendered so far, {} vertices displaced (last block {})", n, DEBUG_MOVED.get(), state.getBlock());
        }
        final GeometryConfig cfg = GeometryConfig.INSTANCE;
        final Field field = new Field(view, pos);

        // sprite of the top face: used for faces that turn into slopes (so a grassy hill stays grass, not striped dirt)
        Sprite ts = null;
        int tc = -1;
        if (cfg.slopeTexture) {
            List<BakedQuad> up = wrapped.getQuads(state, Direction.UP, rnd.get());
            if (!up.isEmpty()) { ts = up.get(0).getSprite(); tc = up.get(0).getColorIndex(); }
        }
        final Sprite topSprite = ts;
        final int topColor = tc;

        ctx.pushTransform(q -> {
            float nySum = 0f;
            int moved = 0;
            for (int i = 0; i < 4; i++) {
                int cx = snap(q.x(i)), cy = snap(q.y(i)), cz = snap(q.z(i));
                if (cx < 0 || cy < 0 || cz < 0) continue; // not a cube corner (slab etc.)
                float[] c = field.corner(cx, cy, cz);
                if (c == null) continue;
                DEBUG_MOVED.incrementAndGet();
                q.pos(i, q.x(i) + c[0], q.y(i) + c[1], q.z(i) + c[2]);
                q.normal(i, c[3], c[4], c[5]);
                nySum += c[4]; // c[4] is the normal Y of this vertex
                moved++;
            }
            // a side face that has become a slope gets the top texture, projected from above
            Direction nf = q.nominalFace();
            if (topSprite != null && moved == 4 && nf != null && nf.getAxis().isHorizontal()
                    && (nySum / 4f) > cfg.slopeTextureMinNormalY) {
                if (topColor >= 0 && q.colorIndex() >= 0) return false; // drop the grass side overlay, the top texture replaces it
                for (int i = 0; i < 4; i++) {
                    float u = Math.max(0f, Math.min(1f, q.x(i)));
                    float v = Math.max(0f, Math.min(1f, q.z(i)));
                    q.uv(i, topSprite.getFrameU(u), topSprite.getFrameV(v));
                }
                q.colorIndex(topColor);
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

    /** Lazily sampled neighbourhood (7 x 7 x 7 cells) and the 8 corner displacements of one block. */
    private static final class Field {
        final BlockRenderView view;
        final BlockPos origin;
        final byte[] grid = new byte[7 * 7 * 7];     // 0 unknown, 1 solid, 2 empty; offsets -3..3 on every axis
        final float[][] corners = new float[8][];
        final boolean[] done = new boolean[8];
        final BlockPos.Mutable m = new BlockPos.Mutable();

        Field(BlockRenderView view, BlockPos origin) {
            this.view = view;
            this.origin = origin;
        }

        boolean solid(int ox, int oy, int oz) {
            int idx = (ox + 3) + 7 * (oy + 3) + 49 * (oz + 3);
            byte g = grid[idx];
            if (g == 0) {
                m.set(origin.getX() + ox, origin.getY() + oy, origin.getZ() + oz);
                g = SmoothBlocks.isSolidForDensity(view.getBlockState(m)) ? (byte) 1 : (byte) 2;
                grid[idx] = g;
            }
            return g == 1;
        }

        /** Blurred density (0..1) at the lattice corner (cx, cy, cz); each coordinate may be -1..2. */
        float rho(int cx, int cy, int cz) {
            float r = 0;
            for (int kz = 0; kz < 4; kz++)
                for (int ky = 0; ky < 4; ky++)
                    for (int kx = 0; kx < 4; kx++)
                        if (solid(cx - 2 + kx, cy - 2 + ky, cz - 2 + kz)) r += W[kx] * W[ky] * W[kz];
            return r;
        }

        float[] corner(int cx, int cy, int cz) {
            int idx = cx + 2 * cy + 4 * cz;
            if (!done[idx]) {
                done[idx] = true;
                corners[idx] = compute(cx, cy, cz);
            }
            return corners[idx];
        }

        float[] compute(int cx, int cy, int cz) {
            GeometryConfig cfg = GeometryConfig.INSTANCE;
            float r0 = rho(cx, cy, cz);
            if (r0 < 1.0e-4f || r0 > 0.9999f) return null; // deep in air or deep in rock

            // g = unit direction from the corner towards the rock (also gives the surface normal = -g)
            float gx = 0, gy = 0, gz = 0;
            for (int kz = 0; kz < 4; kz++)
                for (int ky = 0; ky < 4; ky++)
                    for (int kx = 0; kx < 4; kx++) {
                        if (!solid(cx - 2 + kx, cy - 2 + ky, cz - 2 + kz)) continue;
                        float w = W[kx] * W[ky] * W[kz];
                        gx += w * OFF[kx];
                        gy += w * OFF[ky];
                        gz += w * OFF[kz];
                    }
            float len = (float) Math.sqrt(gx * gx + gy * gy + gz * gz);
            if (len > 1.0e-5f) { gx /= len; gy /= len; gz /= len; } else { gx = 0; gy = 1; gz = 0; }
            float[] g = {gx, gy, gz};
            float gmax2 = Math.max(gx * gx, Math.max(gy * gy, gz * gz));

            // On each axis find where the blurred density crosses 0.5 (the true ground surface) and move the corner
            // there. The axis the surface faces most gets the full move (ground: straight up/down, a 1-block step
            // meets in the middle and becomes a ramp); the other axes get a smaller share, which rounds cliff edges.
            float[] d = new float[3];
            float lim = Math.max(0.05f, cfg.maxShift);
            if (Math.abs(r0 - 0.5f) > 1.0e-5f) {
                for (int a = 0; a < 3; a++) {
                    float w = g[a] * g[a] / gmax2;
                    if (w < 0.1f) continue;
                    int s = r0 > 0.5f ? (g[a] > 0 ? -1 : 1) : (g[a] > 0 ? 1 : -1);
                    float rs = rho(cx + (a == 0 ? s : 0), cy + (a == 1 ? s : 0), cz + (a == 2 ? s : 0));
                    float t = 0f;
                    if (r0 > 0.5f) { float den = r0 - rs; if (den > 1.0e-6f) t = s * (r0 - 0.5f) / den; }
                    else           { float den = rs - r0; if (den > 1.0e-6f) t = s * (0.5f - r0) / den; }
                    d[a] = Math.max(-lim, Math.min(lim, t * cfg.strength)) * w;
                }
            }
            float dx = d[0], dy = d[1], dz = d[2];

            int wx = origin.getX() + cx, wy = origin.getY() + cy, wz = origin.getZ() + cz;
            // irregularity of real ground: white-noise roughness + rolling hills + a finer layer of lumps.
            // All depend only on the world position of the corner, so neighbouring blocks agree (no cracks).
            float r = cfg.roughness;
            dx += hash(wx, wy, wz, 1) * r;
            dy += hash(wx, wy, wz, 2) * r;
            dz += hash(wx, wy, wz, 3) * r;
            if (cfg.hillAmplitude > 0f) {
                float hs = Math.max(1f, cfg.hillScale);
                float nx = wx / hs, ny = wy / hs, nz = wz / hs;
                dx += smoothNoise(nx, ny, nz, 11) * cfg.hillAmplitude * 0.5f;
                dy += smoothNoise(nx, ny, nz, 12) * cfg.hillAmplitude;
                dz += smoothNoise(nx, ny, nz, 13) * cfg.hillAmplitude * 0.5f;
            }
            if (cfg.detailAmplitude > 0f) {
                float ds = Math.max(0.5f, cfg.detailScale);
                float nx = wx / ds, ny = wy / ds, nz = wz / ds;
                dx += smoothNoise(nx, ny, nz, 21) * cfg.detailAmplitude * 0.5f;
                dy += smoothNoise(nx, ny, nz, 22) * cfg.detailAmplitude;
                dz += smoothNoise(nx, ny, nz, 23) * cfg.detailAmplitude * 0.5f;
            }
            return new float[]{dx, dy, dz, -gx, -gy, -gz}; // normal points out of the rock
        }
    }

    /** Trilinear value noise with smoothstep, result in [-1, 1]. */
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

    /** Stable pseudo-random value in [-1, 1]. */
    private static float hash(int x, int y, int z, int salt) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791 ^ salt * 1274126177;
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        return ((h & 0xFFFF) / 32767.5f) - 1f;
    }
}
