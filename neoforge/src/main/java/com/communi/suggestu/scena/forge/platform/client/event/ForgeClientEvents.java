package com.communi.suggestu.scena.forge.platform.client.event;

import com.communi.suggestu.scena.core.client.event.*;
import com.communi.suggestu.scena.core.event.IEventEntryPoint;
import com.communi.suggestu.scena.core.event.IGatherTooltipEvent;
import com.communi.suggestu.scena.core.event.Settable;
import com.communi.suggestu.scena.forge.platform.client.model.ForgeModelManager;
import com.communi.suggestu.scena.forge.platform.client.model.unbaked.UnbakedCustomModelWrapper;
import com.communi.suggestu.scena.forge.platform.event.EventBusEventEntryPoint;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

public final class ForgeClientEvents implements IClientEvents {
    private static final ForgeClientEvents INSTANCE = new ForgeClientEvents();

    public static ForgeClientEvents getInstance() {
        return INSTANCE;
    }

    private ForgeClientEvents() {
    }

    @Override
    public IEventEntryPoint<IClientTickStartedEvent> getClientTickStartedEvent() {
        return EventBusEventEntryPoint.forge(ClientTickEvent.Pre.class, (event, handler) -> {
            handler.handle();
        });
    }

    @Override
    public IEventEntryPoint<IDrawHighlightEvent> getDrawHighlightEvent() {
        return EventBusEventEntryPoint.forge(ExtractBlockOutlineRenderStateEvent.class, (event, handler) -> handler.handle(renderer -> event.addCustomRenderer(renderer::render)), EventPriority.HIGHEST);
    }

    @Override
    public IEventEntryPoint<IHudRenderEvent> getHUDRenderEvent() {
        return EventBusEventEntryPoint.forge(RenderHudEvent.Post.class, (event, handler) -> {
            handler.handle(event.getGuiGraphics());
        });
    }

    @Override
    public IEventEntryPoint<IScrollEvent> getScrollEvent() {
        return EventBusEventEntryPoint.forge(InputEvent.MouseScrollingEvent.class, (event, handler) -> {
            event.setCanceled(handler.handle(event.getScrollDeltaY()));
        });
    }

    @Override
    public IEventEntryPoint<IExtractLevelRenderStateEvent> getExtractLevelRenderStateEvent() {
        return EventBusEventEntryPoint.forge(ExtractLevelRenderStateEvent.class, (event, handler) -> {
            handler.handle(
                    event.getRenderState(),
                    event.getLevel(),
                    event.getCamera(),
                    event.getDeltaTracker(),
                    new IExtractLevelRenderStateEvent.IRenderStateStore() {
                        @Override
                        public <T> void write(Identifier state, T value) {
                            event.getRenderState().setRenderData(RenderStateKeys.get(state), value);
                        }
                    }
            );
        });
    }

    @Override
    public IEventEntryPoint<ISubmitCustomGeometryEvent> getSubmitCustomGeometryEvent() {
        return EventBusEventEntryPoint.forge(SubmitCustomGeometryEvent.class, (event, handler) -> {
            handler.handle(
                    event.getSubmitNodeCollector(),
                    event.getPoseStack(),
                    event.getLevelRenderState(),
                    new ISubmitCustomGeometryEvent.IRenderStateStore() {
                        @Override
                        public <T> T read(Identifier identifier) {
                            return event.getLevelRenderState().getRenderData(RenderStateKeys.get(identifier));
                        }
                    }
            );
        });
    }


    @Override
    public IEventEntryPoint<IResourceRegistrationEvent> getResourceRegistrationEvent() {
        return EventBusEventEntryPoint.mod(RegisterColorHandlersEvent.BlockTintSources.class, (event, handler) -> {
            handler.handle();
        });
    }

    @Override
    public IEventEntryPoint<IGatherTooltipEvent> getGatherTooltipEvent() {
        return EventBusEventEntryPoint.forge(ItemTooltipEvent.class, (event, handler) -> handler.handle(
                event.getItemStack(), event.getContext(), event.getFlags(), event.getToolTip()
        ));
    }

    @Override
    public IEventEntryPoint<IGatherTooltipComponentsEvent> getGatherTooltipComponentsEvent() {
        return EventBusEventEntryPoint.forge(RenderTooltipEvent.GatherComponents.class, (event, handler) -> {
            final Settable<Integer> maxWidth = new Settable<>(event::getMaxWidth, event::setMaxWidth);
            final List<TooltipComponent> components = new ArrayList<>();
            if (!handler.gather(event.getItemStack(), event.getScreenWidth(), event.getScreenHeight(), maxWidth, components)) {
                event.setCanceled(true);
            }

            event.getTooltipElements().addAll(
                    components.stream().map(Either::<FormattedText, TooltipComponent>right).toList()
            );
        });
    }

    @Override
    public IEventEntryPoint<IRegisterTextureAtlasesEvent> getRegisterTextureAtlasesEvent()
    {
        return EventBusEventEntryPoint.mod(RegisterTextureAtlasesEvent.class,
            (registerTextureAtlasesEvent, event) -> event.handle(registerTextureAtlasesEvent::register)
        );
    }

    @Override
    public IEventEntryPoint<IRegisterPIPRenderersEvent> getRegisterPIPRenderersEvent()
    {
        return EventBusEventEntryPoint.mod(RegisterPictureInPictureRenderersEvent.class,
            (registerPictureInPictureRenderersEvent, iRegisterPIPRenderersEvent) -> iRegisterPIPRenderersEvent.handle(registerPictureInPictureRenderersEvent::register)
        );
    }

    @Override
    public IEventEntryPoint<IRegisterBlockStateModelEvent> getRegisterBlockStateModelEvent()
    {
        return handler -> handler.handle(new IRegisterBlockStateModelEvent.Registrar() {

            @Override
            public <T extends BlockStateModel.Unbaked> void registerModel(final Identifier location, final MapCodec<T> codec)
            {
                final UnbakedCustomModelWrapper<T> wrapper = new UnbakedCustomModelWrapper<>(codec);

                ForgeModelManager.getInstance().registerUnbakedModelCodecWrapping(
                    location,
                    codec,
                    wrapper.codec()
                );

                Registry.register(
                    NeoForgeClientRegistries.BLOCK_STATE_MODEL_TYPE,
                    location,
                    wrapper.codec()
                );
            }
        });
    }

    @Override
    public IEventEntryPoint<IRegisterItemModelEvent> getRegisterItemModelEvent()
    {
        return EventBusEventEntryPoint.mod(
            RegisterEvent.class,
            (registerEvent, handler) -> {
                if (!ClientRegistries.ITEM_MODEL_TYPE.equals(registerEvent.getRegistryKey())) {
                    return;
                }
                handler.handle(new IRegisterItemModelEvent.Registrar() {
                    @Override
                    public <T extends ItemModel.Unbaked> void registerModel(final Identifier location, final MapCodec<T> codec)
                    {
                        registerEvent.register(ClientRegistries.ITEM_MODEL_TYPE, location, () -> codec);
                    }
                });
            }
        );
    }

    @Override
    public IEventEntryPoint<IRegisterClientReloadListenersEvent> getRegisterClientResourceReloadListenersEvent()
    {
        return EventBusEventEntryPoint.mod(
            AddClientReloadListenersEvent.class,
            (forge, scena) -> {
                scena.handle(forge::addListener);
            }
        );
    }

    @Override
    public IEventEntryPoint<IPostRenderLevelEvent> getPostRenderLevelEvent() {
        return EventBusEventEntryPoint.forge(
                RenderLevelStageEvent.AfterLevel.class,
                (_, scena) -> scena.handle()
        );
    }
}
