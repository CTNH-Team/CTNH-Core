package io.github.cpearl0.ctnhcore.client.ponder.quest;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.common.blockentity.CableBlockEntity;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class ConnectionLessons {

    private ConnectionLessons() {}

    public static void pipeDirection(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_pipe_direction", "Stop backflow at a bend", "弯管怎么防回流？", "GT fluid pipes", "GT 管道");
        scene.configureBasePlate(0, 0, 4);
        scene.scaleSceneView(0.93f);
        scene.showBasePlate();
        var elbow = util.grid().at(2, 2, 1);
        var drain = elbow.below();
        var feed = elbow.west().above();
        scene.world().showSection(util.select().position(drain), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().layer(2), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().position(feed), Direction.DOWN);
        scene.idle(12);

        scene.showText(130,
                "We want the upper drum to feed the lower one. A connected pipe alone is not a check valve.",
                "目标是上桶送进下桶。管子连通了，却不一定能防止回流。")
                .pointAt(util.vector().centerOf(elbow)).attachKeyFrame();
        scene.overlay().showOutline(PonderPalette.INPUT, "feed", util.select().position(feed), 58);
        scene.idle(65);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "drain", util.select().position(drain), 58);
        scene.idle(77);

        // GT reads the actual player's sneak state for its icons, not the storyboard's key prompt.
        var lowerEdge = util.vector().blockSurface(elbow, Direction.NORTH).add(0, -0.375, 0);
        scene.showToolGrid(elbow, Direction.NORTH).sneakClick().hideTips().show(105);
        scene.showText(135,
                "Aim at the lower edge of the bend. Sneak and right-click with a wrench to block entry from below.",
                "对准弯管的下边格，手持扳手潜行右键，禁止流体从下方进入。").pointAt(lowerEdge).attachKeyFrame();
        scene.idle(85);
        scene.world().modifyBlockEntityNBT(util.select().position(elbow), FluidPipeBlockEntity.class,
                tag -> tag.putInt("blockedConnections", 1 << Direction.DOWN.ordinal()), true);
        scene.idle(62);

        scene.showText(130,
                "Fluid can still leave downwards. The restriction does not pump fluid out of the source drum.",
                "这里仍能向下出液。单向限制不会抽水，别忘了开启上桶的自动输出。").attachKeyFrame();
        for (int pass = 0; pass < 2; pass++) {
            scene.overlay().showOutline(PonderPalette.INPUT, "flow", util.select().position(feed), 13);
            scene.idle(14);
            scene.overlay().showOutline(PonderPalette.BLUE, "flow", util.select().position(elbow.west()), 13);
            scene.idle(14);
            scene.overlay().showOutline(PonderPalette.BLUE, "flow", util.select().position(elbow), 13);
            scene.idle(14);
            scene.overlay().showOutline(PonderPalette.OUTPUT, "flow", util.select().position(drain), 17);
            scene.idle(24);
        }
        scene.idle(12);
        scene.showToolGrid(elbow, Direction.NORTH).sneakClick().hideTips().show(78);
        scene.showText(105, "Repeat on the same edge to allow flow in both directions again.",
                "想恢复双向流动？在同一格再潜行右键一次。").pointAt(lowerEdge).attachKeyFrame();
        scene.idle(70);
        scene.world().modifyBlockEntityNBT(util.select().position(elbow), FluidPipeBlockEntity.class,
                tag -> tag.putInt("blockedConnections", 0), true);
        scene.idle(48);
        scene.markAsFinished();
    }

    public static void cableDiode(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_cable_diode", "Disconnect or direct the current?", "断开线路，还是限制方向？", "GT cables", "GT 线缆");
        scene.configureBasePlate(0, -2, 7);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        var cable = util.grid().at(2, 1, 1);
        var diode = cable.east();
        var wire = util.select().position(cable);
        var source = util.grid().at(5, 1, 1);
        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(18);

        scene.showToolGrid(cable, Direction.NORTH).tool(GTToolType.WIRE_CUTTER).highlight(3).show(82);
        scene.showText(120, "Right-click the edge towards the compressor with wire cutters. That end disconnects.",
                "拿剪线钳右键朝向压缩机的边格，线缆就在这一端断开。").attachKeyFrame();
        scene.idle(72);
        scene.world().modifyBlockEntityNBT(wire, CableBlockEntity.class,
                tag -> tag.putInt("connections", 1 << Direction.EAST.ordinal()), true);
        scene.overlay().showOutline(PonderPalette.RED, "break", wire, 55);
        scene.idle(60);

        scene.showToolGrid(cable, Direction.NORTH).tool(GTToolType.WIRE_CUTTER).highlight(3).show(75);
        scene.showText(125, "Click again to reconnect. Sneaking does not turn a cable into a one-way pipe.",
                "再点一次接回去。线缆没有流体管道那种潜行单向设置。").attachKeyFrame();
        scene.idle(70);
        scene.world().modifyBlockEntityNBT(wire, CableBlockEntity.class,
                tag -> tag.putInt("connections", (1 << Direction.EAST.ordinal()) | (1 << Direction.WEST.ordinal())),
                true);
        scene.idle(68);

        scene.overlay().showOutline(PonderPalette.GREEN, "diode", util.select().position(diode), 125);
        scene.showText(128, "The diode in the middle only sends power out of its front. Face it towards the load.",
                "中间是二极管。只有正面能送电，把它朝向用电的压缩机。")
                .pointAt(util.vector().blockSurface(diode, Direction.WEST)).attachKeyFrame();
        scene.idle(140);
        scene.showText(110,
                "Follow the pulse from the dynamo hatch to the compressor. Current cannot return through the diode.",
                "看电流从动力仓经过二极管送到压缩机。反过来就走不通。").attachKeyFrame();
        for (int x = source.getX(); x >= 1; x--) {
            scene.overlay().showOutline(PonderPalette.OUTPUT, "pulse", util.select().position(x, 1, 1), 18);
            scene.idle(19);
        }
        scene.idle(30);
        scene.markAsFinished();
    }

    public static void computationLink(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("quest_computation_link", "Why is the receiver idle?", "为什么靶仓收不到算力？", "Computation", "算力");
        scene.configureBasePlate(0, -1, 6);
        scene.showBasePlate();
        var sender = util.grid().at(1, 1, 1);
        var receiver = util.grid().at(4, 1, 1);
        scene.world().showSection(util.select().position(sender), Direction.DOWN);
        var target = scene.world().showIndependentSection(util.select().position(receiver), Direction.DOWN);
        scene.world().moveSection(target, new Vec3(-2, 0, 0), 1);
        scene.idle(18);
        scene.showText(130, "Small machines may share computation by contact. These two multiblock hatches cannot.",
                "小机器可以贴着传算力。换成大机器的源仓和靶仓，只贴在一起不行。")
                .pointAt(util.vector().blockSurface(sender, Direction.EAST)).attachKeyFrame();
        scene.idle(142);
        scene.world().moveSection(target, new Vec3(2, 0, 0), 18);
        scene.idle(26);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "sender", util.select().position(sender), 105);
        scene.overlay().showOutline(PonderPalette.INPUT, "receiver", util.select().position(receiver), 105);
        scene.showText(116,
                "Connect the gold transmitter on the producer to the blue receiver on the consumer with fibre.",
                "金框是提供算力的源仓，蓝框是接收算力的靶仓。两端用光缆相连。").attachKeyFrame();
        scene.idle(36);
        scene.world().showSection(util.select().position(sender.east()), Direction.DOWN);
        scene.idle(12);
        scene.world().showSection(util.select().position(receiver.west()), Direction.DOWN);
        scene.idle(80);

        scene.showText(125, "A recipe asking for 8 CWU/t needs 8 every tick. Unused computation cannot be saved up.",
                "假设配方至少要 8 CWU/t，每刻都得供够 8。闲置时的算力存不下来。").attachKeyFrame();
        for (int pulse = 0; pulse < 3; pulse++) {
            for (int x = 1; x <= 4; x++) {
                scene.overlay().showOutline(PonderPalette.GREEN, "packet", util.select().position(x, 1, 1), 10);
                scene.idle(10);
            }
        }
        scene.idle(18);
        scene.world().hideSection(util.select().position(receiver.west()), Direction.UP);
        scene.overlay().showOutline(PonderPalette.RED, "offline", util.select().position(receiver), 105);
        scene.showText(110, "A gap cuts off the request. Check the fibre before adding more computing units.",
                "光缆断了一截，请求就到不了源仓。先检查线路，再考虑加算力。")
                .pointAt(util.vector().centerOf(receiver.west())).attachKeyFrame();
        scene.idle(125);
        scene.world().showSection(util.select().position(receiver.west()), Direction.DOWN);
        scene.idle(25);
        scene.markAsFinished();
    }
}
