package io.github.cpearl0.ctnhcore.common.machine.multiblock.part;

import io.github.cpearl0.ctnhcore.common.machine.fermentation.FermentationMaterials;
import io.github.cpearl0.ctnhcore.common.machine.multiblock.electric.FermentingTankMachine;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerList;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine;

import java.util.List;

/** Buffered feed port: never participates in ordinary GT recipe matching. */
public class FermentationInputPartMachine extends DualHatchPartMachine {

    public FermentationInputPartMachine(IMachineBlockEntity holder) {
        super(holder, 2, IO.IN);
        getInventory().setFilter(FermentationMaterials::acceptsItem);
        tank.setFilter(FermentationMaterials::acceptsFluid);
        // This port has no shared recipe inventory: hidden shared tanks would otherwise
        // accept ingredients which the culture feeder never visits.
        shareTank.setFilter(stack -> false);
        getShareInventory().setFilter(stack -> false);
    }

    @Override
    public boolean canShared() {
        return false;
    }

    @Override
    public List<RecipeHandlerList> getRecipeHandlers() {
        return List.of();
    }

    @Override
    public boolean swapIO() {
        return false;
    }

    public boolean feeds(FermentingTankMachine controller) {
        return getControllers().size() == 1 && getControllers().contains(controller) && controller.isFormed();
    }
}
