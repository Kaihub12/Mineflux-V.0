package br.com.mineflux.core;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Prévia da próxima expedição: usa as validações de aplicar sem persistir a carga candidata. */
public final class PresetComparison {
    public enum Status { READY, INVALID, LOCKED }

    public record Delta(BuildComparison.Metric metric, double before, double after, boolean afterAtCap) {}
    public record Preview(int slot, Status status, Arsenal.ModuleSet modules, List<Delta> changes) {
        public Preview {
            changes = List.copyOf(changes);
        }
        public boolean ready(){return status == Status.READY;}
    }

    public static Preview preview(int slot, GearLoadout current, CardAlbum album, ProgressionData progression,
                                  int maxSlots, Map<String, Long> masteryBlocks, Predicate<Gear> eligible) {
        FluxBuilds builds = album.builds();
        if (!builds.at(slot).saved()) return null;
        var applied = builds.apply(slot, current, album, maxSlots, builds.revision());
        if (applied == null) return unavailable(slot, Status.INVALID);
        Gear target = applied.gear().active();
        if (target != null && (!eligible.test(target) || applied.gear().arsenal().wideHeadLocked(target, masteryBlocks)))
            return unavailable(slot, Status.LOCKED);
        var before = attributes(current, album, progression, masteryBlocks);
        var after = attributes(applied.gear(), applied.album(), progression, masteryBlocks);
        var changes = BuildComparison.compare(before, after).stream()
                .filter(change -> change.direction() != BuildComparison.Direction.SAME)
                .map(change -> new Delta(change.metric(), change.before(), change.after(), change.afterAtCap())).toList();
        return new Preview(slot, Status.READY, applied.gear().arsenal().equipped(target), changes);
    }

    private static MiningAttributes attributes(GearLoadout gear, CardAlbum album, ProgressionData progression,
                                               Map<String, Long> masteryBlocks) {
        Gear active = gear.active();
        // A regra da próxima entrada considera a Sombra sem bônus, mas identifica a
        // sinergia pelo deck original; não consome a Sombra só por fazer a prévia.
        var synergy = MiningAttributes.activeSynergy(progression, gear, album);
        return new MiningAttributes(active, active == null ? 0 : gear.level(active), progression,
                album.withoutBonus(album.nextShadow()), synergy, gear.arsenal().effectiveFor(active, masteryBlocks));
    }

    private static Preview unavailable(int slot, Status status) {
        return new Preview(slot, status, Arsenal.ModuleSet.EMPTY, List.of());
    }

    private PresetComparison(){}
}
