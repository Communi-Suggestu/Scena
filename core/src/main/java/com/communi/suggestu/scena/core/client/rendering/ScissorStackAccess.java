package com.communi.suggestu.scena.core.client.rendering;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;

import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Access to the scissor stack of a {@link GuiGraphicsExtractor}.
 * <p>
 * Since MC 26.4 the scissor stack is a private nested class, so it cannot be referenced
 * (nor shadowed) at compile time; the current scissor rectangle is therefore resolved
 * reflectively with cached handles.
 */
public final class ScissorStackAccess {

    private static final Field STACK_FIELD;
    private static final Method PEEK_METHOD;

    static {
        try {
            final var stackClass = Class.forName("net.minecraft.client.gui.GuiGraphicsExtractor$ScissorStack");
            STACK_FIELD = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
            STACK_FIELD.setAccessible(true);
            PEEK_METHOD = stackClass.getDeclaredMethod("peek");
            PEEK_METHOD.setAccessible(true);
        } catch (final ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private ScissorStackAccess() {
    }

    /**
     * Returns the scissor rectangle on top of the stack of the given extractor, or {@code null} if
     * the stack is empty.
     * <p>
     * The parameter is untyped on purpose: mixin classes are not compiled as subtypes of their
     * target, so they pass themselves as {@code Object}.
     *
     * @param graphics The extractor whose scissor stack is queried.
     * @return The current scissor rectangle.
     */
    public static @Nullable ScreenRectangle peek(final Object graphics) {
        try {
            return (ScreenRectangle) PEEK_METHOD.invoke(STACK_FIELD.get(graphics));
        } catch (final ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
