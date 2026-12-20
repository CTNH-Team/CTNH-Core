/*
 * Ported from BetterPonder (https://github.com/minecraftgive/BetterPonder_MOD)
 * Original author: Nothing · LGPL-3.0
 */
package io.github.cpearl0.ctnhcore.mixin.ponder;

import io.github.cpearl0.ctnhcore.client.ponder.PonderSpeedKeys;

import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PonderUI.class)
public class PonderUISpeederMixin implements PonderSpeedKeys.Controller {

    @Unique
    private static final int CTNHCORE_MAX_SPEED_LEVEL = 10;

    @Unique
    private static final int CTNHCORE_TEXT_IDLE = 0x888888;

    @Unique
    private static final int CTNHCORE_TEXT_ACTIVE = 0x00FF00;

    @Unique
    private static final int CTNHCORE_HINT_COLOR = 0xAAAAAA;

    @Unique
    private static final int CTNHCORE_HINT_GAP = 10;

    @Unique
    private int ctnhcore$speedLevel = 1;

    @Override
    public void ctnhcore$changeSpeed(int delta) {
        ctnhcore$speedLevel = delta == 0 ? 1 : Mth.clamp(ctnhcore$speedLevel + delta, 1, CTNHCORE_MAX_SPEED_LEVEL);
    }

    // Screen.tick is remapped in production, but PonderScene.tick keeps its name.
    @Inject(
            method = "tick()V",
            at = @At(
                     value = "INVOKE",
                     target = "Lnet/createmod/ponder/foundation/PonderScene;tick()V",
                     ordinal = 0,
                     remap = false),
            require = 1)
    private void ctnhcore$speedUpActiveScene(CallbackInfo ci) {
        int extraTicks = ctnhcore$speedLevel - 1;
        if (extraTicks <= 0) {
            return;
        }
        PonderScene scene = ((PonderUI) (Object) this).getActiveScene();
        for (int i = 0; i < extraTicks; i++) {
            scene.tick();
        }
    }

    @Inject(method = "renderWidgets", at = @At("TAIL"), remap = false)
    private void ctnhcore$renderSpeedIndicator(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks,
                                               CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        String levelText = ctnhcore$speedLevel + "x";
        int centerX = minecraft.getWindow().getGuiScaledWidth() / 2;
        int y = minecraft.getWindow().getGuiScaledHeight() - 21 - 60;
        int color = ctnhcore$speedLevel == 1 ? CTNHCORE_TEXT_IDLE : CTNHCORE_TEXT_ACTIVE;
        int levelHalf = font.width(levelText) / 2;

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);
        graphics.drawCenteredString(font, levelText, centerX, y, color);
        int offset = levelHalf + CTNHCORE_HINT_GAP;
        if (!PonderSpeedKeys.SLOWER.isUnbound()) {
            String slower = PonderSpeedKeys.SLOWER.getTranslatedKeyMessage().getString() + "-";
            graphics.drawString(font, slower, centerX - offset - font.width(slower), y, CTNHCORE_HINT_COLOR, false);
        }
        if (!PonderSpeedKeys.FASTER.isUnbound()) {
            String faster = PonderSpeedKeys.FASTER.getTranslatedKeyMessage().getString() + "+";
            graphics.drawString(font, faster, centerX + offset, y, CTNHCORE_HINT_COLOR, false);
        }
        graphics.pose().popPose();
    }
}
