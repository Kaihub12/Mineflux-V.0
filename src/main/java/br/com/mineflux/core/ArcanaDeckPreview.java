package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.List;

/** Contrafactual local sobre o último álbum sincronizado. Nunca aplica ou sorteia uma carta. */
public final class ArcanaDeckPreview {
    public enum Operation {
        EQUIP, REPLACE, REORDER, REMOVE, REDEEM_EQUIP, REDEEM_STORE, LOCKED, NO_SPARE, INVALID, UNCHANGED
    }

    public record Preview(CardAlbum before, CardAlbum after, Operation operation, FluxCard card,
                          FluxCard replaced, int target, int limit) {
        public boolean changesDeck() { return !before.deck().equals(after.deck()); }
        public FluxCard outgoing() { return operation == Operation.REMOVE ? card : replaced; }
    }

    private ArcanaDeckPreview() {}

    public static int limit(CardAlbum album, int maxSlots) {
        return Math.max(0, Math.min(CardAlbum.MAX_SLOTS, Math.min(album.slots(), maxSlots)));
    }

    /** Colocar da coleção usa a mesma lista compacta (sem lacunas) que o servidor. */
    public static Preview placement(CardAlbum album, FluxCard card, int target, int maxSlots, boolean editable) {
        int limit = limit(album, maxSlots);
        if (!editable) return result(album, card, target, limit, Operation.LOCKED);
        if (card == null || target < 0 || target >= limit || album.deck().size() > limit)
            return result(album, card, target, limit, Operation.INVALID);
        if (album.owned(card) <= album.equipped(card))
            return result(album, card, target, limit, Operation.NO_SPARE);
        FluxCard replaced = at(album, target);
        CardAlbum next = album.moveToDeck(card.id(), target, maxSlots, album.revision());
        if (next == album) return result(album, card, target, limit, Operation.UNCHANGED);
        return new Preview(album, next, replaced == null ? Operation.EQUIP : Operation.REPLACE,
                card, replaced, Math.min(target, album.deck().size()), limit);
    }

    /** Arrastar carta equipada para casa vazia retira-a no Curador; não inventar uma lacuna. */
    public static Preview move(CardAlbum album, int source, int target, int maxSlots, boolean editable) {
        int limit = limit(album, maxSlots);
        FluxCard card = at(album, source);
        if (!editable) return result(album, card, target, limit, Operation.LOCKED);
        if (source < 0 || source >= limit || source >= album.deck().size() || target < -1 || target >= limit)
            return result(album, card, target, limit, Operation.INVALID);
        CardAlbum next = album.moveDeck(source, target, album.revision());
        if (next.deck().size() > limit) return result(album, card, target, limit, Operation.INVALID);
        if (next == album) return result(album, card, target, limit, Operation.UNCHANGED);
        return new Preview(album, next, next.deck().size() < album.deck().size() ? Operation.REMOVE : Operation.REORDER,
                card, null, target, limit);
    }

    /** CHOOSE só adiciona cópia e ocupa casa livre. O aspecto Luz/Sombra só sai no servidor. */
    public static Preview redeem(CardAlbum album, FluxCard card, int maxSlots) {
        int limit = limit(album, maxSlots);
        if (card == null || !album.pending().contains(card.id()))
            return result(album, card, -1, limit, Operation.INVALID);
        CardAlbum next = album.change(CardAlbum.Action.CHOOSE, card, 0, album.revision(), ignored -> {
            throw new AssertionError("Resgatar opção conhecida não deve sortear");
        }, maxSlots, FluxCard.RARITIES.length - 1).album();
        if (next == album) return result(album, card, -1, limit, Operation.UNCHANGED);
        boolean equip = next.deck().size() > album.deck().size();
        return new Preview(album, next, equip ? Operation.REDEEM_EQUIP : Operation.REDEEM_STORE,
                card, null, equip ? album.deck().size() : -1, limit);
    }

    private static Preview result(CardAlbum album, FluxCard card, int target, int limit, Operation operation) {
        return new Preview(album, album, operation, card, null, target, limit);
    }

    private static FluxCard at(CardAlbum album, int slot) {
        return slot >= 0 && slot < album.deck().size() ? FluxCard.byId(album.deck().get(slot)) : null;
    }

    /** Grandezas intrínsecas ao deck, não atributos finais nem promessa de resultado. */
    public enum Metric {
        SALE, CAPACITY, SPEED, EXPERIENCE, CRITICAL, COMBO, ECHO, ALCHEMY, DEATH, FOOL, UNSTABLE,
        COSMIC_YIELD, WHEEL, AREA, CHAIN, ATTRACTION, RECHARGE, DISCOUNT, RESISTANCE;

        public double value(CardAlbum deck) {
            return switch (this) {
                case SALE -> deck.sale();
                case CAPACITY -> deck.capacityFactor();
                case RESISTANCE -> deck.equipped(FluxCard.EXPANSION) > 0 ? 1 : 0;
                case SPEED -> deck.factor(FluxCard.SPEED);
                case EXPERIENCE -> deck.boundedBonus(FluxCard.HIEROPHANT, .50) * 100;
                case CRITICAL -> deck.boundedBonus(FluxCard.JUSTICE, .20) * 100;
                case COMBO -> deck.boundedBonus(FluxCard.STAR, .50) * 100;
                case ECHO -> deck.procChance(FluxCard.ECHO) * 100;
                case ALCHEMY -> deck.procChance(FluxCard.ALCHEMY) * 100;
                case DEATH -> deck.boundedBonus(FluxCard.DEATH, .25) * 100;
                case FOOL -> deck.boundedBonus(FluxCard.FOOL, .30) * 100;
                case UNSTABLE -> deck.procChance(FluxCard.UNSTABLE) * 100;
                case COSMIC_YIELD -> deck.boundedBonus(FluxCard.TIME, .40) * 100;
                case WHEEL -> (ArcanaAspect.wheelSpeed(deck, 0) - 1) * 100;
                case AREA -> MiningAttributes.cardExtras(deck, FluxCard.FRACTURE);
                case CHAIN -> MiningAttributes.cardExtras(deck, FluxCard.DOMINO);
                case ATTRACTION -> (int)Math.min(8, deck.factor(FluxCard.SINGULARITY) - 1);
                case RECHARGE -> Math.round(5 * deck.boundedBonus(FluxCard.HERMIT, 1));
                case DISCOUNT -> 40 - new ActivePowers(new MiningAttributes(null, 0, ProgressionData.EMPTY,
                        deck, null)).cost(ActivePower.COSMIC_SACRIFICE);
            };
        }
    }

    public record Delta(Metric metric, double before, double after) {
        public boolean changes() { return Math.abs(before - after) > 1e-8; }
    }

    private static List<Metric> relevant(FluxCard card) {
        if (card == null) return List.of();
        return switch (card) {
            case DUPLICATION -> List.of(Metric.SALE, Metric.DISCOUNT);
            case OVERLOAD -> List.of(Metric.SALE, Metric.CAPACITY);
            case TRIPLICATION, MIDAS, INFINITE -> List.of(Metric.SALE);
            case EXPANSION -> List.of(Metric.CAPACITY, Metric.RESISTANCE);
            case SPEED -> List.of(Metric.SPEED);
            case HIEROPHANT -> List.of(Metric.EXPERIENCE);
            case JUSTICE -> List.of(Metric.CRITICAL);
            case STAR -> List.of(Metric.COMBO);
            case ECHO -> List.of(Metric.ECHO);
            case ALCHEMY -> List.of(Metric.ALCHEMY);
            case DEATH -> List.of(Metric.DEATH);
            case FOOL -> List.of(Metric.FOOL);
            case UNSTABLE -> List.of(Metric.UNSTABLE);
            case TIME -> List.of(Metric.COSMIC_YIELD);
            case FORTUNE -> List.of(Metric.WHEEL);
            case FRACTURE -> List.of(Metric.AREA);
            case DOMINO -> List.of(Metric.CHAIN);
            case SINGULARITY -> List.of(Metric.ATTRACTION);
            case HERMIT -> List.of(Metric.RECHARGE);
            case JUDGEMENT -> List.of(Metric.DISCOUNT);
        };
    }

    public static List<Delta> compare(Preview preview) {
        if (!preview.changesDeck()) return List.of();
        var metrics = new ArrayList<Metric>();
        if (preview.operation != Operation.REORDER && preview.operation != Operation.REMOVE)
            metrics.addAll(relevant(preview.card));
        for (Metric metric : relevant(preview.outgoing())) if (!metrics.contains(metric)) metrics.add(metric);
        return metrics.stream().map(metric -> new Delta(metric, metric.value(preview.before),
                metric.value(preview.after))).toList();
    }
}
