package io.github.cpearl0.ctnhcore.client.ponder.Electric;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraftforge.fluids.FluidStack;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.ui.MachineUI;

public final class DistillationTower {

    private static final BlockPos CONTROLLER = new BlockPos(2, 1, 1);
    private static final BlockPos FLUID_INPUT = new BlockPos(3, 1, 1);
    private static final BlockPos ITEM_OUTPUT = new BlockPos(1, 1, 1);
    private static final BlockPos ENERGY_INPUT = new BlockPos(2, 1, 3);
    private static final BlockPos MAINTENANCE = new BlockPos(1, 1, 3);
    private static final int FIRST_OUTPUT_Y = 2;
    private static final int TOP_Y = 5;

    private DistillationTower() {}

    public static void building(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("distillation_tower_building", "Building a Distillation Tower", "搭建蒸馏塔",
                "Distillation Tower Construction", "蒸馏塔搭建");
        scene.init5x5(util);
        scene.scaleSceneView(0.75f);
        scene.idle(15);

        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 1, 3), Direction.UP);
        scene.showText(135,
                "Build a solid 3-by-3 base of Clean Stainless Steel Casings. Put the controller in the middle of the front edge.",
                "用洁净不锈钢机械方块铺满 3×3 的底层，主方块放在正面边缘的中央。")
                .pointAt(util.vector().blockSurface(CONTROLLER, Direction.NORTH)).attachKeyFrame();
        scene.idle(145);

        scene.overlay().showOutline(PonderPalette.BLUE, FLUID_INPUT, util.select().position(FLUID_INPUT), 150);
        scene.overlay().showOutline(PonderPalette.GREEN, ITEM_OUTPUT, util.select().position(ITEM_OUTPUT), 150);
        scene.showText(150,
                "Put exactly one Fluid Input Hatch in the base. If a recipe also makes items, add one Output Bus here.",
                "底层必须装一个流体输入仓。如果配方还会产出物品，就在底层再装一个输出总线。")
                .pointAt(util.vector().blockSurface(FLUID_INPUT, Direction.NORTH)).attachKeyFrame();
        scene.idle(160);

        scene.rotateCameraY(180);
        scene.idle(40);
        scene.overlay().showOutline(PonderPalette.BLUE, ENERGY_INPUT, util.select().position(ENERGY_INPUT), 155);
        scene.overlay().showOutline(PonderPalette.GREEN, MAINTENANCE, util.select().position(MAINTENANCE), 155);
        scene.showText(155,
                "Install one or two Energy Hatches in the base. The tower requires exactly one Maintenance Hatch; put it in the base as shown.",
                "底层装一到两个能源仓。蒸馏塔还必须装且只能装一个维护仓，按图放在底层即可。")
                .pointAt(util.vector().blockSurface(ENERGY_INPUT, Direction.SOUTH)).attachKeyFrame();
        scene.idle(165);
        scene.rotateCameraY(-180);
        scene.idle(40);

        scene.world().showSection(util.select().fromTo(1, FIRST_OUTPUT_Y, 1, 3, FIRST_OUTPUT_Y, 3), Direction.DOWN);
        scene.showText(155,
                "Build a 3-by-3 ring above the base. Leave the center of each middle layer empty. The tower can be 3 to 13 blocks tall.",
                "在底层上方围出 3×3 的塔身，每层中央留空。蒸馏塔总高可以是 3 到 13 格。")
                .pointAt(util.vector().topOf(2, FIRST_OUTPUT_Y, 2)).attachKeyFrame();
        scene.idle(75);
        for (int y = FIRST_OUTPUT_Y + 1; y < TOP_Y; y++) {
            scene.world().showSection(util.select().fromTo(1, y, 1, 3, y, 3), Direction.DOWN);
            scene.idle(12);
        }
        scene.idle(66);

        scene.world().showSection(util.select().fromTo(1, TOP_Y, 1, 3, TOP_Y, 3), Direction.DOWN);
        scene.showText(155,
                "Fill in the roof, including its center. Use at most one single-tank Fluid Output Hatch on each layer above the base, including the roof.",
                "在塔顶铺满一层，中央也要封住。底层以上每层最多装一个单槽流体输出仓，塔顶也能装。")
                .pointAt(util.vector().blockSurface(outlet(TOP_Y), Direction.NORTH)).attachKeyFrame();
        scene.idle(165);

        scene.overlay().showOutline(PonderPalette.GREEN, "distillation_outlets",
                util.select().fromTo(outlet(FIRST_OUTPUT_Y), outlet(TOP_Y)), 150);
        scene.showText(150,
                "You need at least one output hatch to form the tower. This five-block tower has four output layers for Oil.",
                "至少要装一个流体输出仓才能成型。示例塔高 5 格，四个输出层正好收齐石油蒸馏的产物。")
                .pointAt(util.vector().blockSurface(outlet(FIRST_OUTPUT_Y), Direction.NORTH)).attachKeyFrame();
        scene.idle(160);
        scene.markAsFinished();
    }

    public static void operation(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("distillation_tower_operation", "Using a Distillation Tower", "使用蒸馏塔",
                "Layered Distillation Outputs", "蒸馏塔的分层出液");
        scene.init5x5(util);
        scene.scaleSceneView(0.75f);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, TOP_Y, 3), Direction.DOWN);
        scene.idle(20);

        scene.showText(155,
                "Pump Oil into the bottom Fluid Input Hatch. With enough power, the tower automatically runs the matching recipe.",
                "把石油泵入底层的流体输入仓。供电充足时，蒸馏塔会自动运行匹配的配方。")
                .pointAt(util.vector().blockSurface(CONTROLLER, Direction.NORTH)).attachKeyFrame();
        scene.showUI(MachineUI.of(GTMachines.FLUID_IMPORT_HATCH[GTValues.HV]).scale(0.65f))
                .at(FLUID_INPUT).tank(0).withFluid(GTMaterials.Oil.getFluid(50), 20).show(150);
        scene.idle(170);

        scene.showText(155,
                "Read the fluid outputs in recipe order. The first goes one block above the controller, then each successive output goes one layer higher.",
                "按配方里的流体产物顺序接管：第一种在主方块上一层输出，往后的每种产物依次再高一层。")
                .pointAt(util.vector().blockSurface(outlet(FIRST_OUTPUT_Y), Direction.NORTH)).attachKeyFrame();
        scene.overlay().showOutline(PonderPalette.GREEN, "distillation_order",
                util.select().fromTo(outlet(FIRST_OUTPUT_Y), outlet(TOP_Y)), 155);
        scene.idle(165);

        var outputUi = MachineUI.of(GTMachines.FLUID_EXPORT_HATCH[GTValues.HV]).scale(0.65f);
        showFraction(scene, util, outputUi, FIRST_OUTPUT_Y, GTMaterials.SulfuricHeavyFuel.getFluid(15),
                "1. Sulfuric Heavy Fuel", "第 1 层：含硫重燃油");
        showFraction(scene, util, outputUi, FIRST_OUTPUT_Y + 1, GTMaterials.SulfuricLightFuel.getFluid(50),
                "2. Sulfuric Light Fuel", "第 2 层：含硫轻燃油");
        showFraction(scene, util, outputUi, FIRST_OUTPUT_Y + 2, GTMaterials.SulfuricNaphtha.getFluid(20),
                "3. Sulfuric Naphtha", "第 3 层：含硫石脑油");
        showFraction(scene, util, outputUi, TOP_Y, GTMaterials.SulfuricGas.getFluid(60),
                "4. Sulfuric Gas", "第 4 层：含硫炼油气");

        var skippedOutlet = outlet(FIRST_OUTPUT_Y + 1);
        scene.world().setBlock(skippedOutlet, GTBlocks.CASING_STAINLESS_CLEAN.getDefaultState(), false);
        scene.overlay().showOutline(PonderPalette.RED, skippedOutlet, util.select().position(skippedOutlet), 165);
        scene.overlay().showOutline(PonderPalette.GREEN, outlet(FIRST_OUTPUT_Y + 2),
                util.select().position(outlet(FIRST_OUTPUT_Y + 2)), 165);
        scene.showText(165,
                "A casing in place of the second hatch discards the light fuel. The third output stays on the third layer.",
                "第 2 层用机壳代替输出仓，含硫轻燃油就会被丢弃；第 3 种产物仍从第 3 层输出。")
                .pointAt(util.vector().blockSurface(skippedOutlet, Direction.NORTH)).attachKeyFrame();
        scene.idle(175);

        scene.showText(175,
                "If a recipe stalls, check for a full hatch or too few output layers. Raise the tower, drain the hatches, or enable fluid voiding if you can spare the excess.",
                "配方不运行时，检查输出仓是否已满，以及最高输出仓是否够高。可以排空仓室、加高塔身，或在不需要多余产物时启用流体销毁。")
                .pointAt(util.vector().blockSurface(outlet(TOP_Y), Direction.NORTH)).attachKeyFrame();
        scene.idle(185);
        scene.markAsFinished();
    }

    public static void largeDistillery(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("large_distillery_building", "Large Fractionating Distillery", "大型分馏蒸馏厂",
                "Building the Large Fractionating Distillery", "搭建大型分馏蒸馏厂");
        scene.init7x7(util);
        scene.scaleSceneView(0.65f);
        scene.idle(15);

        var controller = util.grid().at(3, 2, 1);
        var fluidInput = util.grid().at(2, 2, 1);
        var maintenance = util.grid().at(4, 2, 1);
        var energyInput = util.grid().at(2, 1, 1);
        var itemOutput = util.grid().at(4, 1, 1);
        var firstOutlet = controller.above();
        var topOutlet = firstOutlet.above(3);
        int roofY = topOutlet.getY() + 1;
        var pipeColumn = util.select().fromTo(3, firstOutlet.getY(), 3, 3, topOutlet.getY(), 3);
        var roof = util.select().fromTo(2, roofY, 2, 4, roofY, 4);

        scene.world().showSection(util.select().layer(1), Direction.UP);
        scene.idle(12);
        scene.world().showSection(util.select().layer(2), Direction.UP);
        scene.showText(150,
                "Start with the base, just like the Distillation Tower. Use Watertight Casings for a 5-by-5 floor with clipped corners, then build a hollow rim above it.",
                "和蒸馏塔一样，先搭底座。用防水机械方块铺出削去四角的 5×5 底板，再沿边缘围一层，中间留空。")
                .pointAt(util.vector().blockSurface(controller, Direction.NORTH)).attachKeyFrame();
        scene.idle(160);

        scene.overlay().showOutline(PonderPalette.INPUT, fluidInput, util.select().position(fluidInput), 160);
        scene.overlay().showOutline(PonderPalette.BLUE, energyInput, util.select().position(energyInput), 160);
        scene.overlay().showOutline(PonderPalette.WHITE, maintenance, util.select().position(maintenance), 160);
        scene.overlay().showOutline(PonderPalette.OUTPUT, itemOutput, util.select().position(itemOutput), 160);
        scene.showText(160,
                "Fit the base with a Fluid Input Hatch, one or two Energy Hatches, and exactly one Maintenance Hatch. Add an Output Bus for recipes with item outputs.",
                "在底座装流体输入仓、一到两个能源仓，以及恰好一个维护仓。配方有物品产出时，再装输出总线。")
                .pointAt(util.vector().blockSurface(maintenance, Direction.NORTH)).attachKeyFrame();
        scene.idle(170);

        scene.world().showSection(pipeColumn, Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.WHITE, "distillery_pipe_column", pipeColumn, 135);
        scene.showText(135,
                "Put a Steel Pipe Casing at the center of each tower layer. Leave air between the center pipe and the outer casing.",
                "每层塔身中央都放一个钢管道方块，钢管道方块和外壳之间留空。")
                .pointAt(util.vector().topOf(3, topOutlet.getY(), 3)).attachKeyFrame();
        scene.idle(145);

        for (int y = firstOutlet.getY(); y <= topOutlet.getY(); y++) {
            scene.world().showSection(util.select().layer(y).substract(util.select().position(3, y, 3)),
                    Direction.DOWN);
            scene.idle(10);
        }
        scene.world().showSection(roof, Direction.DOWN);
        scene.showText(145,
                "Repeat the tower layer 1 to 12 times to fit the recipe. Finish with a 3-by-3 casing roof; the roof has no fluid output.",
                "按配方需要搭 1 到 12 层塔身，最后用 3×3 的防水机械方块封顶。顶盖不能装流体输出仓。")
                .pointAt(util.vector().topOf(3, roofY, 3)).attachKeyFrame();
        scene.idle(155);

        var outlets = util.select().fromTo(firstOutlet, topOutlet);
        scene.overlay().showOutline(PonderPalette.GREEN, "distillery_outlets", outlets, 145);
        scene.showText(145,
                "Just like the Distillation Tower, the first fraction comes out one block above the controller. Fit one single-tank Fluid Output Hatch per fraction, in recipe order.",
                "出液方式也和蒸馏塔一样：第一种流体从主方块上一层输出，后续按配方顺序逐层往上，每层装一个单槽流体输出仓。")
                .pointAt(util.vector().blockSurface(firstOutlet, Direction.NORTH)).attachKeyFrame();
        scene.idle(155);
        scene.markAsFinished();
    }

    private static void showFraction(CTNHCorePonderSceneBuilder scene, SceneBuildingUtil util, MachineUI outputUi,
                                     int y, FluidStack fluid, String english, String chinese) {
        var hatch = outlet(y);
        scene.overlay().showOutline(PonderPalette.GREEN, hatch, util.select().position(hatch), 75);
        scene.showText(75, english, chinese)
                .pointAt(util.vector().blockSurface(hatch, Direction.NORTH)).attachKeyFrame();
        scene.showUI(outputUi).at(hatch).tank(0).withFluid(fluid, 10).show(75);
        scene.idle(90);
    }

    private static BlockPos outlet(int y) {
        return new BlockPos(2, y, 1);
    }
}
