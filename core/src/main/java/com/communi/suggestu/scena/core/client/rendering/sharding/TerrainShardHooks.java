package com.communi.suggestu.scena.core.client.rendering.sharding;

import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.core.BlockPos;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.DynamicGpuData;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.slf4j.Logger;

public final class TerrainShardHooks
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static int NEEDS_SHARDS_LOGS;

    private TerrainShardHooks()
    {
    }

    public static boolean eligible(final ChunkSectionLayer layer, final ByteBuffer vertices, final ByteBuffer indices)
    {
        return TerrainShardGate.isEnabled() && layer != ChunkSectionLayer.TRANSLUCENT && vertices != null && indices == null;
    }

    public static boolean needsShards(final TerrainSectionAccess owner, final CompiledSectionMesh mesh, final ChunkSectionLayer layer, final int bytes)
    {
        final TerrainCpuBatch batch = ((TerrainMeshAccess) mesh).scena$shards().cpuBatch();
        final int budget = budget((TerrainDispatcherAccess) owner.scena$dispatcher(), layer);
        if (Boolean.getBoolean("scena.debugTerrainSharding") && NEEDS_SHARDS_LOGS < 5)
        {
            NEEDS_SHARDS_LOGS++;
            LOGGER.info("Terrain shard check: layer={} bytes={} budget={} cpuBatch={}",
                layer, bytes, budget, batch != null && batch.hasLayer(layer));
        }
        return (batch != null && batch.hasLayer(layer)) || bytes > budget;
    }

    private static int budget(final TerrainDispatcherAccess dispatcher, final ChunkSectionLayer layer)
    {
        return Math.min(32 * 1024 * 1024, Math.min(dispatcher.scena$stagingCapacity(), dispatcher.scena$heapCapacity(layer)));
    }

    public static boolean stage(final TerrainSectionAccess owner, final ChunkSectionLayer layer, final CompiledSectionMesh parent, final ByteBuffer vertices)
    {
        final SectionRenderDispatcher dispatcher = owner.scena$dispatcher();
        dispatcher.lock();
        try
        {
            final TerrainMeshState state = ((TerrainMeshAccess) parent).scena$shards();
            final TerrainDispatcherAccess access = (TerrainDispatcherAccess) dispatcher;
            if (access.scena$uploads().isClosed())
            {
                owner.scena$cancelTasks();
                return false;
            }
            if (state.isReleased() || !state.isCurrent(owner))
            {
                return false;
            }
            final int stride = layer.vertexBufferFaceSize() / 4;
            final TerrainCpuBatch batch = state.cpuBatch();
            final boolean cpuSharded = batch != null && batch.hasLayer(layer);
            final List<ByteBuffer> sources = cpuSharded ? batch.buffers(layer) : List.of(vertices);
            TerrainLayerShards shards = state.layer(layer);
            if (shards == null)
            {
                shards = state.begin(owner, parent, layer, sources, stride, budget(access, layer));
                LOGGER.info("Experimental terrain sharding: layer={}, bytes={}, shards={}, shardBudget={}",
                    layer, sources.stream().mapToLong(ByteBuffer::remaining).sum(), shards.keys().size(), budget(access, layer));
                parent.setIndexBufferUploaded(layer);
                TerrainShardStats.recordLayerSharded(shards.keys().size());
            }
            final boolean accepted = shards.stage(sources, access.scena$vertices(layer), () -> state.uploaded(layer));
            if (accepted && cpuSharded)
            {
                batch.releaseLayer(layer);
            }
            if (!accepted && RenderSystem.isOnRenderThread())
            {
                dispatcher.uploadTerrainBuffersToGpu();
            }
            return accepted;
        }
        finally
        {
            dispatcher.unlock();
        }
    }

    public static SectionMesh first(final SectionMesh mesh, final ChunkSectionLayer layer)
    {
        if (mesh instanceof TerrainMeshAccess access)
        {
            final TerrainLayerShards shards = access.scena$shards().layer(layer);
            if (shards != null)
            {
                return shards.keys().getFirst();
            }
        }
        return mesh;
    }

    public static boolean sharded(final SectionMesh mesh, final ChunkSectionLayer layer)
    {
        return mesh instanceof TerrainMeshAccess access && access.scena$shards().layer(layer) != null;
    }

    public static boolean appendDraws(final List<DynamicGpuData.ChunkSectionInfo> sectionInfos,
                                      final List<DynamicGpuData.IndexedDraw> draws, final SectionMesh parent,
                                      final ChunkSectionLayer layer, final SectionRenderDispatcher dispatcher,
                                      final BlockPos renderOffset, final float visibility, final int formatSizeBytes)
    {
        if (!(parent instanceof TerrainMeshAccess access))
        {
            return true;
        }
        final TerrainLayerShards shards = access.scena$shards().layer(layer);
        if (shards == null)
        {
            return true;
        }
        for (int i = 1; i < shards.keys().size(); i++)
        {
            final SectionMesh key = shards.keys().get(i);
            final SectionRenderDispatcher.RenderSectionBufferSlice slice = dispatcher.getRenderSectionSlice(key, layer);
            if (slice == null)
            {
                throw new IllegalStateException("Published terrain shard has no GPU allocation");
            }
            final SectionMesh.SectionDraw childDraw = key.getSectionDraw(layer);
            final long faceCount = Long.divideUnsigned(childDraw.indexCount(), 6L);
            final long bakedFaceStartOffset = slice.vertexBufferOffset() + faceCount * layer.vertexBufferFaceSize();
            final int bufferStartOffset = (int) Long.divideUnsigned(slice.vertexBufferOffset(), formatSizeBytes);
            final int bakedBufferOffset = (int) Long.divideUnsigned(bakedFaceStartOffset, formatSizeBytes);
            sectionInfos.add(new DynamicGpuData.ChunkSectionInfo(
                renderOffset.getX(), renderOffset.getY(), renderOffset.getZ(), visibility, bufferStartOffset, bakedBufferOffset));
            draws.add(new DynamicGpuData.IndexedDraw(childDraw.indexCount(), 1, 0, 0, sectionInfos.size() - 1));
        }
        TerrainShardStats.recordDrawsAppended(shards.keys().size() - 1);
        return true;
    }
}
