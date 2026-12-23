package com.communi.suggestu.scena.fabric.mixin.platform.client;

import com.communi.suggestu.scena.fabric.platform.client.rendering.IGuiGraphicsTooltipHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks the item shown in a slot while its tooltip is extracted, so that the {@link
 * net.minecraft.client.gui.GuiGraphicsExtractor} can gather Scena's custom tooltip components.
 * <p>
 * In MC 26.4 the container screen tooltip extraction moved into {@link SlotWidget}; the former
 * {@code AbstractContainerScreen.extractTooltip} hook is gone.
 */
@Mixin(SlotWidget.class)
public class SlotWidgetMixin {

    @Shadow
    private Slot slot;

    @Shadow
    private @Nullable ItemStack overrideItemStack;

    @Inject(
            method = "extractTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("HEAD")
    )
    private void preRenderTooltipInSlot(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ((IGuiGraphicsTooltipHandler) graphics).scena$setCurrentStack(
                this.overrideItemStack != null ? this.overrideItemStack : this.slot.getItem()
        );
    }

    @Inject(
            method = "extractTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("RETURN")
    )
    private void postRenderTooltip(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ((IGuiGraphicsTooltipHandler) graphics).scena$setCurrentStack(ItemStack.EMPTY);
    }
}
