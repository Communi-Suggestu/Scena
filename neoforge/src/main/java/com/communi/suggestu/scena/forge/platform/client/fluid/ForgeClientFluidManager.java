package com.communi.suggestu.scena.forge.platform.client.fluid;

import com.communi.suggestu.scena.core.client.fluid.IClientFluidManager;
import com.communi.suggestu.scena.core.fluid.FluidInformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.FluidModel;

/**
 * Resolves fluid colors on the client.
 * <p>
 * MC 26.4.1: NeoForge's FluidType extensions - which previously supplied a tint for a standalone
 * fluid stack - are gone. Tint is now resolved per block state through the fluid model's
 * {@link BlockTintSource}; {@link FluidInformation} carries no world context, so the tint is
 * evaluated against the fluid's legacy block state and reported as "no tint" (-1, the sentinel the
 * vanilla fluid renderer uses) when the model defines no tint source.
 */
public final class ForgeClientFluidManager implements IClientFluidManager
{
    private static final ForgeClientFluidManager INSTANCE = new ForgeClientFluidManager();

    public static ForgeClientFluidManager getInstance()
    {
        return INSTANCE;
    }

    private ForgeClientFluidManager()
    {
    }

    @Override
    public int getFluidColor(final FluidInformation fluid)
    {
        final FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet()
                .get(fluid.fluid().defaultFluidState());

        final BlockTintSource tintSource = model.tintSource();
        if (tintSource == null) {
            return -1;
        }

        return tintSource.color(fluid.fluid().defaultFluidState().createLegacyBlock());
    }

}
