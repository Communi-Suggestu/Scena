package com.communi.suggestu.scena.mixin.terrain;

import com.communi.suggestu.scena.core.client.rendering.sharding.TerrainBuilderAccess;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SectionBufferBuilder.class)
public abstract class SectionBufferBuilderMixin implements TerrainBuilderAccess
{
    @Override
    @Accessor("vertices")
    public abstract int scena$vertexCount();

    @Override
    @Accessor("layer")
    public abstract ChunkSectionLayer scena$layer();
}
