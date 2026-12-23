package com.communi.suggestu.scena.mixin.terrain;

import java.util.List;

import com.communi.suggestu.scena.core.client.rendering.sharding.TerrainShardHooks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin
{
    @Shadow
    private SectionRenderDispatcher sectionRenderDispatcher;

    @Shadow
    private OptionsRenderState optionsRenderState;

    @WrapOperation(
        method = "extractSectionDrawGroups(ZLjava/util/List;Ljava/util/Map;)I",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionMesh;getSectionDraw(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)Lnet/minecraft/client/renderer/chunk/SectionMesh$SectionDraw;")
    )
    private SectionMesh.SectionDraw scena$firstDraw(final SectionMesh mesh, final ChunkSectionLayer layer,
                                                    final Operation<SectionMesh.SectionDraw> original)
    {
        return original.call(TerrainShardHooks.first(mesh, layer), layer);
    }

    @WrapOperation(
        method = "extractSectionDrawGroups(ZLjava/util/List;Ljava/util/Map;)I",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;getRenderSectionSlice(Lnet/minecraft/client/renderer/chunk/SectionMesh;Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;)Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSectionBufferSlice;")
    )
    private SectionRenderDispatcher.RenderSectionBufferSlice scena$firstSlice(
        final SectionRenderDispatcher dispatcher, final SectionMesh mesh, final ChunkSectionLayer layer,
        final Operation<SectionRenderDispatcher.RenderSectionBufferSlice> original)
    {
        return original.call(dispatcher, TerrainShardHooks.first(mesh, layer), layer);
    }

    @WrapOperation(
        method = "extractSectionDrawGroups(ZLjava/util/List;Ljava/util/Map;)I",
        at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 2)
    )
    private boolean scena$drawChildren(final List<DynamicGpuData.IndexedDraw> draws, final Object value,
                                       final Operation<Boolean> original,
                                       @Local final SectionRenderDispatcher.RenderSection section,
                                       @Local final SectionMesh mesh, final ChunkSectionLayer layer,
                                       @Local final BlockPos renderOffset,
                                       final List<DynamicGpuData.ChunkSectionInfo> sectionInfos)
    {
        if (!(value instanceof DynamicGpuData.IndexedDraw) || !TerrainShardHooks.sharded(mesh, layer))
        {
            return original.call(draws, value);
        }
        final float visibility = section.getVisibility(Util.getMillis(), Util.toMillis(optionsRenderState.chunkSectionFadeInTime));
        return TerrainShardHooks.appendDraws(sectionInfos, draws, mesh, layer, sectionRenderDispatcher,
                                             renderOffset, visibility, BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize());
    }
}
