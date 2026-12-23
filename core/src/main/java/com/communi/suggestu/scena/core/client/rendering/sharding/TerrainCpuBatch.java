package com.communi.suggestu.scena.core.client.rendering.sharding;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;

/**
 * Compile-local CPU ownership, transferred to the parent mesh on successful compilation.
 */
public final class TerrainCpuBatch
{
    public static final int MAX_VERTEX_BYTES = 32 * 1024 * 1024;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static int ROTATE_LOGS;
    private static int COMPILE_LOGS;
    private static final ThreadLocal<TerrainCpuBatch> CURRENT = new ThreadLocal<>();
    private final Map<ChunkSectionLayer, List<OwnedMesh>> meshes = new EnumMap<>(ChunkSectionLayer.class);
    private final Map<ChunkSectionLayer, ByteBufferBuilder> current = new EnumMap<>(ChunkSectionLayer.class);
    private boolean finished;
    private long maxBuilderBytes;

    private record OwnedMesh(MeshData mesh, ByteBufferBuilder owner)
    {
        void close()
        {
            mesh.close();
            if (owner != null)
            {
                owner.close();
            }
        }
    }

    private TerrainCpuBatch()
    {
    }

    public static SectionCompiler.Results compile(final SectionPos pos, final Supplier<SectionCompiler.Results> operation)
    {
        if (!TerrainShardGate.isEnabled())
        {
            return operation.get();
        }
        if (CURRENT.get() != null)
        {
            throw new IllegalStateException("Nested terrain compilation on the same thread");
        }
        final TerrainCpuBatch batch = new TerrainCpuBatch();
        TerrainShardStats.recordCompile();
        CURRENT.set(batch);
        boolean transferred = false;
        try
        {
            final SectionCompiler.Results results = operation.get();
            long bytes = 0;
            for (final MeshData part : results.renderedLayers.values())
            {
                bytes += part.vertexBuffer().remaining();
            }
            if (Boolean.getBoolean("scena.debugTerrainSharding") && COMPILE_LOGS < 20 && bytes > 1024 * 1024)
            {
                COMPILE_LOGS++;
                LOGGER.info("Terrain compile result: pos={} layers={} bytes={} builder={} batches={}",
                    pos, results.renderedLayers.size(), bytes, batch.maxBuilderBytes, batch.meshes.size());
            }
            batch.finish(results);
            ((TerrainCpuResultAccess) (Object) results).scena$cpuBatch(batch);
            transferred = true;
            return results;
        }
        finally
        {
            CURRENT.remove();
            if (!transferred)
            {
                batch.close();
            }
        }
    }

    public static SectionBufferBuilder rotate(final Map<ChunkSectionLayer, SectionBufferBuilder> builders,
                                              final ChunkSectionLayer layer, final SectionBufferBuilder builder)
    {
        final TerrainCpuBatch batch = CURRENT.get();
        if (batch == null || layer == ChunkSectionLayer.TRANSLUCENT)
        {
            return builder;
        }
        final TerrainBuilderAccess access = (TerrainBuilderAccess) builder;
        final int vertices = access.scena$vertexCount();
        final int stride = access.scena$layer().vertexBufferFaceSize() / 4;
        final long builderBytes = (long) vertices * stride;
        batch.maxBuilderBytes = Math.max(batch.maxBuilderBytes, builderBytes);
        if (Boolean.getBoolean("scena.debugTerrainSharding") && ROTATE_LOGS < 10)
        {
            ROTATE_LOGS++;
            LOGGER.info("Terrain rotate check: layer={} vertices={} stride={} bytes={}",
                layer, vertices, stride, builderBytes);
        }
        if (!shouldRotate(vertices, stride))
        {
            return builder;
        }
        final MeshData mesh = builder.build();
        batch.meshes.computeIfAbsent(layer, ignored -> new ArrayList<>()).add(new OwnedMesh(mesh, batch.current.remove(layer)));
        TerrainShardStats.recordBuilderRotation();
        if (Boolean.getBoolean("scena.debugTerrainSharding"))
        {
            LOGGER.info("Terrain builder rotated: layer={} vertices={} bytes={}", layer, vertices, builderBytes);
        }
        final ByteBufferBuilder buffer = new ByteBufferBuilder(32 * 1024);
        batch.current.put(layer, buffer);
        final SectionBufferBuilder next = new SectionBufferBuilder(buffer, PrimitiveTopology.QUADS, access.scena$layer());
        builders.put(layer, next);
        return next;
    }

    static boolean shouldRotate(final int vertices, final int stride)
    {
        return vertices > 0 && vertices % 4 == 0 && ((long) vertices + 4) * stride > MAX_VERTEX_BYTES;
    }

    private void finish(final SectionCompiler.Results results)
    {
        for (final Map.Entry<ChunkSectionLayer, List<OwnedMesh>> entry : meshes.entrySet())
        {
            final ChunkSectionLayer layer = entry.getKey();
            final MeshData tail = results.renderedLayers.get(layer);
            if (tail == null || tail.indexBuffer() != null)
            {
                throw new IllegalStateException("Sharded opaque terrain must have a nonempty implicit-index tail");
            }
            entry.getValue().add(new OwnedMesh(tail, current.remove(layer)));
        }
        finished = true;
    }

    public static long additionalQuadCount(final SectionCompiler.Results results)
    {
        if (!((Object) results instanceof TerrainCpuResultAccess access))
        {
            return 0;
        }
        final TerrainCpuBatch attached = access.scena$cpuBatch();
        final TerrainCpuBatch batch = attached == null ? CURRENT.get() : attached;
        return batch == null ? 0 : batch.quadCount();
    }

    public synchronized boolean hasLayer(final ChunkSectionLayer layer)
    {
        return meshes.containsKey(layer);
    }

    public synchronized List<ByteBuffer> buffers(final ChunkSectionLayer layer)
    {
        final List<OwnedMesh> owned = meshes.get(layer);
        if (owned == null)
        {
            throw new IllegalArgumentException("Layer has no CPU shards: " + layer);
        }
        return owned.stream().map(part -> part.mesh().vertexBuffer()).toList();
    }

    public long quadCount()
    {
        long count = 0;
        for (final List<OwnedMesh> parts : meshes.values())
        {
            // After finish, the final part is already present in Results.renderedLayers.
            for (int i = 0; i < parts.size() - (finished ? 1 : 0); i++)
            {
                count += parts.get(i).mesh().drawState().vertexCount() / 4;
            }
        }
        return count;
    }

    public synchronized void releaseLayer(final ChunkSectionLayer layer)
    {
        final List<OwnedMesh> owned = meshes.remove(layer);
        if (owned != null)
        {
            owned.forEach(OwnedMesh::close);
        }
    }

    public synchronized void close()
    {
        for (final ChunkSectionLayer layer : List.copyOf(meshes.keySet()))
        {
            releaseLayer(layer);
        }
        current.values().forEach(ByteBufferBuilder::close);
        current.clear();
    }
}
