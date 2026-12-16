package io.github.cpearl0.ctnhcore.common.machine.multiblock.electric;

import io.github.cpearl0.ctnhcore.common.machine.fermentation.FermentationMaterials;
import io.github.cpearl0.ctnhcore.common.machine.fermentation.FermentationState;
import io.github.cpearl0.ctnhcore.common.machine.multiblock.part.FermentationInputPartMachine;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerGroup;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fluids.FluidStack;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Prefix;
import org.jetbrains.annotations.NotNull;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.List;
import java.util.Locale;

@Prefix("fermenting_tank_machine")
public class FermentingTankMachine extends CoilWorkableElectricMultiblockMachine {

    public static final double HARVEST_CONCENTRATION = 8;
    public static final long CULTURE_EUT = 96;
    protected final FermentationState culture = new FermentationState();
    private double targetTemperature = 30;
    private double growthPerSecond;

    @CN("培养液：%s / %s B；菌株：%s")
    @EN("Culture: %s / %s B; strain: %s")
    public static Lang cultureVolume;
    @CN("菌体：%s g/L(%s)；收获阈值：8 g/L")
    @EN("Biomass: %s g/L; harvest threshold: 8 g/L")
    public static Lang cultureBiomass;
    @CN("+%s g/s")
    @EN("+%s g/s")
    public static Lang cultureGrowth;
    @CN("碳源：%s g/L")
    @EN("Carbon: %s g/L")
    public static Lang cultureCarbon;
    @CN("氮源：%s g/L")
    @EN("Nitrogen: %s g/L")
    public static Lang cultureNitrogen;
    @CN("溶氧：%s mg/L")
    @EN("Dissolved oxygen: %s mg/L")
    public static Lang cultureOxygen;
    @CN("pH：%s；罐温：%s °C；目标：%s °C")
    @EN("pH: %s; temperature: %s C; target: %s C")
    public static Lang cultureConditions;
    @CN("[降温 1°C]")
    @EN("[Target -1 C]")
    public static Lang lowerTemperature;
    @CN("[升温 1°C]")
    @EN("[Target +1 C]")
    public static Lang raiseTemperature;
    @CN("[排空培养液]")
    @EN("[Discard culture]")
    public static Lang discardCulture;
    @CN("培养已停止：检查供电与菌株线圈门槛；缺料、缺氧或不适宜的温度/pH 会限制生长。")
    @EN("Culture stopped: check power and strain coil requirement; nutrients, oxygen, temperature and pH limit growth.")
    public static Lang cultureStopped;
    @CN("先停止机器，再点击两次排空培养液。")
    @EN("Stop the machine, then click twice to discard the culture.")
    public static Lang discardHint;
    private long discardArmedUntil;

    public FermentingTankMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new RecipeLogic(this) {

            @Override
            public void serverTick() {
                var fermenter = (FermentingTankMachine) machine;
                if (!fermenter.isFormed() || !isWorkingEnabled()) return;
                // Finish an already running legacy recipe before taking any culture feed.
                if (fermenter.culture.volume == 0 && getLastRecipe() != null && !isIdle()) {
                    super.serverTick();
                    return;
                }
                fermenter.acceptFeed();
                if (fermenter.culture.volume > 0) {
                    if (getLastRecipe() != null) reset();
                    fermenter.cultureTick();
                    setStatus(fermenter.growthPerSecond > 0 ? Status.WORKING : Status.IDLE);
                } else {
                    super.serverTick();
                    // Empty reactor idles in standby (still enabled, no culture power draw)
                    // until feed arrives or a legacy recipe matches.
                    if (getLastRecipe() == null) setStatus(Status.IDLE);
                    updateTickSubscription();
                }
            }
        };
    }

    @Override
    public boolean keepSubscribing() {
        return true;
    }

    /** Legacy non-culture recipes keep their normal coil requirement and overclock. */
    public static Component recipeModifier(MetaMachine machine, RecipeHandlerGroup group, GTRecipe recipe) {
        return null;
    }

    private void acceptFeed() {
        for (var part : getParts()) {
            if (!(part instanceof FermentationInputPartMachine input) || !input.feeds(this)) continue;
            // Liquids first so that a dry reactor can dissolve solids in the same tick.
            for (int i = 0; i < input.tank.getTanks(); i++) {
                var fluid = input.tank.getFluidInTank(i);
                if (fluid.isEmpty()) continue;
                var offered = fluid.copy();
                offered.setAmount(Math.min(1000, offered.getAmount()));
                int accepted = FermentationMaterials.addFluid(culture, offered);
                if (accepted > 0) {
                    var remainder = fluid.copy();
                    remainder.shrink(accepted);
                    input.tank.setFluidInTank(i, remainder);
                    markDirty();
                }
            }
            if (getOffsetTimer() % 5 != 0) continue;
            for (int i = 0; i < input.getInventory().getSlots(); i++) {
                var candidate = input.getInventory().extractItemInternal(i, 1, true);
                if (!candidate.isEmpty() && FermentationMaterials.dissolve(culture, candidate)) {
                    input.getInventory().extractItemInternal(i, 1, false);
                    markDirty();
                }
            }
        }
    }

    private void cultureTick() {
        growthPerSecond = 0;
        double ambient = BioMachine.getAmbientTemperature(getLevel(), getPos());
        culture.temperature += (ambient - culture.temperature) * 0.0001;
        long requiredEUt = culturePower(culture.strain);
        boolean sufficientCoil = getTraitOrThrow(
                com.gregtechceu.gtceu.common.machine.trait.multiblock.CoilMachineTrait.class)
                .getWorkingTemperature() >= cultureCoilRequirement(culture.strain);
        if (sufficientCoil && getOverclockVoltage() >= requiredEUt &&
                energyContainer.getEnergyStored() >= requiredEUt) {
            energyContainer.removeEnergy(requiredEUt);
            // A powered jacket controls 10..45 C. Coil tiers remain a legacy recipe gate.
            culture.temperature += Math.max(-0.02, Math.min(0.02, targetTemperature - culture.temperature));
            if (culture.strain >= 0) {
                double beforeBiomass = culture.biomass;
                double beforeConcentration = culture.biomassConcentration();
                culture.step(0.05, optimalTemperature(culture.strain), FermentationState.MAX_GROWTH_RATE,
                        FermentationState.CARRYING_CAPACITY);
                growthPerSecond = (culture.biomass - beforeBiomass) * 20;
                afterGrowth(beforeConcentration, culture.biomassConcentration());
            }
        }
        // Save every mutation tick so chunk saves cannot lose a feed/harvest transaction.
        markDirty();
    }

    /** Called after a successful growth step; subclasses may react to threshold crossings. */
    protected void afterGrowth(double concentrationBefore, double concentrationAfter) {}

    public int cultureCapacity() {
        return culture.capacity;
    }

    public static long culturePower(int strain) {
        return switch (strain) {
            case 1, 2, 3, 4 -> 480;
            case 5 -> 1920;
            case 6 -> 7680;
            default -> CULTURE_EUT;
        };
    }

    public static int cultureCoilRequirement(int strain) {
        return switch (strain) {
            case 1 -> 1800;
            case 2 -> 1500;
            case 3 -> 2200;
            case 4 -> 2500;
            case 5 -> 3000;
            case 6 -> 4500;
            default -> 1000;
        };
    }

    private static double optimalTemperature(int strain) {
        return switch (strain) {
            case 1 -> 37;
            case 2 -> 28;
            case 3 -> 25;
            case 4 -> 24;
            case 5 -> 30;
            case 6 -> 35;
            default -> 30;
        };
    }

    public FluidStack drainCulture(int amount, boolean execute) {
        if (!isFormed() || amount <= 0 || culture.strain < 0 ||
                culture.biomassConcentration() + 1e-9 < HARVEST_CONCENTRATION)
            return FluidStack.EMPTY;
        int drained = Math.min(amount, culture.volume);
        var result = FermentationMaterials.broth(culture.strain).getFluid(drained);
        if (execute && !isRemote()) {
            culture.drain(drained, true);
            markDirty();
        }
        return result;
    }

    @CN("缺料警告：%s")
    @EN("Low nutrient warning: %s")
    public static Lang lowNutrientWarning;
    @CN("氧气不足")
    @EN("Low oxygen")
    public static Lang lowOxygen;
    @CN("碳源不足")
    @EN("Low carbon")
    public static Lang lowCarbon;
    @CN("氮源不足")
    @EN("Low nitrogen")
    public static Lang lowNitrogen;

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        if (culture.volume == 0) super.addDisplayText(textList);
        var material = FermentationMaterials.yeast(culture.strain);
        textList.add(cultureVolume.translate(number(culture.volume / 1000.0), number(culture.capacity / 1000.0),
                material == null ? "-" : Component.translatable(material.getUnlocalizedName()).getString()));
        textList.add(cultureBiomass.translate(number(culture.biomassConcentration()),
                cultureGrowth.translate(number(growthPerSecond)).withStyle(ChatFormatting.GREEN)));
        double litres = Math.max(0.001, culture.volume / 1000.0);
        textList.add(cultureCarbon.translate(number(culture.carbon / litres)));
        textList.add(cultureNitrogen.translate(number(culture.nitrogen / litres)));
        textList.add(cultureOxygen.translate(number(culture.oxygen / litres * 1000)));
        textList.add(cultureConditions.translate(number(culture.getPh()), number(culture.temperature),
                number(targetTemperature)));
        textList.add(withButton(lowerTemperature.translate(), "culture_cool"));
        textList.add(withButton(raiseTemperature.translate(), "culture_heat"));
        textList.add(withButton(discardCulture.translate(), "culture_discard"));
        textList.add(discardHint.translate());
        if (culture.volume > 0 && growthPerSecond == 0) textList.add(cultureStopped.translate());
        // Keep shortages last so they remain easy to spot below controls and status.
        if (culture.volume > 0) {
            var shortages = Component.empty();
            if (culture.isOxygenLow()) shortages.append(lowOxygen.translate());
            if (culture.isCarbonLow()) {
                if (!shortages.getString().isEmpty()) shortages.append(" / ");
                shortages.append(lowCarbon.translate());
            }
            if (culture.isNitrogenLow()) {
                if (!shortages.getString().isEmpty()) shortages.append(" / ");
                shortages.append(lowNitrogen.translate());
            }
            if (!shortages.getString().isEmpty()) {
                textList.add(lowNutrientWarning.translate(shortages)
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
    }

    private Component withButton(net.minecraft.network.chat.MutableComponent text, String action) {
        return com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget.withButton(text, action);
    }

    @Override
    public void handleDisplayClick(String componentData, com.lowdragmc.lowdraglib.gui.util.ClickData clickData) {
        if (clickData.isRemote) return;
        if (componentData.equals("culture_heat")) targetTemperature = Math.min(45, targetTemperature + 1);
        else if (componentData.equals("culture_cool")) targetTemperature = Math.max(10, targetTemperature - 1);
        else if (componentData.equals("culture_discard")) {
            if (isWorkingEnabled() || getLevel().getGameTime() > discardArmedUntil) {
                discardArmedUntil = isWorkingEnabled() ? 0 : getLevel().getGameTime() + 60;
                return;
            }
            culture.drain(culture.volume, true);
            growthPerSecond = 0;
            discardArmedUntil = 0;
        } else {
            super.handleDisplayClick(componentData, clickData);
            return;
        }
        markDirty();
    }

    @Override
    public void saveCustomPersistedData(@NotNull CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        var state = new CompoundTag();
        state.putInt("version", 1);
        state.putInt("volume", culture.volume);
        state.putInt("strain", culture.strain);
        state.putDouble("carbon", culture.carbon);
        state.putDouble("nitrogen", culture.nitrogen);
        state.putDouble("oxygen", culture.oxygen);
        state.putDouble("biomass", culture.biomass);
        state.putDouble("acid", culture.acid);
        state.putDouble("buffer", culture.buffer);
        state.putDouble("temperature", culture.temperature);
        state.putDouble("target", targetTemperature);
        tag.put("culture", state);
    }

    @Override
    public void loadCustomPersistedData(@NotNull CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        if (!tag.contains("culture")) return;
        var state = tag.getCompound("culture");
        culture.volume = Math.max(0, Math.min(culture.capacity, state.getInt("volume")));
        int strain = state.getInt("strain");
        culture.strain = strain >= 0 && strain < 7 ? strain : -1;
        culture.carbon = positive(state.getDouble("carbon"));
        culture.nitrogen = positive(state.getDouble("nitrogen"));
        culture.oxygen = positive(state.getDouble("oxygen"));
        culture.biomass = positive(state.getDouble("biomass"));
        culture.acid = Double.isFinite(state.getDouble("acid")) ? state.getDouble("acid") : 0;
        culture.buffer = positive(state.getDouble("buffer"));
        culture.temperature = Double.isFinite(state.getDouble("temperature")) ? state.getDouble("temperature") : 25;
        targetTemperature = Math.max(10, Math.min(45, positive(state.getDouble("target"))));
        if (culture.volume == 0) culture.drain(Integer.MAX_VALUE, true);
    }

    private static double positive(double value) {
        return Double.isFinite(value) ? Math.max(0, value) : 0;
    }
}
