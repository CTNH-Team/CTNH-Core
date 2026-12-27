package io.github.cpearl0.ctnhcore.client.ponder.quest;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTMachines;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.machine.MachineEdits;

public final class PowerLessons {

    private PowerLessons() {}

    public static void lineVoltage(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_line_voltage", "Can I connect a 128 V line?", "128 V 的线能接哪台炉子？", "Input voltage", "GT 电压");
        scene.configureBasePlate(0, -1, 5);
        scene.showBasePlate();
        var lv = util.grid().at(1, 1, 1);
        var mv = lv.east();
        var hv = mv.east();
        scene.world().showSection(util.select().position(lv), Direction.DOWN);
        scene.idle(14);
        scene.showText(110, "Check the input rating before connecting power. This LV furnace accepts up to 32 V.",
                "接线前先读机器的输入电压。这台 LV 电炉最多承受 32 V。")
                .pointAt(util.vector().topOf(lv)).attachKeyFrame();
        scene.idle(122);

        scene.world().showSection(util.select().position(mv), Direction.DOWN);
        scene.idle(14);
        scene.overlay().showOutline(PonderPalette.GREEN, "rated", util.select().position(mv), 105);
        scene.showText(108, "The next tier is four times higher. A 128 V supply matches the MV furnace.",
                "升一阶，电压乘 4。128 V 正好匹配这台 MV 电炉。")
                .pointAt(util.vector().topOf(mv)).attachKeyFrame();
        scene.idle(120);
        scene.world().showSection(util.select().position(hv), Direction.DOWN);
        scene.idle(14);
        scene.showText(110, "Four times 128 V gives 512 V, the HV rating. A cable does not step voltage down.",
                "再乘 4 就是 HV 的 512 V。换一根线缆并不能降压。")
                .pointAt(util.vector().topOf(hv)).attachKeyFrame();
        scene.idle(124);
        scene.overlay().showOutline(PonderPalette.RED, "unsafe", util.select().position(lv), 130);
        scene.overlay().showOutline(PonderPalette.GREEN, "match", util.select().position(mv), 130);
        scene.showText(130, "Keep 128 V off the red LV furnace. Step down to 32 V first or it will explode.",
                "同一条 128 V 线路直接接红框的 LV 炉会炸机！给它供电前先降到 32 V。")
                .pointAt(util.vector().topOf(lv)).attachKeyFrame();
        scene.idle(143);
        scene.markAsFinished();
    }

    public static void recipeVoltage(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_recipe_voltage", "Full buffer, idle assembler", "电量满了，组装机为什么不动？",
                "Recipe voltage", "配方电压");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        var low = util.grid().at(1, 1, 1);
        var medium = util.grid().at(3, 1, 1);
        var hatch = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(low), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showOutline(PonderPalette.RED, "too_low", util.select().position(low), 130);
        scene.showText(135, "Suppose EMI lists a 120 EU/t MV recipe. A full LV assembler still cannot start it.",
                "假设 EMI 右下角写着 120 EU/t，属于 MV。LV 组装机即使满电也不能开工。")
                .pointAt(util.vector().topOf(low)).attachKeyFrame();
        scene.idle(146);
        scene.world().showSection(util.select().position(medium), Direction.DOWN);
        scene.idle(15);
        MachineEdits.setWorkingModel(scene, medium, true, 20);
        scene.overlay().showOutline(PonderPalette.GREEN, "enough", util.select().position(medium), 122);
        scene.showText(125, "Use an MV assembler with matching power. With the other conditions met, it can start.",
                "换成 MV 组装机并配好电源。材料和其他条件都满足，配方就能启动。")
                .pointAt(util.vector().topOf(medium)).attachKeyFrame();
        scene.idle(137);
        MachineEdits.setWorkingModel(scene, medium, false);
        scene.world().hideSection(util.select().fromTo(1, 1, 1, 3, 1, 1), Direction.UP);
        scene.idle(20);
        scene.world().showSection(util.select().position(hatch), Direction.DOWN);
        scene.idle(15);
        scene.showText(135,
                "For a multiblock, check its energy hatches instead. A single MV hatch sets the limit to MV.",
                "大机器改看能源仓。只装这一个 MV 能源仓时，配方电压上限就是 MV。")
                .pointAt(util.vector().topOf(hatch)).attachKeyFrame();
        scene.idle(146);
        scene.markAsFinished();
    }

    public static void dualHatch(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_dual_hatch", "Upgrade the furnace without MV power", "不接 MV 电，怎么做 MV 配方？",
                "Dual energy hatches", "双仓升压");
        scene.init5x5(util);
        var first = util.grid().at(1, 1, 1);
        var second = util.grid().at(3, 1, 1);
        for (int y = 1; y <= 4; y++) {
            scene.world().showSection(util.select().layer(y), Direction.DOWN);
            scene.idle(10);
        }
        scene.overlay().showOutline(PonderPalette.INPUT, "first", util.select().position(first), 114);
        scene.showText(116,
                "Find the single LV energy hatch beside the controller. This furnace is limited to LV recipes.",
                "控制器旁只有一个 LV 能源仓。现在高炉最多只能做 LV 配方。")
                .pointAt(util.vector().blockSurface(first, Direction.NORTH)).attachKeyFrame();
        scene.idle(128);
        scene.overlay().showOutline(PonderPalette.GREEN, "second", util.select().position(second), 130);
        scene.showText(135,
                "Replace the other corner casing with a second LV energy hatch. Let the furnace form again.",
                "把另一角的耐热机器方块换成第二个 LV 能源仓，让高炉重新成型。")
                .pointAt(util.vector().blockSurface(second, Direction.NORTH)).attachKeyFrame();
        scene.idle(42);
        scene.world().setBlock(second, GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH), true);
        scene.idle(104);

        scene.overlay().showOutline(PonderPalette.INPUT, "pair",
                util.select().position(first).add(util.select().position(second)), 145);
        scene.showText(145, "Two LV hatches unlock MV recipes together. Both sockets still take LV, not MV!",
                "两个 LV 仓一起把配方上限升到 MV。两个仓的输入仍是 LV，千万别接 MV 电！").attachKeyFrame();
        scene.idle(158);
        scene.rotateCameraY(60);
        scene.idle(32);
        scene.showText(130,
                "Check the structure preview first. A machine that permits only one energy hatch cannot use this trick.",
                "先看结构预览允许几个能源仓。只能装一个的机器，不能靠双仓升压。").attachKeyFrame();
        scene.idle(144);
        scene.rotateCameraY(-60);
        scene.idle(30);
        scene.markAsFinished();
    }

    public static void overclockRace(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_overclock_race", "Race three compressors", "三台压缩机，谁先完工？", "Overclocking", "关于超频");
        scene.configureBasePlate(0, -1, 5);
        scene.showBasePlate();
        var lv = util.grid().at(1, 1, 1);
        var mv = lv.east();
        var hv = mv.east();
        for (int x = 1; x <= 3; x++) {
            scene.world().showSection(util.select().position(x, 1, 1), Direction.DOWN);
            scene.idle(10);
        }
        scene.showText(135,
                "Start the same LV job on three tiers. At 32 EU/t it normally takes 10 seconds. Watch for green.",
                "假设一道 LV 配方需要 32 EU/t，耗时 10 秒。三台同时开工，绿框表示完成。")
                .pointAt(util.vector().topOf(lv)).attachKeyFrame();
        scene.idle(147);

        // Real-time race at 20 ticks/s: two, one and zero standard overclocks.
        MachineEdits.setWorkingModel(scene, lv, true);
        MachineEdits.setWorkingModel(scene, mv, true);
        MachineEdits.setWorkingModel(scene, hv, true);
        scene.idle(50);
        MachineEdits.setWorkingModel(scene, hv, false);
        scene.overlay().showOutline(PonderPalette.GREEN, "hv_done", util.select().position(hv), 46);
        scene.showText(43, "HV: 2.5 s", "HV：2.5 秒").pointAt(util.vector().topOf(hv)).attachKeyFrame();
        scene.idle(50);
        MachineEdits.setWorkingModel(scene, mv, false);
        scene.overlay().showOutline(PonderPalette.GREEN, "mv_done", util.select().position(mv), 90);
        scene.showText(88, "MV: 5 s at 128 EU/t", "MV：5 秒，消耗 128 EU/t。")
                .pointAt(util.vector().topOf(mv)).attachKeyFrame();
        scene.idle(100);
        MachineEdits.setWorkingModel(scene, lv, false);
        scene.overlay().showOutline(PonderPalette.GREEN, "lv_done", util.select().position(lv), 110);
        scene.showText(115, "LV: 10 s. One standard overclock quadruples power but only halves time.",
                "LV：10 秒。有损超频每升一阶，功率乘 4，时间减半。")
                .pointAt(util.vector().topOf(lv)).attachKeyFrame();
        scene.idle(128);
        scene.overlay().showOutline(PonderPalette.FAST, "cost", util.select().position(hv), 130);
        scene.showText(135, "Two steps to HV: 16 times the power for a quarter of the time. Four times the total EU.",
                "HV 连超两次：功率变成 16 倍，时间剩四分之一，总耗电是原来的 4 倍。")
                .pointAt(util.vector().topOf(hv)).attachKeyFrame();
        scene.idle(147);
        scene.showText(135,
                "Perfect overclocking cuts time to a quarter per step instead. Check the machine tooltip for it.",
                "无损超频每阶把时间缩到四分之一，总耗电不变。看机器说明确认是否支持。").attachKeyFrame();
        scene.idle(146);
        scene.markAsFinished();
    }

    public static void hatchPower(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_hatch_power", "One hatch, two limits", "一个能源仓，两种电压", "Recipe and overclock tiers",
                "配方电压与超频电压");
        scene.configureBasePlate(0, -1, 5);
        scene.showBasePlate();
        var normal = util.grid().at(3, 1, 1);
        var four = normal.west();
        var sixteen = four.west();
        scene.world().showSection(util.select().position(normal), Direction.DOWN);
        scene.idle(14);
        scene.showText(120,
                "Compare three alternatives for one socket. With one EV hatch, only EV recipes or lower can start.",
                "同一个仓位，试三种装法。只装一个 EV 能源仓，最高能启动 EV 配方。")
                .pointAt(util.vector().topOf(normal)).attachKeyFrame();
        scene.idle(134);
        scene.world().hideSection(util.select().position(normal), Direction.UP);
        scene.idle(16);
        scene.world().showSection(util.select().position(four), Direction.DOWN);
        scene.idle(14);
        scene.showText(130,
                "A 4 A EV hatch can supply 8,192 EU/t. That is IV power, but it is still a single EV hatch.",
                "换成 4 A 的 EV 仓，最多输入 8192 EU/t。功率到了 IV，仓的等级仍是 EV。")
                .pointAt(util.vector().topOf(four)).attachKeyFrame();
        scene.idle(143);
        scene.world().hideSection(util.select().position(four), Direction.UP);
        scene.idle(16);
        scene.world().showSection(util.select().position(sixteen), Direction.DOWN);
        scene.idle(14);
        scene.overlay().showOutline(PonderPalette.FAST, "power", util.select().position(sixteen), 140);
        scene.showText(140,
                "16 A at 2,048 V supplies up to 32,768 EU/t. That is LuV power for two standard overclocks on an EV job.",
                "16 A 乘 2048 V，最多 32768 EU/t。超频按 LuV 算，普通 EV 配方能超两次。")
                .pointAt(util.vector().topOf(sixteen)).attachKeyFrame();
        scene.idle(154);
        scene.overlay().showOutline(PonderPalette.RED, "limit", util.select().position(sixteen), 125);
        scene.showText(130, "The EV job can finish in a quarter of the time. An IV recipe still cannot start.",
                "EV 配方能缩到原来的四分之一时间。但换成 IV 配方，单个 EV 仓依然启动不了。").attachKeyFrame();
        scene.idle(145);
        scene.markAsFinished();
    }
}
