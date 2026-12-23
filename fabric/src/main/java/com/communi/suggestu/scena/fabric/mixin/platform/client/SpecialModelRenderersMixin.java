package com.communi.suggestu.scena.fabric.mixin.platform.client;

import com.communi.suggestu.scena.fabric.platform.client.rendering.FabricRenderingManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpecialModelRenderers.class)
public class SpecialModelRenderersMixin
{

    @Inject(
        method = "bootstrap",
        at = @At("RETURN")
    )
    private static void onBootstrapReturn(final WritableRegistry<MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> registry, final CallbackInfo ci) {
        FabricRenderingManager.ON_SPECIAL_MODEL_BAKE.invoker().accept(
            (name, source) -> registry.register(ResourceKey.create(registry.key(), name), source, RegistrationInfo.BUILT_IN)
        );
    }
}
