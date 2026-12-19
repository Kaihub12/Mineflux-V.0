package br.com.mineflux.client;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.core.FluxCard;
import java.util.Locale;
import net.minecraft.network.chat.Component;

final class ArcanaPreviewText {
    static Component t(String key, Object... args) {
        return Component.translatable("arcana.mineflux.preview." + key, args);
    }

    static Component action(ArcanaDeckPreview.Preview p) {
        return switch (p.operation()) {
            case EQUIP, REDEEM_EQUIP -> t("equip", p.target() + 1);
            case REPLACE -> t("replace", p.target() + 1, ArcanaText.name(p.replaced()));
            case REORDER -> t("reorder", p.target() + 1);
            case REMOVE -> t("remove");
            case REDEEM_STORE -> t("store");
            case LOCKED -> t("locked");
            case NO_SPARE -> t("no_spare");
            case INVALID -> t("invalid");
            case UNCHANGED -> t("unchanged");
        };
    }

    static Component occupancy(ArcanaDeckPreview.Preview p) {
        return t("occupancy", p.before().deck().size(), p.after().deck().size(), p.limit());
    }

    static Component metric(ArcanaDeckPreview.Delta d) {
        var m = d.metric();
        String type = switch (m) {
            case SALE, CAPACITY, SPEED, AREA, CHAIN -> "multiplier";
            case CRITICAL -> "points";
            case ATTRACTION, RECHARGE, DISCOUNT, RESISTANCE -> "units";
            default -> "percent";
        };
        return t("delta." + type, t("metric." + m.name().toLowerCase(Locale.ROOT)), fmt(d.before()), fmt(d.after()));
    }

    /** Valor-base intrínseco quando aplicável, não um resultado garantido da rodada. */
    static boolean conditional(ArcanaDeckPreview.Metric metric) {
        return switch(metric) {
            case SALE, CAPACITY, SPEED, EXPERIENCE, COMBO -> false;
            case CRITICAL, ECHO, ALCHEMY, DEATH, FOOL, UNSTABLE, COSMIC_YIELD, WHEEL,
                    AREA, CHAIN, ATTRACTION, RECHARGE, DISCOUNT, RESISTANCE -> true;
        };
    }

    static FluxCard equippedAtTarget(ArcanaDeckPreview.Preview p) {
        if(p.operation()==ArcanaDeckPreview.Operation.REMOVE)return p.card();
        int i=p.target();
        return i>=0&&i<p.before().deck().size()?FluxCard.byId(p.before().deck().get(i)):null;
    }

    static FluxCard candidate(ArcanaDeckPreview.Preview p) {
        return p.operation()==ArcanaDeckPreview.Operation.REMOVE?null:p.card();
    }

    static Component nameOrEmpty(FluxCard card) {
        return card==null?t("empty_slot"):ArcanaText.name(card);
    }

    static Component comparePower(FluxCard equipped,FluxCard candidate) {
        var a=ActivePower.fromCard(equipped);
        var b=ActivePower.fromCard(candidate);
        if(a==ActivePower.NONE&&b==ActivePower.NONE)return null;
        return t("manual_pair",powerName(a),powerName(b));
    }

    static Component compareCondition(FluxCard card,boolean incoming) {
        if(card==null)return null;
        var key=switch(card){
            case FORTUNE -> "cycle";
            case TIME -> "condition.time";
            case HERMIT -> "condition.recharge";
            case FOOL, ECHO, ALCHEMY, DEATH, UNSTABLE -> "condition.chance";
            case FRACTURE, DOMINO, SINGULARITY -> "condition.terrain";
            case EXPANSION -> "condition.resistance";
            case JUSTICE -> "condition.critical";
            case DUPLICATION, JUDGEMENT -> "condition.discount";
            default -> null;
        };
        return key==null?null:t(incoming?"candidate_condition":"equipped_condition",t(key));
    }

    private static String fmt(double n) {
        if (n == Math.rint(n) && n < 1000) return String.format(Locale.ROOT, "%.0f", n);
        return n >= 1000 ? br.com.mineflux.core.Economy.abbreviated(n) : String.format(Locale.ROOT, "%.2f", n);
    }

    static Component behavior(FluxCard card) {
        return switch (card) {
            case FORTUNE -> t("cycle");
            case TIME -> t("condition.time");
            case HERMIT -> t("condition.recharge");
            case FOOL, ECHO, ALCHEMY, DEATH, UNSTABLE -> t("condition.chance");
            case FRACTURE, DOMINO, SINGULARITY -> t("condition.terrain");
            default -> t("passive");
        };
    }

    static Component activation(FluxCard card) {
        ActivePower power = ActivePower.fromCard(card);
        return power == ActivePower.NONE ? t("no_active")
                : t("manual", Component.translatable(power.nameKey()), power.energy);
    }

    static Component firstPower(ArcanaDeckPreview.Preview p) {
        ActivePower before = ActivePower.fromDeck(p.before()), after = ActivePower.fromDeck(p.after());
        return before == after ? null : t("first_power", powerName(before), powerName(after));
    }

    private static Component powerName(ActivePower power) {
        return power == ActivePower.NONE ? t("none") : Component.translatable(power.nameKey());
    }

    private ArcanaPreviewText() {}
}
