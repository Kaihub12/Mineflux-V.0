package br.com.mineflux.core;

/** Persistent, interchangeable upgrades for the head, core, and socket of a tool. */
public enum ToolModule {
    FOCUSED_HEAD("focused_head", Slot.HEAD, 900),
    WIDE_HEAD("wide_head", Slot.HEAD, 900),
    OVERCLOCK_CORE("overclock_core", Slot.CORE, 1800),
    VALUE_CORE("value_core", Slot.CORE, 1800),
    PROSPECTOR_SOCKET("prospector_socket", Slot.SOCKET, 3600),
    CAPACITOR_SOCKET("capacitor_socket", Slot.SOCKET, 3600);

    public enum Slot { HEAD, CORE, SOCKET }

    public final String id;
    public final Slot slot;
    public final long price;

    ToolModule(String id, Slot slot, long price) {
        this.id = id;
        this.slot = slot;
        this.price = price;
    }

    public static ToolModule byId(String id) {
        if (id == null) return null;
        for (ToolModule module : values()) if (module.id.equals(id)) return module;
        return null;
    }

    public String nameKey() { return "module.mineflux." + id + ".name"; }
    public String descKey() { return "module.mineflux." + id + ".desc"; }

    public double speedFactor() { return this == OVERCLOCK_CORE ? 1.10 : 1; }
    public double saleFactor() { return this == VALUE_CORE ? 1.08 : 1; }
    public double criticalBonus() { return this == FOCUSED_HEAD ? 0.10 : 0; }
    public double rareBonus() { return this == PROSPECTOR_SOCKET ? 0.05 : 0; }
    public double cooldownBonus() { return this == CAPACITOR_SOCKET ? 0.10 : 0; }
    public int areaBonus() { return this == WIDE_HEAD ? 1 : 0; }
}
