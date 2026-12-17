package aaa.refabriced.geometry;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EmptyBlockView;

public class SeamlessGeometryClient implements ClientModInitializer {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("AAA Seamless Geometry");
    private static final java.util.concurrent.atomic.AtomicInteger WRAPPED = new java.util.concurrent.atomic.AtomicInteger();

    @Override
    public void onInitializeClient() {
        GeometryConfig.load();
        LOG.info("mod loaded (strength={}, hillAmplitude={}, roughness={})", GeometryConfig.INSTANCE.strength, GeometryConfig.INSTANCE.hillAmplitude, GeometryConfig.INSTANCE.roughness);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(
                client -> LOG.info("{} block models were wrapped for smoothing", WRAPPED.get()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SmoothBlocks.reload());
        ModelLoadingPlugin.register(ctx -> ctx.modifyModelAfterBake().register(ModelModifier.WRAP_PHASE, (model, mctx) -> {
            ModelIdentifier id = mctx.topLevelId();
            if (id == null) return model;
            String full = id.toString();                 // "namespace:path#variant"
            int hash = full.indexOf('#');
            if (hash < 0 || "inventory".equals(full.substring(hash + 1))) return model;
            Identifier blockId = Identifier.tryParse(full.substring(0, hash));
            if (blockId == null || !Registries.BLOCK.containsId(blockId)) return model;
            Block block = Registries.BLOCK.get(blockId);
            if (block == Blocks.AIR) return model;
            // only wrap opaque full cubes; the per-state "is smoothable" check happens at render time
            if (!block.getDefaultState().isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) return model;
            WRAPPED.incrementAndGet();
            return new SmoothedModel(model);
        }));
    }
}
