package br.com.mineflux.core;

import java.util.HashMap;
import java.util.Map;

/** Uma compra ou evolução só vale para o nível que a interface exibiu. */
public record GearLoadout(String selected, Map<String, Integer> levels, Arsenal arsenal) {
    public static final GearLoadout EMPTY = new GearLoadout("", Map.of(), Arsenal.EMPTY);

    public GearLoadout {
        levels = Map.copyOf(levels);
        arsenal = arsenal == null ? Arsenal.EMPTY : arsenal;
        if (Gear.byId(selected) == null || !levels.containsKey(selected)) selected = "";
    }

    public GearLoadout(String selected, Map<String, Integer> levels) {
        this(selected, levels, Arsenal.EMPTY);
    }

    public int level(Gear gear) { return levels.getOrDefault(gear.id, 0); }

    public GearLoadout withLevel(Gear gear, int level) {
        if (gear == null || level != this.level(gear) + 1 || level > Gear.MAX_LEVEL) return this;
        Map<String, Integer> next = new HashMap<>(levels);
        if (level == 0) next.remove(gear.id); else next.put(gear.id, level);
        return new GearLoadout(selected, next, arsenal);
    }

    public Gear active() { return Gear.byId(selected); }

    public GearLoadout select(Gear gear) {
        return level(gear) == 0 ? this : new GearLoadout(gear.id, levels, arsenal);
    }

    public GearLoadout deselect() {
        return selected.isEmpty() ? this : new GearLoadout("", levels, arsenal);
    }

    public GearLoadout withArsenal(Arsenal next) {
        return next == arsenal ? this : new GearLoadout(selected, levels, next);
    }

    public GearLoadout advance(Gear gear, int expectedLevel) {
        int current = level(gear);
        if (current != expectedLevel || current >= Gear.MAX_LEVEL) return this;
        Map<String, Integer> next = new HashMap<>(levels);
        next.put(gear.id, current + 1);
        return new GearLoadout(selected, next, arsenal);
    }
}
