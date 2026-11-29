package io.github.cpearl0.ctnhcore.client;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.common.item.ArkOfHomoItem;
import io.github.cpearl0.ctnhcore.common.network.ArkOfHomoNetwork;
import io.github.cpearl0.ctnhcore.common.network.ArkOfHomoNetwork.Action;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CTNHCore.MODID, value = Dist.CLIENT)
public final class ArkOfHomoInput {

    private static LocalPlayer player;
    private static int attackSlot = -1;
    private static boolean useDown;

    private ArkOfHomoInput() {}

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft client = Minecraft.getInstance();
        updateKeys(client);
        if (!canFight(client) || event.getHand() != InteractionHand.MAIN_HAND) return;

        if (event.isAttack()) {
            if (attackSlot < 0 && (client.hitResult == null || client.hitResult.getType() == HitResult.Type.BLOCK)) {
                return;
            }
            cancelVanilla(event);
            if (attackSlot < 0) {
                attackSlot = player.getInventory().selected;
                ArkOfHomoNetwork.send(Action.ATTACK);
            }
        } else if (event.isUseItem()) {
            cancelVanilla(event);
            if (!useDown) {
                useDown = true;
                ArkOfHomoNetwork.send(client.options.keyUp.isDown() ? Action.USE_FORWARD : Action.USE);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) updateKeys(Minecraft.getInstance());
    }

    private static void updateKeys(Minecraft client) {
        if (player != client.player) {
            player = client.player;
            attackSlot = -1;
            useDown = false;
        }
        if (!client.options.keyUse.isDown()) useDown = false;
        if (attackSlot < 0 || client.getConnection() == null) return;

        if (!canFight(client) || player.getInventory().selected != attackSlot) {
            ArkOfHomoNetwork.send(Action.CANCEL);
        } else if (!client.options.keyAttack.isDown()) {
            ArkOfHomoNetwork.send(Action.RELEASE);
        } else {
            return;
        }
        attackSlot = -1;
    }

    private static boolean canFight(Minecraft client) {
        return player != null && client.screen == null && client.mouseHandler.isMouseGrabbed() &&
                player.isAlive() && !player.isSpectator() && !player.isShiftKeyDown() &&
                player.getMainHandItem().getItem() instanceof ArkOfHomoItem;
    }

    private static void cancelVanilla(InputEvent.InteractionKeyMappingTriggered event) {
        event.setCanceled(true);
        event.setSwingHand(false);
    }
}
