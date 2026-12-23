package com.communi.suggestu.scena.forge.platform.client.screens;

import com.communi.suggestu.scena.core.client.screens.IScreenManager;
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

import java.util.Objects;
import java.util.function.Consumer;

public final class ForgeScreenManager implements IScreenManager {
    private static final ForgeScreenManager INSTANCE = new ForgeScreenManager();

    public static ForgeScreenManager getInstance() {
        return INSTANCE;
    }

    private ForgeScreenManager() {
    }

    @Override
    public void registerMenus(final Consumer<IMenuRegistrar> registrarConsumer) {
        registrarConsumer.accept(new IMenuRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    final MenuType<? extends M> type, final ScreenConstructor<M, U> constructor) {
                final MenuScreens.ScreenConstructor<M, U> factory = constructor::create;
                Registry.register(
                    BuiltInClientRegistries.MENU_SCREEN,
                    ResourceKey.create(ClientRegistries.MENU_SCREEN, Objects.requireNonNull(BuiltInRegistries.MENU.getKey(type))),
                    factory
                );
            }
        });
    }
}
