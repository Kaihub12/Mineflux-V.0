package br.com.mineflux.core;

/** Energia e recargas transitórias da câmara privada. */
public final class ActivePowers {
    public static final int MAX_ENERGY = 100;
    private static final int INITIAL_ENERGY = 40;
    private static final int ENERGY_PER_BREAK = 5;

    public enum Slot { TOOL, CARD }
    public enum Readiness { READY, UNAVAILABLE, COOLDOWN, ENERGY }

    public final ActivePower tool;
    public ActivePower card;
    public final ArcanaBoon boon=new ArcanaBoon();
    private final java.util.List<ActivePower> cardPowers;
    private final java.util.EnumMap<ActivePower,Long> cardReady=new java.util.EnumMap<>(ActivePower.class);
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
        cardPowers=attributes.deck().deck().stream().map(FluxCard::byId).map(ActivePower::fromCard)
                .filter(power->power!=ActivePower.NONE).distinct().toList();
        cooldownReduction = attributes.cooldownReduction();
        rechargePerBreak=ENERGY_PER_BREAK+(int)Math.round(ENERGY_PER_BREAK*attributes.deck().boundedBonus(FluxCard.HERMIT,1));
        energyDiscount=(int)Math.round(10*attributes.deck().boundedBonus(FluxCard.JUDGEMENT,.30))
                +(int)Math.round(2*attributes.deck().boundedBonus(FluxCard.DUPLICATION,1));
    }

    public ActivePower power(Slot slot) { return slot == Slot.TOOL ? tool : card; }
    public int energy() { return energy; }
    public long readyAt(Slot slot) { return slot==Slot.CARD?cardReady.getOrDefault(card,0L):readyAt[slot.ordinal()]; }
    public boolean cycleCard() {
        if(cardPowers.size()<2)return false;
        card=cardPowers.get((cardPowers.indexOf(card)+1)%cardPowers.size());
        return true;
    }

    public boolean recharge() { return recharge(Long.MIN_VALUE); }
    public boolean recharge(long now) {
        if (energy == MAX_ENERGY || (tool == ActivePower.NONE && card == ActivePower.NONE)) return false;
        energy = Math.min(MAX_ENERGY, energy + aspect.recharge(rechargePerBreak,now)+boon.energyBonus(now));
        return true;
    }

    public Readiness readiness(Slot slot, long tick) {return readiness(slot,tick,Long.MIN_VALUE);}
    public Readiness readiness(Slot slot, long tick,long now) {
        var power = power(slot);
        if (power == ActivePower.NONE) return Readiness.UNAVAILABLE;
        if (tick < readyAt(slot)) return Readiness.COOLDOWN;
        return energy >= cost(power,now) ? Readiness.READY : Readiness.ENERGY;
    }

    public int cost(ActivePower power) { return power==ActivePower.NONE?0:Math.max(1,power.energy-energyDiscount); }
    public int cost(ActivePower power,long now) { return power==ActivePower.NONE?0:Math.max(1,cost(power)+aspect.energyExtra(now)-boon.energyDiscount(now)); }

    public boolean sustainCooldown(Slot slot,long levelGameTime,int rank) {
        if(power(slot)==ActivePower.NONE||power(slot)==ActivePower.COSMIC_SACRIFICE||power(slot)==ActivePower.AWAKENING)return false;
        long old=readyAt(slot),next=SanctuaryVariants.sustainedReady(levelGameTime,old,rank);
        if(next==old)return false;
        if(slot==Slot.CARD)cardReady.put(card,next);else readyAt[slot.ordinal()]=next;
        return true;
    }

    public boolean spend(Slot slot, long tick) { return spend(slot,tick,Long.MIN_VALUE); }
    public boolean spend(Slot slot, long tick, long now) {
        if (power(slot)==ActivePower.NONE || tick<readyAt(slot) || aspect.suppressPower(now)
                || energy < cost(power(slot),now)) return false;
        var power = power(slot);
        energy -= cost(power,now);
        long next = power == ActivePower.COSMIC_SACRIFICE || power == ActivePower.AWAKENING ? Long.MAX_VALUE / 2
                : tick + (long)Math.ceil(power.cooldownTicks * (1 - cooldownReduction));
        if(slot==Slot.CARD)cardReady.put(power,next);else readyAt[slot.ordinal()]=next;
        return true;
    }
}
