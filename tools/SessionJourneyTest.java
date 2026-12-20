package br.com.mineflux.client;

import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.core.Balance;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionGuide.Action;
import br.com.mineflux.core.ExpeditionGuide.Destination;
import br.com.mineflux.core.ExpeditionGuide.Place;
import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionDecision.Contract;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.ExtractionHudSpace;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.FerroUnstableVein.End;
import br.com.mineflux.core.FluxBuilds;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.GuideLayout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.HudViewport;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.NexusNavigation.Target;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.WorkshopComparisonLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Uma sessão sintética; só o driver simula escolhas/dimensão, não o preço, o mapa ou as regras. */
public final class SessionJourneyTest {
    private static final Mine IRON = Mine.IRON, CRYSTAL = Mine.CRYSTAL;
    private static final String RAW_IRON = "minecraft:raw_iron";
    private static final int W = 256, H = 180;
    private static final long START = 1_000, WALLET = 500, CRYSTAL_PRICE = 524;
    private static final int CRYSTAL_LEVEL = ProgressionCatalog.requiredLevelMine(CRYSTAL.ordinal());
    private static int checks;

    private record Ore(int x, int y, int z) {}
    private record Extraction(MiningRound receipt, ProgressionData progress) {}

    private static void require(boolean condition, String failure) {
        checks++;
        if (!condition) throw new AssertionError(failure);
    }

    private static List<Long> costs() {
        var values = new ArrayList<>(Arrays.stream(Mine.values()).map(mine -> mine.unlockCost).toList());
        values.set(CRYSTAL.ordinal(), CRYSTAL_PRICE);
        return List.copyOf(values);
    }

    private static long first(MineDynamics dynamics, MineDynamics.Phase phase) {
        for (long tick = 0; tick < MineDynamics.CYCLE_TICKS; tick++) {
            if (dynamics.state(tick).phase() == phase) return tick;
        }
        throw new AssertionError("janela não encontrada: " + phase);
    }

    private static MiningAttributes attributes(GearLoadout gear, CardAlbum album, ProgressionData progress) {
        var active = gear.active();
        var synergy = ProgressionCatalog.activeSynergies(progress, gear, album).stream().findFirst().orElse(null);
        return new MiningAttributes(active, active == null ? 0 : gear.level(active), progress,
                album.withoutBonus(album.nextShadow()), synergy, gear.arsenal());
    }

    private static void arrival() {
        var outside = ExpeditionGuide.resolve(Place.OTHER, MiningRound.EMPTY, 0, 0);
        var spawn = HubLayout.SPAWN;
        var next = ExpeditionGuide.resolve(Place.HUB, MiningRound.EMPTY, spawn.x(), spawn.z());
        require(outside.action() == Action.ENTER_HUB && outside.destination() == Destination.NEXUS
                        && next.destination() == Destination.IRON && next.waypoint() != null,
                "o Guia leva ao começo da rota, não abre a mina sozinho");

        int[] portal = MineLayout.portalCenter(IRON);
        var planner = MinePlannerLayout.at(W, H);
        require(planner.compact() && planner.scale() == 1F && planner.selector(0).width() > 0,
                "Planejador compacto mantém seletor de Ferro em tamanho lógico normal");
        var plan = MineAccessPlan.of(CRYSTAL_LEVEL, 0, WALLET, MiningRound.EMPTY, costs());
        require(plan.next().orElseThrow().mine() == IRON && MineLayout.hubPortal(portal[0], HubLayout.FLOOR + 1, portal[1]) == IRON
                        && MineAdmission.entrance(plan.at(IRON), true) == MineAdmission.Block.READY,
                "primeira passagem real é Ferro; não custa nem depende de escolher Cristal");
    }

    private static Extraction finishFerro(String id, End ending) {
        var progress = new ProgressionData(CRYSTAL_LEVEL, 0, 0, Map.of(), Map.of());
        var round = attributes(GearLoadout.EMPTY, CardAlbum.EMPTY, progress)
                .start(id, IRON.ordinal(), START, 180, 128, Economy.defaultMineMultiplier(IRON), 1);
        var dynamics = new MineDynamics(IRON, 0L, 2);
        var vein = new FerroUnstableVein(id);
        long warning = first(dynamics, MineDynamics.Phase.WARNING);
        long pulse = first(dynamics, MineDynamics.Phase.ACTIVE);
        long warningTime = START + warning * 50L;
        var atWarning = dynamics.state(warning);
        var atPulse = dynamics.state(pulse);
        require(ExpeditionGuide.resolve(Place.MINE, round, IRON.originX(), 0).action() == Action.OPEN_RECEIPT
                        && ReceiptJourney.finishMatches(id, round, true)
                        && !ReceiptJourney.finishMatches("stale", round, true)
                        && !ReceiptJourney.finishMatches(id, round, false),
                "abrir extracao não encerra; botão só aceita o ID e dimensão em que abriu");
        require(vein.accept(round, warningTime, warning, atWarning)
                        && ExtractionDecision.evaluate(round, round.secondsLeft(warningTime), Contract.IN_PROGRESS)
                        == Recommendation.CONTINUE,
                "aviso aceito na Veia não é um prêmio nem manda sair antes da hora");

        var candidates = new ArrayList<Ore>();
        MineLayout.fillPit(IRON, 42L, (x, y, z, material) -> {
            if (MineLayout.isMineable(IRON, x, y, z) && y == MineLayout.FLOOR && material.equals("minecraft:iron_ore")
                    && MineDynamics.zoneAt(x - IRON.originX(), z) == atPulse.zone()) {
                candidates.add(new Ore(x, y, z));
            }
        });
        candidates.sort(Comparator.comparingInt(Ore::z).thenComparingInt(Ore::x));
        require(candidates.size() >= FerroUnstableVein.ORE_BLOCKS, "fixture usa minérios reais diferentes no quadrante do pulso");
        long now = START + pulse * 50L;
        for (int i = 0; i < FerroUnstableVein.ORE_BLOCKS; i++) {
            var position = candidates.get(i);
            var collected = round.collect(Map.of(RAW_IRON, 1), now);
            long positionKey = (long)position.x() * 10_000 + position.y() * 100 + position.z();
            require(vein.ore(collected, id, now, pulse, atPulse, position.x() - IRON.originX(),
                    position.z(), positionKey, true, collected.used() - round.used()), "o minério aceito é contado na Veia");
            round = collected;
        }
        round = round.collect(Map.of(RAW_IRON, 20 - round.used()), now + 1_000);
        progress = progress.gainExperience(Balance.miningExperience(round.used(), round.mine(), 1)).state();

        long endTime = now + 3_000;
        var confirmed = vein.hudStatus(round, endTime, pulse + 60, dynamics.state(pulse + 60));
        require(confirmed == FerroUnstableVein.HUD_STABILIZED && round.used() == 20 && progress.experience() == 80
                        && ExtractionDecision.evaluate(round, round.secondsLeft(endTime), Contract.CONFIRMED)
                        == Recommendation.EXTRACT_CONTRACT,
                "HUD mostra saída com motivo após coleta real e estabilização");
        require(!ReceiptJourney.bonusForfeitAcknowledged(false, true)
                        && ReceiptJourney.bonusForfeitAcknowledged(true, true),
                "confirmar atalho com aviso antigo não pode renunciar a bônus que acabou de ficar disponível");
        require(MineLayout.onExit(IRON, IRON.originX(), MineLayout.FLOOR + 1, MineLayout.ROOM - 2),
                "fim físico é o gatilho do piso da câmara, distinto do atalho");

        var result = round.finish(endTime, Economy.PRICES, vein.finish(round, endTime, ending));
        require(result.pending() && result.resources().equals(round.resources())
                        && !ReceiptJourney.finishMatches(id, result, true),
                "término gera recibo pago apenas depois; botão da rodada antiga deixa de valer");
        return new Extraction(result, progress);
    }

    private static void returnAndPrepare(Extraction physical, Extraction shortcut) {
        var pending = physical.receipt();
        require(pending.payout() == 144L && pending.exitBonus() == 24L
                        && shortcut.receipt().payout() == 120L && shortcut.receipt().exitBonus() == 0L,
                "mesma coleta: a saída ganha 24 FC; o atalho preserva os 120 FC de base");
        var landing = NexusNavigation.MINE_RETURN;
        var sale = ExpeditionGuide.resolve(Place.HUB, pending, landing.x(), landing.z());
        require(sale.destination() == Destination.MARKET && sale.action() == Action.OPEN_RECEIPT
                        && ExpeditionGuide.togglePreparation(Place.HUB, pending, null, pending.id(), Target.TERMINAL) == null
                        && ReceiptJourney.postSalePlan(pending, true, CRYSTAL_LEVEL, 0, WALLET, costs()).isEmpty(),
                "na volta, só orientação para a Doca; ainda não é planejamento pós-venda");
        var locked = MineAccessPlan.of(CRYSTAL_LEVEL, 0, WALLET, pending, costs()).at(IRON);
        var contact = new MineAdmission.PortalContact();
        var block = MineAdmission.entrance(locked, true);
        require(block == MineAdmission.Block.RECEIPT_PENDING && contact.notice(IRON, block)
                        && !contact.notice(IRON, block),
                "voltar ao portal com dívida não inicia nem repete a notificação no mesmo contato");
        require(ReceiptJourney.saleMatches(pending, pending, true)
                        && !ReceiptJourney.saleMatches(pending, shortcut.receipt(), true)
                        && !ReceiptJourney.saleMatches(pending, pending, false),
                "clique de venda não toma o recibo de outra sessão ou de outra dimensão");
        var sold = pending.sell(pending.id());
        long wallet = Economy.saturatedAdd(WALLET, sold.payout());
        require(sold.sold() && wallet == 644L && sold.sell(sold.id()) == sold
                        && !ReceiptJourney.saleMatches(pending, sold, true)
                        && !ReceiptJourney.navigationMatches(pending, sold, true)
                        && ReceiptJourney.replayMatches(sold, sold, true),
                "venda única, limpa callback antigo; replay válido continua sendo da mina do recibo");

        var plan = ReceiptJourney.postSalePlan(sold, true, CRYSTAL_LEVEL, 0, wallet, costs()).orElseThrow();
        require(plan.next().orElseThrow().mine() == CRYSTAL
                        && ExpeditionGuide.galleryRecommendation(plan).orElseThrow().canUnlock()
                        && !plan.at(CRYSTAL).readyToEnter(), "Cristal recomendado ainda não é portal aberto");
        var guidance = ExpeditionGuide.resolve(Place.HUB, sold, landing.x(), landing.z(),
                ExpeditionGuide.togglePreparation(Place.HUB, sold, null, sold.id(), Target.WORKSHOP));
        require(guidance.destination() == Destination.WORKSHOP
                        && guidance.waypoint().equals(NexusNavigation.route(Target.WORKSHOP).getLast())
                        && ExpeditionGuide.togglePreparation(Place.HUB, sold, null, pending.id() + "-old", Target.CURATOR) == null,
                "rota de investimento nasceu só da escolha do recibo atual");
        var quote = WorkshopPreview.of(GearLoadout.EMPTY, Gear.INDUSTRIAL, false, true, wallet, Map.of());
        require(quote.quote().offer() == WorkshopPreview.Offer.BUY && quote.quote().cost() == 120L
                        && quote.quote().missingCoins() == 0L && !quote.changes().isEmpty()
                        && GearLoadout.EMPTY.active() == null && wallet == 644L,
                "ler prévia não seleciona nem cobra uma ferramenta");
        var bought = GearLoadout.EMPTY.advance(Gear.INDUSTRIAL, 0).select(Gear.INDUSTRIAL);
        wallet -= quote.quote().cost(); // compra confirmada no driver, não pela consulta
        require(wallet == CRYSTAL_PRICE && bought.active() == Gear.INDUSTRIAL && sold.payout() == 144L,
                "gastar na Oficina deixa o orçamento exato do preço customizado e não recalcula recibo");

        var album = new CardAlbum(Map.of(FluxCard.EXPANSION.id(), 1), Map.of(), List.of(), 3, 0, 2,
                List.of(), FluxBuilds.EMPTY, List.of());
        var mark = ExpeditionGuide.togglePreparation(Place.HUB, sold, null, sold.id(), Target.CURATOR);
        var preview = ArcanaDeckPreview.placement(album, FluxCard.EXPANSION, 0, 3, true);
        require(ExpeditionGuide.resolve(Place.HUB, sold, landing.x(), landing.z(), mark).destination() == Destination.CURATOR
                        && preview.changesDeck() && album.deck().isEmpty() && album.revision() == 2
                        && album.moveToDeck(FluxCard.EXPANSION.id(), 0, 3, 1) == album,
                "comparar no Curador não aplica, e pedido com revisão velha não muda o baralho");
        var applied = album.moveToDeck(FluxCard.EXPANSION.id(), 0, 3, album.revision());
        require(applied.equals(preview.after()) && applied.capacityFactor() > album.capacityFactor(),
                "aplicação explícita do Arcano corresponde à prévia");

        var galleryMark = ExpeditionGuide.togglePreparation(Place.HUB, sold, mark, sold.id(), Target.TERMINAL);
        var access = MineAccessPlan.of(CRYSTAL_LEVEL, 0, wallet, sold, costs());
        var recommended = ExpeditionGuide.galleryRecommendation(access).orElseThrow();
        var gallery = ExpeditionGuide.resolve(Place.HUB, sold, landing.x(), landing.z(), galleryMark, recommended.mine());
        var route = NexusNavigation.galleryRoute(recommended.mine());
        require(gallery.destination() == Destination.TERMINAL && gallery.waypoint().equals(route.approach())
                        && MineLayout.hubPortal(route.approach().x(), route.consultationY(), route.approach().z()) == null,
                "a legenda e o waypoint são da mesma mina, mas a marca termina antes do gatilho");
        require(recommended.canUnlock() && recommended.unlockCost() == wallet
                        && MineAdmission.entrance(recommended, true) == MineAdmission.Block.MINE_CLOSED
                        && MineAccessPlan.of(CRYSTAL_LEVEL, 0, wallet - 1, sold, costs()).at(CRYSTAL).coinsMissing() == 1,
                "nível e dinheiro exatos disponibilizam a confirmação, não entrada; orçamento antigo fica inválido");
        int acquired = 1 << CRYSTAL.ordinal();
        wallet -= recommended.unlockCost(); // desbloqueio confirmado no driver
        var open = MineAccessPlan.of(CRYSTAL_LEVEL, acquired, wallet, sold, costs()).at(CRYSTAL);
        require(wallet == 0 && open.readyToEnter() && !open.canUnlock()
                        && MineAdmission.entrance(open, true) == MineAdmission.Block.READY
                        && MineAdmission.entrance(open, false) == MineAdmission.Block.INVENTORY,
                "depois de confirmar, não recompra; entrar ainda exige espaço de inventário");
        var nextAttributes = attributes(bought, applied, physical.progress());
        var next = nextAttributes.start("cristal", CRYSTAL.ordinal(), 100_000,
                180, 128, Economy.defaultMineMultiplier(CRYSTAL), 1);
        require(next.active() && next.mine() == CRYSTAL.ordinal() && next.toolId().equals(Gear.INDUSTRIAL.id)
                        && nextAttributes.deck().equipped(FluxCard.EXPANSION) == 1 && sold.payout() == 144L
                        && ExpeditionGuide.validPreparation(Place.MINE, next, galleryMark) == null
                        && !ReceiptJourney.replayMatches(sold, next, false),
                "a nova rodada usa investimento e Arcano, sem levar marcador nem recalcular o passado");
    }

    private static void compactLayouts(Extraction physical) {
        var help = GuideLayout.help(W, H, true, true);
        var smaller = GuideLayout.help(210, 145, true, true);
        int totalLines = 19; // simula um texto longo já quebrado; não replica a tipografia do Minecraft
        require(help.pageSize() > 0 && GuideLayout.pages(totalLines, smaller.pageSize()) > 1
                        && GuideLayout.page(100, totalLines, smaller.pageSize())
                        == GuideLayout.pages(totalLines, smaller.pageSize()) - 1
                        && smaller.footer().action() == null && smaller.auxiliaryCount() == 4
                        && smaller.auxiliary(3).bottom() <= smaller.textY(),
                "Guia estreito pagina e mantém a ação fora da coluna de texto");
        var inMine = RoundPanelLayout.extraction(W, H, true);
        require(inMine.scale() > .75F && inMine.top() + inMine.px(inMine.height()) < H
                        && inMine.px(RoundPanelLayout.EXTRACTION_KEEP + RoundPanelLayout.EXTRACTION_BUTTON_H)
                        <= inMine.px(RoundPanelLayout.EXTRACTION_FINISH),
                "no painel pequeno, voltar a minerar não se sobrepõe a encerrar");
        require(!RoundPanelLayout.preferReceiptDetails(W, H, RoundPanelLayout.GUIDANCE_HEIGHT)
                        && RoundPanelLayout.receipt(W, H, RoundPanelLayout.GUIDANCE_HEIGHT, false).scale()
                        > RoundPanelLayout.receipt(W, H, RoundPanelLayout.GUIDANCE_HEIGHT, true).scale(),
                "recibo pós-venda usa resumo mais legível em GUI menor e mantém detalhes opcionais");
        String id = physical.receipt().id();
        var pending = new RoundPanelLayout.Context(id, RoundPanelLayout.Phase.PENDING, true, false, 1, 180);
        var sold = new RoundPanelLayout.Context(id, RoundPanelLayout.Phase.SOLD, true, false, 1, 180);
        var newQuote = new RoundPanelLayout.Context(id, RoundPanelLayout.Phase.SOLD, true, false, 2, 250);
        require(RoundPanelLayout.preferredControl(RoundPanelLayout.Control.SELL, pending, pending, true)
                    == RoundPanelLayout.Control.SELL
                        && RoundPanelLayout.preferredControl(RoundPanelLayout.Control.SELL, pending, sold, false)
                    == RoundPanelLayout.Control.CLOSE
                        && RoundPanelLayout.preferredControl(RoundPanelLayout.Control.UPGRADE, sold, newQuote, true)
                    == RoundPanelLayout.Control.CLOSE,
                "reconstrução de widgets não transfere Enter da venda antiga ou de um preço atualizado a outra ação");
        var compare = WorkshopComparisonLayout.fit(W, H);
        var changes = WorkshopPreview.of(GearLoadout.EMPTY, Gear.INDUSTRIAL, false, true, WALLET, Map.of()).changes();
        require(compare.compact() && compare.metricPages(changes.size()) > 1
                        && WorkshopComparisonLayout.focus(WorkshopComparisonLayout.Control.NEXT, true, false, true)
                        == WorkshopComparisonLayout.Control.PREVIOUS,
                "Oficina fatiada preserva foco em navegação, não em oferta");
        var planner = MinePlannerLayout.at(W, H);
        require(!planner.button(4).overlaps(planner.button(5))
                        && !planner.selector(CRYSTAL.ordinal()).overlaps(planner.button(5))
                        && planner.button(5).y() + planner.button(5).height() < planner.height(),
                "confirmar não sobrepõe Cancelar nem toca o seletor");
        var hud = HudViewport.layout(W, H, 3, 90, 72, 41, 127);
        var map = HudViewport.minimap(hud.compactWidth(), 30, true);
        var fit = ExtractionHudSpace.fit(6, 20, 140, 66, 11);
        require(hud.compact() && map.header() > 0 && map.mapSize() == 0
                        && fit.rowCount() > 0 && 20 + fit.rowCount() * 11 + 10 <= 66,
                "HUD sem espaço mantém destino por texto; faixa de extração respeita limite vertical");
    }

    public static void main(String[] args) {
        arrival();
        var physical = finishFerro("sessao-fisica", End.PHYSICAL_EXIT);
        var shortcut = finishFerro("sessao-atalho", End.OTHER);
        returnAndPrepare(physical, shortcut);
        compactLayouts(physical);
        System.out.println("Sessão cumulativa: " + checks + " verificações integradas de extração, venda, investimento, retorno e layouts.");
    }
}
