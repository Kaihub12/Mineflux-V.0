package br.com.mineflux.core;

import java.util.Locale;

public enum FluxCard {
    DUPLICATION("Duplicação", 1, Kind.VENDA, "Venda", 2),
    TRIPLICATION("Triplicação", 3, Kind.VENDA, "Venda", 3),
    OVERLOAD("Sobrecarga", 5, Kind.VENDA, "Venda", 5),
    FORTUNE("Fortuna", 1, Kind.COLETA, "Bônus", 1.25),
    FRACTURE("Fratura Sísmica", 3, Kind.CORTE, "Área", 2),
    DOMINO("Efeito Dominó", 2, Kind.CORTE, "Cadeia", 2),
    TIME("Dilatação Temporal", 2, Kind.SUPORTE, "Tempo", 1.25),
    EXPANSION("Expansão", 0, Kind.SUPORTE, "Mochila", 1.5),
    ALCHEMY("Alquimia", 4, Kind.COLETA, "Conversão", 1.20),
    SPEED("Aceleração", 0, Kind.SUPORTE, "Velocidade", 1.3),
    MIDAS("Toque de Midas", 4, Kind.VENDA, "Venda", 1.75),
    SINGULARITY("Singularidade", 5, Kind.CORTE, "Atração", 2),
    ECHO("Eco Mineral", 2, Kind.COLETA, "Repetição", 1.25),
    UNSTABLE("Núcleo Instável", 4, Kind.CORTE, "Explosão", 2),
    INFINITE("Fluxo Infinito", 6, Kind.VENDA, "Venda", 10);

    public enum Kind { VENDA, COLETA, CORTE, SUPORTE }
    public static final String[] RARITIES = {"Comum","Incomum","Rara","Épica","Lendária","Mítica","Cósmica"};
    public final String title, ability;
    public final Kind kind;
    public final int rarity;
    private final double base;

    FluxCard(String title, int rarity, Kind kind, String ability, double base) {
        this.title=title; this.rarity=rarity; this.kind=kind; this.ability=ability; this.base=base;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public static FluxCard byId(String id) {
        if (id == null || id.isEmpty()) return null;
        for (FluxCard card : values()) if (card.id().equals(id)) return card;
        return null;
    }
    public double factor(int level) { return 1 + (base-1)*(1 + .25*(level-1)); }
    public int price() { return 100 << rarity; }
    public int weight() { return 1 << (6-rarity); }
}
