package com.communi.suggestu.scena.forge.mixin.platform.client;

import com.communi.suggestu.scena.core.client.rendering.IExtendedGuiGraphics;
import com.communi.suggestu.scena.core.client.rendering.ScissorStackAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Extends the vanilla {@link GuiGraphicsExtractor} with Scena's client rendering extensions.
 * <p>
 * The scissor stack is a private nested class since MC 26.4 and therefore cannot be shadowed;
 * the current scissor rectangle is resolved reflectively through {@link ScissorStackAccess}.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin implements IExtendedGuiGraphics
{

    @Shadow
    @Final
    public GuiRenderState guiRenderState;

    @Override
    public void submitPip(final PictureInPictureRenderState renderState)
    {
        this.guiRenderState.addPicturesInPictureState(renderState);
    }

    @Override
    public @Nullable ScreenRectangle currentScissorArea()
    {
        return ScissorStackAccess.peek(this);
    }
}
