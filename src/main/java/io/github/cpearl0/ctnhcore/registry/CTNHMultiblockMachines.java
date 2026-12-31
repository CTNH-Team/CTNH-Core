package io.github.cpearl0.ctnhcore.registry;

import io.github.cpearl0.ctnhcore.common.machine.multiblock.AlfheimPortalMachine;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.*;

import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.resources.ResourceLocation;

import com.ironsword.gtportal.common.data.GTPBlocks;
import vazkii.botania.common.block.BotaniaBlocks;

import static io.github.cpearl0.ctnhcore.registry.CTNHRegistration.REGISTRATE;

public class CTNHMultiblockMachines {

    static {
        REGISTRATE.creativeModeTab(() -> CTNHCreativeModeTabs.MACHINE);
    }

    public static final MultiblockMachineDefinition ALFHEIM_PORTAL_CONTROLLER = REGISTRATE
            .multiblock("alfheim_portal_controller", AlfheimPortalMachine::new)
            .cnLangValue("亚尔夫海姆传送门主控")
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(false)
            .allowFlip(false)
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .tooltips(AlfheimPortalMachine.hint.translate())
            .pattern(definition -> FactoryBlockPattern.start()
                    .aisle("LE@EL", "L###L", "L###L", "L###L", "LLLLL")
                    .where("@", Predicates.controller(Predicates.blocks(definition.get())))
                    .where("L", Predicates.blocks(BotaniaBlocks.livingwoodLogGlimmering))
                    .where("E", Predicates.blocks(BotaniaBlocks.livingwoodLogGlimmering)
                            .or(Predicates.abilities(PartAbility.INPUT_ENERGY).setExactLimit(1)))
                    .where("#", Predicates.air().or(Predicates.blocks(GTPBlocks.EMPTY_PORTAL_BLOCK.get())))
                    .build())
            .workableCasingModel(ResourceLocation.fromNamespaceAndPath("botania", "block/glimmering_livingwood_log"),
                    ResourceLocation.fromNamespaceAndPath("gtportal",
                            "block/single_dimensional_portal_controller_overlay"))
            .register();

    public static void init() {
        MultiblocksA.init();
        MultiblocksB.init();
        CTNHRoboticAssemblyLine.init();
        MultiblocksC.init();
        GTNNMultiblocks.init();
        Mechanical.init();
    }
}
