package com.communi.suggestu.scena.forge.platform.client.model;

import com.communi.suggestu.scena.core.client.models.IModelManager;
import com.communi.suggestu.scena.core.client.models.processing.DeconstructedModelPartComponent;
import com.communi.suggestu.scena.core.util.SingleBlockBlockAndTintGetter;
import com.communi.suggestu.scena.core.IScenaPlatform;
import com.communi.suggestu.scena.forge.platform.ForgeScenaPlatform;
import com.communi.suggestu.scena.forge.platform.client.model.unbaked.UnbakedCustomModelWrapper;
import com.google.common.collect.Maps;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.Registry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ForgeModelManager implements IModelManager
{
    private static final ForgeModelManager INSTANCE = new ForgeModelManager();

    public static ForgeModelManager getInstance()
    {
        return INSTANCE;
    }


    private final List<Consumer<IItemModelPropertyRegistrar>> modelPropertyRegistrars = Collections.synchronizedList(new ArrayList<>());

    private final Map<
        MapCodec<? extends BlockStateModel.Unbaked>,
        MapCodec<UnbakedCustomModelWrapper<?>>
        > blockStateModelCodecDelegates = Maps.newConcurrentMap();

    private ForgeModelManager()
    {
        // Built-in client registries are frozen during client bootstrap and only writable inside
        // NeoForge's RegisterEvent unfreeze window. Queue property registrations and dispatch them
        // when the matching registry's RegisterEvent fires, matching the item model registration path.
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
        final var registryKey = registerEvent.getRegistryKey();
        if (!ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE.equals(registryKey)
                && !ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE.equals(registryKey)) {
            return;
        }

        modelPropertyRegistrars.forEach(callback -> callback.accept(new IItemModelPropertyRegistrar() {
            @Override
            public void registerRangeProperty(final @NotNull Identifier name, final @NotNull MapCodec<? extends RangeSelectItemModelProperty> property)
            {
                registerEvent.register(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, name, () -> property);
            }

            @Override
            public void registerConditionalProperty(final @NotNull Identifier name, final @NotNull MapCodec<? extends ConditionalItemModelProperty> property)
            {
                registerEvent.register(ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, name, () -> property);
            }
        }));
    }

    @Override
    public void registerItemModelProperty(final Consumer<IItemModelPropertyRegistrar> callback)
    {
        modelPropertyRegistrars.add(callback);
    }

    @Override
    public Material.Baked getParticleMaterial(
        final BlockState blockState,
        final Supplier<@Nullable BlockEntity> blockEntitySupplier,
        final @Nullable BlockAndTintGetter blockAndTintGetter,
        final BlockPos pos)
    {
        final BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(blockState);
        return model.particleMaterial(
            new SingleBlockBlockAndTintGetter.Builder()
                .withBlockState(blockState)
                .withBlockEntity(blockEntitySupplier)
                .withPos(pos)
                .withSource(blockAndTintGetter)
                .createSingleBlockBlockAndTintGetter(),
            pos,
            blockState
        );
    }

    @Override
    public @Nullable Object determineModelCacheKey(
        final BlockState blockState,
        final Supplier<@Nullable BlockEntity> blockEntitySupplier,
        final @Nullable BlockAndTintGetter blockAndTintGetter,
        final BlockPos pos)
    {
        final BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(blockState);
        final RandomSource random = RandomSource.createThreadLocalInstance(blockState.getSeed(pos));
        return model.createGeometryKey(
            new SingleBlockBlockAndTintGetter.Builder()
                .withBlockState(blockState)
                .withBlockEntity(blockEntitySupplier)
                .withPos(pos)
                .withSource(blockAndTintGetter)
                .createSingleBlockBlockAndTintGetter(),
            pos,
            blockState,
            random
        );
    }

    @Override
    public void extractQuads(
        final BlockState blockState,
        final Supplier<@Nullable BlockEntity> blockEntitySupplier,
        @Nullable final Direction cullDirection,
        final @Nullable BlockAndTintGetter blockAndTintGetter,
        final BlockPos pos,
        final Consumer<DeconstructedModelPartComponent> pipeline)
    {
        final BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(blockState);
        final RandomSource random = RandomSource.createThreadLocalInstance(blockState.getSeed(pos));

        final List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(
            new SingleBlockBlockAndTintGetter.Builder()
                .withBlockState(blockState)
                .withBlockEntity(blockEntitySupplier)
                .withPos(pos)
                .withSource(blockAndTintGetter)
                .createSingleBlockBlockAndTintGetter(),
            pos,
            blockState,
            random,
            parts
        );
        for (final BlockStateModelPart part : parts)
        {
            for (final BakedQuad quad : part.getQuads(cullDirection))
            {
                pipeline.accept(
                    DeconstructedModelPartComponent.Builder
                        .create(part, quad)
                        .build()
                );
            }
        }
    }


    @Nullable
    public MapCodec<UnbakedCustomModelWrapper<?>> wrapUnbakedModelCodec(final MapCodec<? extends BlockStateModel.Unbaked> platformAgnosticCodec)
    {
        return blockStateModelCodecDelegates.get(platformAgnosticCodec);
    }

    public void registerUnbakedModelCodecWrapping(
        final Identifier location, final MapCodec<? extends BlockStateModel.Unbaked> platformAgnostic,
        final MapCodec<UnbakedCustomModelWrapper<?>> platformSpecific
    ) {
        //Right now DataGen needs both platform type mappers. So lets add it on the coApply.
        this.blockStateModelCodecDelegates.put(platformAgnostic, platformSpecific
            .mapResult(new MapCodec.ResultFunction<>()
            {
                @Override
                public <T> DataResult<UnbakedCustomModelWrapper<?>> apply(final DynamicOps<T> ops, final MapLike<T> input, final DataResult<UnbakedCustomModelWrapper<?>> a)
                {
                    return a;
                }

                @Override
                public <T> RecordBuilder<T> coApply(final DynamicOps<T> ops, final UnbakedCustomModelWrapper<?> input, final RecordBuilder<T> t)
                {
                    t.add("fabric:type", ops.createString(location.toString()));
                    return t;
                }
            })
        );
    }
}
