package io.github.cpearl0.ctnhcore.client.ponder.quest;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.ui.MachineUI;

public final class FluidLessons {

    private FluidLessons() {}

    public static void cells(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_fluid_cells", "How do I collect the last 250 mB?", "最后 250 mB 怎么拿走？",
                "Fluid containers", "流体的储存与拿取");
        scene.configureBasePlate(0, 0, 4);
        scene.showBasePlate();
        var washer = util.grid().at(1, 1, 1);
        var bench = washer.east();
        var panel = MachineUI.of(GTMachines.ORE_WASHER[GTValues.LV]).scale(0.75f);
        scene.world().showSection(util.select().position(washer), Direction.DOWN);
        scene.idle(18);

        scene.showUI(panel).at(washer).tank(0).withFluid(new FluidStack(Fluids.WATER, 1000), 15)
                .outlineTank(0, 10).show(120);
        scene.showText(120, "Left-click the highlighted slot with a water bucket. One bucket adds 1,000 mB.",
                "拿水桶左键点红框里的流体槽。一桶正好倒入 1000 mB。").attachKeyFrame();
        scene.idle(135);
        scene.showUI(panel).at(washer).tank(0).withFluid(new FluidStack(Fluids.WATER, 250)).outlineTank(0, 15)
                .show(125);
        scene.showText(125,
                "Now suppose only 250 mB remain. Neither a bucket nor a regular cell can take a partial bucket.",
                "假如只剩 250 mB，凑不满一桶。原版桶和普通空单元都取不出来。").attachKeyFrame();
        scene.idle(140);

        scene.world().showSection(util.select().position(bench), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(bench), Pointing.DOWN, 50)
                .withItem(GTItems.FLUID_CELL.asStack());
        scene.showText(130, "Craft an empty regular cell by itself to turn it into a universal cell.",
                "把普通空单元单独放进合成栏，取出通用流体单元。").pointAt(util.vector().topOf(bench)).attachKeyFrame();
        scene.idle(62);
        scene.overlay().showControls(util.vector().topOf(bench), Pointing.DOWN, 62)
                .withItem(GTItems.FLUID_CELL_UNIVERSAL.asStack());
        scene.idle(80);
        scene.showUI(panel).at(washer).tank(0).withFluid(new FluidStack(Fluids.WATER, 250))
                .outlineTank(0, 10).tank(0).withFluid(FluidStack.EMPTY, 75).show(145);
        scene.showText(145,
                "Left-click the tank with the universal cell to take exactly 250 mB. Check temperature limits for hot fluids.",
                "用通用单元左键点流体槽，250 mB 也能取走。装高温流体前还要看容器耐温。").attachKeyFrame();
        scene.idle(160);
        scene.markAsFinished();
    }

    public static void hatches(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_fluid_hatches", "Which port takes water?", "水管该接到哪个口？", "Fluid I/O", "流体");
        scene.configureBasePlate(0, -1, 5);
        scene.showBasePlate();
        var input = util.grid().at(1, 1, 1);
        var bus = input.east();
        var output = bus.east();
        scene.world().showSection(util.select().position(bus), Direction.DOWN);
        scene.idle(16);
        scene.overlay().showOutline(PonderPalette.RED, "wrong_port", util.select().position(bus), 110);
        scene.showText(110, "An item input bus accepts stacks. A water pipe connected here cannot fill the machine.",
                "这是物品输入总线，里面是物品格。水管接到这里，机器就喝不到水。")
                .pointAt(util.vector().topOf(bus)).attachKeyFrame();
        scene.idle(124);
        scene.world().showSection(util.select().position(input), Direction.DOWN);
        scene.idle(18);
        scene.overlay().showOutline(PonderPalette.INPUT, "in", util.select().position(input), 124);
        scene.showUI(MachineUI.of(GTMachines.FLUID_IMPORT_HATCH[GTValues.LV]).scale(0.78f)).at(input)
                .tank(0).withFluid(new FluidStack(Fluids.WATER, 3000), 15).outlineTank(0).show(126);
        scene.showText(126, "Pipe water into a fluid input hatch. Three buckets register as 3,000 mB in its tank.",
                "水管要接蓝框的流体输入仓。送进三桶水，储罐里就有 3000 mB。").attachKeyFrame();
        scene.idle(140);
        scene.world().showSection(util.select().position(output), Direction.DOWN);
        scene.idle(16);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "out", util.select().position(output), 125);
        scene.showText(125,
                "For a recipe that makes fluid, collect it at an output hatch. Keep the product line separate.",
                "配方产出的流体从金框的输出仓收集。给产物单独接一条管线。")
                .pointAt(util.vector().topOf(output)).attachKeyFrame();
        scene.idle(138);
        scene.world().hideSection(util.select().position(bus), Direction.UP);
        scene.idle(16);
        scene.overlay().showOutline(PonderPalette.INPUT, "in", util.select().position(input), 110);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "out", util.select().position(output), 110);
        scene.showText(115,
                "When troubleshooting a multiblock, match the hatch type and direction before checking the pipe.",
                "大机器不进液？先认准流体仓，再核对输入和输出方向，最后检查管道。").attachKeyFrame();
        scene.idle(128);
        scene.markAsFinished();
    }
}
