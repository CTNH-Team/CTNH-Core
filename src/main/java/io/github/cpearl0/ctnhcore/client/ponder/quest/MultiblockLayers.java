package io.github.cpearl0.ctnhcore.client.ponder.quest;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class MultiblockLayers {

    private MultiblockLayers() {}

    public static void preview(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_multiblock_layers", "Read a structure one layer at a time", "把结构预览拆开看",
                "Building multiblocks", "关于 GT 多方块的搭建");
        scene.init5x5(util);
        var controller = util.grid().at(2, 2, 1);
        var hatch = util.grid().at(1, 2, 2);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 2, 3), Direction.DOWN);
        var roof = scene.world().showIndependentSection(util.select().layer(3), Direction.DOWN);
        scene.idle(18);

        scene.overlay().showOutline(PonderPalette.GREEN, "controller", util.select().position(controller), 125);
        scene.showText(125,
                "Hover over the controller item and press U. Find that same block in the structure preview.",
                "鼠标指向控制器物品，按 U 打开结构预览。先在图里找到主方块。")
                .pointAt(util.vector().blockSurface(controller, Direction.NORTH)).attachKeyFrame();
        scene.idle(140);
        scene.showText(115, "Drag with the left button to rotate. Right-drag pans; the wheel zooms.",
                "左键拖动旋转，右键拖动平移，滚轮缩放。先看看背后有没有藏着仓室。").attachKeyFrame();
        scene.rotateCameraY(180);
        scene.idle(70);
        scene.rotateCameraY(-180);
        scene.idle(60);
        scene.world().moveSection(roof, new Vec3(0, 1, 0), 14);
        scene.idle(20);
        scene.world().hideIndependentSection(roof, Direction.UP);
        scene.idle(18);
        scene.overlay().showOutline(PonderPalette.RED, "air", util.select().position(2, 2, 2), 135);
        scene.showText(135,
                "Use ALL to step through layers. The coke oven looks solid outside, but its centre must be air.",
                "点 ALL 逐层查看。焦炉外面看着严实，中层正中央这一格却必须留空。")
                .pointAt(util.vector().centerOf(2, 2, 2)).attachKeyFrame();
        scene.idle(150);
        scene.overlay().showOutline(PonderPalette.INPUT, "option", util.select().position(hatch), 135);
        scene.showText(135,
                "Click a position to see valid alternatives. This wall can use a coke oven hatch instead of a brick.",
                "点击结构中的方块，看左上角的替换列表。这里可以用焦炉仓代替焦炉砖。")
                .pointAt(util.vector().blockSurface(hatch, Direction.WEST)).attachKeyFrame();
        scene.idle(148);
        scene.world().showSection(util.select().layer(3), Direction.DOWN);
        scene.idle(15);
        scene.showText(115, "Check the materials list against your chosen substitutions before building.",
                "最后对照下方材料表，按实际替换的仓室调整备料数量。").attachKeyFrame();
        scene.idle(128);
        scene.markAsFinished();
    }
}
