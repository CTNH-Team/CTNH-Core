/*
 * Back navigation ported from BetterPonder (https://github.com/minecraftgive/BetterPonder_MOD)
 * Original author: Nothing · LGPL-3.0
 */
package io.github.cpearl0.ctnhcore.client.ponder;

import io.github.cpearl0.ctnhcore.CTNHCore;

import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

import static io.github.cpearl0.ctnhcore.registry.CTNHRegistration.REGISTRATE;

@Mod.EventBusSubscriber(modid = CTNHCore.MODID, value = Dist.CLIENT)
public final class PonderSpeedKeys {

    private static final String CATEGORY = "key.categories.ctnhcore.ponder";
    public static final KeyMapping FASTER = mapping("faster", GLFW.GLFW_KEY_C);
    public static final KeyMapping SLOWER = mapping("slower", GLFW.GLFW_KEY_X);
    public static final KeyMapping RESET = mapping("reset", GLFW.GLFW_KEY_Z);
    private static final Set<InputConstants.Key> HELD = new HashSet<>();

    public interface Controller {

        void ctnhcore$changeSpeed(int delta);
    }

    private static KeyMapping mapping(String name, int key) {
        return new KeyMapping("key.ctnhcore.ponder." + name, KeyConflictContext.GUI,
                InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    static void registerLang() {
        REGISTRATE.genLang(CATEGORY, "CTNH Ponder", "CTNH 思索");
        REGISTRATE.genLang(FASTER.getName(), "Increase playback speed", "加快思索播放速度");
        REGISTRATE.genLang(SLOWER.getName(), "Decrease playback speed", "减慢思索播放速度");
        REGISTRATE.genLang(RESET.getName(), "Reset playback speed", "重置思索播放速度");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void keyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (event.getScreen() instanceof PonderUI screen) {
            press(screen, InputConstants.getKey(event.getKeyCode(), event.getScanCode()), event);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof PonderUI screen) {
            press(screen, InputConstants.Type.MOUSE.getOrCreate(event.getButton()), event);
        }
    }

    private static void press(PonderUI screen, InputConstants.Key key, ScreenEvent event) {
        if (HELD.contains(key)) {
            event.setCanceled(true);
            return;
        }
        int delta;
        if (FASTER.isActiveAndMatches(key)) {
            delta = 1;
        } else if (SLOWER.isActiveAndMatches(key)) {
            delta = -1;
        } else if (RESET.isActiveAndMatches(key)) {
            delta = 0;
        } else {
            return;
        }
        event.setCanceled(true);
        if (key.getType() != InputConstants.Type.MOUSE) {
            HELD.add(key);
        }
        ((Controller) screen).ctnhcore$changeSpeed(delta);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void keyReleased(ScreenEvent.KeyReleased.Pre event) {
        if (event.getScreen() instanceof PonderUI &&
                HELD.remove(InputConstants.getKey(event.getKeyCode(), event.getScanCode()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof PonderUI) {
            HELD.clear();
        }
    }

    @SubscribeEvent
    public static void back(ScreenEvent.KeyPressed.Pre event) {
        if (event.getScreen() instanceof PonderUI screen && event.getKeyCode() == GLFW.GLFW_KEY_B) {
            event.setCanceled(true);
            ScreenOpener.openPreviousScreen(screen, null);
        }
    }
}
