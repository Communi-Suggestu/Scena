package com.communi.suggestu.scena.mixin.compat;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * Compatibility gate that hands Scena's chunk-load short-circuit over to a Lithium-aware variant
 * whenever Lithium is present.
 *
 * <p>
 * The short-circuit itself ({@code platform.common.ServerChunkCacheMixin} reading what
 * {@code platform.common.ChunkStatusTasksMixin} records) prevents a deadlock: during a chunk's
 * post-load window - the interval in which {@code LevelChunk.runPostLoad()} and
 * {@code registerAllBlockEntitiesAfterLevelLoad()} execute - the holder's chunk future is by
 * definition incomplete, because it only completes once that very task chain returns. Any code
 * that resolves a chunk inside that window re-enters {@code ServerChunkCache.getChunk} and blocks
 * ({@code managedBlock}) on the future that can only finish after the blocking call returns.
 * Chisels & Bits hits exactly this: its block entities resolve their own chunk via
 * {@code getChunkAt(getBlockPos())} while sending their update packet (ChiseledBlockEntity and
 * ChiseledPrinterBlockEntity), and the block-entity registration phase is part of the post-load
 * window. Without the short-circuit the world hangs; with it, the in-flight {@code LevelChunk} is
 * returned immediately. This is a real-world needed patch, not merely defensive infrastructure.
 *
 * <p>
 * Lithium {@code @Overwrite}s {@code ServerChunkCache.getChunk} wholesale, which deletes the
 * vanilla injection anchor (the {@code getChunkFutureMainThread} call inside {@code getChunk}).
 * With the anchor gone, Scena's required injector failed the class-load check and crashed every
 * world load (issue #1416). Lithium does not compensate on Fabric: its
 * {@code ChunkLoadTricks.tryRetrieveCurrentlyLoading} is a {@code null}-returning stub that is
 * only patched on NeoForge, so the deadlock protection is genuinely missing under Lithium and must
 * be re-anchored rather than dropped.
 *
 * <p>
 * This plugin therefore flips two gates, detected once at config load through the mixin bytecode
 * provider - the same mechanism {@code TerrainShardingMixinPlugin} uses for Sodium, and the only
 * viable one: the method the compat mixin targets is injected into {@code ServerChunkCache} at
 * runtime by Lithium's own mixin, so it does not exist in Lithium's published jar and there is
 * nothing Scena could compile against.
 *
 * <ul>
 *   <li>Lithium absent: the vanilla {@code ServerChunkCacheMixin} applies as usual.</li>
 *   <li>Lithium present: the vanilla mixin is skipped (its anchor no longer exists) and
 *       {@code LithiumServerChunkCacheCompatMixin} applies instead, re-anchoring the identical
 *       short-circuit at the head of Lithium's {@code getChunkBlocking} - the single blocking
 *       retrieval point that both of Lithium's {@code getChunk} paths funnel through.</li>
 * </ul>
 *
 * <p>
 * Degradation is always graceful: a moved or renamed marker class closes the gate (vanilla-only,
 * exactly as before Lithium existed - which is also what happens when Scena is ported to a new
 * Minecraft version before Lithium has caught up), and a Lithium release that moves or reshapes
 * {@code getChunkBlocking} leaves the compat injector unmatched - with {@code require = 0} that is
 * a silently missing short-circuit, never a crash.
 */
public final class ChunkLoadCompatMixinPlugin implements IMixinConfigPlugin {

    /** Lithium marker class; shipped in the common module of every Lithium artifact. */
    private static final String LITHIUM_MARKER_CLASS = "net.caffeinemc.mods.lithium.common.LithiumMod";

    /** The vanilla consumer of the short-circuit; unusable while Lithium replaces getChunk. */
    private static final String VANILLA_SHORT_CIRCUIT_MIXIN =
            "com.communi.suggestu.scena.fabric.mixin.platform.common.ServerChunkCacheMixin";

    /** The Lithium re-anchor of the same short-circuit. */
    private static final String LITHIUM_COMPAT_MIXIN =
            "com.communi.suggestu.scena.fabric.mixin.platform.compat.LithiumServerChunkCacheCompatMixin";

    private boolean lithiumPresent;

    @Override
    public void onLoad(final String mixinPackage) {
        lithiumPresent = classIsPresent(LITHIUM_MARKER_CLASS);

        if (lithiumPresent) {
            MixinService.getService().getLogger("scena-chunk-compat").info(
                    "Lithium detected: its ServerChunkCache.getChunk overwrite removes Scena's chunk-load "
                            + "short-circuit anchor; handing the short-circuit over to the Lithium compatibility mixin."
            );
        }
    }

    @Override
    public boolean shouldApplyMixin(final String targetClassName, final String mixinClassName) {
        if (VANILLA_SHORT_CIRCUIT_MIXIN.equals(mixinClassName)) {
            return !lithiumPresent;
        }

        if (LITHIUM_COMPAT_MIXIN.equals(mixinClassName)) {
            return lithiumPresent;
        }

        return true;
    }

    /**
     * Checks class presence through the active mixin bytecode provider, mirroring the Sodium
     * detection in {@code TerrainShardingMixinPlugin}. A {@code ClassNotFoundException} means the
     * mod is absent; anything else is a broken environment and must not be swallowed.
     */
    private static boolean classIsPresent(final String className) {
        try {
            MixinService.getService().getBytecodeProvider().getClassNode(className);
            return true;
        } catch (final ClassNotFoundException absent) {
            return false;
        } catch (final IOException error) {
            throw new IllegalStateException("Cannot determine whether " + className + " is present", error);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(final Set<String> ownTargets, final Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(final String target, final ClassNode node, final String name, final IMixinInfo info) {
    }

    @Override
    public void postApply(final String target, final ClassNode node, final String name, final IMixinInfo info) {
    }
}
