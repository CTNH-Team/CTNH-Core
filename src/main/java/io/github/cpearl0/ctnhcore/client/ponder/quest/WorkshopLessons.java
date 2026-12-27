package io.github.cpearl0.ctnhcore.client.ponder.quest;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.common.data.GTMachines;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;

import tech.vixhentx.mcmod.ctnhlib.client.ponder.machine.MachineEdits;
import tech.vixhentx.mcmod.ctnhlib.client.ponder.ui.MachineUI;

public final class WorkshopLessons {

    private WorkshopLessons() {}

    public static void toolGrid(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_tool_grid", "Reach six faces from one side", "站在一面，怎么选中六面？", "GT tool grid", "GT 九宫格");
        scene.configureBasePlate(0, 0, 3);
        scene.scaleSceneView(1.25f);
        scene.showBasePlate();
        var bender = util.grid().at(1, 1, 1);
        scene.world().showSection(util.select().position(bender), Direction.DOWN);
        // Keep the machine front on the west so the face under the cursor can accept an output.
        MachineEdits.setFrontFacing(scene, bender, Direction.WEST);
        MachineEdits.setItemOutput(scene, bender, Direction.DOWN, 5);
        scene.idle(18);

        scene.showToolGrid(bender, Direction.NORTH).highlight(4).show(72);
        scene.showText(116, "The centre selects the face under your cursor, even on the side of a machine.",
                "中心格选中你正对的面。看，输出口移到了这块侧板上。").attachKeyFrame();
        MachineEdits.setItemOutput(scene, bender, Direction.NORTH, 74);
        scene.idle(128);

        scene.showToolGrid(bender, Direction.NORTH).highlight(1).highlight(3, 10).highlight(5, 20)
                .highlight(7, 30).show(76);
        scene.showText(115, "Each edge selects its neighbour. Pick the upper edge to send items upwards.",
                "四条边选相邻面。点上边，输出口就朝上。").attachKeyFrame();
        MachineEdits.setItemOutput(scene, bender, Direction.UP, 78);
        scene.idle(128);

        scene.showToolGrid(bender, Direction.NORTH).highlight(0).highlight(2, 8).highlight(8, 16)
                .highlight(6, 24).show(75);
        scene.showText(105, "All four corners select the same hidden face. Pick any corner.",
                "四个角都指向同一个背面。任选一角，再绕过去看。").attachKeyFrame();
        MachineEdits.setItemOutput(scene, bender, Direction.SOUTH, 78);
        scene.idle(115);
        scene.rotateCameraY(180);
        scene.idle(32);
        scene.showText(125, "Here is the outlet. For sneak-click actions, keep your other hand empty.",
                "输出口就在背面。需要潜行右键时，记得先腾空副手。")
                .pointAt(util.vector().blockSurface(bender, Direction.SOUTH)).attachKeyFrame();
        scene.idle(138);
        scene.rotateCameraY(-180);
        scene.idle(32);
        scene.markAsFinished();
    }

    public static void tools(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_machine_tools", "Send wire into a barrel", "让线材自动进木桶", "GT tools", "GT 工具");
        scene.configureBasePlate(0, 0, 3);
        scene.scaleSceneView(1.12f);
        scene.showBasePlate();
        var mill = util.grid().at(1, 1, 1);
        scene.world().showSection(util.select().position(mill), Direction.DOWN);
        scene.idle(15);
        MachineEdits.setWorkingModel(scene, mill, true);
        scene.showToolGrid(mill, Direction.NORTH).tool(GTToolType.HARD_HAMMER).show(92);
        scene.showText(105, "A hard hammer mutes the wiremill. It keeps working.",
                "拉丝机太吵？用锻造锤右键静音，机器照常工作。").attachKeyFrame();
        scene.idle(120);

        scene.showToolGrid(mill, Direction.NORTH).tool(GTToolType.SOFT_MALLET).show(85);
        scene.showText(106, "A soft mallet stops the machine instead. Pause it while changing the outlet.",
                "软锤才管启停。先停机，准备调整出料方向。").attachKeyFrame();
        MachineEdits.setWorkingModel(scene, mill, false, 40);
        scene.idle(118);

        scene.showToolGrid(mill, Direction.NORTH).highlight(1).show(72);
        scene.showText(110, "Right-click the upper edge with a wrench to put the outlet on top.",
                "用扳手右键上边格，把物品输出口调到顶面。").attachKeyFrame();
        MachineEdits.setItemOutput(scene, mill, Direction.UP, 74);
        scene.idle(123);

        scene.showToolGrid(mill, Direction.NORTH).tool(GTToolType.SCREWDRIVER).highlight(1).show(90);
        scene.showText(125, "A screwdriver toggles automatic export at that outlet. Leave it on.",
                "螺丝刀右键输出口能切换自动输出。这里要保持开启。").attachKeyFrame();
        scene.idle(136);
        scene.world().showSection(util.select().position(mill.above()), Direction.DOWN);
        scene.idle(15);
        scene.showToolGrid(mill, Direction.NORTH).tool(GTToolType.SOFT_MALLET).show(65);
        MachineEdits.setWorkingModel(scene, mill, true, 36);
        scene.showText(125, "Restart with the soft mallet. The barrel now sits directly against the outlet.",
                "木桶紧贴顶面，再用软锤开机。做好的线材就有去处了。").attachKeyFrame();
        scene.idle(48);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "barrel", util.select().position(mill.above()), 72);
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void machineUi(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_machine_ui", "One mixer, two outlets", "一台搅拌机，两路输出", "GT machine UI", "GT 机器界面");
        scene.configureBasePlate(0, 0, 4);
        scene.showBasePlate();
        var mixer = util.grid().at(2, 1, 1);
        var panel = MachineUI.of(GTMachines.MIXER[GTValues.LV]).showFullUI().scale(0.55f);
        scene.world().showSection(util.select().position(mixer), Direction.DOWN);
        scene.idle(15);

        scene.showUI(panel).at(mixer).outlineDirectionalTab(18).show(130);
        scene.showText(130, "Open the 3D view from the top left. Drag the model to reach the face you need.",
                "从界面左上角打开立体视图，拖动模型找到要用的面。").attachKeyFrame();
        scene.idle(145);

        var itemFace = util.vector().blockSurface(mixer, Direction.WEST);
        MachineEdits.setItemOutput(scene, mixer, Direction.WEST, 20);
        scene.showText(130, "Left-click a face for items. Click it again to enable automatic export to the barrel.",
                "左键选物品输出面，再点一次开启自动输出。木桶接在这一侧。")
                .pointAt(itemFace).attachKeyFrame();
        scene.idle(10);
        scene.overlay().showControls(itemFace, Pointing.UP, 10).leftClick();
        scene.idle(25);
        scene.overlay().showControls(itemFace, Pointing.UP, 10).leftClick();
        scene.idle(40);
        scene.world().showSection(util.select().position(mixer.west()), Direction.DOWN);
        scene.idle(67);

        var fluidFace = util.vector().topOf(mixer);
        MachineEdits.setFluidOutput(scene, mixer, Direction.UP, 20);
        scene.showText(125, "Right-click twice on top for fluids. The item outlet stays on the side.",
                "右键顶面两次，流体就往上送。侧面的物品出口不变。")
                .pointAt(fluidFace).attachKeyFrame();
        scene.idle(10);
        scene.overlay().showControls(fluidFace, Pointing.DOWN, 10).rightClick();
        scene.idle(25);
        scene.overlay().showControls(fluidFace, Pointing.DOWN, 10).rightClick();
        scene.idle(35);
        scene.world().showSection(util.select().position(mixer.above()), Direction.DOWN);
        scene.idle(68);

        scene.showUI(panel).at(mixer).outlineCircuitButton(12).expandCircuitTab(38).setCircuit(1, 65).show(155);
        scene.showText(150, "Check EMI for the circuit number. For a recipe marked 1, set the virtual circuit to 1.",
                "再看 EMI 配方上的电路号。配方标了 1，就把左下角的虚拟电路设为 1。").attachKeyFrame();
        scene.idle(168);
        scene.markAsFinished();
    }
}
