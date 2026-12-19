import br.com.mineflux.core.Economy;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.StrataSample;
import java.util.Map;

/** Transições do contrato sem cliente, sem IO de mundos e sem APIs Minecraft. */
public final class StrataSampleTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static MiningRound start(String id, MineLayout.Mine mine) {
        return new MiningRound(id, mine.ordinal(), 1000, 90_000, 128, 1.5, 2,
                Map.of(), -1, 0, false, "", 0);
    }

    public static void main(String[] args) {
        var round = start("mine-1", MineLayout.Mine.IRON);
        check(StrataSample.permitsOptIn(MiningRound.EMPTY, ""), "primeira adesão");
        check(!StrataSample.permitsOptIn(MiningRound.EMPTY, "mine-1"), "pacote de outro recibo");
        check(!StrataSample.permitsOptIn(round, round.id()), "adesão durante a rodada");

        int state = StrataSample.STARTED;
        int floor = MineLayout.FLOOR;
        check(StrataSample.active(state) && StrataSample.count(state) == 0, "primeiro estado");
        check(!StrataSample.active(16) && StrataSample.count(16) == 0, "status de rede inválido");
        check(StrataSample.collect(StrataSample.NONE, floor, true, 1, true) == 0, "portal normal não inicia");
        check(StrataSample.collect(state, floor, false, 1, true) == state, "quebra em área não conta");
        check(StrataSample.collect(state, floor, true, 0, true) == state, "nenhum item aceito");
        check(StrataSample.collect(state, floor, true, 1, false) == state, "bloco fora da lista da mina");
        for (String ore : new String[]{"coal_ore", "copper_ore", "iron_ore", "gold_ore"})
            check(StrataSample.isNativeOre("minecraft:" + ore), "minério nativo válido " + ore);
        for (String otherBlock : new String[]{"stone", "andesite", "diamond_ore", "raw_iron_block"})
            check(!StrataSample.isNativeOre("minecraft:" + otherBlock), "sem falso positivo " + otherBlock);
        check(StrataSample.collect(state, floor + 1, true, 1, true) == state, "acima do poço");
        check(StrataSample.collect(state, floor - MineLayout.DEPTH, true, 1, true) == state, "fundo do poço");
        for (int d = 0; d < MineLayout.DEPTH; d++) {
            int expected = 1 << (d < 4 ? 0 : d < 8 ? 1 : 2);
            int next = StrataSample.collect(StrataSample.STARTED, floor - d, true, 42, true);
            check(next == (StrataSample.STARTED | expected), "fronteira da faixa " + d);
        }

        for (int mask = 0; mask <= 7; mask++) {
            int selected = StrataSample.STARTED | mask;
            var next = StrataSample.nextMissingBand(selected);
            if (mask == 7) check(next == null, "contrato completo não sugere outra faixa");
            else {
                int firstMissing = Integer.numberOfTrailingZeros(~mask & 7);
                check(next.equals(new StrataSample.Band(61 - firstMissing * 4, 64 - firstMissing * 4)),
                        "intervalo preciso da primeira faixa em aberto " + mask);
                check(StrataSample.collect(selected, next.minY(), true, 1, true)
                                == StrataSample.collect(selected, next.maxY(), true, 1, true)
                        && StrataSample.count(StrataSample.collect(selected, next.minY(), true, 1, true))
                                == StrataSample.count(selected) + 1, "a faixa sugerida resolve a mesma lacuna " + mask);
            }
        }
        check(StrataSample.nextMissingBand(StrataSample.NONE) == null && StrataSample.nextMissingBand(16) == null,
                "estado sem opt-in ou inválido não gera instrução");

        int deep = StrataSample.collect(state, floor - 11, true, 4, true);
        int top = StrataSample.collect(deep, floor, true, 2, true);
        int done = StrataSample.collect(top, floor - 4, true, 1, true);
        check(StrataSample.count(deep) == 1 && !StrataSample.complete(deep), "contagem por faixa, não por volume");
        check(StrataSample.collect(deep, floor - 10, true, 4, true) == deep, "mesma faixa não duplica");
        check(StrataSample.count(top) == 2 && StrataSample.complete(done), "as três faixas em qualquer ordem");
        check(StrataSample.collect(done, floor - 5, true, 1, true) == done, "finalização idempotente");

        var other = start("mine-2", MineLayout.Mine.IRON);
        var crystal = start("mine-1", MineLayout.Mine.CRYSTAL);
        check(StrataSample.read(round, round.id(), done) == done, "status do próprio UUID");
        check(StrataSample.read(other, round.id(), done) == 0, "nova rodada não herda o selo");
        check(StrataSample.read(crystal, round.id(), done) == 0, "outra mina não herda o selo");
        check(StrataSample.read(MiningRound.EMPTY, "", done) == 0, "sem rodada");
        var pending = round.collect(Map.of("minecraft:coal", 8), 1400).finish(2800, Economy.PRICES);
        var sold = pending.sell(round.id());
        check(!StrataSample.permitsOptIn(pending, pending.id()), "não sobrescreve recibo pendente");
        check(StrataSample.permitsOptIn(sold, sold.id()), "próxima adesão após venda");
        check(StrataSample.read(pending, round.id(), done) == done, "selo no recibo sem coletar prêmios");
        check(StrataSample.read(sold, round.id(), done) == done, "vender não altera o selo");
        check(StrataSample.read(sold, round.id(), 17) == 0, "NBT fora do intervalo");
        check(pending.payout() == sold.payout() && pending.payout() == Economy.payout(
                pending.baseValue(Economy.PRICES), pending.totalMultiplier()), "economia normal intacta");
        System.out.println("Amostra Estratificada: três faixas, adesão por rodada e recibo sem prêmio financeiro.");
    }
}
