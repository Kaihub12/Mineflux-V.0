package br.com.mineflux.client;

import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.core.ArcanaDeckPreview.Operation;
import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.Balance;
import br.com.mineflux.core.BuildComparison;
import br.com.mineflux.core.BuildComparison.Metric;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.FluxBuilds;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.PresetComparison;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ToolModule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Validação em Java da jornada venda → comparação → aplicar → abrir outra rodada. */
public final class InvestmentJourneyTest {
    private static final String IRON="minecraft:raw_iron";
    private static int checks;

    private static void require(boolean ok,String why){
        checks++;
        if(!ok)throw new AssertionError(why);
    }
    private static boolean equal(double a,double b){return Math.abs(a-b)<1e-9;}
    private static BuildComparison.Change row(MiningAttributes a,MiningAttributes b,Metric metric){
        return BuildComparison.compare(a,b).stream().filter(field->field.metric()==metric).findFirst().orElseThrow();
    }
    private static MiningRound receipt(MiningAttributes attrs,Mine mine,String id,int units) {
        // Neutraliza somente bolsa/mina para comparar o mesmo conteúdo e o mesmo preço.
        return attrs.start(id,mine.ordinal(),1000,180,128,1,1)
                .collect(Map.of(IRON,units),1500).finish(2000,Economy.PRICES);
    }
    private static MiningAttributes nextRound(GearLoadout loadout,CardAlbum cards,ProgressionData progression){
        var active=loadout.active();
        var synergy=ProgressionCatalog.activeSynergies(progression,loadout,cards).stream().findFirst().orElse(null);
        return new MiningAttributes(active,active==null?0:loadout.level(active),progression,
                cards.withoutBonus(cards.nextShadow()),synergy,loadout.arsenal());
    }

    private static void firstSaleAndEquipment(){
        var old=GearLoadout.EMPTY;
        var empty=BuildComparison.toolOnly(null,0,old.arsenal());
        var owed=receipt(empty,Mine.IRON,"primeira",20);
        require(owed.pending()&&owed.payout()==120,"produção inicial é de 20 ferros × 6 FC; ainda não é saldo");
        var sold=owed.sell(owed.id());
        long wallet=sold.payout();
        require(sold.sold()&&wallet==Gear.INDUSTRIAL.price,"venda liquida o preço exato da primeira ferramenta");
        require(wallet-1<Gear.INDUSTRIAL.price&&Gear.INDUSTRIAL.price==120
                &&Gear.INDUSTRIAL.upgradeCost(1)==120,"limite exato de compra/evolução sem arredondamento");
        var quote=WorkshopPreview.of(old,Gear.INDUSTRIAL,false,true,wallet, Map.of());
        require(quote.quote().offer()==WorkshopPreview.Offer.BUY&&quote.quote().cost()==Gear.INDUSTRIAL.price
                &&quote.quote().missingCoins()==0&&quote.quote().meetsRequirements()&&quote.shownLevel()==1,
                "Oficina usa preço e nível real da primeira compra");
        require(WorkshopPreview.of(old,Gear.INDUSTRIAL,false,true,wallet-1, Map.of()).quote().missingCoins()==1
                &&!WorkshopPreview.of(old,Gear.CRYSTAL,false,false,Long.MAX_VALUE, Map.of()).quote().meetsRequirements(),
                "saldo e requisitos são independentes; mostrar valores não abre a compra bloqueada");
        var proposed=BuildComparison.toolOnly(Gear.INDUSTRIAL,1,old.arsenal());
        require(equal(row(empty,proposed,Metric.POWER).before(),1)
                &&equal(row(empty,proposed,Metric.POWER).after(),2),"comparação inicial usa a ferramenta de serviço");
        require(old.active()==null&&old.levels().isEmpty()&&wallet==sold.payout(),
                "ler a prévia não registra equipamento nem gasta a venda anterior");
        var bought=old.advance(Gear.INDUSTRIAL,0);
        long remaining=wallet-Gear.INDUSTRIAL.price;
        require(bought.active()==null&&bought.level(Gear.INDUSTRIAL)==1&&remaining==0,
                "comprar não equivale a equipar; custo cobrado só na compra explícita");
        var equipped=bought.select(Gear.INDUSTRIAL);
        var evolution=WorkshopPreview.of(equipped,Gear.INDUSTRIAL,true,true,0, Map.of());
        require(evolution.quote().offer()==WorkshopPreview.Offer.EVOLVE
                &&evolution.quote().cost()==Gear.INDUSTRIAL.upgradeCost(1)
                &&evolution.quote().missingCoins()==120&&evolution.shownLevel()==2,
                "custo de evolução vem do nível ativo, não do custo futuro nem do item genérico");
        var actual=nextRound(equipped,CardAlbum.EMPTY,ProgressionData.EMPTY);
        require(BuildComparison.compare(proposed,actual).stream().allMatch(m->equal(m.before(),m.after())),
                "comparação da ferramenta isolada coincide com o núcleo depois de equipar");
        var next=receipt(actual,Mine.IRON,"segunda",20);
        require(next.toolId().equals(Gear.INDUSTRIAL.id)&&next.toolLevel()==1
                &&next.payout()==owed.payout()&&sold.sold()&&sold.payout()==120,
                "novo recibo captura compra/equipamento sem alterar venda anterior");
        require(bought.advance(Gear.INDUSTRIAL,0)==bought,"pedido de evolução obsoleto não avança");

        var module=ToolModule.OVERCLOCK_CORE;
        long veteranWallet=module.price;
        var blueprints=old.arsenal().unlock(module);
        require(veteranWallet==1800&&veteranWallet-1<module.price,"preço exato do esquema no catálogo");
        var withOnlyBlueprint=equipped.withArsenal(blueprints);
        require(blueprints.owns(module)&&blueprints.equipped(Gear.INDUSTRIAL).empty(),
                "comprar esquema não instala um módulo");
        var proposedArsenal=blueprints.install(Gear.INDUSTRIAL,module);
        var preview=BuildComparison.toolOnly(Gear.INDUSTRIAL,1,proposedArsenal);
        require(equal(row(actual,preview,Metric.SPEED).after(),actual.speed()*module.speedFactor()),
                "módulo de velocidade afeta velocidade e não se multiplica duas vezes");
        require(withOnlyBlueprint.arsenal().equipped(Gear.INDUSTRIAL).empty()&&veteranWallet==1800,
                "simular instalação não modifica os esquemas instalados nem o saldo");
        var applied=withOnlyBlueprint.withArsenal(withOnlyBlueprint.arsenal().install(Gear.INDUSTRIAL,module));
        require(equal(nextRound(applied,CardAlbum.EMPTY,ProgressionData.EMPTY).speed(),preview.speed()),
                "instalar explicitamente reproduz a prévia sem recomprar esquema");
    }

    private static void veteranCaps(){
        var gear=Gear.ABYSSAL;
        var arsenal=Arsenal.EMPTY.unlock(ToolModule.FOCUSED_HEAD).unlock(ToolModule.OVERCLOCK_CORE)
                .unlock(ToolModule.VALUE_CORE).install(gear,ToolModule.FOCUSED_HEAD).install(gear,ToolModule.OVERCLOCK_CORE);
        var before=new GearLoadout(gear.id,Map.of(gear.id,Gear.MAX_LEVEL),arsenal);
        var capped=WorkshopPreview.of(before,gear,true,true,Long.MAX_VALUE, Map.of());
        require(before.advance(gear,Gear.MAX_LEVEL)==before&&gear.upgradeCost(Gear.MAX_LEVEL)==Long.MAX_VALUE
                &&!capped.canPreviewNext()&&capped.quote().offer()==WorkshopPreview.Offer.OWNED
                &&capped.shownLevel()==Gear.MAX_LEVEL&&capped.quote().cost()==0,
                "ferramenta no teto não evolui nem oferece preço de próxima melhoria");
        var deck=album(12,12,List.of(FluxCard.SPEED,FluxCard.SPEED,FluxCard.SPEED,
                FluxCard.DOMINO,FluxCard.DOMINO,FluxCard.DOMINO,FluxCard.JUSTICE,FluxCard.JUSTICE,FluxCard.JUSTICE,
                FluxCard.DUPLICATION,FluxCard.DUPLICATION,FluxCard.TRIPLICATION),List.of(),List.of());
        var progression=new ProgressionData(60,200,2,Map.of(),Map.of("mining_speed",20,"sale_multiplier",20));
        var a=nextRound(before,deck,progression);
        var b=nextRound(before.withArsenal(arsenal.install(gear,ToolModule.VALUE_CORE)),deck,progression);
        require(equal(a.acceleration(),Balance.ACCELERATION_CAP)&&equal(b.acceleration(),Balance.ACCELERATION_CAP)
                &&row(a,b,Metric.SPEED).afterAtCap()&&equal(row(a,b,Metric.SPEED).delta(),0),
                "troca de núcleo no teto não inventa ganho/perda de aceleração");
        require(a.chain()==16&&!row(a,b,Metric.CHAIN_LIMIT).afterAtCap()
                &&equal(b.criticalChance(),.45)&&!row(a,b,Metric.CRITICAL_CHANCE).afterAtCap(),
                "crítico e corrente mantêm margem para bônus temporários; crítico de 45% não deve ser rotulado como 50%");
        var one=receipt(a,Mine.ABYSSAL,"avancada-a",8);
        var two=receipt(b,Mine.ABYSSAL,"avancada-b",8);
        var sale=row(a,b,Metric.SALE_MULTIPLIER);
        require(equal(sale.before(),one.totalMultiplier())&&equal(sale.after(),two.totalMultiplier())
                &&two.payout()>one.payout(),"efeito de valor aparece no recibo novo sob condições iguais");
        require(before.arsenal().module(gear,ToolModule.Slot.CORE)==ToolModule.OVERCLOCK_CORE,
                "substituição simulada não muda o módulo instalado");
    }

    private static CardAlbum album(int slots,long rev,List<FluxCard> deck,List<FluxCard> pending,List<FluxCard> shadows){
        var copies=new HashMap<String,Integer>();
        for(var card:deck) copies.merge(card.id(),1,Integer::sum);
        // Apenas uma sobra de Velocidade e de Duplicação para testar inserção real.
        copies.merge(FluxCard.SPEED.id(),1,Integer::sum);
        copies.merge(FluxCard.DUPLICATION.id(),1,Integer::sum);
        return new CardAlbum(copies,Map.of(),deck.stream().map(FluxCard::id).toList(),slots,0,rev,
                pending.stream().map(FluxCard::id).toList(),FluxBuilds.EMPTY,shadows.stream().map(FluxCard::id).toList());
    }

    private static void cardsAndPreset(){
        var starter=album(3,6,List.of(FluxCard.EXPANSION,FluxCard.FOOL,FluxCard.FOOL),
                List.of(FluxCard.SPEED),List.of());
        var locked=ArcanaDeckPreview.placement(starter,FluxCard.SPEED,2,3,false);
        var noSpare=ArcanaDeckPreview.placement(starter,FluxCard.FOOL,0,3,true);
        require(locked.operation()==Operation.LOCKED&&locked.after()==starter
                &&noSpare.operation()==Operation.NO_SPARE&&noSpare.after()==starter,"preview não contorna permissão ou cópias");
        var placement=ArcanaDeckPreview.placement(starter,FluxCard.SPEED,2,3,true);
        var applied=starter.moveToDeck(FluxCard.SPEED.id(),2,3,starter.revision());
        require(placement.operation()==Operation.REPLACE&&placement.after().equals(applied)
                &&applied.deck().size()==3&&applied.owned(FluxCard.FOOL)==starter.owned(FluxCard.FOOL),
                "comparação do deck cheio coincide com troca real e não descarta propriedade");
        require(starter.moveToDeck(FluxCard.SPEED.id(),2,3,starter.revision()-1)==starter,
                "revisão velha não aplica o que estava no preview");
        require(ArcanaDeckPreview.compare(placement).stream().anyMatch(d->d.metric()==ArcanaDeckPreview.Metric.SPEED
                &&equal(d.after(),applied.factor(FluxCard.SPEED))),"efeito da carta coincide com deck resultante");
        var redeemed=ArcanaDeckPreview.redeem(starter,FluxCard.SPEED,3);
        var chosen=starter.change(CardAlbum.Action.CHOOSE,FluxCard.SPEED,0,starter.revision(),
                unused->{throw new AssertionError("opção de pedestal já era conhecida");},3,6);
        require(redeemed.operation()==Operation.REDEEM_STORE&&redeemed.after().equals(chosen.album())
                &&chosen.cost()==0&&chosen.album().deck().equals(starter.deck())&&starter.pending().size()==1,
                "prévia de resgate cheio guarda a carta; não consome pendência nem dinheiro");
        require(starter.cost(CardAlbum.Action.BUY,FluxCard.SPEED)==FluxCard.SPEED.price()
                &&starter.change(CardAlbum.Action.BUY,FluxCard.SPEED,FluxCard.SPEED.price()-1,starter.revision(),
                        unused->0,3,0).album()==starter,
                "compra de carta respeita preço real e um FC abaixo não muda o álbum");

        var gear=Gear.PLASMA;
        var arsenal=Arsenal.EMPTY.unlock(ToolModule.VALUE_CORE).unlock(ToolModule.OVERCLOCK_CORE)
                .install(gear,ToolModule.OVERCLOCK_CORE);
        var current=new GearLoadout(Gear.INDUSTRIAL.id,Map.of(gear.id,4,Gear.INDUSTRIAL.id,2),arsenal);
        var target=current.select(gear).withArsenal(arsenal.install(gear,ToolModule.VALUE_CORE));
        var desired=album(3,10,List.of(FluxCard.SPEED,FluxCard.DUPLICATION,FluxCard.FOOL),
                List.of(),List.of(FluxCard.SPEED));
        var builds=FluxBuilds.EMPTY.save(0,target,desired,0);
        var live=new CardAlbum(desired.copies(),desired.levels(),List.of(FluxCard.FOOL.id()),3,0,10,List.of(),builds,desired.shadows());
        var points=new HashMap<String,Integer>();
        ProgressionCatalog.nodes(ProgressionCatalog.Path.SPEED).stream().limit(2).forEach(n->points.put(n.id(),1));
        var progression=new ProgressionData(55,183,4,points,Map.of());
        var compare=PresetComparison.preview(0,current,live,progression,3,Map.of(),g->g==gear);
        var apply=builds.apply(0,current,live,3,builds.revision());
        require(compare!=null&&compare.ready()&&apply!=null&&compare.modules().equals(apply.gear().arsenal().equipped(gear)),
                "preset prevê módulos exatamente como a aplicação de produção");
        var before=nextRound(current,live,progression);
        var next=nextRound(apply.gear(),apply.album(),progression);
        require(next.synergy()==ProgressionCatalog.Synergy.HYPERDRIVE && next.deck().equipped(FluxCard.SPEED)==0
                &&live.nextShadow()==FluxCard.SPEED,"Sombra retira bônus de deck sem consumir Sombra na prévia nem quebrar a sinergia");
        var expected=BuildComparison.compare(before,next).stream().filter(d->d.direction()!=BuildComparison.Direction.SAME)
                .map(d->new PresetComparison.Delta(d.metric(),d.before(),d.after(),d.afterAtCap())).toList();
        require(!expected.isEmpty()&&compare.changes().equals(expected),"todos os efeitos previstos coincidem com entrada real");
        require(current.active()==Gear.INDUSTRIAL&&live.deck().equals(List.of(FluxCard.FOOL.id()))
                &&live.revision()==10&&live.builds().revision()==1&&live.copies().equals(desired.copies())
                &&arsenal.module(gear,ToolModule.Slot.CORE)==ToolModule.OVERCLOCK_CORE,
                "a prévia preserva equipamento, instalações, cartas, cópias e revisões do perfil");
        require(PresetComparison.preview(0,current,live,progression,3,Map.of(),g->false).status()==PresetComparison.Status.LOCKED
                &&PresetComparison.preview(0,current,live,progression,2,Map.of(),g->true).status()==PresetComparison.Status.INVALID
                &&builds.apply(0,current,live,3,0)==null,"preset bloqueado, cap menor ou revisão velha não aplicam mudanças");
    }

    public static void main(String[] args){
        firstSaleAndEquipment();
        veteranCaps();
        cardsAndPreset();
        System.out.println("Jornada do investimento: "+checks+" verificações de custos, limites, aplicação e prévias sem mutação.");
    }
}
