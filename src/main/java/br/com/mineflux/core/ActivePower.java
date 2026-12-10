package br.com.mineflux.core;

import java.util.Locale;

/** Catálogo das ativações disponíveis para o equipamento e o deck congelados. */
public enum ActivePower {
    NONE(0, 0),
    STRIKE(15, 4),
    GEODE_BURST(20, 7),
    VOLCANIC_WAVE(30, 9),
    PLASMA_BORE(25, 7),
    ABYSSAL_CHAIN(30, 9),
    QUANTUM_PULSE(35, 10),
    FRACTURE(25, 8),
    DOMINO(25, 8),
    SINGULARITY(30, 9),
    UNSTABLE(35, 10),
    COSMIC_SACRIFICE(40, 40),
    ABUNDANCE(25, 35), REBIRTH(25, 35), GUIDING_STAR(20, 35),
    HARMONY(25, 40), SOLAR_APOGEE(30, 40), AWAKENING(35, 40),
    CONVERGENCE(40, 45), GREED_PACT(35, 45);

    public final int energy;
    public final int cooldownTicks;

    ActivePower(int energy, int cooldownSeconds) {
        this.energy = energy;
        this.cooldownTicks = cooldownSeconds * 20;
    }

    public String nameKey() { return "power.mineflux." + name().toLowerCase(Locale.ROOT); }

    public static ActivePower fromTool(Gear gear) {
        if (gear == null) return NONE;
        return switch (gear) {
            case INDUSTRIAL -> STRIKE;
            case CRYSTAL -> GEODE_BURST;
            case VOLCANIC -> VOLCANIC_WAVE;
            case PLASMA -> PLASMA_BORE;
            case ABYSSAL -> ABYSSAL_CHAIN;
            case QUANTUM -> QUANTUM_PULSE;
        };
    }

    public static ActivePower fromCard(FluxCard card) {
        if (card == null || card.rarity < 3) return NONE;
        return switch (card) {
            case FRACTURE -> FRACTURE;
            case TIME -> COSMIC_SACRIFICE;
            case SINGULARITY -> SINGULARITY;
            case UNSTABLE -> GREED_PACT;
            case TRIPLICATION -> ABUNDANCE;
            case DEATH -> REBIRTH;
            case STAR -> GUIDING_STAR;
            case ALCHEMY -> HARMONY;
            case MIDAS -> SOLAR_APOGEE;
            case JUDGEMENT -> AWAKENING;
            case INFINITE -> CONVERGENCE;
            default -> NONE;
        };
    }

    public static ActivePower fromDeck(CardAlbum deck) {
        if (deck.equipped(FluxCard.TIME) > 0) return COSMIC_SACRIFICE;
        for (String id : deck.deck()) {
            ActivePower power = fromCard(FluxCard.byId(id));
            if (power != NONE) return power;
        }
        return NONE;
    }
}
