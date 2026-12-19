import br.com.mineflux.core.*;
import br.com.mineflux.core.MineAdmission.Block;
import br.com.mineflux.core.MineLayout.Mine;
import java.util.Map;

public final class MineAdmissionTest {
    private static int checks;
    private static void check(boolean pass,String note){checks++;if(!pass)throw new AssertionError(note);}
    private static Block attempt(Mine mine,int level,int unlocked,long coins,MiningRound round,long price,boolean room){
        return MineAdmission.entrance(MineAccessPlan.forMine(mine,level,unlocked,coins,round,price),room);
    }
    public static void main(String[] args){
        Mine crystal=Mine.CRYSTAL, laser=Mine.FLUX;
        int crystalLevel=ProgressionCatalog.requiredLevelMine(crystal.ordinal());
        int fluxLevel=ProgressionCatalog.requiredLevelMine(laser.ordinal());
        int bought=1<<crystal.ordinal();
        long price=1000;
        var shaft=new MiningRound("sale",Mine.IRON.ordinal(),0,60_000,20,1,1,
                Map.of(),-1,0,false,"",0).collect(Map.of("minecraft:raw_iron",7),1_000);
        var pending=shaft.finish(2_000,Economy.PRICES);
        var sold=pending.sell(pending.id());
        check(attempt(Mine.IRON,1,0,0,shaft,0,true)==Block.ROUND_ACTIVE,
                "rodada ainda ativa impede criar outra");
        check(attempt(crystal,1,0,0,pending,price,false)==Block.RECEIPT_PENDING,
                "recibo tem prioridade sobre nível, saldo e inventário");
        check(attempt(crystal,crystalLevel,bought,0,pending,price,true)==Block.RECEIPT_PENDING,
                "mina comprada continua esperando a venda");
        check(attempt(crystal,1,bought,price,sold,price,true)==Block.LEVEL,
                "comprar não dispensa nível");
        check(attempt(crystal,crystalLevel,0,price-1,sold,price,false)==Block.MISSING_COINS,
                "saldo faltante é anterior a inventário, mesmo por 1 FC");
        check(attempt(crystal,crystalLevel,0,price,sold,price,true)==Block.MINE_CLOSED,
                "saldo exato apenas permite confirmar na outra ação");
        check(attempt(crystal,crystalLevel,bought,0,sold,price,false)==Block.INVENTORY,
                "até mina aberta precisa de espaço para nova ferramenta");
        check(attempt(crystal,crystalLevel,bought,0,sold,price,true)==Block.READY,
                "venda + nível + liberação + inventário permitem entrar");
        check(attempt(laser,fluxLevel,0,0,sold,0,true)==Block.READY
                        && attempt(laser,fluxLevel-1,0,0,sold,0,true)==Block.LEVEL,
                "custo configurado zero dispensa comprar, não dispensa nível");
        check(attempt(Mine.IRON,1,0,0,MiningRound.EMPTY,0,false)==Block.INVENTORY,
                "inventário após as demais condições da primeira expedição");

        var sameContact=new MineAdmission.PortalContact();
        check(sameContact.notice(crystal,Block.RECEIPT_PENDING),"primeiro toque avisa sobre a venda");
        for(int i=0;i<120;i++)check(!sameContact.notice(crystal,Block.RECEIPT_PENDING),"não reabrir a cada tick");
        check(sameContact.notice(crystal,Block.LEVEL)&&!sameContact.notice(crystal,Block.LEVEL),"nova trava avisa uma vez");
        check(sameContact.notice(laser,Block.LEVEL),"outro portal não herda o aviso");
        check(!sameContact.notice(laser,Block.READY)&&sameContact.notice(laser,Block.INVENTORY),
                "se ficar elegível, não quer só avisar; nova trava pode ser reportada");
        check(new MineAdmission.PortalContact().notice(crystal,Block.RECEIPT_PENDING),"novo contato reativa a mensagem");
        check(pending.pending()&&!pending.sold()&&sold.sold()&&sold.payout()==pending.payout(),
                "gerar decisão não vende nem altera a coleta");
        System.out.println("Entrada das minas: "+checks+" verificações (prioridade, posse e avisos sem repetição).");
    }
}
