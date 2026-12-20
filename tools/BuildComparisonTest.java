import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.Balance;
import br.com.mineflux.core.BuildComparison;
import br.com.mineflux.core.BuildComparison.Change;
import br.com.mineflux.core.BuildComparison.Direction;
import br.com.mineflux.core.BuildComparison.Metric;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ToolModule;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Compara prévias da Oficina e de builds com as funções usadas na entrada da mina. */
public final class BuildComparisonTest {
    private static int checks;

    public static void main(String[] args) {
        toolTradeoffs();
        moduleAndArea();
        combinedBuild();
        capsAndIdenticalInputs();
        System.out.println("Comparação de builds: " + checks + " verificações de valores efetivos, deltas e limites.");
    }

    private static void toolTradeoffs() {
        var service = BuildComparison.toolOnly(null, 0, Arsenal.EMPTY);
        var crystal = BuildComparison.toolOnly(Gear.CRYSTAL, 3, Arsenal.EMPTY);
        var plasma = BuildComparison.toolOnly(Gear.PLASMA, 2, Arsenal.EMPTY);
        var compare = BuildComparison.compare(crystal, plasma);
        check(compare.size() == Metric.values().length, "uma linha por métrica");
        check(change(compare, Metric.SPEED).direction() == Direction.INCREASE, "troca acelera");
        check(change(compare, Metric.FORTUNE_LEVEL).direction() == Direction.DECREASE, "mas perde Fortuna de mineração");
        check(near(change(compare, Metric.FORTUNE_LEVEL).delta(), -2), "delta absoluto de nível de Fortuna");
        check(change(compare, Metric.AREA_TARGETS).direction() == Direction.SAME, "não inventa área sem fonte");
        check(near(change(BuildComparison.compare(service, crystal), Metric.SPEED).before(), 1),
                "picareta emprestada é a referência");
        check(near(change(compare, Metric.SPEED).after(), plasma.speed())
                && near(change(compare, Metric.SALE_MULTIPLIER).after(), plasma.start("real", 0, 1000, 90, 128, 1, 1).totalMultiplier()),
                "velocidade e venda seguem entrada real sem cotação ou volume");
    }

    private static void moduleAndArea() {
        var arsenal = Arsenal.EMPTY.unlock(ToolModule.WIDE_HEAD).unlock(ToolModule.FOCUSED_HEAD)
                .unlock(ToolModule.OVERCLOCK_CORE).unlock(ToolModule.VALUE_CORE);
        var a = BuildComparison.toolOnly(Gear.PLASMA, 4, arsenal.install(Gear.PLASMA, ToolModule.FOCUSED_HEAD)
                .install(Gear.PLASMA, ToolModule.OVERCLOCK_CORE));
        var b = BuildComparison.toolOnly(Gear.PLASMA, 4, arsenal.install(Gear.PLASMA, ToolModule.WIDE_HEAD)
                .install(Gear.PLASMA, ToolModule.VALUE_CORE));
        var result = BuildComparison.compare(a, b);
        check(near(change(result, Metric.AREA_TARGETS).before(), 1)
                && near(change(result, Metric.AREA_TARGETS).after(), 3), "cabeça sozinha é linha, não raio quadrado");
        check(near(change(result, Metric.CRITICAL_CHANCE).delta(), -.10), "perda de dez pontos percentuais da lente");
        check(change(result, Metric.SALE_MULTIPLIER).direction() == Direction.INCREASE
                && change(result, Metric.SPEED).direction() == Direction.DECREASE, "núcleo de valor troca aceleração por fator de venda");
        var volcano = BuildComparison.toolOnly(Gear.VOLCANIC, 1, arsenal.install(Gear.VOLCANIC, ToolModule.WIDE_HEAD));
        check(near(change(BuildComparison.compare(b, volcano), Metric.AREA_TARGETS).after(), 7),
                "na Vulcânica com área existente, amplia o plano");
        var abyss = BuildComparison.toolOnly(Gear.ABYSSAL, 1, Arsenal.EMPTY);
        check(near(change(BuildComparison.compare(b, abyss), Metric.CHAIN_LIMIT).after(), 4),
                "corrente indica só vizinhos, sem confundir com o alvo central");
        check(arsenal.equipped(Gear.PLASMA).empty() && a.arsenal().module(Gear.PLASMA, ToolModule.Slot.HEAD) == ToolModule.FOCUSED_HEAD,
                "comparar não aplica troca ou instala módulo");
    }

    private static void combinedBuild() {
        CardAlbum deck = new CardAlbum(Map.of(FluxCard.MIDAS.id(), 1, FluxCard.EXPANSION.id(), 1),
                Map.of(), List.of(FluxCard.MIDAS.id(), FluxCard.EXPANSION.id()), 3, 0, 7);
        var skills = new ProgressionData(40, 0, 0, Map.of(),
                Map.of("fortune", 5, "sale_multiplier", 2, "rare_chance", 3, "ability_cooldown", 4));
        var arsenal = Arsenal.EMPTY.unlock(ToolModule.CAPACITOR_SOCKET).install(Gear.PLASMA, ToolModule.CAPACITOR_SOCKET);
        var model = new MiningAttributes(Gear.PLASMA, 1, skills, deck, null, arsenal);
        var result = BuildComparison.compare(BuildComparison.toolOnly(Gear.PLASMA, 1, Arsenal.EMPTY), model);
        check(near(change(result, Metric.POWER).delta(), 1), "Força eleva resistência removida por golpe");
        check(near(change(result, Metric.FORTUNE_BONUS).after(), .10), "não confunde bônus fracionário com encantamento");
        check(near(change(result, Metric.RARE_CHANCE).after(), .024), "chance base de recurso raro da progressão");
        check(near(change(result, Metric.COOLDOWN_REDUCTION).after(), .20), "capacitor acumula com redução real da progressão");
        check(near(change(result, Metric.SALE_MULTIPLIER).after(), model.start("real", 0, 1200, 90, 128, 1, 1).totalMultiplier())
                && change(result, Metric.SALE_MULTIPLIER).direction() == Direction.INCREASE,
                "inclui os efeitos de venda das cartas e dos talentos, mas não coleta real");
    }

    private static void capsAndIdenticalInputs() {
        Map<String, Integer> active = new HashMap<>();
        for (var node : ProgressionCatalog.nodes(ProgressionCatalog.Path.SPEED)) active.put(node.id(), 1);
        var progression = new ProgressionData(40, 0, 0, active, Map.of("mining_speed", 20));
        var deck = new CardAlbum(Map.of(FluxCard.SPEED.id(), 1, FluxCard.FRACTURE.id(), 2),
                Map.of(), List.of(FluxCard.SPEED.id(), FluxCard.FRACTURE.id(), FluxCard.FRACTURE.id()), 3, 0, 0);
        var a = new MiningAttributes(Gear.VOLCANIC, 5, progression, deck, null, Arsenal.EMPTY);
        var b = new MiningAttributes(Gear.VOLCANIC, 5, progression, deck, null, Arsenal.EMPTY.unlock(ToolModule.WIDE_HEAD)
                .unlock(ToolModule.OVERCLOCK_CORE).install(Gear.VOLCANIC, ToolModule.WIDE_HEAD)
                .install(Gear.VOLCANIC, ToolModule.OVERCLOCK_CORE));
        var result = BuildComparison.compare(a, b);
        check(near(a.acceleration(), Balance.ACCELERATION_CAP) && change(result, Metric.SPEED).afterAtCap()
                && change(result, Metric.SPEED).beforeAtCap() && change(result, Metric.SPEED).delta() == 0,
                "módulo acelerador não mostra ganho imaginário após o limite");
        check(near(change(result, Metric.AREA_TARGETS).after(), 13) && change(result, Metric.AREA_TARGETS).afterAtCap()
                && change(result, Metric.AREA_TARGETS).direction() == Direction.SAME, "área já saturada fica inalterada");
        var faster = new MiningAttributes(Gear.PLASMA, 5, progression, deck, null, Arsenal.EMPTY);
        check(change(BuildComparison.compare(a, faster), Metric.SPEED).direction() == Direction.INCREASE,
                "o teto da aceleração não achata a velocidade própria de outras ferramentas");
        check(BuildComparison.compare(a, a).stream().allMatch(c -> c.delta() == 0 && c.direction() == Direction.SAME),
                "build idêntica não mostra sinal falso");
    }

    private static Change change(List<Change> rows, Metric metric) {
        return rows.stream().filter(row -> row.metric() == metric).findFirst().orElseThrow();
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

    private static void check(boolean okay, String description) {
        if (!okay) throw new AssertionError(description);
        checks++;
    }
}
