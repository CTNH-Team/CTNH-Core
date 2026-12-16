package io.github.cpearl0.ctnhcore.client.ponder;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.data.tags.ItemTags;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.GTNNMultiblocks;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.Mechanical;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.MultiblocksA;

import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterialItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.CTNHPonderTagHelper;
import tech.vixhentx.mcmod.ctnhlib.client.ponder.PonderTagItemGroups;

import static io.github.cpearl0.ctnhcore.registry.CTNHRegistration.REGISTRATE;

public final class CTNHCorePonderTags {

    public static final ResourceLocation MechanicalMultiblock = ResourceLocation.tryBuild(CTNHCore.MODID,
            "mechanical_multiblock");
    public static final ResourceLocation CTNHPonder = ResourceLocation.tryBuild(CTNHCore.MODID, "ctnhponder");
    public static final ResourceLocation Misc = ResourceLocation.tryBuild(CTNHCore.MODID, "misc");

    public static void register(PonderTagRegistrationHelper<ResourceLocation> helper) {
        CTNHPonderTagHelper.registerTag(REGISTRATE, helper, MechanicalMultiblock,
                "Mechanical Multiblock", "机械多方块机器",
                "Ponders on CTNH mechanical multiblock machines", "CTNH机械多方块机器思索")
                .addToIndex()
                .item(Mechanical.MECHANICAL_PRESSOR.getItem(), true, false)
                .register();

        CTNHPonderTagHelper.registerTag(REGISTRATE, helper, CTNHPonder,
                "CTNH Electric Machine", "CTNHCore机器",
                "CTNH Electric Machine Ponders", "CTNHCore机器思索")
                .addToIndex()
                .item(GTItems.COVER_WIRELESS_TRANSMITTER.asItem(), true, false)
                .register();

        CTNHPonderTagHelper.registerTag(REGISTRATE, helper, Misc,
                "Miscellaneous", "杂项",
                "Ponders on odds and ends: game tips and tricks", "杂项思索：游戏技巧")
                .addToIndex()
                .item(GTMaterialItems.TOOL_ITEMS.get(GTMaterials.Iron, GTToolType.WRENCH), true, false)
                .register();

        helper.addToTag(MechanicalMultiblock)
                .add(Mechanical.MECHANICAL_PRESSOR.getId())
                .add(Mechanical.MECHANICAL_MIXER.getId())
                .add(Mechanical.MECHANICAL_CENTRIFUGE.getId())
                .add(Mechanical.MECHANICAL_SIFTER.getId())
                .add(Mechanical.MECHANICAL_LATHE.getId());

        PonderTagItemGroups.addItemTagGroup(helper, Misc, ItemTags.DRUMS);
        PonderTagItemGroups.addItemTagGroup(helper, Misc, CustomTags.CRAFTING_WRENCHES);

        helper.addToTag(CTNHPonder)
                .add(GTMultiMachines.COKE_OVEN.getId())
                .add(GTMultiMachines.DISTILLATION_TOWER.getId())
                .add(GCYMMachines.LARGE_DISTILLERY.getId())
                .add(GTMultiMachines.CLEANROOM.getId())
                .add(GTMultiMachines.ASSEMBLY_LINE.getId())
                .add(GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.getId())
                .add(GTResearchMachines.NETWORK_SWITCH.getId())
                .add(GTNNMultiblocks.NEUTRON_ACTIVATOR.getId())
                .add(GTNNMultiblocks.CHEMICAL_PLANT.getId())
                .add(MultiblocksA.VOID_MINER.getId())
                .add(MultiblocksA.MEADOW.getId());

        CTNHCore.LOGGER.info("Ponder tags initialized");
    }
}
