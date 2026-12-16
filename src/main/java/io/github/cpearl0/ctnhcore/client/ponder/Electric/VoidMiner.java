package io.github.cpearl0.ctnhcore.client.ponder.Electric;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;
import io.github.cpearl0.ctnhcore.registry.material.CTNHMaterials;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.machine.MachineEdits;
import tech.vixhentx.mcmod.ctnhlib.client.ponder.ui.MachineUI;

public final class VoidMiner {

    private static final BlockPos CONTROLLER = new BlockPos(4, 4, 1);
    private static final BlockPos ENERGY_INPUT = new BlockPos(1, 4, 1);
    private static final BlockPos DRILLING_FLUID_INPUT = new BlockPos(2, 4, 1);
    private static final BlockPos ITEM_INPUT = new BlockPos(3, 4, 1);
    private static final BlockPos ITEM_OUTPUT = new BlockPos(6, 4, 1);
    private static final BlockPos TEMPERATURE_FLUID_INPUT = new BlockPos(7, 4, 1);
    private static final MachineUI ITEM_INPUT_UI = MachineUI.of(GTMachines.ITEM_IMPORT_BUS[GTValues.LV])
            .showFullUI().scale(0.55f);
    private static final MachineUI TEMPERATURE_FLUID_INPUT_UI = MachineUI
            .of(GTMachines.FLUID_IMPORT_HATCH_MULTI[GTValues.MV]).scale(0.85f);

    private VoidMiner() {}

    public static void common(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("void_miner", "Running and Tuning the Void Miner", "虚空采矿场的运行与温控",
                "Void Miner", "虚空采矿场");
        scene.init9x9(util);
        scene.scaleSceneView(0.48f);
        scene.setSceneOffsetY(-3);
        scene.idle(15);

        var controller = util.select().position(CONTROLLER);
        scene.world().showSection(controller, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(front(util, CONTROLLER), Pointing.DOWN, 45)
                .rightClick().withItem(GTItems.TERMINAL.asStack()).whileSneaking();
        scene.showText(100,
                "With the materials ready, sneak-right-click the controller with a GT Terminal to build in one go.",
                "备齐材料后，手持 GT 终端潜行右键主方块，即可一键搭建。")
                .pointAt(front(util, CONTROLLER)).attachKeyFrame();
        scene.idle(30);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 7, 12, 7).substract(controller), Direction.DOWN);
        scene.idle(80);

        outline(scene, util, ENERGY_INPUT, PonderPalette.BLUE, 160);
        outline(scene, util, DRILLING_FLUID_INPUT, PonderPalette.INPUT, 160);
        scene.showText(160,
                "Supply power and 100,000 B of Drilling Fluid per run. Configure the ME Stocking Input Hatch to draw the fluid from ME storage.",
                "接通电源。每轮消耗 100,000 B 钻井液，可用 ME 库存输入仓从 ME 网络取液。")
                .pointAt(front(util, DRILLING_FLUID_INPUT)).attachKeyFrame();
        scene.overlay().showControls(front(util, DRILLING_FLUID_INPUT), Pointing.DOWN, 100)
                .withItem(new ItemStack(GTMaterials.DrillingFluid.getFluid().getBucket()));
        scene.idle(170);

        var itemInputFace = front(util, ITEM_INPUT);
        outline(scene, util, ITEM_INPUT, PonderPalette.FAST, 155);
        scene.showText(155,
                "Open the Input Bus and set its Programmed Circuit to 1. The controller matches the mining recipe automatically.",
                "打开输入总线，把编程电路设为 1。主方块会自动匹配采矿配方。")
                .pointAt(itemInputFace).attachKeyFrame();
        scene.showUI(ITEM_INPUT_UI).at(itemInputFace).machinePos(ITEM_INPUT)
                .outlineCircuitButton().expandCircuitTab(35).setCircuit(1, 60).show(155);
        scene.idle(170);

        MachineEdits.setWorkingModel(scene, CONTROLLER, true);
        outline(scene, util, ITEM_OUTPUT, PonderPalette.OUTPUT, 125);
        scene.showText(125,
                "The miner generates random raw ores without a local vein. Leave room in the ME network for the output.",
                "不需要当地矿脉，采矿场会随机产出粗矿。给 ME 输出总线接入有存储空间的网络。")
                .pointAt(front(util, ITEM_OUTPUT)).attachKeyFrame();
        for (var ore : new ItemStack[] { new ItemStack(Items.RAW_IRON), new ItemStack(Items.RAW_COPPER),
                new ItemStack(Items.RAW_GOLD) }) {
            scene.overlay().showControls(front(util, ITEM_OUTPUT), Pointing.DOWN, 28).withItem(ore);
            scene.idle(40);
        }
        scene.idle(15);

        outline(scene, util, TEMPERATURE_FLUID_INPUT, PonderPalette.MEDIUM, 165);
        scene.showText(165,
                "A new miner starts at 0 K. To heat it, supply only Pyrotheum. Odd runs try to heat; even runs try to cool with Cryotheum.",
                "新机从 0 K 起步，先只供烈焰之炽焱。奇数轮尝试用它升温，偶数轮尝试用极寒之凛冰降温。")
                .pointAt(front(util, TEMPERATURE_FLUID_INPUT)).attachKeyFrame();
        scene.showUI(TEMPERATURE_FLUID_INPUT_UI).at(TEMPERATURE_FLUID_INPUT).pointing(Pointing.UP)
                .tank(0).withFluid(CTNHMaterials.Pyrotheum.getFluid(1_000))
                .outlineTank(0).show(165);
        scene.idle(180);

        outline(scene, util, CONTROLLER, PonderPalette.MEDIUM, 175);
        scene.showText(175,
                "Each fluid starts at 1,000 mB. Temperature changes by the amount used divided by 100, rounded down (10 K at first). After each use, multiply the amount used by 1.02 and round down to get the next required amount.",
                "两种流体的初始用量都是 1,000 mB，升降 10 K。每轮温差是消耗量除以 100，再向下取整。该流体的下次用量为本轮用量乘 1.02，再向下取整。")
                .pointAt(front(util, CONTROLLER)).attachKeyFrame();
        scene.idle(190);

        outline(scene, util, TEMPERATURE_FLUID_INPUT, PonderPalette.MEDIUM, 185);
        scene.showText(185,
                "For a new miner, supply only 2,430 B of Pyrotheum in total. After 198 heating rounds it reaches 24,101 K. The remaining Pyrotheum isn't enough for another heating round.",
                "新机预热时，总共只供 2,430 B 烈焰之炽焱，不供极寒之凛冰。升温 198 次后到达 24,101 K，仓内余量不足以再升温。")
                .pointAt(front(util, TEMPERATURE_FLUID_INPUT)).attachKeyFrame();
        scene.showUI(TEMPERATURE_FLUID_INPUT_UI).at(TEMPERATURE_FLUID_INPUT).pointing(Pointing.UP)
                .tank(0).withFluid(CTNHMaterials.Pyrotheum.getFluid(48_341))
                .outlineTank(0).show(185);
        scene.idle(200);

        outline(scene, util, CONTROLLER, PonderPalette.MEDIUM, 150);
        scene.showText(150,
                "Pause refilling and compare the hatch's fluid level before and after a run to see how much was used. Calculate the next required amount separately for each fluid.",
                "调温时先停补液，比较运行前后仓内储量，就能知道本轮消耗了多少。两种流体的下次用量要分别计算。")
                .pointAt(front(util, CONTROLLER)).attachKeyFrame();
        scene.idle(165);

        outline(scene, util, CONTROLLER, PonderPalette.RED, 180);
        scene.showText(180,
                "At 24,594 K, the next 50,293 mB of Pyrotheum would raise the temperature by 502 K and hit the 25,000 K limit. Stop heating before that run.",
                "例如，当前是 24,594 K。若下次消耗 50,293 mB 烈焰之炽焱，温度还会升 502 K，触及 25,000 K 上限。这一轮开始前就要停供。")
                .pointAt(front(util, CONTROLLER)).attachKeyFrame();
        scene.idle(190);

        outline(scene, util, TEMPERATURE_FLUID_INPUT, PonderPalette.GREEN, 175);
        scene.showText(175,
                "At 24,000 to 24,999 K, shut off both feeds and clear the remaining thermal fluids. With power and Drilling Fluid the miner holds its temperature and keeps the 16x output tier.",
                "进入 24,000～24,999 K 后，关掉两路温控供液并清空残液。电和钻井液照常供应，温度不变，维持 16 倍产出。")
                .pointAt(front(util, TEMPERATURE_FLUID_INPUT)).attachKeyFrame();
        scene.showUI(TEMPERATURE_FLUID_INPUT_UI).at(TEMPERATURE_FLUID_INPUT).pointing(Pointing.UP).show(175);
        scene.idle(190);

        outline(scene, util, TEMPERATURE_FLUID_INPUT, PonderPalette.BLUE, 185);
        scene.showText(185,
                "To fine-tune the temperature, keep the Pyrotheum off and add only enough Cryotheum for one cooling round. Here an even run uses 1,000 mB, lowering 24,594 K to 24,584 K.",
                "温度偏高时，继续停供烈焰之炽焱，只补够一轮用量的极寒之凛冰。本例中偶数轮消耗 1,000 mB，温度从 24,594 K 降到 24,584 K。")
                .pointAt(front(util, TEMPERATURE_FLUID_INPUT)).attachKeyFrame();
        scene.showUI(TEMPERATURE_FLUID_INPUT_UI).at(TEMPERATURE_FLUID_INPUT).pointing(Pointing.UP)
                .tank(0).withFluid(CTNHMaterials.Cryotheum.getFluid(1_000), 15)
                .outlineTank(0, 15).show(185);
        scene.idle(200);

        MachineEdits.setWorkingModel(scene, CONTROLLER, false);
        outline(scene, util, CONTROLLER, PonderPalette.RED, 185);
        scene.showText(185,
                "If the miner reaches 25,000 K, it enters forced cooling. Leave it enabled and powered, shut off both thermal feeds, and wait for 0 K before heating again.",
                "如果温度触及 25,000 K，机器会进入强制降温。保持启用和供电，切断两路温控供液，等降到 0 K 恢复采矿后再加热。")
                .pointAt(front(util, CONTROLLER)).attachKeyFrame();
        scene.idle(200);

        MachineEdits.setWorkingModel(scene, CONTROLLER, true);
        scene.overlay().showControls(front(util, ITEM_OUTPUT), Pointing.DOWN, 35)
                .withItem(new ItemStack(Items.RAW_IRON));
        scene.idle(45);
        scene.markAsFinished();
    }

    private static Vec3 front(SceneBuildingUtil util, BlockPos pos) {
        return util.vector().blockSurface(pos, Direction.NORTH);
    }

    private static void outline(CTNHCorePonderSceneBuilder scene, SceneBuildingUtil util, BlockPos pos,
                                PonderPalette color, int duration) {
        scene.overlay().showOutline(color, pos, util.select().position(pos), duration);
    }
}
