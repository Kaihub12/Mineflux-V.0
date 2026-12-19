import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionDecision.Contract;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.MiningRound;
import java.util.Map;

/** Casos puros nas bordas do relógio e da capacidade efetiva da rodada sincronizada. */
public final class ExtractionDecisionTest {
    private static final int MARGIN = ExtractionDecision.RETURN_RESERVE_SECONDS * 20;
    private static final String IRON = "minecraft:raw_iron";
    private static int checks;

    public static void main(String[] args) {
        orderingAndBoundaries();
        actualCollectionAndClientSnapshot();
        System.out.println("Decisão de extração: " + checks + " casos validados.");
    }

    private static void orderingAndBoundaries() {
        check(ExtractionDecision.evaluate(MARGIN + 1, 127, 128, Contract.NONE), Recommendation.CONTINUE,
                "há tempo e um slot, sem prever demais coletas");
        check(ExtractionDecision.evaluate(MARGIN, 127, 128, Contract.NONE), Recommendation.EXTRACT_TIME,
                "igual à margem inclusiva");
        check(ExtractionDecision.evaluate(MARGIN - 1, 128, 128, Contract.CONFIRMED), Recommendation.EXTRACT_TIME,
                "prazo é mais urgente que mochila cheia e objetivo confirmado");
        check(ExtractionDecision.evaluate(0, 0, 128, Contract.NONE), Recommendation.EXTRACT_TIME,
                "snapshot ativo com relógio esgotado não recomenda continuar");
        check(ExtractionDecision.evaluate(MARGIN + 1, 128, 128, Contract.CONFIRMED), Recommendation.EXTRACT_CONTRACT,
                "informa a razão para usar a saída física mesmo com mochila cheia");
        check(ExtractionDecision.evaluate(MARGIN + 1, 127, 128, Contract.CONFIRMED), Recommendation.EXTRACT_CONTRACT,
                "confirmação basta com capacidade disponível");
        check(ExtractionDecision.evaluate(MARGIN + 1, 127, 128, Contract.IN_PROGRESS), Recommendation.CONTINUE,
                "progresso não promete crédito");
        check(ExtractionDecision.evaluate(MARGIN + 1, 128, 128, Contract.IN_PROGRESS), Recommendation.EXTRACT_CAPACITY,
                "não cabe a próxima coleta mesmo com objetivo incompleto");
        check(ExtractionDecision.evaluate(MARGIN + 1, 129, 128, Contract.NONE), Recommendation.EXTRACT_CAPACITY,
                "snapshot superlotado não reabre slots");
        check(ExtractionDecision.evaluate(MARGIN + 1, 127, 128, null), Recommendation.CONTINUE,
                "ausência de estado não vira confirmação");
        check(ExtractionDecision.evaluate(MARGIN, 0, 0, Contract.CONFIRMED), Recommendation.UNAVAILABLE,
                "sem capacidade efetiva não há leitura confiável");
        check(ExtractionDecision.evaluate(-1, 0, 128, Contract.NONE), Recommendation.UNAVAILABLE,
                "relógio inválido difere de relógio esgotado");
        check(ExtractionDecision.evaluate(MARGIN + 1, -1, 128, Contract.NONE), Recommendation.UNAVAILABLE,
                "ocupação inválida não vira bag vazia");
    }

    private static void actualCollectionAndClientSnapshot() {
        var base = new MiningRound("ferro-ativo", 0, 1_000, 60_000, 224,
                1, 1, Map.of(), -1, 0, false, "", 0);
        var partial = base.collect(Map.of(IRON, 128), 2_000);
        var full = partial.collect(Map.of(IRON, 100), 3_000);
        check(ExtractionDecision.evaluate(partial, 13, Contract.NONE), Recommendation.CONTINUE,
                "não usa o limite padrão de 128 se a rodada aceita 224");
        check(ExtractionDecision.evaluate(full, 13, Contract.NONE), Recommendation.EXTRACT_CAPACITY,
                "a coleta real corta os drops no espaço restante");
        check(ExtractionDecision.evaluate(partial, partial.secondsLeft(47_999), Contract.NONE), Recommendation.CONTINUE,
                "12,001s arredonda para 13 no snapshot");
        check(ExtractionDecision.evaluate(partial, partial.secondsLeft(48_000), Contract.NONE), Recommendation.EXTRACT_TIME,
                "12s exatos acionam a margem");

        // O codec de MineState reconstrói o round com startedAt/endsAt zerados.
        var wire = new MiningRound(base.id(), base.mine(), 0, 0, base.capacity(), 1, 1,
                partial.resources(), -1, 0, false, "", 0);
        check(ExtractionDecision.evaluate(wire, 34, Contract.NONE), Recommendation.CONTINUE,
                "não lê timestamp local nem recalcula o prazo do round recebido");
        check(ExtractionDecision.evaluate(wire, Integer.MAX_VALUE, Contract.CONFIRMED), Recommendation.EXTRACT_CONTRACT,
                "conversão de segundos não estoura em ticks");
        check(ExtractionDecision.evaluate(wire, 0, Contract.CONFIRMED), Recommendation.EXTRACT_TIME,
                "relógio esgotado não usa a confirmação para incentivar o bônus");
        check(ExtractionDecision.evaluate(null, 90, Contract.CONFIRMED), Recommendation.UNAVAILABLE,
                "sem snapshot não indica ação");
        check(ExtractionDecision.evaluate(MiningRound.EMPTY, 90, Contract.CONFIRMED), Recommendation.UNAVAILABLE,
                "fora de rodada não indica ação");
        var receipt = full.finish(10_000, Economy.PRICES);
        check(ExtractionDecision.evaluate(receipt, 90, Contract.CONFIRMED), Recommendation.UNAVAILABLE,
                "recibo não herda recomendação anterior");
        check(ExtractionDecision.evaluate(receipt.sell(receipt.id()), 90, Contract.CONFIRMED), Recommendation.UNAVAILABLE,
                "recibo vendido não herda recomendação anterior");
    }

    private static void check(Recommendation got, Recommendation expected, String scenario) {
        if (got != expected) throw new AssertionError(scenario + ": " + got + " != " + expected);
        checks++;
    }
}
