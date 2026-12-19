import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.core.ArcanaPavilion;
import br.com.mineflux.core.ArcanaPedestalFlow;
import br.com.mineflux.core.Balance;
import br.com.mineflux.core.BuildComparison;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionGuide.Destination;
import br.com.mineflux.core.ExpeditionGuide.Place;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MineWayfinding;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.NexusNavigation.Target;
import br.com.mineflux.core.NexusPlan;
import br.com.mineflux.core.NexusStations;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.RoundViewRequest;
import br.com.mineflux.core.StrataSample;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Uma jornada do estado inicial ao primeiro Cristal, usando geometria e transições do núcleo. */
public final class NexusExpeditionAcceptanceTest {
    private static final Mine IRON = Mine.IRON, CRYSTAL = Mine.CRYSTAL;
    private static final FluxCard MAGE = FluxCard.DUPLICATION;
    private static final String RAW_IRON = "minecraft:raw_iron", IRON_ORE = "minecraft:iron_ore";
    private static final List<Long> COSTS = Arrays.stream(Mine.values()).map(mine -> mine.unlockCost).toList();
    private static final long START = 1_000L;
    private static final int F = HubLayout.FLOOR;
    private static int checks;

    private record Cell(int x, int y, int z) {
        Cell above(int dy) { return new Cell(x, y + dy, z); }
    }

    private record Traveler(long wallet, int unlocked, ProgressionData progress, CardAlbum album,
                            GearLoadout gear, MiningRound round) {}

    private static void require(boolean okay, String detail) {
        checks++;
        if (!okay) throw new AssertionError(detail);
    }

    private static Cell cell(HubLayout.Point p) { return new Cell(p.x(), p.y(), p.z()); }
    private static Cell cell(NexusStations.Station s) { return new Cell(s.x(), s.y(), s.z()); }
    private static Cell approach(NexusStations.Station s) { return new Cell(s.approachX(), s.approachY(), s.approachZ()); }
    private static boolean stand(Set<Cell> solid, Cell p) {
        return solid.contains(p.above(-1)) && !solid.contains(p) && !solid.contains(p.above(1));
    }

    private static void hubs() {
        var spawn = cell(HubLayout.SPAWN);
        var arrival = cell(NexusNavigation.MINE_RETURN);
        var central = ArcanaPavilion.drawStands().get(1);
        var standTarget = new Cell(central.x(), central.y() + 1, central.z());
        var standFront = new Cell(central.approachX(), central.y(), central.z());
        var sell = NexusStations.ALL.stream().filter(s -> s.kind() == NexusStations.Kind.SELL).findFirst().orElseThrow();
        var workshop = NexusStations.gear(Gear.INDUSTRIAL.ordinal());
        var gallery = NexusNavigation.galleryRoute(CRYSTAL);
        var galleryRead = new Cell(gallery.approach().x(), gallery.station().approachY(), gallery.approach().z());
        var iron = MineLayout.portalCenter(IRON);
        var portal = new Cell(iron[0], F + 1, iron[1]);
        var ground = List.of(spawn, arrival, standFront, approach(sell), approach(workshop),
                cell(ArcanaPavilion.CURATOR), portal, galleryRead);
        var watched = new HashSet<>(List.of(standTarget, cell(sell), cell(workshop), cell(gallery.station())));
        for (var foot : ground) watched.addAll(List.of(foot.above(-1), foot, foot.above(1)));
        var solid = new HashSet<Cell>();
        // Não guarda o mapa inteiro. Usa a última escrita sobre as células realmente consultadas.
        HubLayout.build((x, y, z, material) -> {
            var p = new Cell(x, y, z);
            if (watched.contains(p)) {
                if (material.equals("minecraft:air")) solid.remove(p); else solid.add(p);
            }
        });

        require(ground.stream().allMatch(p -> stand(solid, p)),
                "chegada, balcões, baías e pedestal têm piso e espaço para ficar de pé no mapa do jogo");
        require(solid.containsAll(List.of(standTarget, cell(sell), cell(workshop), cell(gallery.station())))
                        && ArcanaPavilion.drawSlot(standTarget.x(), standTarget.y(), standTarget.z()) == 1
                        && NexusStations.at(sell.x(), sell.y(), sell.z()) == sell
                        && NexusStations.at(workshop.x(), workshop.y(), workshop.z()) == workshop,
                "pedestal, Doca e vitrine da Oficina são as mesmas interações da planta");
        require(MineLayout.hubPortal(portal.x(), portal.y(), portal.z()) == IRON
                        && MineLayout.hubPortal(arrival.x(), arrival.y(), arrival.z()) == null
                        && MineLayout.hubPortal(galleryRead.x(), galleryRead.y(), galleryRead.z()) == null
                        && gallery.station().near(galleryRead.x() + .5, galleryRead.y(), galleryRead.z() + .5),
                "entrada de Ferro tem gatilho; desembarque e leitura da baia Cristal não");
    }

    private static CardAlbum firstArcano() {
        var empty = CardAlbum.EMPTY;
        var central = ArcanaPedestalFlow.inspect(1, empty, true, 0, ArcanaPedestalFlow.REVEAL_TICKS);
        var opening = empty.change(central.action(), FluxCard.EXPANSION, 0, empty.revision(), unused -> 0,
                empty.slots(), ProgressionCatalog.maximumCardRarity(1));
        var offered = opening.album();
        int slot = offered.pending().indexOf(MAGE.id());
        require(central.action() == CardAlbum.Action.OPEN && opening.cost() == 0 && slot >= 0
                        && offered.deck().isEmpty() && offered.pending().size() == 3,
                "pacote inicial revela opções; sorteio controlado da fixture não promete Mago para o jogador");
        var prompt = ArcanaPedestalFlow.inspect(slot, offered, true, 0, ArcanaPedestalFlow.REVEAL_TICKS);
        var preview = ArcanaDeckPreview.redeem(offered, MAGE, empty.slots());
        var claim = offered.change(prompt.action(), MAGE, 0, offered.revision(),
                unused -> { throw new AssertionError("uma escolha já revelada não sorteia de novo"); });
        require(prompt.action() == CardAlbum.Action.CHOOSE && offered.owned(MAGE) == 0
                        && claim.cost() == 0 && claim.album().equals(preview.after())
                        && claim.album().equipped(MAGE) == 1 && claim.album().pending().isEmpty(),
                "confirmar a primeira carta aplica o que a prévia descreveu, sem gasto");
        return claim.album().reveal(MAGE, .5); // Luz somente no cenário controlado.
    }

    private static MineAccessPlan plan(Traveler t) {
        return MineAccessPlan.of(t.progress().level(), t.unlocked(), t.wallet(), t.round(), COSTS);
    }

    private static Traveler trip(Traveler t, int runNumber, int units) {
        require(MineAdmission.entrance(plan(t).at(IRON), true) == MineAdmission.Block.READY,
                "abrir a rodada exige caminho normal de admissão");
        var gear = t.gear().active();
        var deck = t.album().withoutBonus(t.album().nextShadow());
        var synergy = ProgressionCatalog.activeSynergies(t.progress(), t.gear(), t.album()).stream().findFirst().orElse(null);
        var stats = new MiningAttributes(gear, gear == null ? 0 : t.gear().level(gear), t.progress(), deck, synergy,
                t.gear().arsenal());
        var live = stats.start("ferro-" + runNumber, IRON.ordinal(), START, 180, 128,
                Economy.defaultMineMultiplier(IRON), 1);
        int[] count = {0};
        MineLayout.fillPit(IRON, 42L + runNumber, (x, y, z, material) -> {
            if (IRON_ORE.equals(material) && MineLayout.isMineable(IRON, x, y, z)) count[0]++;
        });
        require(count[0] >= units, "os recursos do ensaio vêm da faixa minerável de um poço gerado");
        var collected = live.collect(Map.of(RAW_IRON, units), START + 15_000);
        var xp = Balance.miningExperience(collected.used(), collected.mine(), 1);
        var gain = t.progress().gainExperience(xp);
        long beforeSale = Economy.saturatedAdd(t.wallet(), gain.rewardCoins());
        var receipt = collected.finish(START + 30_000, Economy.PRICES);
        var request = RoundViewRequest.from(collected);
        require(receipt.pending() && receipt.used() == units && receipt.exitBonus() == 0
                        && !request.matches(receipt) && StrataSample.read(receipt, receipt.id(), StrataSample.NONE) == 0,
                "saída normal conserva minério sem inventar selo, Veia, ou abertura antiga de mochila");
        return new Traveler(beforeSale, t.unlocked(), gain.state(), t.album(), t.gear(), receipt);
    }

    private static Traveler sell(Traveler t) {
        var receipt = t.round();
        require(ReceiptJourney.saleMatches(receipt, receipt, true) && !ReceiptJourney.saleMatches(receipt, receipt, false),
                "recibo só pode ser liquidado por seu ID no Nexus");
        var paid = receipt.sell(receipt.id());
        require(paid.sold() && paid.sell(receipt.id()) == paid && paid.payout() == receipt.payout(),
                "venda única: não recalcula nem duplica o mesmo recibo");
        return new Traveler(Economy.saturatedAdd(t.wallet(), paid.payout()), t.unlocked(), t.progress(), t.album(),
                t.gear(), paid);
    }

    private static void realExit() {
        var spawn = IRON.spawn();
        var arrow = MineWayfinding.resolve(IRON.originX(), true, -1, 0,
                spawn.x() + .5, spawn.y(), spawn.z() + .5, spawn.yaw());
        var point = arrow.next();
        int x = (int)Math.floor(point.x()), y = (int)Math.floor(point.y()), z = (int)Math.floor(point.z());
        var solid = new HashSet<Cell>();
        Cell feet = new Cell(x, y, z);
        Cell floor = feet.above(-1), head = feet.above(1);
        MineLayout.buildRoom(IRON, (bx, by, bz, material) -> {
            var position = new Cell(bx, by, bz);
            if (position.equals(feet) || position.equals(floor) || position.equals(head)) {
                if (material.equals("minecraft:air")) solid.remove(position); else solid.add(position);
            }
        });
        require(arrow.target() == MineWayfinding.Target.EXIT && MineLayout.onExit(IRON, x, y, z)
                        && stand(solid, feet),
                "o alvo da indicação aponta para o gatilho físico numa célula realmente caminhável");
    }

    private static void guideAfterSale(Traveler sold, Target target, Destination destination, NexusPlan.Node stop) {
        var receipt = sold.round();
        var mark = ExpeditionGuide.togglePreparation(Place.HUB, receipt, null, receipt.id(), target);
        var merchant = HubLayout.Role.MERCHANT.pos;
        var guide = ExpeditionGuide.resolve(Place.HUB, receipt, merchant.x(), merchant.z(), mark,
                target == Target.TERMINAL ? CRYSTAL : null);
        require(guide.destination() == destination && guide.waypoint().equals(stop)
                        && ExpeditionGuide.togglePreparation(Place.HUB, receipt, null, "obsoleto", target) == null,
                "orientação aponta à escolha e exige recibo atual, sem transação ou teleporte");
    }

    public static void main(String[] args) {
        hubs();
        var traveler = new Traveler(0, 0, ProgressionData.EMPTY, firstArcano(), GearLoadout.EMPTY, MiningRound.EMPTY);
        var plaza = HubLayout.SPAWN;
        var first = ExpeditionGuide.resolve(Place.HUB, traveler.round(), plaza.x(), plaza.z());
        require(first.destination() == Destination.IRON && plan(traveler).at(IRON).readyToEnter(),
                "o Guia inicial orienta para Ferro sem exigir saldo ou adiantar a rodada");
        var pending = trip(traveler, 1, 20);
        realExit();
        var at = NexusNavigation.MINE_RETURN;
        var dock = ExpeditionGuide.resolve(Place.HUB, pending.round(), at.x(), at.z());
        require(dock.destination() == Destination.MARKET && !plan(pending).at(IRON).readyToEnter()
                        && pending.wallet() == 0 && pending.round().payout() == 240
                        && pending.progress().experience() == 80,
                "trazer 20 ferros com Mago dá proposta de 240 FC e 80 XP; ainda não há saldo de venda");
        traveler = sell(pending);
        var historical = traveler.round();
        require(traveler.wallet() == 240 && historical.cardMultiplier() == 2.0,
                "Doca credita o valor congelado no recibo com o fator do Arcano");
        guideAfterSale(traveler, Target.WORKSHOP, Destination.WORKSHOP, NexusNavigation.route(Target.WORKSHOP).getLast());
        guideAfterSale(traveler, Target.CURATOR, Destination.CURATOR, NexusNavigation.route(Target.CURATOR).getLast());

        var metrics = BuildComparison.compare(BuildComparison.toolOnly(null, 0, traveler.gear().arsenal()),
                BuildComparison.toolOnly(Gear.INDUSTRIAL, 1, traveler.gear().arsenal()));
        var temporary = ArcanaDeckPreview.move(traveler.album(), 0, -1, traveler.album().slots(), true);
        require(metrics.stream().anyMatch(delta -> delta.metric() == BuildComparison.Metric.POWER
                        && delta.after() > delta.before()) && temporary.changesDeck() && traveler.gear().active() == null
                        && traveler.album().equipped(MAGE) == 1 && traveler.wallet() == 240,
                "Oficina/Curador comparam sem alterar equipamento, deck, saldo ou recibo");
        var acquired = traveler.gear().advance(Gear.INDUSTRIAL, 0);
        require(acquired.active() == null && acquired.level(Gear.INDUSTRIAL) == 1
                        && traveler.progress().level() >= ProgressionCatalog.requiredLevelGear(Gear.INDUSTRIAL.id),
                "comprar uma ferramenta não equivale a equipá-la");
        traveler = new Traveler(traveler.wallet() - Gear.INDUSTRIAL.price, 0, traveler.progress(),
                traveler.album(), acquired.select(Gear.INDUSTRIAL), traveler.round());
        var blocked = plan(traveler).next().orElseThrow();
        require(blocked.mine() == CRYSTAL && blocked.status() == MineAccessPlan.Status.NEED_BOTH && blocked.coinsMissing() > 0,
                "depois da primeira venda e compra a meta permanece Cristal, ainda bloqueada");

        int trips = 1;
        while (!plan(traveler).at(CRYSTAL).canUnlock() && trips < 32)
            traveler = sell(trip(traveler, ++trips, 32));
        var eligible = plan(traveler).at(CRYSTAL);
        require(trips > 1 && eligible.canUnlock() && !eligible.readyToEnter()
                        && traveler.round().toolId().equals(Gear.INDUSTRIAL.id) && historical.payout() == 240,
                "nova ferramenta nas rodadas seguintes e nível/saldo evoluem sem reabrir venda antiga");
        var portal = NexusNavigation.galleryRoute(CRYSTAL);
        guideAfterSale(traveler, Target.TERMINAL, Destination.TERMINAL, portal.approach());
        long previous = traveler.wallet();
        traveler = new Traveler(previous - eligible.unlockCost(), 1 << CRYSTAL.ordinal(),
                traveler.progress(), traveler.album(), traveler.gear(), traveler.round());
        var ready = plan(traveler).at(CRYSTAL);
        require(ready.readyToEnter() && !ready.canUnlock() && previous - traveler.wallet() == eligible.unlockCost()
                        && MineAdmission.entrance(ready, false) == MineAdmission.Block.INVENTORY
                        && MineAdmission.entrance(ready, true) == MineAdmission.Block.READY,
                "desbloquear só ocorre no driver explícito; entrar é ação separada com verificação de inventário");
        var portalCenter = MineLayout.portalCenter(CRYSTAL);
        var next = new MiningAttributes(traveler.gear().active(), traveler.gear().level(Gear.INDUSTRIAL),
                traveler.progress(), traveler.album().withoutBonus(traveler.album().nextShadow()), null)
                .start("cristal-entrada", CRYSTAL.ordinal(), START, 180, 128, Economy.defaultMineMultiplier(CRYSTAL), 1);
        require(MineLayout.hubPortal(portalCenter[0], F + 1, portalCenter[1]) == CRYSTAL
                        && next.active() && next.mine() == CRYSTAL.ordinal() && next.used() == 0
                        && next.toolId().equals(Gear.INDUSTRIAL.id) && next.cardMultiplier() == 2.0
                        && !ReceiptJourney.replayMatches(traveler.round(), next, false),
                "entrada confirmada começa outra rodada com a build escolhida e não reaproveita o recibo");
        System.out.println("Expedição Nexus: " + checks + " verificações da chegada à próxima rodada.");
    }
}
