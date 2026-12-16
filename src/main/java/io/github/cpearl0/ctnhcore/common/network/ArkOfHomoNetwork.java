package io.github.cpearl0.ctnhcore.common.network;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.client.renderer.ArkOfHomoFxClient;
import io.github.cpearl0.ctnhcore.common.item.ArkOfHomoCombat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ArkOfHomoNetwork {

    private static final String VERSION = "2";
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

    /** Visual beats emitted by the server so every nearby client sees the same choreography. */
    public enum FxEvent {
        SLASH,
        THROW,
        BLADE,
        BLADE_END,
        SNAP,
        PARRY,
        PARRY_SUCCESS,
        BLOCK,
        RIFT
    }

    private record Input(Action action) {}

    /** Position is world-space. Direction is a unit aim vector, or the raw start-to-end delta for RIFT. */
    public record Fx(FxEvent event, int playerId, double x, double y, double z, float dx, float dy, float dz,
                     int data) {

        public Vec3 position() {
            return new Vec3(x, y, z);
        }

        public Vec3 direction() {
            return new Vec3(dx, dy, dz);
        }
    }

    public static void register() {
        CHANNEL.messageBuilder(Input.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((input, buffer) -> buffer.writeEnum(input.action()))
                .decoder(buffer -> new Input(buffer.readEnum(Action.class)))
                .consumerMainThread((input, context) -> {
                    var player = context.get().getSender();
                    if (player != null) ArkOfHomoCombat.handleInput(player, input.action());
                })
                .add();
        CHANNEL.messageBuilder(Fx.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((fx, buffer) -> {
                    buffer.writeEnum(fx.event());
                    buffer.writeVarInt(fx.playerId());
                    buffer.writeDouble(fx.x());
                    buffer.writeDouble(fx.y());
                    buffer.writeDouble(fx.z());
                    buffer.writeFloat(fx.dx());
                    buffer.writeFloat(fx.dy());
                    buffer.writeFloat(fx.dz());
                    buffer.writeVarInt(fx.data());
                })
                .decoder(buffer -> new Fx(buffer.readEnum(FxEvent.class), buffer.readVarInt(), buffer.readDouble(),
                        buffer.readDouble(), buffer.readDouble(), buffer.readFloat(), buffer.readFloat(),
                        buffer.readFloat(), buffer.readVarInt()))
                .consumerMainThread((fx, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> ArkOfHomoFxClient.handle(fx)))
                .add();
    }

    public static void send(Action action) {
        CHANNEL.sendToServer(new Input(action));
    }

    public static void sendFx(ServerPlayer player, FxEvent event, Vec3 position, Vec3 direction, int data) {
        Fx fx = new Fx(event, player.getId(), position.x, position.y, position.z,
                (float) direction.x, (float) direction.y, (float) direction.z, data);
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), fx);
    }
}
