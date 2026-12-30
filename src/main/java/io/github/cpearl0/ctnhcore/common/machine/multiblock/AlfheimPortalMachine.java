package io.github.cpearl0.ctnhcore.common.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.widget.SlotWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.machine.trait.WorkLogic;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;

import com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ironsword.gtportal.common.block.PortalBlock;
import com.ironsword.gtportal.common.data.GTPBlocks;
import com.ironsword.gtportal.common.machine.multiblock.SingleDimensionPortalControllerMachine;
import com.ironsword.gtportal.common.machine.multiblock.logic.PortalLogic;
import com.magicbee.ctnhmana.common.item.equipment.MagicCoordinateRelocatorItem;
import com.magicbee.ctnhmana.common.world.Alfheim;
import org.jetbrains.annotations.Nullable;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.List;
import java.util.Set;

public final class AlfheimPortalMachine extends SingleDimensionPortalControllerMachine implements IMachineLife {

    @CN("用微光活木原木搭建 5×5 门框，底边中央放主控，旁边放一个能源仓。插入已定位的魔法坐标重定位器，持续消耗 32 EU/t 单向通往亚尔夫海姆。")
    @EN("Build a 5×5 glimmering livingwood log frame. Place the controller at bottom center with one energy hatch beside it. Insert a located Magic Coordinate Relocator to open a one-way portal to Alfheim for 32 EU/t.")
    public static Lang hint;

    @CN({ "亚尔夫海姆 · 32 EU/t", "请完成传送门结构", "请插入已定位的重定位器", "已暂停", "电力不足", "单向传送门已开启",
            "目标维度不可用", "附近没有安全落点" })
    @EN({ "Alfheim · 32 EU/t", "Complete the portal frame", "Insert a located relocator", "Paused",
            "Insufficient power", "One-way portal open", "Destination unavailable", "No safe landing nearby" })
    public static Lang[] portalInfo;

    private static final long EU_PER_TICK = GTValues.V[GTValues.LV];

    @Persisted
    private final CustomItemStackHandler locator = new CustomItemStackHandler(1) {

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };

    private boolean open;
    private boolean updatingPortal;
    private boolean checkSavedPortal;
    private AABB entrance;

    public AlfheimPortalMachine(IMachineBlockEntity holder) {
        super(holder, Alfheim.LEVEL.location());
        locator.setFilter(MagicCoordinateRelocatorItem::isLocated);
        locator.setOnContentsChanged(() -> {
            markDirty();
            if (open && !hasLocator()) closeGate();
        });
    }

    private boolean hasLocator() {
        return MagicCoordinateRelocatorItem.isLocated(locator.getStackInSlot(0));
    }

    // 沿用 GT 的工作开关与结构订阅。定位器只作钥匙，不参与普通配方匹配或超频。
    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new PortalLogic(this) {

            @Override
            public void serverTick() {
                if (!isSuspend()) tickPortal();
            }
        };
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        var center = getPos().above(2).getCenter();
        boolean alongX = getFrontFacing().getAxis() == Direction.Axis.Z;
        entrance = AABB.ofSize(center, alongX ? 3 : 0.25, 3, alongX ? 0.25 : 3);
        checkSavedPortal = true;
        if (!isWorkingEnabled()) closeGate();
    }

    private void tickPortal() {
        if (!(getLevel() instanceof ServerLevel level) || !isFormed()) return;
        if (!hasLocator() || level.dimension().equals(Alfheim.LEVEL) ||
                level.getServer().getLevel(Alfheim.LEVEL) == null ||
                energyContainer.getEnergyStored() < EU_PER_TICK ||
                energyContainer.removeEnergy(EU_PER_TICK) != EU_PER_TICK) {
            if (checkSavedPortal || open || getRecipeLogic().isWorking()) closeGate();
            return;
        }
        if (checkSavedPortal || !open || getOffsetTimer() % 20 == 0) {
            checkSavedPortal = false;
            var cells = getPortalPoses();
            for (var pos : cells) {
                var state = level.getBlockState(pos);
                if (!state.isAir() && !state.is(GTPBlocks.EMPTY_PORTAL_BLOCK.get())) {
                    closeGate();
                    return;
                }
            }
            if (cells.stream().anyMatch(level::isEmptyBlock)) placePortalBlock();
            if (cells.stream().anyMatch(pos -> !level.getBlockState(pos).is(GTPBlocks.EMPTY_PORTAL_BLOCK.get()))) {
                closeGate();
                return;
            }
            open = true;
            setStatus(WorkLogic.Status.WORKING);
        }
        teleportEntities();
    }

    @Override
    public boolean shouldIgnoreChange(BlockPos pos, BlockState state) {
        // 同步写入九格门面时，不为每个方块递归重建一次整个多方块。
        return (updatingPortal && (state.isAir() || state.is(GTPBlocks.EMPTY_PORTAL_BLOCK.get())) &&
                getPortalPoses().contains(pos)) || super.shouldIgnoreChange(pos, state);
    }

    @Override
    protected void placePortalBlock() {
        updatePortal(true);
    }

    // GTPortal 默认销毁整个门洞。这里仅移除门面，避免破坏刚放下的其他方块。
    @Override
    protected void destroyPortalBlock() {
        open = false;
        checkSavedPortal = false;
        updatePortal(false);
    }

    private void updatePortal(boolean place) {
        if (!(getLevel() instanceof ServerLevel level) || updatingPortal) return;
        var block = GTPBlocks.EMPTY_PORTAL_BLOCK.get();
        var state = block.defaultBlockState().setValue(PortalBlock.AXIS, getFrontFacing().getAxis());
        updatingPortal = true;
        try {
            for (var pos : getPortalPoses()) {
                if (!level.hasChunkAt(pos)) continue;
                if (place && level.isEmptyBlock(pos)) level.setBlockAndUpdate(pos, state);
                else if (!place && level.getBlockState(pos).is(block)) level.removeBlock(pos, false);
            }
        } finally {
            updatingPortal = false;
        }
    }

    @Override
    protected void fillAir() {
        destroyPortalBlock();
    }

    private void closeGate() {
        destroyPortalBlock();
        if (isWorkingEnabled()) setStatus(WorkLogic.Status.IDLE);
    }

    @Override
    public void notifyWorkingEnabledChanged(boolean oldValue, boolean newValue) {
        super.notifyWorkingEnabledChanged(oldValue, newValue);
        if (!newValue && isFormed()) closeGate();
    }

    @Override
    public void onMachineRemoved() {
        if (open || isFormed()) destroyPortalBlock();
        clearInventory(locator);
    }

    @Override
    public boolean canTeleport() {
        return open && isFormed() && isWorkingEnabled() && hasLocator();
    }

    @Override
    public void teleportEntities() {
        if (!canTeleport() || entrance == null || !(getLevel() instanceof ServerLevel level)) return;
        var destination = level.getServer().getLevel(Alfheim.LEVEL);
        if (destination == null || destination == level) return;
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, entrance,
                p -> p.isAlive() && !p.isOnPortalCooldown() && p.canChangeDimensions())) {
            var landing = findLanding(destination, player);
            if (landing == null) {
                player.displayClientMessage(portalInfo[7].translate(), true);
                player.setPortalCooldown();
                continue;
            }
            player.teleportTo(destination, landing.x, landing.y, landing.z, Set.of(), player.getYRot(),
                    player.getXRot());
            if (player.serverLevel() == destination) {
                player.fallDistance = 0;
                player.setDeltaMovement(Vec3.ZERO);
                player.setPortalCooldown();
            }
        }
    }

    @Nullable
    private Vec3 findLanding(ServerLevel level, ServerPlayer player) {
        var origin = getPos();
        for (var column : BlockPos.spiralAround(origin, 16, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            var feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (level.isOutsideBuildHeight(feet.above()) || level.isOutsideBuildHeight(feet.below())) continue;
            var floor = level.getBlockState(feet.below());
            if (!floor.isFaceSturdy(level, feet.below(), Direction.UP) || !floor.getFluidState().isEmpty() ||
                    floor.is(BlockTags.LEAVES) || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS) ||
                    floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE) ||
                    !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above()))
                continue;
            var center = Vec3.atBottomCenterOf(feet);
            var bounds = player.getDimensions(Pose.STANDING).makeBoundingBox(center);
            if (level.noCollision(player, bounds) && !level.containsAnyLiquid(bounds)) return center;
        }
        return null;
    }

    @Override
    public Widget createUIWidget() {
        var group = new WidgetGroup(0, 0, 190, 125);
        group.setBackground(getScreenTexture());
        group.addWidget(new ComponentPanelWidget(10, 12, getLevel().isClientSide ? lines -> {} : this::addDisplayText)
                .setMaxWidthLimit(170));
        group.addWidget(new SlotWidget(locator, 0, 86, 77, true, true)
                .setBackground(GuiTextures.SLOT).setHoverTooltips(portalInfo[2].translate()));
        return group;
    }

    @Override
    public void addDisplayText(List<Component> lines) {
        lines.add(portalInfo[0].translate());
        int status = !isFormed() ? 1 : !hasLocator() ? 2 : !isWorkingEnabled() ? 3 :
                getLevel() instanceof ServerLevel level && (level.dimension().equals(Alfheim.LEVEL) ||
                        level.getServer().getLevel(Alfheim.LEVEL) == null) ? 6 : open ? 5 : 4;
        lines.add(portalInfo[status].translate());
    }
}
