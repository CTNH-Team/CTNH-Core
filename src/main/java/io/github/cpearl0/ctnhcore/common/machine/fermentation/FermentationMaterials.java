package io.github.cpearl0.ctnhcore.common.machine.fermentation;

import io.github.cpearl0.ctnhcore.data.materials.YeastRelatedMaterials;
import io.github.cpearl0.ctnhcore.registry.material.CTNHMaterials;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;

/** Converts registered ingredients to the reactor's simplified nutrient units (grams and litres). */
public final class FermentationMaterials {

    private FermentationMaterials() {}

    public static Material yeast(int strain) {
        return switch (strain) {
            case 0 -> YeastRelatedMaterials.NORMAL_YEAST;
            case 1 -> YeastRelatedMaterials.CRIMSON_YEAST;
            case 2 -> YeastRelatedMaterials.WARPED_YEAST;
            case 3 -> YeastRelatedMaterials.END_YEAST;
            case 4 -> YeastRelatedMaterials.FLUORESCENCE_YEAST;
            case 5 -> YeastRelatedMaterials.LIGHT_YEAST;
            case 6 -> YeastRelatedMaterials.RADIATION_MUTATED_YEAST;
            default -> null;
        };
    }

    public static Material broth(int strain) {
        return switch (strain) {
            case 0 -> YeastRelatedMaterials.NORMAL_YEAST_LIQUID;
            case 1 -> YeastRelatedMaterials.CRIMSON_YEAST_LIQUID;
            case 2 -> YeastRelatedMaterials.WARPED_YEAST_LIQUID;
            case 3 -> YeastRelatedMaterials.END_YEAST_LIQUID;
            case 4 -> YeastRelatedMaterials.FLUORESCENCE_YEAST_LIQUID;
            case 5 -> YeastRelatedMaterials.LIGHT_YEAST_LIQUID;
            case 6 -> YeastRelatedMaterials.RADIATION_MUTATED_YEAST_LIQUID;
            default -> null;
        };
    }

    public static boolean isDust(ItemStack stack, Material material) {
        return dustFactor(stack, material) > 0;
    }

    /** Relative material amount of a dust pile: full dust 1, small pile 1/4, tiny pile 1/9; 0 if not this material. */
    public static double dustFactor(ItemStack stack, Material material) {
        if (material == null || stack.isEmpty()) return 0;
        if (stack.is(ChemicalHelper.get(TagPrefix.dust, material).getItem())) return 1;
        if (stack.is(ChemicalHelper.get(TagPrefix.dustSmall, material).getItem())) return 0.25;
        if (stack.is(ChemicalHelper.get(TagPrefix.dustTiny, material).getItem())) return 1.0 / 9;
        return 0;
    }

    public static int itemStrain(ItemStack stack) {
        for (int i = 0; i < 7; i++) if (isDust(stack, yeast(i))) return i;
        return -1;
    }

    public static int fluidStrain(FluidStack stack) {
        for (int i = 0; i < 7; i++) {
            if (stack.getFluid() == broth(i).getFluid()) return i;
        }
        return -1;
    }

    public static boolean acceptsItem(ItemStack stack) {
        return stack.is(Items.SUGAR) || isDust(stack, GTMaterials.Sugar) ||
                isDust(stack, GTMaterials.AmmoniumChloride) || isDust(stack, GTMaterials.SodiumHydroxide) ||
                isDust(stack, YeastRelatedMaterials.LIGNIN) || itemStrain(stack) >= 0;
    }

    public static boolean acceptsFluid(FluidStack stack) {
        return stack.getFluid() == Fluids.WATER || stack.getFluid() == GTMaterials.Water.getFluid() ||
                stack.getFluid() == GTMaterials.DistilledWater.getFluid() ||
                stack.getFluid() == GTMaterials.Oxygen.getFluid() ||
                stack.getFluid() == GTMaterials.Ammonia.getFluid() ||
                stack.getFluid() == GTMaterials.HydrochloricAcid.getFluid() ||
                stack.getFluid() == GTMaterials.AceticAcid.getFluid() ||
                stack.getFluid() == YeastRelatedMaterials.PHOSPHATE_BUFFER.getFluid() ||
                stack.getFluid() == YeastRelatedMaterials.CARBONATE_BUFFER.getFluid() ||
                stack.getFluid() == CTNHMaterials.SimpleGrowthMedium.getFluid() ||
                stack.getFluid() == GTMaterials.SterileGrowthMedium.getFluid() || fluidStrain(stack) >= 0;
    }

    /** Consumes exactly one solid ingredient, leaving unsupported or incompatible stacks untouched. */
    public static boolean dissolve(FermentationState state, ItemStack stack) {
        if (state.volume <= 0 || stack.isEmpty()) return false;
        int strain = itemStrain(stack);
        if (strain >= 0) {
            if (state.strain >= 0 && state.strain != strain) return false;
            // A powder inoculum is intentionally far below harvest concentration.
            if (state.biomassConcentration() >= 2) return false;
            state.strain = strain;
            state.biomass += Math.min(dustFactor(stack, yeast(strain)), state.volume / 1000.0 * 2 - state.biomass);
        } else if (stack.is(Items.SUGAR) || isDust(stack, GTMaterials.Sugar)) {
            if (state.carbon / (state.volume / 1000.0) >= 100) return false;
            state.carbon += 10 * (stack.is(Items.SUGAR) ? 1 : dustFactor(stack, GTMaterials.Sugar));
        } else if (isDust(stack, YeastRelatedMaterials.LIGNIN)) {
            if (state.carbon / (state.volume / 1000.0) >= 100) return false;
            state.carbon += 3 * dustFactor(stack, YeastRelatedMaterials.LIGNIN);
        } else if (isDust(stack, GTMaterials.AmmoniumChloride)) {
            if (state.nitrogen / (state.volume / 1000.0) >= 10) return false;
            state.nitrogen += dustFactor(stack, GTMaterials.AmmoniumChloride);
        } else if (isDust(stack, GTMaterials.SodiumHydroxide)) {
            if (state.getPh() >= 8) return false;
            state.acid -= dustFactor(stack, GTMaterials.SodiumHydroxide);
        } else return false;
        return true;
    }

    /** Returns accepted mB. Gas transfer does not occupy liquid volume. */
    public static int addFluid(FermentationState state, FluidStack fluid) {
        if (fluid.isEmpty() || !acceptsFluid(fluid)) return 0;
        if (fluid.getFluid() == GTMaterials.Oxygen.getFluid()) {
            if (state.volume <= 0) return 0;
            int amount = Math.min(fluid.getAmount(), (int) Math.floor(
                    Math.max(0, state.volume / 1000.0 * FermentationState.OXYGEN_SATURATION - state.oxygen) /
                            FermentationState.OXYGEN_PER_MB + 1e-9));
            state.acceptOxygen(amount * FermentationState.OXYGEN_PER_MB);
            return amount;
        }
        int strain = fluidStrain(fluid);
        if (strain >= 0 && state.strain >= 0 && strain != state.strain) return 0;
        double carbon = 0, nitrogen = 0, acid = 0, buffer = 0;
        if (fluid.getFluid() == CTNHMaterials.SimpleGrowthMedium.getFluid() ||
                fluid.getFluid() == GTMaterials.SterileGrowthMedium.getFluid()) {
            carbon = 20;
            nitrogen = 2;
            buffer = 1;
        } else if (fluid.getFluid() == GTMaterials.Ammonia.getFluid()) {
            nitrogen = 10;
            acid = -1;
        } else if (fluid.getFluid() == GTMaterials.HydrochloricAcid.getFluid()) {
            acid = 2;
        } else if (fluid.getFluid() == GTMaterials.AceticAcid.getFluid()) {
            acid = 0.5;
        } else if (fluid.getFluid() == YeastRelatedMaterials.PHOSPHATE_BUFFER.getFluid()) {
            buffer = 4;
        } else if (fluid.getFluid() == YeastRelatedMaterials.CARBONATE_BUFFER.getFluid()) {
            acid = -0.5;
            buffer = 4;
        }
        double oldVolume = state.volume;
        double oldTemperature = state.temperature;
        int accepted = state.addLiquid(fluid.getAmount(), carbon, nitrogen, acid, buffer);
        if (accepted > 0) {
            // Feed solutions enter at 25 C; solids have negligible volume in this simplified model.
            state.temperature = (oldTemperature * oldVolume + 25 * accepted) / state.volume;
            if (strain >= 0) {
                state.strain = strain;
                // Harvested broth carries at least the 8 g/L harvest concentration.
                state.biomass += accepted / 1000.0 * 8;
            }
        }
        return accepted;
    }
}
