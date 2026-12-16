package com.communi.suggestu.scena.fabric.platform.client.events;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.resources.Identifier;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class RenderStateKeys {
    private static final ConcurrentMap<Identifier, RenderStateDataKey<?>> KEYS = new ConcurrentHashMap<>();

    private RenderStateKeys() {}

    @SuppressWarnings("unchecked")
    static <T> RenderStateDataKey<T> get(final Identifier id) {
        return (RenderStateDataKey<T>) KEYS.computeIfAbsent(id, key -> RenderStateDataKey.create(key::toString));
    }
}
