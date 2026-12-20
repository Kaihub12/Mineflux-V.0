package br.com.mineflux.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Reusable module blueprints and per-tool installations. */
public record Arsenal(Set<String> blueprints, Map<String, ModuleSet> installed) {
    public static final Arsenal EMPTY = new Arsenal(Set.of(), Map.of());

    public Arsenal {
        Set<String> validBlueprints = new HashSet<>();
        if (blueprints != null) {
            for (String id : blueprints) if (ToolModule.byId(id) != null) validBlueprints.add(id);
        }
        blueprints = Set.copyOf(validBlueprints);

        Map<String, ModuleSet> validInstallations = new HashMap<>();
        if (installed != null) {
            for (var entry : installed.entrySet()) {
                String gearId = entry.getKey();
                ModuleSet modules = entry.getValue();
                if (Gear.byId(gearId) == null || modules == null) continue;
                ModuleSet valid = modules.filter(blueprints);
                if (!valid.empty()) validInstallations.put(gearId, valid);
            }
        }
        installed = Map.copyOf(validInstallations);
    }

    public boolean owns(ToolModule module) {
        return module != null && blueprints.contains(module.id);
    }

    public ToolModule module(Gear gear, ToolModule.Slot slot) {
        if (gear == null || slot == null) return null;
        return ToolModule.byId(equipped(gear).id(slot));
    }

    /** Configuração atual daquela ferramenta, não a coleção de esquemas. */
    public ModuleSet equipped(Gear gear) {
        return gear == null ? ModuleSet.EMPTY : installed.getOrDefault(gear.id, ModuleSet.EMPTY);
    }

    public boolean wideHeadLocked(Gear gear, Map<String, Long> masteryBlocks) {
        return module(gear, ToolModule.Slot.HEAD) == ToolModule.WIDE_HEAD
                && !GearMastery.wideHeadReady(gear, masteryBlocks);
    }

    /** Visão para uma expedição ou prévia. A instalação original continua no perfil. */
    public Arsenal effectiveFor(Gear gear, Map<String, Long> masteryBlocks) {
        return wideHeadLocked(gear, masteryBlocks) ? remove(gear, ToolModule.Slot.HEAD) : this;
    }

    /** Substituição atômica de três encaixes; null rejeita sem editar esquemas ou outras ferramentas. */
    Arsenal restore(Gear gear, ModuleSet requested) {
        if (requested == null || !requested.equals(requested.filter(blueprints))) return null;
        if (gear == null) return requested.empty() ? this : null;
        if (requested.equals(equipped(gear))) return this;
        Map<String, ModuleSet> next = new HashMap<>(installed);
        if (requested.empty()) next.remove(gear.id); else next.put(gear.id, requested);
        return new Arsenal(blueprints, next);
    }

    public Arsenal unlock(ToolModule module) {
        if (module == null || owns(module)) return this;
        Set<String> next = new HashSet<>(blueprints);
        next.add(module.id);
        return new Arsenal(next, installed);
    }

    public Arsenal install(Gear gear, ToolModule module) {
        if (gear == null || !owns(module)) return this;
        ModuleSet current = installed.getOrDefault(gear.id, ModuleSet.EMPTY);
        if (module.id.equals(current.id(module.slot))) return this;
        Map<String, ModuleSet> next = new HashMap<>(installed);
        next.put(gear.id, current.with(module.slot, module.id));
        return new Arsenal(blueprints, next);
    }

    public Arsenal remove(Gear gear, ToolModule.Slot slot) {
        if (gear == null || slot == null) return this;
        ModuleSet current = installed.get(gear.id);
        if (current == null || current.id(slot).isEmpty()) return this;
        ModuleSet nextSet = current.with(slot, "");
        Map<String, ModuleSet> next = new HashMap<>(installed);
        if (nextSet.empty()) next.remove(gear.id); else next.put(gear.id, nextSet);
        return new Arsenal(blueprints, next);
    }

    public double speedFactor(Gear gear) {
        ToolModule module = module(gear, ToolModule.Slot.CORE);
        return module == null ? 1 : module.speedFactor();
    }

    public double saleFactor(Gear gear) {
        ToolModule module = module(gear, ToolModule.Slot.CORE);
        return module == null ? 1 : module.saleFactor();
    }

    public double criticalBonus(Gear gear) {
        ToolModule module = module(gear, ToolModule.Slot.HEAD);
        return module == null ? 0 : module.criticalBonus();
    }

    public double rareBonus(Gear gear) {
        ToolModule module = module(gear, ToolModule.Slot.SOCKET);
        return module == null ? 0 : module.rareBonus();
    }

    public double cooldownBonus(Gear gear) {
        ToolModule module = module(gear, ToolModule.Slot.SOCKET);
        return module == null ? 0 : module.cooldownBonus();
    }

    public int areaBonus(Gear gear) {
        ToolModule module = module(gear, ToolModule.Slot.HEAD);
        return module == null ? 0 : module.areaBonus();
    }

    public record ModuleSet(String head, String core, String socket) {
        public static final ModuleSet EMPTY = new ModuleSet("", "", "");

        public ModuleSet {
            head = valid(head, ToolModule.Slot.HEAD);
            core = valid(core, ToolModule.Slot.CORE);
            socket = valid(socket, ToolModule.Slot.SOCKET);
        }

        public String id(ToolModule.Slot slot) {
            return switch (slot) {
                case HEAD -> head;
                case CORE -> core;
                case SOCKET -> socket;
            };
        }

        public ModuleSet with(ToolModule.Slot slot, String id) {
            return switch (slot) {
                case HEAD -> new ModuleSet(id, core, socket);
                case CORE -> new ModuleSet(head, id, socket);
                case SOCKET -> new ModuleSet(head, core, id);
            };
        }

        public ModuleSet filter(Set<String> owned) {
            return new ModuleSet(owned.contains(head) ? head : "",
                    owned.contains(core) ? core : "", owned.contains(socket) ? socket : "");
        }

        public boolean empty() { return head.isEmpty() && core.isEmpty() && socket.isEmpty(); }

        private static String valid(String id, ToolModule.Slot slot) {
            ToolModule module = ToolModule.byId(id);
            return module != null && module.slot == slot ? id : "";
        }
    }
}
