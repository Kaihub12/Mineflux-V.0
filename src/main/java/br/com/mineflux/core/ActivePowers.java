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
    private final double cooldownReduction;
    private final long[] readyAt = new long[Slot.values().length];
    private int energy = INITIAL_ENERGY;

    public ActivePowers(MiningAttributes attributes) {
        tool = ActivePower.fromTool(attributes.gear());
        card = ActivePower.fromDeck(attributes.deck());
        cooldownReduction = attributes.cooldownReduction();
    }

    public ActivePower power(Slot slot) { return slot == Slot.TOOL ? tool : card; }
    public int energy() { return energy; }
    public long readyAt(Slot slot) { return readyAt[slot.ordinal()]; }

    public boolean recharge() {
        if (energy == MAX_ENERGY || (tool == ActivePower.NONE && card == ActivePower.NONE)) return false;
        energy = Math.min(MAX_ENERGY, energy + ENERGY_PER_BREAK);
        return true;
    }

    public Readiness readiness(Slot slot, long tick) {
        var power = power(slot);
        if (power == ActivePower.NONE) return Readiness.UNAVAILABLE;
        if (tick < readyAt(slot)) return Readiness.COOLDOWN;
        return energy >= power.energy ? Readiness.READY : Readiness.ENERGY;
    }

    public boolean spend(Slot slot, long tick) {
        if (readiness(slot, tick) != Readiness.READY) return false;
        var power = power(slot);
        energy -= power.energy;
        readyAt[slot.ordinal()] = tick + (long)Math.ceil(power.cooldownTicks * (1 - cooldownReduction));
        return true;
    }
}
