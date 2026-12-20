package br.com.mineflux.client;

import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.BuildComparison;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import java.util.List;
import java.util.Map;

/** Prévia imutável: lê a configuração da Oficina, sem enviar ações ou simular o inventário. */
record WorkshopPreview(Gear equipped, int equippedLevel, Gear candidate, int ownedLevel, int shownLevel,
                       Quote quote, List<BuildComparison.Change> changes) {
    enum Offer { OWNED, BUY, EVOLVE }
    record Quote(Offer offer, long cost, long missingCoins, boolean meetsRequirements) {}

    static WorkshopPreview of(GearLoadout loadout, Gear candidate, boolean showNext,
                              boolean eligible, long coins, Map<String, Long> masteryBlocks) {
        Gear equipped = loadout.active();
        int equippedLevel = equipped == null ? 0 : Math.clamp(loadout.level(equipped), 0, Gear.MAX_LEVEL);
        if (equippedLevel == 0) equipped = null;
        int owned = Math.clamp(loadout.level(candidate), 0, Gear.MAX_LEVEL);
        Offer offer = owned == 0 ? Offer.BUY : showNext && owned < Gear.MAX_LEVEL ? Offer.EVOLVE : Offer.OWNED;
        int shown = switch (offer) {
            case BUY -> 1;
            case EVOLVE -> owned + 1;
            case OWNED -> owned;
        };
        long cost = switch (offer) {
            case BUY -> candidate.price;
            case EVOLVE -> candidate.upgradeCost(owned);
            case OWNED -> 0;
        };
        var quote = new Quote(offer, cost, Math.max(0, cost - Math.max(0, coins)), offer != Offer.BUY || eligible);
        var arsenal = loadout.arsenal();
        var before = BuildComparison.toolOnly(equipped, equippedLevel, arsenal.effectiveFor(equipped, masteryBlocks));
        var after = BuildComparison.toolOnly(candidate, shown,
                owned == 0 ? Arsenal.EMPTY : arsenal.effectiveFor(candidate, masteryBlocks));
        return new WorkshopPreview(equipped, equippedLevel, candidate, owned, shown, quote,
                BuildComparison.compare(before, after));
    }

    boolean canPreviewNext() { return ownedLevel > 0 && ownedLevel < Gear.MAX_LEVEL; }

    double value(BuildComparison.Metric metric, boolean equippedSide) {
        var change = changes.stream().filter(c -> c.metric() == metric).findFirst().orElseThrow();
        return equippedSide ? change.before() : change.after();
    }
}
