package com.communi.suggestu.scena.forge.platform.client.screens;

import com.communi.suggestu.scena.core.IScenaPlatform;
import com.communi.suggestu.scena.core.client.screens.IScreenManager;
import com.communi.suggestu.scena.forge.platform.ForgeScenaPlatform;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class ForgeScreenManager implements IScreenManager {
    private static final ForgeScreenManager INSTANCE = new ForgeScreenManager();

    public static ForgeScreenManager getInstance() {
        return INSTANCE;
    }

    private final List<Consumer<IMenuRegistrar>> menuRegistrars = Collections.synchronizedList(new ArrayList<>());

    private ForgeScreenManager() {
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

    private void onRegisterEvent(final RegisterEvent registerEvent) {
        if (!ClientRegistries.MENU_SCREEN.equals(registerEvent.getRegistryKey())) {
            return;
        }

        final Registry<MenuScreens.ScreenConstructor<?, ?>> registry = registerEvent.getRegistry(ClientRegistries.MENU_SCREEN);
        if (registry == null) {
            return;
        }

        menuRegistrars.forEach(callback -> callback.accept(new IMenuRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    final MenuType<? extends M> type, final ScreenConstructor<M, U> constructor) {
                final MenuScreens.ScreenConstructor<M, U> factory = constructor::create;
                Registry.register(
                        registry,
                        ResourceKey.create(ClientRegistries.MENU_SCREEN, Objects.requireNonNull(BuiltInRegistries.MENU.getKey(type))),
                        factory
                );
            }
        }));
    }

    @Override
    public void registerMenus(final Consumer<IMenuRegistrar> registrarConsumer) {
        menuRegistrars.add(registrarConsumer);
    }
}
