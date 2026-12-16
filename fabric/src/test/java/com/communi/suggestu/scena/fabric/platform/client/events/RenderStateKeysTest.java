package com.communi.suggestu.scena.fabric.platform.client.events;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class RenderStateKeysTest {
    @Test
    void equalIdentifiersReuseKeyAndDifferentIdentifiersRemainSeparate() {
        var first = Identifier.fromNamespaceAndPath("test", "first");
        var same = Identifier.fromNamespaceAndPath("test", "first");
        var other = Identifier.fromNamespaceAndPath("test", "other");

        assertSame(RenderStateKeys.get(first), RenderStateKeys.get(same));
        assertNotSame(RenderStateKeys.get(first), RenderStateKeys.get(other));
    }
}
