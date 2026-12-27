package io.github.cpearl0.ctnhcore.client.ponder.Misc;

import io.github.cpearl0.ctnhcore.client.ponder.CTNHCorePonderSceneBuilder;

import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;

public final class PowerBasics {

    private PowerBasics() {}

    public static void overclock(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("gt_overclock", "What does a faster recipe cost?", "超频要多花多少电？", "Macerators", "研磨机");
        scene.configureBasePlate(0, -1, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(1, 1, 1), Direction.DOWN);
        step(scene, util, 1,
                "Suppose an LV recipe draws 30 EU/t for 10 seconds. At 20 ticks per second, that costs 6,000 EU.",
                "假设一道 LV 配方消耗 30 EU/t，耗时 10 秒。每秒 20 刻，一共用电 6000 EU。");
        scene.world().showSection(util.select().position(3, 1, 1), Direction.DOWN);
        step(scene, util, 3,
                "Run it in an MV macerator. One standard overclock raises the draw to 120 EU/t but cuts the time to 5 seconds.",
                "换用 MV 研磨机。同一道配方有损超频一次，功率升至 120 EU/t，耗时缩短到 5 秒。");
        step(scene, util, 3, "That is 12,000 EU for the same batch. Twice the speed costs twice the energy.",
                "120 EU/t 乘以 100 刻就是 12000 EU。同一批原料，加工速度翻倍，总耗电也翻倍。");
        step(scene, util, 1,
                "Use a higher-tier machine, not a higher-voltage cable feed. MV power can destroy an LV machine.",
                "想提速就换机器。别把 MV 电源直接接到 LV 研磨机上，过压会炸机！");
        scene.markAsFinished();
    }

    public static void voltage(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CTNHCorePonderSceneBuilder(builder);
        scene.title("gt_voltage", "Recipe tier and overclocking", "双仓升压与超频", "Energy Hatches", "能源仓");
        scene.configureBasePlate(0, -1, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(1, 1, 1), Direction.DOWN);
        step(scene, util, 1,
                "An Electric Blast Furnace with one LV energy hatch can run LV recipes. More stored EU will not unlock MV.",
                "电力高炉只装一个 LV 能源仓时，最高能运行 LV 配方。再多的存电也解锁不了 MV。");
        scene.world().showSection(util.select().position(2, 1, 1), Direction.DOWN);
        step(scene, util, 2,
                "Form the furnace with two LV hatches to unlock MV recipes. Both hatches still need LV power.",
                "用两个 LV 能源仓让高炉成型，就能运行 MV 配方。两个仓仍然都要接 LV 电！");
        scene.world().hideSection(util.select().fromTo(1, 1, 1, 2, 1, 1), Direction.UP);
        scene.idle(20);
        scene.world().showSection(util.select().position(3, 1, 1), Direction.DOWN);
        step(scene, util, 3,
                "Compare a single 16 A EV hatch. It still counts as one hatch, so the recipe limit stays at EV.",
                "再看单个 16A EV 能源仓。电流再大也只有一个仓，配方等级上限仍是 EV。");
        step(scene, util, 3,
                "16 A at 2,048 V gives 32,768 EU/t. That is LuV power for overclocking, not permission to run LuV recipes.",
                "16 A 乘以 2048 V，每刻可输入 32768 EU。超频按 LuV 计算，却不能因此运行 LuV 配方。");
        scene.markAsFinished();
    }

    private static void step(CTNHCorePonderSceneBuilder scene, SceneBuildingUtil util, int x, String en, String cn) {
        scene.idle(12);
        scene.showText(150, en, cn).pointAt(util.vector().blockSurface(util.grid().at(x, 1, 1), Direction.UP))
                .attachKeyFrame();
        scene.idle(155);
    }
}
