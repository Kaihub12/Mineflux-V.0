import br.com.mineflux.client.ArcanaHudHint;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.ActivePowers.Readiness;
import br.com.mineflux.core.ActivePowers.Slot;
import br.com.mineflux.core.ArcanaAspect;
import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.core.ArcanaDeckPreview.Metric;
import br.com.mineflux.core.ArcanaPavilion;
import br.com.mineflux.core.ArcanaPedestalFlow;
import br.com.mineflux.core.ArcanaPedestalFlow.Cue;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.CosmicSacrifice;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ReceiptJourney;
import java.util.Map;
import java.util.Random;

/** Fixture de três primeiras escolhas a partir da mesma oferta, sem simular interface ou servidor. */
public final class ArcanaFieldJourneyTest {
    private static final FluxCard MAGE = FluxCard.DUPLICATION, WHEEL = FluxCard.FORTUNE, CHARIOT = FluxCard.SPEED;
    private static final int INITIAL_SLOTS = 3;
    private static final long START = 1_000L;
    private static final String IRON = "minecraft:raw_iron";
    private static int checks;

    private static void require(boolean condition, String evidence) {
        checks++;
        if (!condition) throw new AssertionError(evidence);
    }

    private static boolean equal(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static int actualStand(int index) {
        var stand = ArcanaPavilion.drawStands().get(index);
        return ArcanaPavilion.drawSlot(stand.x(), stand.y() + 1, stand.z());
    }

    private static CardAlbum firstDraw() {
        var album = CardAlbum.EMPTY;
        int center = actualStand(1);
        var opening = ArcanaPedestalFlow.inspect(center, album, true, 0, ArcanaPedestalFlow.REVEAL_TICKS);
        require(center == 1 && opening.cue() == Cue.OPEN_PACK && opening.action() == CardAlbum.Action.OPEN
                        && ArcanaPedestalFlow.inspect(actualStand(0), album, true, 0, 100).action() == null,
                "entrada inicial usa o pedestal central, com pacote grátis real");
        // Seleciona uma oferta de referência com RNG fixo, sem forjar pending nem sortear na prévia.
        var rng = new Random(0x31);
        int maxRarity = ProgressionCatalog.maximumCardRarity(1);
        for (int i = 0; i < 1_024; i++) {
            var result = album.change(opening.action(), FluxCard.EXPANSION, 0, album.revision(),
                    rng::nextInt, INITIAL_SLOTS, maxRarity);
            var pending = result.album();
            if (!pending.pending().containsAll(java.util.List.of(MAGE.id(), WHEEL.id(), CHARIOT.id()))) continue;
            require(result.cost() == 0L && pending.pending().size() == 3 && pending.packs() == 0
                            && pending.copies().isEmpty() && pending.deck().isEmpty() && album.packs() == 1,
                    "revelar opções não equipa, paga nem adjudica todas; cada ramo é a primeira escolha de um mundo");
            return pending;
        }
        throw new AssertionError("oferta controlada não apareceu na piscina real de nível inicial");
    }

    private static CardAlbum claim(CardAlbum drawn, FluxCard selected, Metric metric) {
        int slot = actualStand(drawn.pending().indexOf(selected.id()));
        require(ArcanaPedestalFlow.inspect(slot, drawn, true, 0, ArcanaPedestalFlow.REVEAL_TICKS - 1).action() == null
                        && ArcanaPedestalFlow.inspect(slot, drawn, false, 0, 100).action() == null,
                "nem antes da revelação nem durante rodada ativa há escolha no pedestal");
        var action = ArcanaPedestalFlow.inspect(slot, drawn, true, 0, ArcanaPedestalFlow.REVEAL_TICKS);
        var preview = ArcanaDeckPreview.redeem(drawn, selected, INITIAL_SLOTS);
        require(action.action() == CardAlbum.Action.CHOOSE && preview.operation() == ArcanaDeckPreview.Operation.REDEEM_EQUIP
                        && preview.before() == drawn && drawn.pending().size() == 3 && drawn.deck().isEmpty()
                        && ArcanaDeckPreview.compare(preview).stream().anyMatch(d -> d.metric() == metric && d.changes()),
                "prévia mostra diferença contextual mas não consome as opções");
        var applied = drawn.change(action.action(), selected, 0, drawn.revision(),
                unused -> { throw new AssertionError("resolver escolha já revelada não sorteia outra carta"); },
                INITIAL_SLOTS, ProgressionCatalog.maximumCardRarity(1));
        var taken = applied.album();
        require(applied.cost() == 0L && taken.equals(preview.after()) && taken.pending().isEmpty()
                        && taken.owned(selected) == 1 && taken.equipped(selected) == 1 && taken.copies().size() == 1,
                "uma escolha confirmada equipa somente a carta escolhida se o deck tem espaço");
        require(taken.change(CardAlbum.Action.CHOOSE, selected, 0, drawn.revision(), unused -> 0).album() == taken,
                "repetir confirmação com revisão anterior não concede cópia");
        return taken;
    }

    private static MiningAttributes attributes(CardAlbum album) {
        return new MiningAttributes(null, 0, ProgressionData.EMPTY, album.withoutBonus(album.nextShadow()), null);
    }

    private static MiningRound begin(CardAlbum album, String id) {
        return attributes(album).start(id, Mine.IRON.ordinal(), START, 180, 128, Economy.defaultMineMultiplier(Mine.IRON), 1);
    }

    private static MiningRound receipt(MiningRound round, long elapsed, int count) {
        return round.collect(Map.of(IRON, count), START + elapsed).finish(START + elapsed + 1, Economy.PRICES);
    }

    private static String marker(CardAlbum deck, FluxCard card) {
        return card.id() + "|" + Economy.abbreviated(deck.factor(card));
    }

    private static void mage(CardAlbum exposed) {
        var deck = claim(exposed, MAGE, Metric.SALE).reveal(MAGE, .5);
        var baseline = receipt(begin(CardAlbum.EMPTY, "sem-carta"), 2_000, 4);
        var run = begin(deck, "com-mago");
        var billed = receipt(run, 2_000, 4);
        require(equal(run.cardMultiplier(), 2) && equal(baseline.cardMultiplier(), 1)
                        && billed.used() == baseline.used() && billed.payout() == 48L && baseline.payout() == 24L
                        && billed.exitBonus() == 0L && equal(billed.synergyMultiplier(), 1),
                "o Mago em Luz dobra o fator permanente de venda da rodada, não as unidades nem o bônus de saída");
        var marker = marker(deck, MAGE);
        var passive = ArcanaHudHint.effect(run, true, marker);
        require(passive.kind() == ArcanaHudHint.Kind.PASSIVE && passive.card() == MAGE
                        && ArcanaHudHint.effect(billed, true, marker).kind() == ArcanaHudHint.Kind.NONE,
                "HUD mostra a passiva identificada enquanto a câmara é ativa, não repete um marcador em recibo");
        var before = new ActivePowers(attributes(deck));
        require(before.power(Slot.CARD) == ActivePower.NONE && !before.cycleCard(),
                "não possuir ação B não remove a carta passiva nem seu efeito de venda");

        var unequipped = deck.moveDeck(0, -1, deck.revision());
        require(equal(begin(unequipped, "depois-de-tirar").cardMultiplier(), 1)
                        && billed.finish(START + 10_000, Map.of(IRON, 999L)) == billed
                        && billed.payout() == 48L,
                "novo deck e outra cotação não reescrevem recibo antigo");
        checkSale(billed);
    }

    private static void wheel(CardAlbum exposed) {
        var deck = claim(exposed, WHEEL, Metric.WHEEL).reveal(WHEEL, .5);
        var frozen = attributes(deck).deck();
        var run = begin(deck, "roda");
        var inHud = ArcanaHudHint.effect(run, true, marker(frozen, WHEEL));
        require(inHud.kind() == ArcanaHudHint.Kind.CONDITIONAL && inHud.card() == WHEEL,
                "mesmo com fator 1,25 no catálogo, a Roda não é mostrada como bônus garantido");
        double speedFirst = ArcanaAspect.wheelSpeed(frozen, 29_999);
        double yieldFirst = ArcanaAspect.wheelYield(frozen, 29_999);
        double speedSecond = ArcanaAspect.wheelSpeed(frozen, 30_000);
        double yieldSecond = ArcanaAspect.wheelYield(frozen, 30_000);
        require(equal(speedFirst, 1.25) && equal(yieldFirst, 1) && equal(speedSecond, 1) && equal(yieldSecond, 1.25)
                        && equal(ArcanaAspect.wheelYield(frozen, 59_999), 1.25) && equal(ArcanaAspect.wheelYield(frozen, 60_000), 1),
                "Roda alterna velocidade e coleta na fronteira real de trinta segundos; não rende os dois juntos");
        // Mesmo ponto usado por MineManager.collect quando não há Sacrifício Cósmico/benção ativados.
        int speedPhase = CosmicSacrifice.scale(4, yieldFirst, .99);
        int yieldPhase = CosmicSacrifice.scale(4, yieldSecond, .99);
        require(speedPhase == 4 && yieldPhase == 5 && CosmicSacrifice.scale(1, yieldSecond, .25) == 1
                        && CosmicSacrifice.scale(1, yieldSecond, .249) == 2,
                "o valor fracionário é arredondado por chance; um minério extra não é garantido em cada quebra");
        var ordinary = receipt(run, 29_999, speedPhase);
        var enriched = receipt(run, 30_000, yieldPhase);
        var noExtra = receipt(run, 30_000, CosmicSacrifice.scale(1, yieldSecond, .25));
        require(ordinary.used() == 4 && ordinary.payout() == 24L && enriched.used() == 5 && enriched.payout() == 30L
                        && enriched.resources().equals(Map.of(IRON, 5)) && noExtra.payout() == 6L,
                "só unidades aceitas mudam a venda; sem proc, uma unidade rende apenas o preço unitário");
        require(equal(ordinary.cardMultiplier(), 1) && equal(enriched.cardMultiplier(), 1) && enriched.exitBonus() == 0L,
                "efeito de coleta não vira multiplicador de venda nem parcela inventada no recibo");
        checkSale(enriched);
    }

    private static void chariot(CardAlbum exposed) {
        var chosen = claim(exposed, CHARIOT, Metric.SPEED);
        var fullLight = chosen.reveal(CHARIOT, ArcanaAspect.SHADOW_CHANCE);
        var shaded = chosen.reveal(CHARIOT, 0);
        var mining = attributes(shaded);
        var aspect = new ArcanaAspect(shaded.nextShadow());
        aspect.begin(START);
        require(equal(attributes(fullLight).acceleration(), 1.3) && equal(mining.acceleration(), 1)
                        && equal(aspect.speed(START), .75)
                        && equal(aspect.speed(START + ArcanaAspect.DURATION), 1),
                "Carro em Luz acelera, mas a Sombra suspende o benefício na rodada capturada e sua penalidade tem prazo");
        require(shaded.owned(CHARIOT) == 1 && shaded.equipped(CHARIOT) == 1 && mining.deck().equipped(CHARIOT) == 0
                        && shaded.consumeShadow().nextShadow() == null,
                "Sombra altera efeitos do deck congelado, não retira carta, cópia ou casa do álbum persistido");
        var run = begin(shaded, "carro-em-sombra");
        var shadow = ArcanaHudHint.effect(run, true, "!" + shaded.nextShadow().id() + "|" + aspect.remaining(START));
        require(shadow.kind() == ArcanaHudHint.Kind.SHADOW && shadow.card() == CHARIOT && shadow.seconds() == 30
                        && ArcanaHudHint.effect(run, false, "!speed|30").kind() == ArcanaHudHint.Kind.NONE,
                "indicador de Sombra só vale com duração válida na câmara atual");
        var paid = receipt(run, 2_000, 4);
        require(paid.payout() == 24L && equal(paid.cardMultiplier(), 1) && paid.exitBonus() == 0L,
                "um efeito de velocidade não é prêmio do recibo");
    }

    private static void checkSale(MiningRound receipt) {
        require(receipt.pending() && ReceiptJourney.saleMatches(receipt, receipt, true)
                        && !ReceiptJourney.saleMatches(receipt, receipt, false)
                        && receipt.sell("id-antigo") == receipt,
                "liquidação depende de recibo e dimensão, não de mostrar uma carta no HUD");
        var sold = receipt.sell(receipt.id());
        require(sold.sold() && sold.payout() == receipt.payout() && sold.resources().equals(receipt.resources())
                        && sold.sell(sold.id()) == sold && !ReceiptJourney.saleMatches(receipt, sold, true),
                "pagamento confirma histórico uma vez, sem recalcular benefícios");
    }

    private static CardAlbum equipOwned(CardAlbum album, FluxCard card) {
        int unlockedRarity = ProgressionCatalog.maximumCardRarity(17);
        var purchase = album.change(CardAlbum.Action.BUY, card, card.price(), album.revision(), unused -> 0,
                INITIAL_SLOTS, unlockedRarity);
        require(purchase.cost() == card.price() && purchase.album().owned(card) == 1
                        && purchase.album().equipped(card) == 0, "compra avançada só pode equipar depois da aquisição");
        var owned = purchase.album();
        return owned.moveToDeck(card.id(), album.deck().size(), INITIAL_SLOTS, owned.revision());
    }

    private static void activeSelection() {
        var star = equipOwned(CardAlbum.EMPTY, FluxCard.STAR);
        var single = new ActivePowers(attributes(star));
        require(single.power(Slot.CARD) == ActivePower.GUIDING_STAR && !single.cycleCard(),
                "um poder conhecido não anuncia seleção que não mudou");
        var advanced = equipOwned(star, FluxCard.MIDAS);
        var both = new ActivePowers(attributes(advanced));
        var run = begin(advanced, "conjunto-avancado");
        long tick = 800L;
        var hint = ArcanaHudHint.effect(run, true, marker(advanced, FluxCard.STAR));
        var readiness = ArcanaHudHint.readiness(run, true, run.id(), both.power(Slot.CARD), both.readyAt(Slot.CARD),
                tick, both.energy(), both.cost(both.power(Slot.CARD)), true, 40, hint);
        require(readiness.status() == ArcanaHudHint.Status.READY
                        && ArcanaHudHint.action(readiness, true, true, false) == ArcanaHudHint.Action.PRESS,
                "sugestão explícita de tecla só para poder com snapshot da rodada e pronto");
        require(both.power(Slot.CARD) == ActivePower.GUIDING_STAR && both.spend(Slot.CARD, tick),
                "Estrela só consome energia e começa recarga na ativação");
        int energy = both.energy();
        long ready = both.readyAt(Slot.CARD);
        require(ready > tick && both.cycleCard() && both.power(Slot.CARD) == ActivePower.SOLAR_APOGEE
                        && both.energy() == energy && both.readyAt(Slot.CARD) == 0,
                "alternar seleciona Sol sem ativar, gastar nem herdar a recarga da Estrela");
        var blocked = ArcanaHudHint.readiness(run, true, run.id(), both.power(Slot.CARD), both.readyAt(Slot.CARD),
                tick + 1, both.energy(), both.cost(both.power(Slot.CARD)), true, 40, hint);
        require(blocked.status() == ArcanaHudHint.Status.ENERGY && blocked.energyMissing() == 10
                        && ArcanaHudHint.action(blocked, true, true, false) == ArcanaHudHint.Action.NONE
                        && ArcanaHudHint.readiness(run, true, "anterior", both.power(Slot.CARD), 0,
                                tick + 1, 100, 30, true, 40, hint).status() == ArcanaHudHint.Status.ABSENT,
                "Sol selecionado sem energia não sugere gastar tecla; snapshot de outra rodada não serve");
        require(both.cycleCard() && both.power(Slot.CARD) == ActivePower.GUIDING_STAR && both.energy() == energy
                        && both.readyAt(Slot.CARD) == ready && both.readiness(Slot.CARD, tick + 1) == Readiness.COOLDOWN,
                "voltar à Estrela preserva sua recarga, sem nova vantagem fictícia");
    }

    public static void main(String[] args) {
        var exposed = firstDraw();
        mage(exposed);
        wheel(exposed);
        chariot(exposed);
        activeSelection();
        System.out.println("Cartas em campo: " + checks + " verificações de escolha, atributos, condições, recibos e seleção de poder.");
    }
}
