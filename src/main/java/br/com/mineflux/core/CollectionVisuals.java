package br.com.mineflux.core;

/** Regras visuais da coleta; nunca cria itens nem altera quantidade econômica. */
public final class CollectionVisuals {
    public enum Rarity { COMMON, UNCOMMON, RARE, EPIC }

    /** A faixa usa o valor unitário já cadastrado para o recurso. */
    public static Rarity rarity(String resourceId) {
        long value = Economy.PRICES.getOrDefault(resourceId, 0L);
        if (value >= 180) return Rarity.EPIC;
        if (value >= 50) return Rarity.RARE;
        if (value >= 20) return Rarity.UNCOMMON;
        return Rarity.COMMON;
    }

    public static int fragments(int accepted, int intensity) {
        if (accepted <= 0 || intensity <= 0) return 0;
        int tier = Math.min(12, 2 + 31 - Integer.numberOfLeadingZeros(accepted));
        return tier * Math.min(3, intensity);
    }

    private CollectionVisuals() {}
}
