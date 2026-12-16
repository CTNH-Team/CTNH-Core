package io.github.cpearl0.ctnhcore.client.ponder;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.AssemblyLine;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.ChemicalPlant;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.Cleanroom;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.CokeOven;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.ComputationNetwork;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.DistillationTower;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.NeutronActivator;
import io.github.cpearl0.ctnhcore.client.ponder.Electric.VoidMiner;
import io.github.cpearl0.ctnhcore.client.ponder.Kinetic.*;
import io.github.cpearl0.ctnhcore.client.ponder.Misc.Drum;
import io.github.cpearl0.ctnhcore.client.ponder.Misc.WrenchUsage;
import io.github.cpearl0.ctnhcore.client.ponder.example.ChemicalReactorUi;
import io.github.cpearl0.ctnhcore.data.tags.ItemTags;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.GTNNMultiblocks;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.MultiblocksA;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterialItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.CTNHPonderItemTags;

import java.util.List;

public final class CTNHCorePonderScenes {

    private CTNHCorePonderScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(MultiblocksA.MEADOW.getId())
                .addStoryBoard("meadow/common", Meadow::Common, CTNHCorePonderTags.CTNHPonder);;
        CTNHPonderItemTags.forItemTags(helper, GTMachines.STEEL_DRUM.getId(), List.of(ItemTags.DRUMS))
                .addStoryBoard("drum/common", Drum::Common, CTNHCorePonderTags.Misc);

        helper.forComponents(GTMultiMachines.COKE_OVEN.getId())
                .addStoryBoard("coke_oven/common", CokeOven::Common, CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTMultiMachines.DISTILLATION_TOWER.getId())
                .addStoryBoard("distillation_tower/building", DistillationTower::building,
                        CTNHCorePonderTags.CTNHPonder)
                .addStoryBoard("distillation_tower/operation", DistillationTower::operation,
                        CTNHCorePonderTags.CTNHPonder);
        helper.forComponents(GTMultiMachines.DISTILLATION_TOWER.getId(), GCYMMachines.LARGE_DISTILLERY.getId())
                .addStoryBoard("large_distillery/building", DistillationTower::largeDistillery,
                        CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTMultiMachines.CLEANROOM.getId())
                .addStoryBoard("cleanroom/building", Cleanroom::building, CTNHCorePonderTags.CTNHPonder)
                .addStoryBoard("cleanroom/operation", Cleanroom::operation, CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(MultiblocksA.VOID_MINER.getId())
                .addStoryBoard("void_miner", VoidMiner::common, CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTMachines.CHEMICAL_REACTOR[GTValues.LV].getId())
                .addStoryBoard("chemical_reactor_ui/common", ChemicalReactorUi::Common,
                        CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.getId())
                .addStoryBoard("computation/hpca_building", ComputationNetwork::hpcaBasics,
                        CTNHCorePonderTags.CTNHPonder)
                .addStoryBoard("computation/computation_optical_fiber", ComputationNetwork::opticalFiber,
                        CTNHCorePonderTags.CTNHPonder);
        helper.forComponents(GTResearchMachines.NETWORK_SWITCH.getId())
                .addStoryBoard("computation/computation_network_switch", ComputationNetwork::switchBasics,
                        CTNHCorePonderTags.CTNHPonder);
        helper.forComponents(GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.getId(),
                GTResearchMachines.NETWORK_SWITCH.getId())
                .addStoryBoard("computation/computation_network_bridge", ComputationNetwork::bridge,
                        CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTMultiMachines.ASSEMBLY_LINE.getId())
                .addStoryBoard("assembly_line/common", AssemblyLine::Basics, CTNHCorePonderTags.CTNHPonder)
                .addStoryBoard("assembly_line/ae_automation", AssemblyLine::AeAutomation,
                        CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTNNMultiblocks.NEUTRON_ACTIVATOR.getId())
                .addStoryBoard("neutron_activator/common", NeutronActivator::Common, CTNHCorePonderTags.CTNHPonder);

        helper.forComponents(GTNNMultiblocks.CHEMICAL_PLANT.getId())
                .addStoryBoard("chemical_plant/common", ChemicalPlant::Common, CTNHCorePonderTags.CTNHPonder);

        CTNHPonderItemTags
                .forItemTags(helper, GTMaterialItems.TOOL_ITEMS.get(GTMaterials.Iron, GTToolType.WRENCH).getId(),
                        List.of(CustomTags.CRAFTING_WRENCHES))
                .addStoryBoard("wrench/common", WrenchUsage::Common, CTNHCorePonderTags.Misc);

        helper.forComponents(ResourceLocation.fromNamespaceAndPath("jackseconomy", "mechanical_exporter"))
                .addStoryBoard("mechanicalexporter/common", MechanicalExporter::Common, CTNHCorePonderTags.CTNHPonder);

        CTNHCore.LOGGER.info("Ponder scenes initialized");
    }
}
