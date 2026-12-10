package io.github.cpearl0.ctnhcore.common.network;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.common.item.ArkOfHomoCombat;

import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ArkOfHomoNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            CTNHCore.id("ark_of_homo"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ArkOfHomoNetwork() {}

    public enum Action {
        ATTACK,
        RELEASE,
        CANCEL,
        USE,
        USE_FORWARD
    }

    private record Input(Action action) {}

    public static void register() {
        CHANNEL.messageBuilder(Input.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((input, buffer) -> buffer.writeEnum(input.action()))
                .decoder(buffer -> new Input(buffer.readEnum(Action.class)))
                .consumerMainThread((input, context) -> {
                    var player = context.get().getSender();
                    if (player != null) ArkOfHomoCombat.handleInput(player, input.action());
                })
                .add();
    }

    public static void send(Action action) {
        CHANNEL.sendToServer(new Input(action));
    }
}
