package com.communi.suggestu.scena.fabric.mixin.platform.client;

import com.communi.suggestu.scena.fabric.platform.client.effect.FabricEffectManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin
{
    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapOperation(
        method = "addDestroyBlockEffect",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isAir()Z"
        )
    )
    private boolean shouldInvokeCustomDestroyParticleSpawn(final BlockState instance, final Operation<Boolean> original, @Local final BlockPos pos) {
        if (!FabricEffectManager.getInstance().getDestroyEffectHandlerMap()
            .containsKey(instance.getBlock())) {
            return original.call(instance);
        }

        final var destroyHandler = FabricEffectManager.getInstance().getDestroyEffectHandlerMap().get(instance.getBlock());
        return !destroyHandler.addDestroyEffects(
            instance,
            (Level) (Object) this,
            pos,
            this.minecraft.particleEngine
        );
    }

    @WrapOperation(
        method = "addBreakingBlockEffects",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"
        )
    )
    private RenderShape shouldInvokeCustomHitParticleSpawn(final BlockState instance, final Operation<RenderShape> original,
                                                           @Local final BlockPos pos, @Local final Direction direction) {
        if (!FabricEffectManager.getInstance().getHitEffectHandlerMap()
            .containsKey(instance.getBlock())) {
            return original.call(instance);
        }

        final var hitHandler = FabricEffectManager.getInstance().getHitEffectHandlerMap().get(instance.getBlock());
        if (!hitHandler.addHitEffects(
            instance,
            (Level) (Object) this,
            pos,
            direction,
            this.minecraft.particleEngine)) {
            return original.call(instance);
        }
        // The handler took over particle spawning; suppress the vanilla hit particles.
        return RenderShape.INVISIBLE;
    }
}
