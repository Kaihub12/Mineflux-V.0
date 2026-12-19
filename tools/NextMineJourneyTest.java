import br.com.mineflux.core.Balance;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionGuide.Place;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAccessPlan.Status;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.core.MineAdmission.Block;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ReceiptJourney;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** A venda e o investimento usam o núcleo; os destinos só apresentam o que o perfil já permite. */
public final class NextMineJourneyTest {
    private static final String RAW_IRON="minecraft:raw_iron", QUARTZ="minecraft:quartz";
    private static final long CRYSTAL_OVERRIDE=1739L, FLUX_OVERRIDE=2_345_678L;
    private static int checks;

    private static void require(boolean ok,String why){
        checks++;
        if(!ok)throw new AssertionError(why);
    }
    private static List<Long> costs(long crystal,long flux){
        var c=new ArrayList<>(Arrays.stream(Mine.values()).map(m->m.unlockCost).toList());
        c.set(Mine.CRYSTAL.ordinal(),crystal);c.set(Mine.FLUX.ordinal(),flux);
        return List.copyOf(c);
    }
    private static int required(Mine mine){return ProgressionCatalog.requiredLevelMine(mine.ordinal());}
    private static int mask(Mine mine){return 1<<mine.ordinal();}
    private static MiningRound active(Mine mine,String id,GearLoadout loadout,ProgressionData progress){
        var gear=loadout.active();
        var attributes=new MiningAttributes(gear,gear==null?0:loadout.level(gear),progress,CardAlbum.EMPTY,null,loadout.arsenal());
        return attributes.start(id,mine.ordinal(),1_000,180,128,Economy.defaultMineMultiplier(mine),1);
    }
    private static MiningRound receipt(Mine mine,String id,String material,int count){
        return active(mine,id,GearLoadout.EMPTY,ProgressionData.EMPTY).collect(Map.of(material,count),1_500)
                .finish(4_000,Economy.PRICES);
    }
    private static MineAccessPlan soldPlan(MiningRound r,int level,int unlocked,long coins,List<Long> costs){
        return ReceiptJourney.postSalePlan(r,true,level,unlocked,coins,costs).orElseThrow(
                ()->new AssertionError("recibo liquidado deveria mostrar a progressão"));
    }

    private static void beginner(){
        var setup=costs(CRYSTAL_OVERRIDE,FLUX_OVERRIDE);
        var start=active(Mine.IRON,"ferro-inicio",GearLoadout.EMPTY,ProgressionData.EMPTY);
        var collected=start.collect(Map.of(RAW_IRON,7),2_000);
        var progressed=ProgressionData.EMPTY.gainExperience(Balance.miningExperience(collected.used(),start.mine(),1)).state();
        var owed=collected.finish(3_000,Economy.PRICES);
        require(progressed.level()==1&&progressed.experience()==28L&&owed.pending()&&owed.payout()==42L,
                "a jornada começa com coleta e XP reais, não destrava Cristal na primeira venda");
        require(ReceiptJourney.postSalePlan(start,true,progressed.level(),0,0,setup).isEmpty()
                &&ReceiptJourney.postSalePlan(owed,true,progressed.level(),0,0,setup).isEmpty(),"não oferecer jornada pós-venda cedo");
        require(!ReceiptJourney.saleMatches(owed,owed,false)&&!ReceiptJourney.saleMatches(owed,start,true)
                &&ReceiptJourney.saleMatches(owed,owed,true)&&owed.sell("outro-id")==owed,
                "venda exige o recibo pendente mostrado no Nexus");

        var pending=MineAccessPlan.of(required(Mine.CRYSTAL),mask(Mine.CRYSTAL),5000,owed,setup);
        require(pending.pendingSale()&&pending.at(Mine.CRYSTAL).status()==Status.PENDING_SALE
                &&!pending.at(Mine.CRYSTAL).readyToEnter()
                &&MineAdmission.entrance(pending.at(Mine.CRYSTAL),false)==Block.RECEIPT_PENDING,
                "uma mina comprada com inventário cheio ainda prioriza resolver a venda pendente");
        var buyWhilePending=MineAccessPlan.of(required(Mine.CRYSTAL),0,CRYSTAL_OVERRIDE,owed,setup).at(Mine.CRYSTAL);
        require(buyWhilePending.status()==Status.PENDING_SALE&&buyWhilePending.canUnlock()
                &&!buyWhilePending.readyToEnter(),"venda é barreira da entrada, não uma nova proibição de comprar");

        var sold=owed.sell(owed.id());
        long wallet=Economy.saturatedAdd(0L,sold.payout());
        require(sold.sold()&&wallet==42L&&sold.sell(sold.id())==sold,"liquidar o mesmo ID uma vez");
        var next=soldPlan(sold,progressed.level(),0,wallet,setup).next().orElseThrow();
        require(next.mine()==Mine.CRYSTAL&&next.status()==Status.NEED_BOTH
                &&next.levelsMissing()==required(Mine.CRYSTAL)-1&&next.coinsMissing()==CRYSTAL_OVERRIDE-wallet
                &&next.unlockCost()==CRYSTAL_OVERRIDE&&MineAdmission.entrance(next,true)==Block.LEVEL,
                "próximo portal mostra as duas travas com preço real; ao entrar o nível tem prioridade");
        require(ReceiptJourney.postSalePlan(sold,false,1,0,wallet,setup).isEmpty(),"fora do Nexus não navega por compra");
        require(soldPlan(sold,progressed.level(),0,CRYSTAL_OVERRIDE,setup).next().orElseThrow().status()==Status.NEED_LEVEL,
                "juntar FluxCoins não substitui nível");

        // Outra carteira depois de várias rodadas: olhar o investimento não mexe no recibo liquidado.
        int level=required(Mine.CRYSTAL);
        long beforeInvestment=CRYSTAL_OVERRIDE+Gear.INDUSTRIAL.price-1;
        var allowed=soldPlan(sold,level,0,beforeInvestment,setup).next().orElseThrow();
        require(allowed.status()==Status.CAN_UNLOCK&&allowed.canUnlock()&&!allowed.readyToEnter()
                &&MineAdmission.entrance(allowed,true)==Block.MINE_CLOSED,
                "saldo e nível habilitam confirmação, não entrada automática");
        var intent=ExpeditionGuide.togglePreparation(Place.HUB,sold,null,sold.id(),NexusNavigation.Target.WORKSHOP);
        require(intent!=null&&beforeInvestment==1858L&&sold.payout()==42L,
                "marcar Oficina não compra nem recalcula a venda");
        var bought=GearLoadout.EMPTY.advance(Gear.INDUSTRIAL,0).select(Gear.INDUSTRIAL);
        long afterInvestment=beforeInvestment-Gear.INDUSTRIAL.price;
        var after=soldPlan(sold,level,0,afterInvestment,setup).next().orElseThrow();
        require(after.status()==Status.NEED_COINS&&after.coinsMissing()==1L&&after.levelsMissing()==0
                &&MineAdmission.entrance(after,true)==Block.MISSING_COINS,
                "gastar na ferramenta muda orçamento, não nível nem preço do portal");
        var exact=soldPlan(sold,level,0,afterInvestment+1,setup).next().orElseThrow();
        require(exact.canUnlock()&&exact.unlockCost()==CRYSTAL_OVERRIDE,"o valor exato pode confirmar a compra");
        int unlocked=mask(exact.mine());
        long afterUnlock=afterInvestment+1-exact.unlockCost();
        var open=soldPlan(sold,level,unlocked,afterUnlock,setup).next().orElseThrow();
        require(open.readyToEnter()&&open.status()==Status.READY&&!open.canUnlock()&&afterUnlock==0&&open.coinsMissing()==0
                &&MineAdmission.entrance(open,true)==Block.READY&&MineAdmission.entrance(open,false)==Block.INVENTORY,
                "Cristal aberto por máscara continua aberto sem moeda; não recompra");
        require(!MineAccessPlan.of(level-1,unlocked,0,sold,setup).at(Mine.CRYSTAL).readyToEnter(),
                "máscara antiga não contorna requisito atual de nível");
        var free=costs(0,FLUX_OVERRIDE);
        require(MineAccessPlan.of(level,0,0,sold,free).at(Mine.CRYSTAL).readyToEnter()
                &&!MineAccessPlan.of(level,0,0,sold,free).at(Mine.CRYSTAL).canUnlock()
                &&MineAccessPlan.of(level-1,0,0,sold,free).at(Mine.CRYSTAL).status()==Status.NEED_LEVEL,
                "preço configurado zero dispensa compra, não nível");

        var nextRun=active(open.mine(),"cristal-seguinte",bought,new ProgressionData(level,28,2,Map.of(),Map.of()));
        require(nextRun.mine()==Mine.CRYSTAL.ordinal()&&nextRun.toolId().equals(Gear.INDUSTRIAL.id)
                &&nextRun.active()&&sold.payout()==42L,"próxima sessão usa investimento e não altera recibo anterior");
        require(!ReceiptJourney.navigationMatches(sold,nextRun,true)
                &&!ReceiptJourney.navigationMatches(owed,sold,true)
                &&!ReceiptJourney.navigationMatches(sold,sold,false)
                &&ReceiptJourney.navigationMatches(owed,owed,true)
                &&ReceiptJourney.navigationMatches(sold,sold,true),
                "navegação não usa rodada ativa, outro local ou snapshot pré-venda");
        var replayReceipt=receipt(Mine.IRON,"ferro-replay",RAW_IRON,1);
        require(!ReceiptJourney.replayMatches(sold,replayReceipt,true)&&!ReceiptJourney.replayMatches(owed,owed,true)
                &&!ReceiptJourney.replayMatches(sold,sold,false)&&!ReceiptJourney.replayMatches(sold,nextRun,true)
                &&ReceiptJourney.replayMatches(sold,sold,true)&&sold.mine()==Mine.IRON.ordinal(),
                "replay rejeita recibo trocado/pendente, fora do Nexus ou rodada ativa; mantém a mina jogada");
    }

    private static void veteran(){
        var setup=costs(CRYSTAL_OVERRIDE,FLUX_OVERRIDE);
        var cosmic=receipt(Mine.COSMIC,"cosmica",QUARTZ,2);
        var sold=cosmic.sell(cosmic.id());
        int level=required(Mine.FLUX);
        long coins=FLUX_OVERRIDE-1;
        require(sold.sold()&&sold.payout()>0,"mesmo fluxo de coleta/venda no veterano");
        var next=soldPlan(sold,level,mask(Mine.COSMIC),coins,setup).next().orElseThrow();
        require(next.mine()==Mine.FLUX&&next.status()==Status.NEED_COINS&&next.levelsMissing()==0
                &&next.coinsMissing()==1&&next.unlockCost()==FLUX_OVERRIDE,"experiente vê próximo destino e preço custom, sem voltar ao Ferro");
        require(soldPlan(sold,level-1,mask(Mine.COSMIC),FLUX_OVERRIDE,setup).next().orElseThrow().status()==Status.NEED_LEVEL,
                "na última mina também há duas regras independentes");
        require(soldPlan(sold,level,mask(Mine.COSMIC),FLUX_OVERRIDE,setup).next().orElseThrow().canUnlock()
                &&soldPlan(sold,level,mask(Mine.FLUX),0,setup).next().orElseThrow().readyToEnter(),
                "Fluxo pronto após confirmar e ainda aberto com carteira vazia");
        var front=MineLayout.portalCenter(Mine.FLUX);
        require(MineLayout.hubPortal(front[0],HubLayout.FLOOR+1,front[1])==Mine.FLUX
                &&MineLayout.hubPortal(front[0],HubLayout.FLOOR+1,front[1]-1)==null
                &&MineLayout.hubPortal(front[0],HubLayout.FLOOR+2,front[1])==null,
                "seleção na Galeria aponta ao portal real; posição vizinha não é entrada");
        var last=receipt(Mine.FLUX,"fim","minecraft:ancient_debris",1);
        require(soldPlan(last.sell(last.id()),level,mask(Mine.FLUX),0,setup).next().isEmpty(),
                "vender Fluxo não inventa mina seguinte nem faz ciclo automático");
        var empty=active(Mine.FLUX,"vazia",GearLoadout.EMPTY,ProgressionData.EMPTY).finish(4_000,Economy.PRICES);
        require(ReceiptJourney.postSalePlan(empty,true,level,mask(Mine.FLUX),0,setup).isEmpty(),
                "rodada vazia não é venda nem desbloqueio");
    }

    public static void main(String[] args){
        beginner();
        veteran();
        System.out.println("Próxima mina: "+checks+" verificações sobre venda, investimento, bloqueios e navegação.");
    }
}
