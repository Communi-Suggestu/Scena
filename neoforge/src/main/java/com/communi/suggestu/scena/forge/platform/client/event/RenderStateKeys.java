package com.communi.suggestu.scena.forge.platform.client.event;

import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class RenderStateKeys {
    private static final ConcurrentMap<Identifier, ContextKey<?>> KEYS = new ConcurrentHashMap<>();

    private RenderStateKeys() {}

    @SuppressWarnings("unchecked")
    static <T> ContextKey<T> get(final Identifier id) {
        return (ContextKey<T>) KEYS.computeIfAbsent(id, ContextKey::new);
    }
}
