package com.communi.suggestu.scena.fabric.mixin.platform.compat;

import com.communi.suggestu.scena.fabric.platform.level.ILoadingAwareChunkHolder;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lithium re-anchor of the chunk-load short-circuit; the exact counterpart of
 * {@code platform.common.ServerChunkCacheMixin}, which Lithium's {@code @Overwrite} of
 * {@code ServerChunkCache.getChunk} makes inapplicable. See
 * {@code com.communi.suggestu.scena.mixin.compat.ChunkLoadCompatMixinPlugin} for the full story -
 * the deadlock this prevents (Chisels & Bits block entities resolve their own chunk via
 * {@code getChunkAt(getBlockPos())} while being registered during
 * {@code registerAllBlockEntitiesAfterLevelLoad}, inside the post-load window in which the holder
 * future can only complete after that call returns), why Lithium does not compensate on Fabric,
 * and how the two mixins are gated against each other.
 *
 * <p>
 * Anchor choice: Lithium's {@code getChunk} funnels every cache-miss retrieval through its
 * {@code getChunkBlocking}, and its off-thread variant ({@code getChunkOffThread}) re-enters
 * {@code getChunk} on the main thread and reaches the same method - so the head of
 * {@code getChunkBlocking} is the single point that replaces the vanilla anchor's position: after
 * the caches, before the blocking future machinery.
 *
 * <p>
 * The targeted method is added to {@code ServerChunkCache} at runtime by Lithium's own mixin; it
 * does not exist in Lithium's published jar, so there is nothing to compile against and the target
 * is a string. The callback deliberately uses only vanilla types ({@code ChunkStatus},
 * {@code ChunkAccess}, {@code CallbackInfoReturnable}), keeping Scena free of any compile-time
 * dependency on Lithium.
 *
 * <p>
 * {@code priority = 1200} places this mixin after Lithium's (default 1000): mixin application
 * orders higher priority later, so {@code getChunkBlocking} is present by the time this injector
 * runs. {@code require = 0} keeps the hand-off crash-free: a Lithium release that renames or
 * reshapes {@code getChunkBlocking} leaves the injector unmatched, which silently degrades to "no
 * short-circuit" instead of failing the class load the way the vanilla anchor did in issue #1416.
 *
 * <p>
 * Semantics are identical to the vanilla anchor: when the holder for this position is finalising a
 * chunk ({@code ILoadingAwareChunkHolder.scena$getCurrentlyLoading()} is non-null), that in-flight
 * {@code LevelChunk} is returned regardless of the requested status or the {@code create} flag -
 * the post-load window is the only window in which the field is set, and returning the in-flight
 * chunk is what breaks the re-entrant {@code getChunk} deadlock. The {@code leastStatus} and
 * {@code create} parameters are intentionally unused for that reason.
 */
@Mixin(value = ServerChunkCache.class, priority = 1200)
public abstract class LithiumServerChunkCacheCompatMixin {

    @Shadow
    protected abstract ChunkHolder getVisibleChunkIfPresent(long key);

    @Inject(
            method = "getChunkBlocking(II Lnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at = @At("HEAD"),
            require = 0,
            cancellable = true
    )
    private void scena$shortCircuitChunkLoadIfCurrentlyLoading(
            int x, int z, ChunkStatus leastStatus, boolean create,
            CallbackInfoReturnable<ChunkAccess> cir) {
        ChunkHolder chunkHolder = getVisibleChunkIfPresent(ChunkPos.pack(x, z));

        if (chunkHolder instanceof ILoadingAwareChunkHolder loadingAwareChunkHolder
                && loadingAwareChunkHolder.scena$getCurrentlyLoading() != null) {
            cir.setReturnValue(loadingAwareChunkHolder.scena$getCurrentlyLoading());
        }
    }
}
