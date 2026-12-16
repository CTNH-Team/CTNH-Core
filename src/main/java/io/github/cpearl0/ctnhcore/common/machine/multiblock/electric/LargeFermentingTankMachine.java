package io.github.cpearl0.ctnhcore.common.machine.multiblock.electric;

import io.github.cpearl0.ctnhcore.common.machine.fermentation.FermentationMaterials;
import io.github.cpearl0.ctnhcore.common.machine.fermentation.FermentationState;
import io.github.cpearl0.ctnhcore.registry.machines.multiblock.MultiblocksA;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.MultiblockTankMachine;

import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

import tech.vixhentx.mcmod.ctnhlib.utils.MachineUtils;

/**
 * 64x culture volume. When an attached large bottle is present, half of the broth is
 * transferred into it as the biomass concentration crosses the harvest threshold.
 */
public class LargeFermentingTankMachine extends FermentingTankMachine {

    public LargeFermentingTankMachine(IMachineBlockEntity holder) {
        super(holder);
        culture.capacity = FermentationState.CAPACITY * 64;
    }

    @Override
    protected void afterGrowth(double concentrationBefore, double concentrationAfter) {
        if (concentrationBefore < HARVEST_CONCENTRATION && concentrationAfter >= HARVEST_CONCENTRATION) {
            transferHalfToBottle();
        }
    }

    private void transferHalfToBottle() {
        var level = getLevel();
        if (level == null || level.isClientSide() || culture.volume <= 0 || culture.strain < 0) return;
        var pos = MachineUtils.getOffset(this, 13, 0, 1);
        if (!level.getBlockState(pos).getBlock().equals(MultiblocksA.LARGE_BOTTLE.getBlock())) return;
        if (!(MetaMachine.getMachine(level, pos) instanceof MultiblockTankMachine bottle)) return;
        var stack = FermentationMaterials.broth(culture.strain).getFluid(culture.volume / 2);
        int accepted = bottle.getTank().fill(stack, FluidAction.EXECUTE);
        if (accepted <= 0) return;
        double remaining = (culture.volume - accepted) / (double) culture.volume;
        // Biomass, acid and buffer move with the broth; carbon, nitrogen and oxygen stay behind,
        // doubling their concentration in the remaining liquid until refilled.
        culture.biomass *= remaining;
        culture.acid *= remaining;
        culture.buffer *= remaining;
        culture.volume -= accepted;
        markDirty();
    }
}
