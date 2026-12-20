package io.github.cpearl0.ctnhcore.client.ponder;

import io.github.cpearl0.ctnhcore.CTNHCore;

import com.gregtechceu.gtceu.GTCEu;

import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class CTNHCorePonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return CTNHCore.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        if (GTCEu.isDataGen()) {
            PonderSpeedKeys.registerLang();
        }
        CTNHCorePonderScenes.register(helper);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        CTNHCorePonderTags.register(helper);
    }
}
