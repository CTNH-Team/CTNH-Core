package io.github.cpearl0.ctnhcore.registry.machines.multiblock;

import io.github.cpearl0.ctnhcore.common.machine.multiblock.electric.RoboticAssemblyLineMachine;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine;
import com.gregtechceu.gtceu.config.ConfigHolder;

import com.lowdragmc.lowdraglib.utils.BlockInfo;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import com.mo_guang.ctpp.registry.CTPPMachines;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltSlope;

import java.util.Arrays;
import java.util.Objects;
import java.util.stream.IntStream;

import static com.gregtechceu.gtceu.api.pattern.Predicates.*;
import static com.gregtechceu.gtceu.api.pattern.util.RelativeDirection.*;
import static com.gregtechceu.gtceu.common.data.GTBlocks.*;
import static io.github.cpearl0.ctnhcore.registry.CTNHRegistration.REGISTRATE;

public final class CTNHRoboticAssemblyLine {

    public static final MultiblockMachineDefinition ROBOTIC_ASSEMBLY_LINE = REGISTRATE
            .multiblock("robotic_assembly_line", RoboticAssemblyLineMachine::new)
            .cnLangValue("机械臂装配线")
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(false)
            .recipeType(GTRecipeTypes.ASSEMBLY_LINE_RECIPES)
            .alwaysTryModifyRecipe(true)
            .recipeModifiers(GTRecipeModifiers.DEFAULT_ENVIRONMENT_REQUIREMENT, GTRecipeModifiers.OC_NON_PERFECT,
                    RoboticAssemblyLineMachine::armSpeed)
            .tooltips(RoboticAssemblyLineMachine.layout.translate(), RoboticAssemblyLineMachine.speed.translate())
            .appearanceBlock(CASING_TUNGSTENSTEEL_ROBUST)
            .pattern(definition -> FactoryBlockPattern.start(BACK, UP, RIGHT)
                    .aisle("EEEEE", "RRRRR", "RGRGR", "RGRGR", " RRR ", "     ")
                    .aisle("RRRRR", "D...R", "S...R", "R...R", " CCC ", "     ")
                    .aisle("RRRRR", "RRRRR", "RGRGR", "RGRGR", "RRRRR", " RRR ")
                    .aisle("FRRRR", "IABAR", "L...L", "L...L", "RU.UR", " GCG ").setRepeatable(4, 16)
                    .aisle("RRRRR", "RRORR", "RGRGR", "RGRGR", "RRRRR", " RRR ")
                    .where('S', controller(blocks(definition.getBlock())))
                    .where('R', blocks(CASING_TUNGSTENSTEEL_ROBUST.get()))
                    .where('E', blocks(CASING_TUNGSTENSTEEL_ROBUST.get())
                            .or(abilities(PartAbility.INPUT_ENERGY).setMinGlobalLimited(1).setMaxGlobalLimited(2)))
                    .where('G', blocks(CASING_GRATE.get()))
                    .where('D', ConfigHolder.INSTANCE.machines.enableResearch ?
                            abilities(PartAbility.DATA_ACCESS, PartAbility.OPTICAL_DATA_RECEPTION).setExactLimit(1) :
                            blocks(CASING_TUNGSTENSTEEL_ROBUST.get()))
                    .where('C', blocks(CASING_ASSEMBLY_CONTROL.get()))
                    .where('L', blocks(CASING_LAMINATED_GLASS.get()))
                    .where('I', abilities(PartAbility.IMPORT_ITEMS))
                    .where('O', abilities(PartAbility.EXPORT_ITEMS))
                    .where('F', blocks(CASING_TUNGSTENSTEEL_ROBUST.get()).or(fluidInputs()))
                    .where('A', arms(Direction.UP))
                    // Keep the ceiling pose first for previews. The GT terminal places arms upright.
                    .where('U', arms(Direction.DOWN).or(arms(Direction.UP)))
                    .where('B', conveyor())
                    .where('.', air())
                    .build())
            .shapeInfos(definition -> IntStream.rangeClosed(4, 16).mapToObj(count -> {
                // GT resets horizontal facing during preview generation. Restore the belt and its two shafts.
                var blocks = definition.getPatternFactory().get().getPreview(new int[] { 1, 1, 1, count, 1 });
                for (int i = 0; i < count; i++) {
                    blocks[i + 3][1][2] = BlockInfo.fromBlockState(RoboticAssemblyLineMachine.beltSegment(
                            AllBlocks.BELT.getDefaultState(), Direction.EAST, i, count));
                }
                return new MultiblockShapeInfo(blocks);
            }).toList())
            .partSorter(AssemblyLineMachine::partSorter)
            .workableCasingModel(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                    GTCEu.id("block/multiblock/assembly_line"))
            .register();

    private static TraceabilityPredicate fluidInputs() {
        if (ConfigHolder.INSTANCE.machines.orderedAssemblyLineFluids) {
            return abilities(PartAbility.IMPORT_FLUIDS_1X).setMaxGlobalLimited(4).setPreviewCount(4);
        }
        return abilities(PartAbility.IMPORT_FLUIDS_1X, PartAbility.IMPORT_FLUIDS_MULTI).setPreviewCount(4);
    }

    private static TraceabilityPredicate arms(Direction facing) {
        return states(Arrays.stream(CTPPMachines.ELECTRIC_ARM).filter(Objects::nonNull)
                .map(def -> def.getBlock().defaultBlockState().setValue(RotationState.Y_AXIS.property, facing))
                .toArray(BlockState[]::new));
    }

    private static TraceabilityPredicate conveyor() {
        return new TraceabilityPredicate(state -> {
            var belt = state.getBlockState();
            if (!AllBlocks.BELT.has(belt) || belt.getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL) return false;
            var facing = belt.getValue(BeltBlock.HORIZONTAL_FACING);
            var controller = state.getController();
            if (controller == null) return false;
            Direction axis = controller.self().getFrontFacing().getClockWise();
            var part = belt.getValue(BeltBlock.PART);
            // Older terminal builds left every segment as START. Repair those on formation.
            if (part == BeltPart.START && terminalNeighbour(state.getOffsetState(axis)) &&
                    terminalNeighbour(state.getOffsetState(axis.getOpposite())))
                return true;
            if (facing.getAxis() != axis.getAxis()) return false;
            // Both belt placement directions are valid. Only the two outer shafts may terminate the belt.
            return (part == BeltPart.START) == !AllBlocks.BELT.has(state.getOffsetState(facing.getOpposite())) &&
                    (part == BeltPart.END) == !AllBlocks.BELT.has(state.getOffsetState(facing));
        }, () -> new BlockInfo[] { BlockInfo.fromBlockState(AllBlocks.BELT.getDefaultState()
                .setValue(BeltBlock.HORIZONTAL_FACING, Direction.EAST).setValue(BeltBlock.PART, BeltPart.MIDDLE)) });
    }

    private static boolean terminalNeighbour(BlockState state) {
        return !AllBlocks.BELT.has(state) || state.getValue(BeltBlock.PART) == BeltPart.START;
    }

    public static void init() {}
}
