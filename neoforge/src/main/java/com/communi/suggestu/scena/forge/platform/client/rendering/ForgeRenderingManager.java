package com.communi.suggestu.scena.forge.platform.client.rendering;

import com.communi.suggestu.scena.core.client.models.IModelManager;
import com.communi.suggestu.scena.core.client.rendering.IRenderingManager;
import com.communi.suggestu.scena.core.IScenaPlatform;
import com.communi.suggestu.scena.core.client.tooltip.IClientTooltipComponentConverter;
import com.communi.suggestu.scena.forge.platform.ForgeScenaPlatform;
import com.mojang.serialization.MapCodec;
import com.communi.suggestu.scena.core.fluid.FluidInformation;
import com.communi.suggestu.scena.forge.platform.client.model.ForgeModelManager;
import com.communi.suggestu.scena.forge.utils.Constants;
import com.google.common.collect.Lists;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class ForgeRenderingManager implements IRenderingManager
{
    private static final ForgeRenderingManager INSTANCE = new ForgeRenderingManager();

    public static ForgeRenderingManager getInstance()
    {
        return INSTANCE;
    }

    private final List<Consumer<IClientTooltipComponentConverterRegistrar>> clientTooltipComponentConverterRegistrars = Collections.synchronizedList(Lists.newArrayList());

    private final List<Consumer<IBlockEntityRendererRegistrar>> blockEntityRegistrars = Collections.synchronizedList(Lists.newArrayList());

    private ForgeRenderingManager()
    {
        // Built-in client registries are frozen during client bootstrap and only writable inside
        // NeoForge's RegisterEvent unfreeze window. Queue registrations and dispatch them when the
        // matching registry's RegisterEvent fires.
        ((ForgeScenaPlatform) IScenaPlatform.getInstance()).getModBus().addListener(
                EventPriority.NORMAL, false, RegisterEvent.class,
                event -> {
                    if (event instanceof RegisterEvent registerEvent) {
                        onRegisterEvent(registerEvent);
                    }
                }
        );
    }

    private void onRegisterEvent(final RegisterEvent registerEvent)
    {
        if (!ClientRegistries.BLOCK_ENTITY_RENDERER.equals(registerEvent.getRegistryKey())) {
            return;
        }

        final Registry<BlockEntityRendererProvider<?, ?>> registry = registerEvent.getRegistry(ClientRegistries.BLOCK_ENTITY_RENDERER);
        if (registry == null) {
            return;
        }

        blockEntityRegistrars.forEach(callback -> callback.accept(new IBlockEntityRendererRegistrar() {
            @Override
            public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
                    final BlockEntityType<? extends T> type, final BlockEntityRendererProvider<T, S> provider) {
                Registry.register(
                        registry,
                        ResourceKey.create(ClientRegistries.BLOCK_ENTITY_RENDERER, Objects.requireNonNull(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type))),
                        provider
                );
            }
        }));
    }

    @Override
    public void registerClientTooltipComponentConverter(Consumer<IClientTooltipComponentConverterRegistrar> callback) {
        clientTooltipComponentConverterRegistrars.add(callback);
    }

    @Override
    public void registerSpecialModelRenderer(final Consumer<ISpecialModelRendererRegistrar> callback)
    {
        callback.accept(new ISpecialModelRendererRegistrar() {
            @Override
            public void register(final Identifier name, final MapCodec<? extends SpecialModelRenderer.Unbaked<?>> source)
            {
                Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, name, source);
            }
        });
    }

    @Override
    public void registerBlockEntityRenderer(final Consumer<IBlockEntityRendererRegistrar> callback)
    {
        blockEntityRegistrars.add(callback);
    }

    @SubscribeEvent
    public static void onRegisterClientTooltipComponentFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        getInstance().clientTooltipComponentConverterRegistrars.forEach(callback -> callback.accept(
                new IClientTooltipComponentConverterRegistrar() {
                    @Override
                    public <T extends TooltipComponent> void registerConvert(Class<T> tooltipComponentType, IClientTooltipComponentConverter converter) {
                        event.register(tooltipComponentType, converter::convert);
                    }
                }
        ));
    }

    @Override
    public IModelManager getModelManager()
    {
        return ForgeModelManager.getInstance();
    }

    @Override
    public int adaptVertexColor(int color) {
        return color;
    }

    @NotNull
    private FluidStack buildFluidStack(final FluidInformation fluid)
    {
        if (fluid.data().isEmpty())
            return new FluidStack(fluid.fluid(), (int) fluid.amount());

        return new FluidStack(
            fluid.fluid(), (int) fluid.amount(), fluid.data());
    }
}
