package br.com.mineflux.core;

import java.util.Locale;

public enum FluxCard {
    DUPLICATION(1, "I", "O Mago", 1, Kind.VENDA, "Manifestação", 2),
    TRIPLICATION(3, "III", "A Imperatriz", 3, Kind.VENDA, "Abundância", 3),
    OVERLOAD(4, "IV", "O Imperador", 2, Kind.VENDA, "Domínio", 4),
    FORTUNE(10, "X", "A Roda da Fortuna", 1, Kind.COLETA, "Destino", 1.25),
    FRACTURE(16, "XVI", "A Torre", 3, Kind.CORTE, "Colapso", 2),
    DOMINO(6, "VI", "Os Enamorados", 2, Kind.CORTE, "Conexão", 2),
    TIME(12, "XII", "O Enforcado", 6, Kind.SUPORTE, "Sacrifício Cósmico", 1.25),
    EXPANSION(11, "XI", "A Força", 0, Kind.SUPORTE, "Poder interior", 1.5),
    ALCHEMY(14, "XIV", "A Temperança", 4, Kind.COLETA, "Transmutação", 1.2),
    SPEED(7, "VII", "O Carro", 0, Kind.SUPORTE, "Avanço", 1.3),
    MIDAS(19, "XIX", "O Sol", 4, Kind.VENDA, "Prosperidade", 1.5),
    SINGULARITY(18, "XVIII", "A Lua", 5, Kind.CORTE, "Gravidade oculta", 2),
    ECHO(2, "II", "A Sacerdotisa", 2, Kind.COLETA, "Eco oculto", 1.25),
    UNSTABLE(15, "XV", "O Diabo", 4, Kind.CORTE, "Tentação", 2),
    INFINITE(21, "XXI", "O Mundo", 5, Kind.VENDA, "Totalidade", 6),
    FOOL(0, "0", "O Louco", 0, Kind.COLETA, "Acaso", 1.1),
    HIEROPHANT(5, "V", "O Hierofante", 1, Kind.SUPORTE, "Sabedoria", 1.1),
    JUSTICE(8, "VIII", "A Justiça", 2, Kind.SUPORTE, "Precisão", 1.1),
    HERMIT(9, "IX", "O Eremita", 2, Kind.SUPORTE, "Iluminação", 1.2),
    DEATH(13, "XIII", "A Morte", 3, Kind.COLETA, "Renascimento", 1.1),
    STAR(17, "XVII", "A Estrela", 3, Kind.SUPORTE, "Esperança", 1.15),
    JUDGEMENT(20, "XX", "O Julgamento", 5, Kind.SUPORTE, "Despertar", 1.1);

    public enum Kind { VENDA, COLETA, CORTE, SUPORTE }
    public static final String[] RARITIES = {"Comum","Incomum","Rara","Épica","Lendária","Mítica","Cósmica"};
    public final String numeral, title, ability;
    public final int arcanaNumber;
    public final Kind kind;
    public final int rarity;
    private final double base;

    FluxCard(int arcanaNumber, String numeral, String title, int rarity, Kind kind, String ability, double base) {
        this.arcanaNumber=arcanaNumber; this.numeral=numeral; this.title=title; this.rarity=rarity; this.kind=kind; this.ability=ability; this.base=base;
    }

    public int arcanaNumber() { return arcanaNumber; }
    /** Legacy IDs and ordinals are intentionally retained for saves, receipts and presets. */
    public String id() { return name().toLowerCase(Locale.ROOT); }
    public static FluxCard byId(String id) {
        if (id == null || id.isEmpty()) return null;
        for (FluxCard card : values()) if (card.id().equals(id)) return card;
        return null;
    }
    public double factor(int level) { return 1 + (base-1)*(1 + .15*(level-1)); }
    public int price() { return 100 << rarity; }
    public int weight() { return 1 << (6-rarity); }
}
