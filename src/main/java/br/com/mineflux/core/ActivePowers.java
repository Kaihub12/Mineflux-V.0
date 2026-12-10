package br.com.mineflux.core;

/** Energia e recargas transitórias da câmara privada. */
public final class ActivePowers {
    public static final int MAX_ENERGY = 100;
    private static final int INITIAL_ENERGY = 40;
    private static final int ENERGY_PER_BREAK = 5;

    public enum Slot { TOOL, CARD }
    public enum Readiness { READY, UNAVAILABLE, COOLDOWN, ENERGY }

    public final ActivePower tool;
    public final ActivePower card;
    public final CosmicSacrifice cosmic = new CosmicSacrifice();
    public final ArcanaAspect aspect;
    private final double cooldownReduction;
    private final long[] readyAt = new long[Slot.values().length];
    private int energy = INITIAL_ENERGY;
    private final int rechargePerBreak;
    private final int energyDiscount;

    public ActivePowers(MiningAttributes attributes) { this(attributes,null); }
    public ActivePowers(MiningAttributes attributes, FluxCard shadow) {
        aspect=new ArcanaAspect(shadow);
        tool = ActivePower.fromTool(attributes.gear());
        card = ActivePower.fromDeck(attributes.deck());
        cooldownReduction = attributes.cooldownReduction();
        rechargePerBreak=ENERGY_PER_BREAK+(int)Math.round(ENERGY_PER_BREAK*attributes.deck().boundedBonus(FluxCard.HERMIT,1));
        energyDiscount=(int)Math.round(10*attributes.deck().boundedBonus(FluxCard.JUDGEMENT,.30));
    }

    public ActivePower power(Slot slot) { return slot == Slot.TOOL ? tool : card; }
    public int energy() { return energy; }
    public long readyAt(Slot slot) { return readyAt[slot.ordinal()]; }

    public boolean recharge() { return recharge(Long.MIN_VALUE); }
    public boolean recharge(long now) {
        if (energy == MAX_ENERGY || (tool == ActivePower.NONE && card == ActivePower.NONE)) return false;
        energy = Math.min(MAX_ENERGY, energy + aspect.recharge(rechargePerBreak,now));
        return true;
    }

    public Readiness readiness(Slot slot, long tick) {
        var power = power(slot);
        if (power == ActivePower.NONE) return Readiness.UNAVAILABLE;
        if (tick < readyAt(slot)) return Readiness.COOLDOWN;
        return energy >= cost(power) ? Readiness.READY : Readiness.ENERGY;
    }

    public int cost(ActivePower power) { return power==ActivePower.NONE?0:Math.max(1,power.energy-energyDiscount); }

    public boolean spend(Slot slot, long tick) { return spend(slot,tick,Long.MIN_VALUE); }
    public boolean spend(Slot slot, long tick, long now) {
        if (readiness(slot, tick) != Readiness.READY || aspect.suppressPower(now)
                || energy < cost(power(slot))+aspect.energyExtra(now)) return false;
        var power = power(slot);
        energy -= cost(power)+aspect.energyExtra(now);
        readyAt[slot.ordinal()] = power == ActivePower.COSMIC_SACRIFICE ? Long.MAX_VALUE / 2
                : tick + (long)Math.ceil(power.cooldownTicks * (1 - cooldownReduction));
        return true;
    }
}
