package com.communi.suggestu.scena.core.client.rendering.sharding;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

public interface TerrainBuilderAccess
{
    int scena$vertexCount();

    ChunkSectionLayer scena$layer();
}
