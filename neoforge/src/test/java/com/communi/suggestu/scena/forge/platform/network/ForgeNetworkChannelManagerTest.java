package com.communi.suggestu.scena.forge.platform.network;

import com.communi.suggestu.scena.core.network.INetworkChannel;
import com.communi.suggestu.scena.core.network.PayloadDirection;
import com.communi.suggestu.scena.core.network.PayloadPhase;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.network.registration.ClientNetworkRegistry;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ForgeNetworkChannelManagerTest {
    @Test
    void registersClientHandlersOnceForEachPhaseAndDirection() {
        final INetworkChannel channel = ForgeNetworkChannelManager.getInstance().create("1", ignored -> {});
        final CustomPacketPayload.Type<TestPayload> playClient = register(channel, "play_client", PayloadPhase.PLAY, PayloadDirection.CLIENTBOUND);
        final CustomPacketPayload.Type<TestPayload> playBoth = register(channel, "play_both", PayloadPhase.PLAY, PayloadDirection.BOTH);
        final CustomPacketPayload.Type<TestPayload> playServer = register(channel, "play_server", PayloadPhase.PLAY, PayloadDirection.SERVERBOUND);
        final CustomPacketPayload.Type<TestPayload> configClient = register(channel, "config_client", PayloadPhase.CONFIG, PayloadDirection.CLIENTBOUND);
        final CustomPacketPayload.Type<TestPayload> configBoth = register(channel, "config_both", PayloadPhase.CONFIG, PayloadDirection.BOTH);
        final CustomPacketPayload.Type<TestPayload> configServer = register(channel, "config_server", PayloadPhase.CONFIG, PayloadDirection.SERVERBOUND);

        ForgeNetworkChannelManager.onRegisterNetworkChannels(new RegisterPayloadHandlersEvent());
        assertDoesNotThrow(() -> ForgeNetworkChannelManager.onRegisterNetworkChannels(new RegisterClientPayloadHandlersEvent()));

        for (final CustomPacketPayload.Type<TestPayload> type : List.of(playClient, playBoth, configClient, configBoth)) {
            assertThrows(UnsupportedOperationException.class, () -> ClientNetworkRegistry.register(type, HandlerThread.NETWORK, (payload, context) -> {}));
        }
        for (final CustomPacketPayload.Type<TestPayload> type : List.of(playServer, configServer)) {
            assertThrows(IllegalArgumentException.class, () -> ClientNetworkRegistry.register(type, HandlerThread.NETWORK, (payload, context) -> {}));
        }
    }

    private static <B extends FriendlyByteBuf> CustomPacketPayload.Type<TestPayload> register(
            final INetworkChannel channel, final String name, final PayloadPhase<B> phase, final PayloadDirection direction) {
        final CustomPacketPayload.Type<TestPayload> type = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("scena_test", name));
        channel.register(type, StreamCodec.unit(new TestPayload(type)), (payload, serverSide, player, executor) -> {}, phase, direction);
        return type;
    }

    private record TestPayload(CustomPacketPayload.Type<TestPayload> type) implements CustomPacketPayload {}
}
