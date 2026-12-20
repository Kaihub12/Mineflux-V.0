package br.com.mineflux.client;

import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.BuildComparison.Metric;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.ToolModule;
import java.util.Map;

/** Mesmo modelo de prévia da Oficina, sem cliente Minecraft ou compra. */
public final class WorkshopPreviewTest {
    public static void main(String[] args) {
        var core = Arsenal.EMPTY.unlock(ToolModule.OVERCLOCK_CORE).install(Gear.PLASMA, ToolModule.OVERCLOCK_CORE);
        var arsenal = core.unlock(ToolModule.VALUE_CORE).install(Gear.CRYSTAL, ToolModule.VALUE_CORE)
                .unlock(ToolModule.WIDE_HEAD).install(Gear.PLASMA, ToolModule.WIDE_HEAD);
        var loadout = new GearLoadout(Gear.PLASMA.id, Map.of(Gear.PLASMA.id, 2, Gear.CRYSTAL.id, 1), arsenal);
        var locked = WorkshopPreview.of(loadout, Gear.QUANTUM, true, false, 7_000, Map.of(Gear.PLASMA.id, 100L));
        require(locked.quote().offer() == WorkshopPreview.Offer.BUY && locked.shownLevel() == 1
                && locked.ownedLevel() == 0 && locked.quote().cost() == Gear.QUANTUM.price
                && !locked.quote().meetsRequirements() && locked.quote().missingCoins() == 0 && !locked.canPreviewNext(),
                "saldo não substitui os requisitos; ferramenta não possuída só pode ser vista no nível inicial");
        var inventory = WorkshopPreview.of(loadout, Gear.CRYSTAL, false, false, 399, Map.of(Gear.PLASMA.id, 100L));
        require(inventory.quote().offer() == WorkshopPreview.Offer.OWNED && inventory.quote().cost() == 0
                && inventory.quote().meetsRequirements() && inventory.canPreviewNext(), "arma já possuída não é recompra");
        near(inventory.value(Metric.SPEED, true), 1.76);
        near(inventory.value(Metric.SPEED, false), .95);
        near(inventory.value(Metric.SALE_MULTIPLIER, false), 1.08 * 1.08);
        near(inventory.value(Metric.AREA_TARGETS, true), 3);
        near(inventory.value(Metric.AREA_TARGETS, false), 1);

        var evolve = WorkshopPreview.of(loadout, Gear.CRYSTAL, true, true, 399, Map.of(Gear.PLASMA.id, 100L));
        require(evolve.quote().offer() == WorkshopPreview.Offer.EVOLVE && evolve.shownLevel() == 2
                && evolve.ownedLevel() == 1 && evolve.quote().cost() == Gear.CRYSTAL.upgradeCost(1)
                && evolve.quote().missingCoins() == 301, "o próximo nível mantém compra distinta e saldo exato");
        near(evolve.value(Metric.SALE_MULTIPLIER, false), 1.105 * 1.08);
        require(loadout.level(Gear.CRYSTAL) == 1 && loadout.active() == Gear.PLASMA
                && loadout.arsenal().equals(arsenal) && loadout.level(Gear.QUANTUM) == 0,
                "o comparador não equipa, não compra e não altera itens instalados");

        var maxed = new GearLoadout(Gear.PLASMA.id, Map.of(Gear.PLASMA.id, 5), core);
        var max = WorkshopPreview.of(maxed, Gear.PLASMA, true, true, 0, Map.of(Gear.PLASMA.id, 100L));
        require(!max.canPreviewNext() && max.shownLevel() == 5 && max.quote().cost() == 0
                && max.changes().stream().allMatch(c -> c.delta() == 0), "nível máximo e comparação consigo mesma");

        var stale = new GearLoadout("", Map.of(), arsenal);
        var fresh = WorkshopPreview.of(stale, Gear.PLASMA, false, true, Gear.PLASMA.price, Map.of(Gear.PLASMA.id, 100L));
        require(fresh.equipped() == null && fresh.equippedLevel() == 0 && fresh.quote().missingCoins() == 0
                && fresh.quote().meetsRequirements(), "serviço como referência e preço exato basta");
        near(fresh.value(Metric.SPEED, true), 1);
        near(fresh.value(Metric.SPEED, false), 1.5);
        near(fresh.value(Metric.AREA_TARGETS, false), 1);
        System.out.println("Oficina: preço/nível/requisitos, módulos instalados, prévia sem compra e nível máximo validados.");
    }

    private static void near(double got, double expected) {
        require(Math.abs(got - expected) < 1e-9, "esperado " + expected + ", obtido " + got);
    }

    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
