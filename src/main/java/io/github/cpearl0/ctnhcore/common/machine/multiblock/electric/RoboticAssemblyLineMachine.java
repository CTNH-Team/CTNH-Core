package io.github.cpearl0.ctnhcore.common.machine.multiblock.electric;

import io.github.cpearl0.ctnhcore.client.renderer.AssemblyLineAnimation;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.machine.trait.feature.IMultiblockMachineTrait;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerGroup;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Prefix;
import com.mo_guang.ctpp.common.machine.arm.ArmAnimation;
import com.mo_guang.ctpp.common.machine.arm.ArmTransfer;
import com.mo_guang.ctpp.common.machine.arm.ElectricArmMachine;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@Prefix("robotic_assembly_line")
public final class RoboticAssemblyLineMachine extends AssemblyLineMachine implements ArmTransfer.Controller {

    @CN("传送带两侧各装一只正装和一只倒装电动机械臂，逐格投料、加工并传送")
    @EN("Install an upright and a ceiling arm on each side of the belt to load, process and advance the assembly")
    public static Lang layout;

    @CN("按整线最低机械臂等级计算。与配方同级时为 1 倍速，每高一级加 0.1 倍，每低一级减 0.2 倍，最低 0.1 倍")
    @EN("The lowest arm tier sets crafting speed. Start at 1×, add 0.1× per tier above the recipe or subtract 0.2× per tier below it, down to 0.1×")
    public static Lang speed;

    @CN("最低机械臂等级：%s")
    @EN("Lowest arm tier: %s")
    private static Lang info;

    @CN("机械臂速度倍率：%s×")
    @EN("Arm speed multiplier: %s×")
    private static Lang multiplier;

    private final ArmLine line;
    @OnlyIn(Dist.CLIENT)
    private AssemblyLineAnimation animation;

    public RoboticAssemblyLineMachine(IMachineBlockEntity holder) {
        super(holder);
        line = attachTrait(new ArmLine(this));
    }

    public static Component armSpeed(MetaMachine machine, RecipeHandlerGroup group, GTRecipe recipe) {
        if (!(machine instanceof RoboticAssemblyLineMachine assembly)) {
            return RecipeModifier.nullWrongType(RoboticAssemblyLineMachine.class, machine);
        }
        // GT's normal overclock already ran. Keep the original recipe tier and EU/t.
        long duration = recipe.duration * 10L / assembly.speedTenths(recipe.tier);
        recipe.duration = (int) Math.max(1, Math.min(Integer.MAX_VALUE, duration));
        return null;
    }

    private int speedTenths(int recipeTier) {
        int difference = line.tier - recipeTier;
        return difference >= 0 ? 10 + difference : Math.max(1, 10 + 2 * difference);
    }

    @Override
    public void addDisplayText(List<Component> text) {
        super.addDisplayText(text);
        if (!isFormed()) return;
        text.add(info.translate(GTValues.VNF[line.tier]));
        var recipe = getRecipeLogic().getLastRecipe();
        if (recipe != null && getRecipeLogic().isActive()) {
            text.add(multiplier.translate(speedTenths(recipe.tier) / 10.0));
        }
    }

    public Direction travel() {
        return RelativeDirection.RIGHT.getRelative(getFrontFacing(), getUpwardsFacing(), isFlipped());
    }

    public BlockPos beltPosition(int index) {
        return getPos().relative(travel(), index + 2).relative(getFrontFacing(), -2).below();
    }

    public static BlockState beltSegment(BlockState state, Direction facing, int index, int length) {
        BeltPart part = index == 0 ? BeltPart.START : index == length - 1 ? BeltPart.END : BeltPart.MIDDLE;
        return state.setValue(BeltBlock.HORIZONTAL_FACING, facing).setValue(BeltBlock.PART, part);
    }

    /** Both terminals call BlockItem.place on each block, bypassing Create's two-shaft placement. */
    public void connectTerminalBelt(int length) {
        if (isRemote() || length < 4 || length > 16) return;
        var level = getLevel();
        var segments = new BeltBlockEntity[length];
        Direction facing = travel();
        // Recognize only the terminal's row of default starts. Leave connected and reversed belts alone.
        for (int i = 0; i < length; i++) {
            BlockPos pos = beltPosition(i);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof BeltBlockEntity belt)) return;
            var state = belt.getBlockState();
            if (state.getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL ||
                    state.getValue(BeltBlock.PART) != BeltPart.START)
                return;
            if (belt.isController() && !belt.getInventory().getTransportedItems().isEmpty()) return;
            segments[i] = belt;
        }
        for (int i = 0; i < length; i++) {
            var belt = segments[i];
            belt.invalidateItemHandler();
            var state = beltSegment(belt.getBlockState(), facing, i, length);
            line.aligningBlock = belt.getBlockPos();
            try {
                KineticBlockEntity.switchToBlockState(level, line.aligningBlock, state);
            } finally {
                line.aligningBlock = null;
            }
        }
        // Initialize only after every segment is in place, before Create ticks any isolated start.
        BeltBlock.initBelt(level, segments[0].getBlockPos());
    }

    @Override
    public boolean shouldIgnoreChange(BlockPos pos, BlockState state) {
        // GT immediately rechecks mapped structures on a block update, including our own rotation.
        return pos.equals(line.aligningBlock) || super.shouldIgnoreChange(pos, state);
    }

    @Override
    public Component beforeWorking(GTRecipe recipe) {
        var failure = super.beforeWorking(recipe);
        if (failure != null) return failure;
        // Sample the actual stacks before GT consumes them, including tag alternatives.
        var inputs = recipe.getInputContents(ItemRecipeCapability.CAP);
        var buses = getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP);
        CompoundTag samples = new CompoundTag();
        int station = 0;
        for (var bus : buses) {
            if (!bus.shouldSearchContent()) continue;
            if (station >= line.stations) break;
            for (Object content : bus.getContents()) {
                if (content instanceof ItemStack stack && !stack.isEmpty() &&
                        inputs.stream().anyMatch(input -> input.test(stack))) {
                    samples.put(Integer.toString(station), stack.copyWithCount(1).save(new CompoundTag()));
                    break;
                }
            }
            station++;
        }
        line.samples = samples;
        line.started = getLevel().getGameTime();
        return null;
    }

    @Override
    public boolean onWorking() {
        if (!super.onWorking()) return false;
        // Only changes on start, resume or regression. No per-tick animation packets.
        line.started = getLevel().getGameTime() - getProgress() - 1;
        return true;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void clientTick() {
        super.clientTick();
        if (!isFormed() || line.stations == 0) {
            if (!line.arms.isEmpty()) line.release();
            clearAnimation();
            return;
        }
        // Arm entities in neighbouring chunks may arrive after the controller's initial sync.
        if (line.arms.isEmpty() || getOffsetTimer() % 10 == 0 &&
                (line.arms.size() != line.stations * 4 ||
                        line.arms.keySet().stream().anyMatch(MetaMachine::isInValid))) {
            line.bind();
        }
        var recipe = getRecipeLogic().getLastRecipe();
        if (recipe == null || !getRecipeLogic().isWorking()) {
            clearAnimation();
            return;
        }
        if (animation == null || !animation.matches(recipe, line.stations, line.samples)) {
            clearAnimation();
            animation = new AssemblyLineAnimation(this, recipe, line.stations, line.samples);
        }
        animation.tick(this, line.started);
    }

    @OnlyIn(Dist.CLIENT)
    private void clearAnimation() {
        if (animation != null) animation.detach();
        animation = null;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public ArmAnimation.Frame armFrame(ElectricArmMachine arm, float partialTick) {
        var rest = line.arms.get(arm);
        return animation == null || rest == null ? rest : animation.frame(arm, partialTick, rest);
    }

    private static final class ArmLine extends MachineTrait implements IMultiblockMachineTrait {

        private final RoboticAssemblyLineMachine owner;
        private BlockPos aligningBlock;
        // Only the client needs the folded pose for each bound arm.
        private final Map<ElectricArmMachine, ArmAnimation.Frame> arms = new IdentityHashMap<>();
        @DescSynced
        private int stations;
        @DescSynced
        private int tier;
        @DescSynced
        private long started;
        @DescSynced
        private CompoundTag samples = new CompoundTag();

        private ArmLine(RoboticAssemblyLineMachine owner) {
            super(owner);
            this.owner = owner;
        }

        @Override
        public void onStructureFormed() {
            int[] repeats = owner.getMultiblockState().getMatchContext().get("formedRepetitionCount");
            stations = repeats[3];
            owner.connectTerminalBelt(stations);
            bind();
        }

        private void bind() {
            release();
            int minimum = GTValues.OpV;
            Direction back = owner.getFrontFacing().getOpposite();
            Direction travel = owner.travel();
            for (int i = 0; i < stations; i++) {
                BlockPos start = owner.getPos().relative(travel, 2 + i);
                BlockPos belt = start.relative(back, 2).below();
                for (int depth = 1; depth <= 3; depth += 2) {
                    for (int height = -1; height <= 2; height += 3) {
                        BlockPos pos = start.relative(back, depth).above(height);
                        if (!owner.getLevel().hasChunkAt(pos)) continue;
                        if (MetaMachine.getMachine(owner.getLevel(), pos) instanceof ElectricArmMachine arm) {
                            if (!owner.isRemote() && height == 2) alignCeilingArm(arm);
                            arms.put(arm, owner.isRemote() ? AssemblyLineAnimation.rest(pos, belt) : null);
                            arm.transfer.attachController(owner);
                            minimum = Math.min(minimum, arm.getTier());
                        }
                    }
                }
            }
            if (!owner.isRemote()) tier = arms.size() == stations * 4 ? minimum : 0;
        }

        private void alignCeilingArm(ElectricArmMachine arm) {
            if (arm.getFrontFacing() == Direction.DOWN) return;
            aligningBlock = arm.getPos();
            try {
                arm.setFrontFacing(Direction.DOWN);
            } finally {
                aligningBlock = null;
            }
        }

        private void release() {
            for (var arm : arms.keySet()) arm.transfer.detachController(owner);
            arms.clear();
        }

        @Override
        public void onStructureInvalid() {
            release();
            stations = tier = 0;
            samples = new CompoundTag();
        }

        @Override
        public void onMachineUnload() {
            release();
            if (owner.isRemote()) owner.clearAnimation();
        }

        @Override
        public void onPartUnload() {
            release();
            stations = tier = 0;
        }
    }
}
