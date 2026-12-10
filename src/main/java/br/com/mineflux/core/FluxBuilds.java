package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Persistent presets of an owned tool and card deck. */
public record FluxBuilds(List<FluxBuild> slots, long revision) {
    public static final int SLOT_COUNT = 3;
    public static final FluxBuild EMPTY_BUILD = new FluxBuild(false, "", List.of());
    public static final FluxBuilds EMPTY = new FluxBuilds(List.of(), 0);

    public FluxBuilds {
        if (slots == null) slots = List.of();
        List<FluxBuild> normalized = new ArrayList<>(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            normalized.add(i < slots.size() && slots.get(i) != null ? slots.get(i) : EMPTY_BUILD);
        }
        slots = List.copyOf(normalized);
        revision = Math.max(0, revision);
    }

    public FluxBuild at(int slot) {
        return slot >= 0 && slot < SLOT_COUNT ? slots.get(slot) : EMPTY_BUILD;
    }

    public FluxBuilds save(int slot, GearLoadout gear, CardAlbum album, long expectedRevision) {
        if (!validRequest(slot, expectedRevision) || album.deck().size() > CardAlbum.MAX_SLOTS) return this;
        FluxBuild snapshot = new FluxBuild(true, gear.selected(), album.deck());
        if (snapshot.equals(at(slot))) return this;
        return replace(slot, snapshot);
    }

    public FluxBuilds clear(int slot, long expectedRevision) {
        if (!validRequest(slot, expectedRevision) || at(slot).equals(EMPTY_BUILD)) return this;
        return replace(slot, EMPTY_BUILD);
    }

    public Applied apply(int slot, GearLoadout ownedGear, CardAlbum album, int maximumSlots,
                         long expectedRevision) {
        if (!validRequest(slot, expectedRevision) || album.revision() == Long.MAX_VALUE) return null;
        FluxBuild build = at(slot);
        int limit = Math.min(album.slots(), Math.clamp(maximumSlots, 0, CardAlbum.MAX_SLOTS));
        if (!build.saved() || build.deck().size() > limit) return null;

        Gear selected = build.gearId().isEmpty() ? null : Gear.byId(build.gearId());
        if (!build.gearId().isEmpty() && (selected == null || ownedGear.level(selected) == 0)) return null;

        Map<String, Integer> requiredCopies = new HashMap<>();
        for (String id : build.deck()) {
            FluxCard card = FluxCard.byId(id);
            if (card == null) return null;
            requiredCopies.merge(id, 1, Integer::sum);
        }
        for (var entry : requiredCopies.entrySet()) {
            FluxCard card = FluxCard.byId(entry.getKey());
            if (album.owned(card) < entry.getValue()) return null;
        }

        GearLoadout nextGear = selected == ownedGear.active() ? ownedGear
                : new GearLoadout(selected == null ? "" : selected.id, ownedGear.levels());
        CardAlbum nextAlbum = build.deck().equals(album.deck()) ? album
                : new CardAlbum(album.copies(), album.levels(), build.deck(), album.slots(), album.packs(),
                        album.revision() + 1, album.pending(), album.builds());
        return new Applied(nextGear, nextAlbum);
    }

    private boolean validRequest(int slot, long expectedRevision) {
        return slot >= 0 && slot < SLOT_COUNT && expectedRevision == revision && revision < Long.MAX_VALUE;
    }

    private FluxBuilds replace(int slot, FluxBuild build) {
        List<FluxBuild> next = new ArrayList<>(slots);
        next.set(slot, build);
        return new FluxBuilds(next, revision + 1);
    }

    public record FluxBuild(boolean saved, String gearId, List<String> deck) {
        public FluxBuild {
            gearId = gearId == null ? "" : gearId;
            deck = deck == null ? List.of() : List.copyOf(deck);
        }
    }

    public record Applied(GearLoadout gear, CardAlbum album) {}
}
