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
