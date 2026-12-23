import br.com.mineflux.client.HudActionHint;
import br.com.mineflux.client.HudActionHint.Action;
import br.com.mineflux.client.MineBriefingHint;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineDynamics.Phase;
import br.com.mineflux.core.MiningRound;
import java.util.Map;

public final class HudActionHintTest {
    private static int checks;

    public static void main(String[] args) {
        var active = new MiningRound("round",0,0,250_000,8,1,1,Map.of("minecraft:raw_iron",8),-1,0,false,"",0);
        var receipt = active.finish(100_000,Economy.PRICES);
        var sold = receipt.sell(receipt.id());
        eq(HudActionHint.pending(true,true,receipt,true),Action.RECEIPT,"atalho associado ao recibo pendente");
        eq(HudActionHint.pending(true,true,receipt,false),Action.DOCK,"tecla não atribuída: Doca a pé");
        var saleKey=HudActionHint.receiptAmountKey(HudActionHint.pending(true,true,receipt,false));
        if(!saleKey.equals("hud.mineflux.resume.sell_dock"))throw new AssertionError("compact unbound sale omits its physical destination");
        if(!HudActionHint.receiptAmountKey(Action.RECEIPT).equals("hud.mineflux.pending_compact")
                ||!HudActionHint.receiptAmountKey(Action.NONE).equals("hud.mineflux.pending_compact"))
            throw new AssertionError("normal compact amount changed");
        eq(HudActionHint.pending(true,false,receipt,true),Action.NONE,"status pode ficar no HUD sem atalho de ajuda");
        eq(HudActionHint.pending(false,true,receipt,true),Action.NONE,"tela aberta, jogador morto ou sem HUD");
        eq(HudActionHint.pending(true,true,sold,true),Action.NONE,"recibo vendido não herda ação de venda");
        eq(HudActionHint.pending(true,true,active,true),Action.NONE,"rodada ativa não vira recibo");
        eq(HudActionHint.pending(true,true,MiningRound.EMPTY,true),Action.NONE,"sem recibo no início");
        eq(HudActionHint.pending(true,true,null,true),Action.NONE,"não inventa recibo ao reconectar");

        var full = MineBriefingHint.from(active,30,0,-1,Phase.NONE,-1,0);
        eq(HudActionHint.exit(full,true,true,true),Action.EXTRACTION,"o atalho que de fato abre Extração tem prioridade");
        eq(HudActionHint.exit(full,true,false,true),Action.GUIDE_EXTRACTION,"Guia oferece Extração se vínculo direto foi removido");
        eq(HudActionHint.exit(full,true,false,false),Action.NONE,"sem teclas, mantenha orientação física, não uma tecla fake");
        eq(HudActionHint.exit(full,false,true,true),Action.NONE,"desligar ajuda não remove urgência nem próximo passo físico");
        var stable = MineBriefingHint.from(active,8,FerroUnstableVein.HUD_STABILIZED,0,Phase.ACTIVE,0,0);
        eq(HudActionHint.exit(stable,true,true,true),Action.PHYSICAL_ONLY,"sem atalho que perderia bônus ao confirmar");
        eq(HudActionHint.exit(stable,false,false,false),Action.PHYSICAL_ONLY,"condição de jogo, não dica de tutorial");
        eq(HudActionHint.exit(MineBriefingHint.from(active,0,0,-1,Phase.NONE,-1,0),true,true,true),
                Action.NONE,"relógio esgotado não sugere abrir menu para extrair");
        eq(HudActionHint.exit(null,true,true,true),Action.NONE,"sem snapshot");
        System.out.printf("Atalhos do HUD: %d verificações de disponibilidade, venda e saída.%n",checks);
    }

    private static void eq(Action actual,Action expected,String context){
        if(actual!=expected)throw new AssertionError(context+": "+actual+" != "+expected);
        checks++;
    }
}
