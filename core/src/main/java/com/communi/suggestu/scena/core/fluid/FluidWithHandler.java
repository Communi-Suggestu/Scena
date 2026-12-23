package com.communi.suggestu.scena.core.fluid;

import net.minecraft.world.level.material.Fluid;

/**
 * A custom fluid which has a variant handler.
 */
public abstract class FluidWithHandler extends Fluid
{
    /**
     * Creates a new fluid with the given properties.
     *
     * @param properties The properties of the fluid.
     */
    protected FluidWithHandler(final Fluid.Properties properties) {
        super(properties);
    }

    /**
     * The variant handler for this fluid.
     *
     * @return The variant handler for this fluid.
     */
    public abstract IFluidVariantHandler getVariantHandler();
}
