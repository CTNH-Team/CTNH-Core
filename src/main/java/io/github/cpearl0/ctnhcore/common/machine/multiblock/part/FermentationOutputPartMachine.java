package io.github.cpearl0.ctnhcore.common.machine.multiblock.part;

import io.github.cpearl0.ctnhcore.common.machine.fermentation.FermentationState;
import io.github.cpearl0.ctnhcore.common.machine.multiblock.electric.FermentingTankMachine;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.transfer.fluid.IFluidHandlerModifiable;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidStack;

import org.jetbrains.annotations.Nullable;

/** A read-through drain capability; no output buffer and no independent copy of the broth. */
public class FermentationOutputPartMachine extends MultiblockPartMachine {

    private final IFluidHandlerModifiable output = new IFluidHandlerModifiable() {

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            var controller = controller();
            return tank == 0 && controller != null ? controller.drainCulture(Integer.MAX_VALUE, false) :
                    FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            var controller = controller();
            return tank == 0 ? (controller != null ? controller.cultureCapacity() : FermentationState.CAPACITY) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack stack, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) {
            if (stack.isEmpty()) return FluidStack.EMPTY;
            var available = getFluidInTank(0);
            if (!available.isFluidEqual(stack)) return FluidStack.EMPTY;
            return drain(stack.getAmount(), action);
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            var controller = controller();
            return controller == null ? FluidStack.EMPTY : controller.drainCulture(amount, action.execute());
        }

        @Override
        public void setFluidInTank(int tank, FluidStack stack) {
            // Covers and pipes cannot replace the controller's mixture through an output port.
        }

        @Override
        public boolean supportsFill(int tank) {
            return false;
        }
    };

    public FermentationOutputPartMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public boolean canShared() {
        return false;
    }

    @Override
    public boolean shouldOpenUI(Player player, InteractionHand hand, BlockHitResult hit) {
        return false;
    }

    @Nullable
    private FermentingTankMachine controller() {
        if (getControllers().size() != 1) return null;
        var controller = getControllers().first();
        return controller instanceof FermentingTankMachine fermenter && fermenter.isFormed() ? fermenter : null;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // A read-through port has no tank-change notifications. Keep checking so
        // harvest starts when the controller reaches its concentration threshold.
        subscribeServerTick(this::exportCulture);
    }

    private void exportCulture() {
        if (getOffsetTimer() % 5 != 0) return;
        var side = getFrontFacing();
        // An installed cover owns transfer policy (rate, direction, filters, redstone).
        // In particular, never bypass a stopped pump with the port's automatic output.
        if (getCoverContainer().getCoverAtSide(side) != null) return;
        var destination = com.gregtechceu.gtceu.utils.GTTransferUtils
                .getAdjacentFluidHandler(getLevel(), getPos(), side).resolve().orElse(null);
        if (destination != null) {
            com.gregtechceu.gtceu.utils.GTTransferUtils.transferFluidsFiltered(
                    output, destination, fluid -> true, 1000);
        }
    }

    @Override
    public IFluidHandlerModifiable getFluidHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        if (!useCoverCapability || side == null) return output;
        var cover = getCoverContainer().getCoverAtSide(side);
        return cover == null ? output : cover.getFluidHandlerCap(output);
    }
}
