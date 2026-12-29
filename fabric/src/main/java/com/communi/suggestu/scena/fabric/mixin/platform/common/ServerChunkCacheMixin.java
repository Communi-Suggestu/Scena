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

/**
 * Consumer half of the chunk-load short-circuit. See
 * {@code com.communi.suggestu.scena.mixin.compat.ChunkLoadCompatMixinPlugin} and
 * {@code platform.compat.LithiumServerChunkCacheCompatMixin} for the full rationale: the deadlock
 * it prevents (Chisels & Bits block entities resolve their own chunk via {@code getChunkAt} while
 * being registered during {@code registerAllBlockEntitiesAfterLevelLoad}, inside the post-load
 * window in which the holder future can only complete after that call returns), and the Lithium
 * hand-off.
 *
 * <p>
 * This mixin applies only while Lithium is absent: Lithium {@code @Overwrite}s
 * {@code ServerChunkCache.getChunk}, which deletes the {@code getChunkFutureMainThread} anchor
 * below. {@code ChunkLoadCompatMixinPlugin} excludes this mixin in that case and applies the
 * compat re-anchor instead. {@code require = 0} is the safety net behind the gate: a misfired
 * presence detection degrades to "no short-circuit" instead of crashing the world load the way it
 * did in issue #1416. Note that the pre-existing {@code allow = 1} caps the number of injections -
 * it never made a missing anchor non-fatal; the non-fatal attribute is {@code require}.
 */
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
                            ordinal = 0)
            },
            allow = 1,
            // Non-fatal: the plugin excludes this mixin under Lithium (its anchor is gone there);
            // require = 0 keeps a misfired detection a graceful degradation, never a crash.
            require = 0,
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
