package br.com.mineflux.client;

import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.BuildComparison.Metric;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxBuilds;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.PresetComparison;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ToolModule;
import java.util.List;
import java.util.Map;

/** A Varredura depende do histórico de cada ferramenta, mesmo nos conjuntos salvos. */
public final class WideMasteryTest {
    private static final Gear PICK = Gear.INDUSTRIAL, DRILL = Gear.PLASMA;
    private static final ToolModule WIDE = ToolModule.WIDE_HEAD;
    private static final Map<String, Long> BLOCKS = Map.of(PICK.id, 99L, DRILL.id, 100L);

    public static void main(String[] args) {
        check(GearMastery.blocksFor(2) == 100 && WIDE.price == 900, "meta e preço do esquema");
        check(!GearMastery.wideHeadReady(null, BLOCKS) && !GearMastery.wideHeadReady(PICK, Map.of()),
                "serviço e ferramenta sem histórico não liberam a Varredura");
        check(!GearMastery.wideHeadReady(PICK, BLOCKS) && GearMastery.wideHeadReady(DRILL, BLOCKS),
                "o centésimo bloco libera somente a ferramenta usada");

        var installed = Arsenal.EMPTY.unlock(WIDE).unlock(ToolModule.VALUE_CORE)
                .install(PICK, WIDE).install(PICK, ToolModule.VALUE_CORE).install(DRILL, WIDE);
        var active = installed.effectiveFor(PICK, BLOCKS);
        check(active.owns(WIDE) && active.areaBonus(PICK) == 0 && active.saleFactor(PICK) == installed.saleFactor(PICK),
                "a suspensão não apaga propriedade nem desliga o núcleo");
        check(installed.areaBonus(PICK) == 1 && installed.effectiveFor(PICK, Map.of(PICK.id, 100L)) == installed,
                "a instalação antiga volta a valer sem recompra");
        var removed = installed.remove(PICK, ToolModule.Slot.HEAD);
        check(removed.owns(WIDE) && !removed.wideHeadLocked(PICK, BLOCKS) && removed.areaBonus(DRILL) == 1,
                "remover a cabeça inativa não altera a outra ferramenta");

        var current = new GearLoadout(PICK.id, Map.of(PICK.id, Gear.MAX_LEVEL, DRILL.id, 1), installed);
        var compare = WorkshopPreview.of(current, DRILL, true, true, Long.MAX_VALUE, BLOCKS);
        check(compare.value(Metric.AREA_TARGETS, true) == 1 && compare.value(Metric.AREA_TARGETS, false) == 3,
                "nem nível máximo nem saldo substituem os blocos na comparação");
        var reverse = WorkshopPreview.of(current.select(DRILL), PICK, false, true, 0, BLOCKS);
        check(reverse.value(Metric.AREA_TARGETS, true) == 3 && reverse.value(Metric.AREA_TARGETS, false) == 1,
                "a ferramenta candidata também respeita a meta");

        var builds = FluxBuilds.EMPTY.save(0, current, CardAlbum.EMPTY, 0)
                .save(1, current.select(DRILL), CardAlbum.EMPTY, 1)
                .save(2, current.withArsenal(removed), CardAlbum.EMPTY, 2);
        var album = CardAlbum.EMPTY.withBuilds(builds);
        var clean = current.withArsenal(removed);
        var pending = builds.apply(0, clean, album, 3, builds.revision());
        check(pending != null && pending.gear().arsenal().wideHeadLocked(pending.gear().active(), BLOCKS)
                        && preview(0, clean, album).status() == PresetComparison.Status.LOCKED,
                "restaurar uma instalação salva fica bloqueado na prévia e na validação do Curador");
        var valid = preview(1, current, album);
        check(valid.ready() && valid.changes().stream().anyMatch(c -> c.metric() == Metric.AREA_TARGETS
                        && c.before() == 1 && c.after() == 3), "prévia usa somente os módulos ativos de cada lado");
        check(preview(2, current, album).ready() && preview(2, current, album).changes().isEmpty(),
                "um conjunto que remove a cabeça inativa permanece disponível");
        var legacy = CardAlbum.EMPTY.withBuilds(new FluxBuilds(List.of(
                new FluxBuilds.FluxBuild(true, PICK.id, List.of())), 0));
        check(preview(0, current, legacy).status() == PresetComparison.Status.LOCKED,
                "conjunto legado sem módulos usa a instalação atual e respeita a trava");
        System.out.println("Varredura: maestria por ferramenta, prévias e instalações antigas verificadas.");
    }

    private static PresetComparison.Preview preview(int slot, GearLoadout current, CardAlbum album) {
        return PresetComparison.preview(slot, current, album, ProgressionData.EMPTY, 3, BLOCKS, gear -> true);
    }

    private static void check(boolean ok, String note) {
        if (!ok) throw new AssertionError(note);
    }
}
