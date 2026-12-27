package io.github.cpearl0.ctnhcore.client.ponder.Electric;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;
import io.github.cpearl0.ctnhcore.registry.CTNHBlocks;
import io.github.cpearl0.ctnhcore.registry.material.CTNHMaterials;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import com.enderio.base.common.init.EIOBlocks;
import tech.vixhentx.mcmod.ctnhlib.client.ponder.AE2CablePonderHelper;
import tech.vixhentx.mcmod.ctnhlib.client.ponder.machine.MachineEdits;
import tech.vixhentx.mcmod.ctnhlib.client.ponder.ui.MachineUI;

public final class AssemblyLine {

    // BACK / UP / RIGHT: the line extends east. The second scene raises it one block for ME cables.
    private static final BlockPos CONTROLLER = new BlockPos(1, 3, 1);
    private static final BlockPos FIRST = new BlockPos(1, 1, 2);
    private static final BlockPos OUTPUT = FIRST.east(4);
    private static final BlockPos FLUID = FIRST.north();

    private AssemblyLine() {}

    public static void operation(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("assembly_line_building", "Assembly Line: Input Order and Output", "装配线：进料顺序与出料位置",
                "Running the Assembly Line", "装配线的使用");
        scene.configureBasePlate(0, -1, 7);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(10);
        for (int x = 1; x <= 5; x++) {
            scene.world().showSection(util.select().fromTo(x, 1, 1, x, 4, 3), Direction.DOWN);
            scene.idle(8);
        }
        highlight(scene, util, CONTROLLER, PonderPalette.WHITE, 130);
        scene.showText(130,
                "Start at the controller. Add 3 to 15 middle sections and one output section, for a total length of 5 to 17 blocks.",
                "从主方块这一段起，接上 3 至 15 个中间段，再加一段出料端。全长 5 至 17 格。")
                .pointAt(util.vector().blockSurface(CONTROLLER, Direction.NORTH)).attachKeyFrame();
        scene.idle(145);

        var data = CONTROLLER.east();
        highlight(scene, util, data, PonderPalette.BLUE, 150);
        scene.showText(150,
                "Fit one Data Access Hatch in the front grating. For advanced grates, leave the Data Stick from researching a regular grate here.",
                "在正面格栅处装一个数据访问仓。制作进阶装配线格栅时，把研究普通装配线格栅得到的闪存留在这里。")
                .pointAt(util.vector().blockSurface(data, Direction.NORTH)).attachKeyFrame();
        scene.idle(165);
        var power = FIRST.east(2).above(3);
        highlight(scene, util, power, PonderPalette.GREEN, 115);
        scene.showText(115,
                "Fit one or two Energy Hatches along the top. This recipe needs 122,330 EU/t, so we use a ZPM hatch.",
                "顶部中间一排可装 1 至 2 个能源仓。这份配方需要 122,330 EU/t，这里用一个 ZPM 能源仓。")
                .pointAt(util.vector().topOf(power)).attachKeyFrame();
        scene.idle(130);

        var upper = util.select().fromTo(1, 2, 1, 5, 4, 3);
        var front = util.select().fromTo(1, 1, 1, 5, 1, 1);
        scene.world().hideSection(upper, Direction.UP);
        scene.idle(20);
        scene.world().hideSection(front, Direction.NORTH);
        scene.idle(20);
        scene.showText(145,
                "The bottom center row starts with ULV Input Buses. Count from the controller end, not from the bus you filled first.",
                "底层中排从主方块端开始放 ULV 输入总线。配方顺序看总线的位置，和你先放哪一份材料无关。")
                .pointAt(util.vector().topOf(FIRST)).attachKeyFrame();
        for (int i = 0; i < 4; i++) {
            highlight(scene, util, FIRST.east(i), PonderPalette.INPUT, 145 - 20 * i);
            scene.idle(20);
        }
        scene.idle(80);
        highlight(scene, util, OUTPUT, PonderPalette.OUTPUT, 135);
        scene.showText(135,
                "Reserve the last center block for the Output Bus. Need a fifth ingredient? Add a section before this bus.",
                "最后一段的底层正中必须是输出总线。配方有第五项物品？在输出端前面再加一段。")
                .pointAt(util.vector().topOf(OUTPUT)).attachKeyFrame();
        scene.idle(150);

        highlight(scene, util, FIRST.east(), PonderPalette.RED, 130);
        scene.showText(130,
                "Leaving slot 2 empty stops the line. Give each recipe entry its own bus and its full count, even for repeated items.",
                "槽位 2 空着，后面的材料不会自动补位。每项都要单独占一条总线并放足数量，重复的材料也不能合并。")
                .pointAt(util.vector().topOf(FIRST.east())).attachKeyFrame();
        scene.idle(145);

        // ctnhcore:assembly_line/advance_machine_casing_grate
        var bus = MachineUI.of(GTMachines.ITEM_IMPORT_BUS[GTValues.ULV]).scale(0.6f);
        load(scene, util, bus, FIRST, ChemicalHelper.get(TagPrefix.frameGt, CTNHMaterials.SpecialCompositeSteelM77),
                "Slot 1: One Special Composite Steel M77 Frame", "槽位 1：特种复合钢-M77 框架 1 个");
        load(scene, util, bus, FIRST.east(), ChemicalHelper.get(TagPrefix.rotor, GTMaterials.Osmiridium, 4),
                "Slot 2: Four Osmiridium Rotors", "槽位 2：铱锇合金转子 4 个");
        load(scene, util, bus, FIRST.east(2), EIOBlocks.END_STEEL_BARS.asStack(4),
                "Slot 3: Four End Steel Bars", "槽位 3：末地钢栏杆 4 个");
        load(scene, util, bus, FIRST.east(3), GTItems.ELECTRIC_MOTOR_LuV.asStack(4),
                "Slot 4: Four LuV Electric Motors", "槽位 4：LuV 电动马达 4 个");

        scene.world().showSection(front, Direction.SOUTH);
        scene.idle(20);
        highlight(scene, util, FLUID, PonderPalette.BLUE, 145);
        scene.showUI(MachineUI.of(GTMachines.FLUID_IMPORT_HATCH[GTValues.LV]).scale(0.6f))
                .at(FLUID).tank(0).withFluid(CTNHMaterials.Cerrobase140.getFluid(16000), 10).show(135);
        scene.showText(145,
                "Supply 16 B of Cerrobase 140 through a bottom side hatch. For multiple fluids, use separate hatches in recipe order.",
                "底层两侧可装流体输入仓，这里注入 16 桶铋铅合金140。遇到多种流体，建议从主方块端按配方顺序分仓供液。")
                .pointAt(util.vector().blockSurface(FLUID, Direction.NORTH)).attachKeyFrame();
        scene.idle(160);
        scene.world().showSection(upper, Direction.DOWN);
        scene.idle(25);
        MachineEdits.setWorkingModel(scene, CONTROLLER, true);
        scene.idle(40);
        MachineEdits.setWorkingModel(scene, CONTROLLER, false);
        scene.rotateCameraY(90);
        scene.idle(35);
        highlight(scene, util, OUTPUT, PonderPalette.OUTPUT, 115);
        scene.showUI(MachineUI.of(GTMachines.ITEM_EXPORT_BUS[GTValues.ULV]).scale(0.6f))
                .at(OUTPUT).slot(0).withItem(CTNHBlocks.ADVANCE_MACHINE_CASING_GRATE.asStack(4), 10).show(105);
        scene.showText(115, "Collect four advanced grates at the far end. Keep the output clear for the next batch.",
                "在另一端收取 4 个进阶装配线格栅方块。及时取走成品，给下一批留出空间。")
                .pointAt(util.vector().blockSurface(OUTPUT, Direction.EAST)).attachKeyFrame();
        scene.idle(130);
        scene.rotateCameraY(-90);
        scene.idle(35);
        scene.markAsFinished();
    }

    private static void load(CTNHCorePonderSceneBuilder scene, SceneBuildingUtil util, MachineUI bus, BlockPos pos,
                             ItemStack stack, String en, String cn) {
        highlight(scene, util, pos, PonderPalette.INPUT, 75);
        scene.showUI(bus).at(pos).slot(0).withItem(stack, 5).show(70);
        scene.showText(75, en, cn).pointAt(util.vector().topOf(pos)).attachKeyFrame();
        scene.idle(90);
    }

    public static void automation(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("assembly_line_ae_automation", "Automating the Assembly Line with AE2", "用 AE2 自动化装配线",
                "Filling Slots by Priority", "按优先级顺序进料");
        scene.configureBasePlate(0, -2, 10);
        scene.scaleSceneView(0.67f);
        scene.showBasePlate();
        scene.idle(10);
        var cables = new AE2CablePonderHelper(scene, util);
        var provider = OUTPUT.above().east();
        var subnet = provider.below();
        var terminal = provider.east();
        cables.showSectionAndConnect(7, 2, 2, 8, 3, 3, Direction.DOWN);
        scene.idle(20);
        highlight(scene, util, terminal, PonderPalette.BLUE, 150);
        scene.showText(150,
                "On a powered ME network with storage and a Crafting CPU, encode a Processing Pattern for one batch of Advance Machine Casing Grates.",
                "主网接好电源、存储和合成 CPU。在 ME 样板编码终端选「处理样板」，录入一批进阶装配线格栅的配方。")
                .pointAt(util.vector().blockSurface(terminal, Direction.NORTH)).attachKeyFrame();
        scene.idle(165);
        scene.showText(145,
                "The provider sends items in pattern order. Enter the frame, four rotors, four bars and four motors in that order.",
                "供应器按处理样板里的顺序发料。照配方依次填入 1 个框架、4 个转子、4 个栏杆和 4 个马达。")
                .pointAt(util.vector().blockSurface(terminal, Direction.NORTH)).attachKeyFrame();
        scene.idle(160);
        cables.showSectionAndConnect(provider, Direction.DOWN);
        scene.idle(15);
        highlight(scene, util, provider, PonderPalette.BLUE, 150);
        scene.showText(150,
                "Add 16 B of Cerrobase 140 as a fluid, not buckets. Leave out the Data Stick. Set four grates as the primary output and put the pattern here.",
                "再填入 16 桶铋铅合金140，选流体本身，不填桶或研究闪存。把 4 个格栅设为主产物，再把样板放入供应器。")
                .pointAt(util.vector().topOf(provider)).attachKeyFrame();
        scene.idle(165);

        cables.showSectionAndConnect(subnet, Direction.UP);
        scene.idle(15);
        highlight(scene, util, subnet, PonderPalette.GREEN, 155);
        scene.showText(155,
                "Wrench the provider to point down at an ME Interface. Leave its stocking slots empty. The arrow sends ingredients without joining the networks.",
                "用扳手把供应器的箭头调向下方的 ME 接口。接口的备货栏留空。箭头这一面只投料，不连接两个网络。")
                .pointAt(util.vector().blockSurface(subnet, Direction.NORTH)).attachKeyFrame();
        scene.idle(170);
        cables.showSectionAndConnect(1, 1, 1, 5, 1, 2, Direction.UP);
        scene.idle(20);
        highlight(scene, util, new BlockPos(3, 1, 1), PonderPalette.GREEN, 135);
        scene.showText(135,
                "Power the subnet separately. Connect only the line's Storage Buses as storage. Keep the subnet off the main network's cables.",
                "给子网单独供电，只用装配线下方的 ME 存储总线作存储。不要用线缆把子网接回主网。")
                .pointAt(util.vector().topOf(3, 1, 1)).attachKeyFrame();
        scene.idle(150);

        scene.showText(165,
                "Fit a Storage Bus under each ULV Input Bus. Leave the filters empty. Starting at the controller, set priorities to 4, 3, 2 and 1.",
                "每条 ULV 输入总线下贴一个 ME 存储总线，过滤栏留空。从主方块端往出料端，依次把优先级设为 4、3、2、1。")
                .pointAt(util.vector().topOf(FIRST)).attachKeyFrame();
        for (int i = 0; i < 4; i++) {
            var storageBus = FIRST.east(i);
            highlight(scene, util, storageBus, PonderPalette.INPUT, 32);
            scene.idle(15);
            scene.world().showSection(util.select().position(storageBus.above()), Direction.DOWN);
            scene.idle(25);
        }
        scene.idle(20);
        var bus = MachineUI.of(GTMachines.ITEM_IMPORT_BUS[GTValues.ULV]).scale(0.6f);
        highlight(scene, util, FIRST, PonderPalette.INPUT, 75);
        load(scene, util, bus, FIRST.above(),
                ChemicalHelper.get(TagPrefix.frameGt, CTNHMaterials.SpecialCompositeSteelM77),
                "Start with empty slots. Priority 4 gets the frame first.", "先清空各槽位。优先级 4 最高，框架先进入槽位 1。");
        highlight(scene, util, FIRST.east(), PonderPalette.INPUT, 75);
        load(scene, util, bus, FIRST.east().above(), ChemicalHelper.get(TagPrefix.rotor, GTMaterials.Osmiridium, 4),
                "Slot 1 can't take rotors. Priority 3 takes all four.", "槽位 1 已有框架，放不下转子。4 个转子就进了优先级 3 的槽位 2。");
        highlight(scene, util, FIRST.east(2), PonderPalette.INPUT, 75);
        load(scene, util, bus, FIRST.east(2).above(), EIOBlocks.END_STEEL_BARS.asStack(4),
                "Priority 2: the bars go into slot 3.", "优先级 2：栏杆进入槽位 3。");
        highlight(scene, util, FIRST.east(3), PonderPalette.INPUT, 75);
        load(scene, util, bus, FIRST.east(3).above(), GTItems.ELECTRIC_MOTOR_LuV.asStack(4),
                "Priority 1: the motors go into slot 4.", "优先级 1：马达进入槽位 4。");
        scene.overlay().showOutline(PonderPalette.WHITE, "item_inputs",
                util.select().fromTo(FIRST.above(), FIRST.east(3).above()), 145);
        scene.showText(145,
                "Each ULV bus holds one stack. Use distinct items that fit in one stack each. Repeated items can stack in an earlier slot instead of filling the next one.",
                "每条 ULV 输入总线只有一个槽位。这种方法适合各项物品都不同、每项不超过一组的配方。相同物品可能叠到前面的槽位里。")
                .pointAt(util.vector().topOf(FIRST.above())).attachKeyFrame();
        scene.idle(160);
        highlight(scene, util, FLUID, PonderPalette.BLUE, 125);
        scene.showText(125,
                "Connect a separate Storage Bus to the Fluid Input Hatch. Only this hatch accepts the fluid, so leave its priority at 0.",
                "流体输入仓单独接一个 ME 存储总线。只有这个仓能接收铋铅合金140，优先级保持默认的 0 即可。")
                .pointAt(util.vector().topOf(FLUID)).attachKeyFrame();
        scene.idle(75);
        scene.world().showSection(util.select().position(FLUID.above()), Direction.DOWN);
        scene.idle(65);

        var exit = OUTPUT.above();
        scene.world().showSection(util.select().position(exit), Direction.DOWN);
        scene.idle(15);
        highlight(scene, util, exit, PonderPalette.OUTPUT, 145);
        highlight(scene, util, provider, PonderPalette.BLUE, 145);
        scene.showText(145,
                "Point the Output Bus into the same provider. Lock crafting until the primary result returns so the next batch cannot mix with this one.",
                "让输出总线朝向原供应器的侧面。把「锁定合成」设为「直到主产物被返回」，等这批格栅回网再发下一批料。")
                .pointAt(util.vector().topOf(exit)).attachKeyFrame();
        scene.idle(160);
        scene.world().showSection(util.select().fromTo(2, 2, 1, 5, 2, 1), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(1, 2, 3, 5, 2, 3), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 3, 1, 5, 5, 3), Direction.DOWN);
        scene.idle(25);
        scene.showText(145,
                "Request four grates. If the next batch stays locked, check that the grates returned through this provider, not a separate Import Bus.",
                "在终端下单 4 个格栅。若第二批一直锁定，检查成品是否经原供应器回网，别让另一个 ME 输入总线抢先抽走。")
                .pointAt(util.vector().blockSurface(provider, Direction.NORTH)).attachKeyFrame();
        MachineEdits.setWorkingModel(scene, CONTROLLER.above(), true);
        scene.idle(55);
        MachineEdits.setWorkingModel(scene, CONTROLLER.above(), false);
        highlight(scene, util, exit, PonderPalette.OUTPUT, 35);
        scene.idle(25);
        highlight(scene, util, provider, PonderPalette.OUTPUT, 65);
        scene.idle(80);
        scene.markAsFinished();
    }

    private static void highlight(CTNHCorePonderSceneBuilder scene, SceneBuildingUtil util, BlockPos pos,
                                  PonderPalette color, int ticks) {
        scene.overlay().showOutline(color, pos, util.select().position(pos), ticks);
    }
}
