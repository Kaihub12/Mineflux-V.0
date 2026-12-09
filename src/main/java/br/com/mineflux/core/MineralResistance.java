package br.com.mineflux.core;

import java.util.HashMap;
import java.util.Map;

/** Uma instância por geração do poço. Só blocos parcialmente danificados ocupam memória. */
public final class MineralResistance {
    private final Map<Long, Integer> remaining = new HashMap<>();

    public static int integrity(String block) {
        return switch (block) {
            case "minecraft:deepslate_diamond_ore" -> 4;
            case "minecraft:deepslate_emerald_ore" -> 6;
            case "minecraft:ancient_debris" -> 8;
            default -> 0;
        };
    }

    public record Hit(int remaining, boolean critical) {}

    public Hit strike(long position, int maximum, double power, double chance, double roll) {
        boolean critical = roll < chance;
        int damage = Math.max(1, (int) power) * (critical ? 2 : 1);
        int left = Math.max(0, remaining.getOrDefault(position, maximum) - damage);
        if (left == 0) remaining.remove(position);
        else remaining.put(position, left);
        return new Hit(left, critical);
    }
}
