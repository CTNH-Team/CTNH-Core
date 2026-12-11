package io.github.cpearl0.ctnhcore.common.machine.fermentation;

/**
 * Pure fermentation accounting. Liquid is measured in mB, solutes and dry biomass in grams,
 * concentrations in g/L, temperature in degrees Celsius, and time in seconds.
 * Public primitive fields are intended for controller-owned persistence and solute additions.
 * Controllers must keep stored quantities finite, nutrients nonnegative and volume within capacity.
 * Acid is a signed net acid/base equivalent; a negative value represents excess base.
 */
public final class FermentationState {

    public static final int CAPACITY = 128_000;
    public static final double OXYGEN_SATURATION = 0.5; // g/L
    public static final double OXYGEN_PER_MB = 0.0005; // g dissolved oxygen per mB supplied gas
    public static final double CARRYING_CAPACITY = 10.0; // g/L
    public static final double CARBON_YIELD = 0.5; // g biomass / g carbon substrate
    public static final double NITROGEN_YIELD = 10.0; // g biomass / g nitrogen
    public static final double OXYGEN_YIELD = 20.0; // g biomass / g oxygen; 10x lower oxygen cost
    public static final double MAX_GROWTH_RATE = 0.04; // per second
    public static final double CARBON_HALF_SATURATION = 1.0;
    public static final double NITROGEN_HALF_SATURATION = 0.1;
    public static final double OXYGEN_HALF_SATURATION = 0.002;
    public static final double ACID_YIELD = 0.1; // g acid / g biomass
    public static final double PH_OPTIMUM = 7.0; // neutral broth grows fastest; acidification or excess base slows
                                                 // growth

    /** Per-machine liquid capacity in mB; the large fermenter multiplies the standard value. */
    public int capacity = CAPACITY;
    public int volume;
    public double carbon;
    public double nitrogen;
    public double oxygen;
    public double biomass;
    public double acid;
    public double buffer;
    public double temperature = 25.0;
    public int strain = -1;

    /** Adds only the portion that fits; input concentrations describe the incoming liquid. */
    public int addLiquid(int amount, double carbonPerLiter, double nitrogenPerLiter,
                         double acidPerLiter, double bufferPerLiter) {
        requireNonnegativeFinite(carbonPerLiter, "carbonPerLiter");
        requireNonnegativeFinite(nitrogenPerLiter, "nitrogenPerLiter");
        if (!Double.isFinite(acidPerLiter)) throw new IllegalArgumentException("acidPerLiter must be finite");
        requireNonnegativeFinite(bufferPerLiter, "bufferPerLiter");
        int accepted = Math.min(Math.max(0, amount), Math.max(0, capacity - volume));
        if (accepted == 0) return 0;
        double liters = accepted / 1000.0;
        carbon += liters * carbonPerLiter;
        nitrogen += liters * nitrogenPerLiter;
        acid += liters * acidPerLiter;
        buffer += liters * bufferPerLiter;
        volume += accepted;
        return accepted;
    }

    /**
     * Returns drainable mB. Simulation (execute=false) leaves every field untouched.
     * Executed drains remove the same fraction of every solute and biomass.
     */
    public int drain(int amount, boolean execute) {
        int drained = Math.min(Math.max(0, amount), Math.max(0, volume));
        if (execute && volume <= 0) {
            carbon = nitrogen = oxygen = biomass = acid = buffer = 0;
            strain = -1;
        }
        if (!execute || drained == 0) return drained;
        double remaining = (volume - drained) / (double) volume;
        carbon *= remaining;
        nitrogen *= remaining;
        oxygen *= remaining;
        biomass *= remaining;
        acid *= remaining;
        buffer *= remaining;
        volume -= drained;
        if (volume == 0) strain = -1;
        return drained;
    }

    /**
     * Gameplay approximation: pH = 7 - 3 log10(1 + acidConc / (0.1 + bufferConc)).
     * The 0.1 g/L term represents background buffering; added buffer resists acidification.
     * This is not an acid-equilibrium calculation. Empty liquid is neutral; results are 0..14.
     */
    public double getPh() {
        if (volume <= 0) return 7.0;
        double liters = volume / 1000.0;
        double ph = 7.0 - Math.signum(acid) * 3.0 * Math.log10(1.0 + Math.abs(acid) /
                (0.1 * liters + Math.max(0.0, buffer)));
        return Math.max(0.0, Math.min(14.0, ph));
    }

    public double biomassConcentration() {
        return volume <= 0 ? 0.0 : biomass / (volume / 1000.0);
    }

    /** Adds dissolved oxygen up to OXYGEN_SATURATION and returns the accepted grams. */
    public double acceptOxygen(double grams) {
        requireNonnegativeFinite(grams, "grams");
        if (volume <= 0) return 0.0;
        double room = Math.max(0.0, OXYGEN_SATURATION * (volume / 1000.0) - oxygen);
        double accepted = Math.min(grams, room);
        oxygen += accepted;
        return accepted;
    }

    /**
     * Advances aerobic growth. maxGrowthRate is per second; carryingCapacity is dry biomass g/L.
     * Logistic growth uses Monod half-saturation concentrations of 1 g/L carbon substrate,
     * 0.1 g/L nitrogen, and 0.002 g/L oxygen. pH has a triangular response centered at
     * PH_OPTIMUM (zero at distance 4); temperature has a triangular response with a 20 C cutoff.
     * Exact logistic integration with factors frozen at the start prevents overshooting K.
     * Actual growth is capped by available nutrients using the documented biomass yields.
     * No death or maintenance is modeled; the controller chooses strain parameters and timing.
     */
    public void step(double seconds, double optimalTemperature, double maxGrowthRate,
                     double carryingCapacity) {
        requireNonnegativeFinite(seconds, "seconds");
        requireNonnegativeFinite(maxGrowthRate, "maxGrowthRate");
        requireNonnegativeFinite(carryingCapacity, "carryingCapacity");
        if (!Double.isFinite(optimalTemperature)) {
            throw new IllegalArgumentException("optimalTemperature must be finite");
        }
        if (volume <= 0 || biomass <= 0.0 || seconds == 0.0 || maxGrowthRate == 0.0) return;
        double liters = volume / 1000.0;
        double capacity = carryingCapacity * liters;
        if (biomass >= capacity) return;
        double phFactor = Math.max(0.0, 1.0 - Math.abs(getPh() - PH_OPTIMUM) / 4.0);
        double temperatureFactor = Math.max(0.0, 1.0 - Math.abs(temperature - optimalTemperature) / 20.0);
        double rate = maxGrowthRate * phFactor * temperatureFactor *
                monod(carbon / liters, CARBON_HALF_SATURATION) * monod(nitrogen / liters, NITROGEN_HALF_SATURATION) *
                monod(oxygen / liters, OXYGEN_HALF_SATURATION);
        if (rate <= 0.0) return;
        double exponent = -rate * seconds;
        double room = capacity - biomass;
        double growth = room * -Math.expm1(exponent) /
                (1.0 + (room / biomass) * Math.exp(exponent));
        growth = Math.min(growth, Math.min(carbon * CARBON_YIELD,
                Math.min(nitrogen * NITROGEN_YIELD, oxygen * OXYGEN_YIELD)));
        if (growth <= 0.0) return;
        biomass += growth;
        carbon = Math.max(0.0, carbon - growth / CARBON_YIELD);
        nitrogen = Math.max(0.0, nitrogen - growth / NITROGEN_YIELD);
        oxygen = Math.max(0.0, oxygen - growth / OXYGEN_YIELD);
        acid += growth * ACID_YIELD;
    }

    /** Below half-saturation, this nutrient cuts its growth factor below 50%. */
    public boolean isCarbonLow() {
        return volume > 0 && carbon / (volume / 1000.0) < CARBON_HALF_SATURATION;
    }

    public boolean isNitrogenLow() {
        return volume > 0 && nitrogen / (volume / 1000.0) < NITROGEN_HALF_SATURATION;
    }

    public boolean isOxygenLow() {
        return volume > 0 && oxygen / (volume / 1000.0) < OXYGEN_HALF_SATURATION;
    }

    private static double monod(double concentration, double halfSaturation) {
        return concentration <= 0.0 ? 0.0 : concentration / (halfSaturation + concentration);
    }

    private static void requireNonnegativeFinite(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be finite and nonnegative");
        }
    }
}
