package com.communi.suggestu.scena.fabric.mixin.platform.common;

import com.communi.suggestu.scena.fabric.platform.level.ILoadingAwareChunkHolder;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ServerChunkCache.class, priority = 1100)
public abstract class ServerChunkCacheMixin {

    @Shadow
    @Nullable
    protected abstract ChunkHolder getVisibleChunkIfPresent(long key);

    @Inject(
            method = "getChunk",
            at = {
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/server/level/ServerChunkCache;getChunkFutureMainThread(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;",
                            ordinal = 0),
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/server/level/ServerChunkCache;getChunkBlocking(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
                            ordinal = 0)
            },
            allow = 1,
            cancellable = true
    )
    public void shortCircuitChunkLoadingFutureIfInCurrentlyLoadingChunk(int x, int z, ChunkStatus targetStatus, boolean loadOrGenerate, CallbackInfoReturnable<ChunkAccess> cir) {
        long l = new ChunkPos(x, z).pack();
        ChunkHolder chunkholder = this.getVisibleChunkIfPresent(l);
        if (chunkholder instanceof ILoadingAwareChunkHolder loadingAwareChunkHolder && loadingAwareChunkHolder.scena$getCurrentlyLoading() != null) {
            cir.setReturnValue(loadingAwareChunkHolder.scena$getCurrentlyLoading());
        }
    }
}
