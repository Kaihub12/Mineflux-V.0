import br.com.mineflux.core.ArcanaPavilion;
import br.com.mineflux.core.ArcanaPedestalFlow;
import br.com.mineflux.core.ArcanaPedestalFlow.Cue;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.CardAlbum.Action;
import br.com.mineflux.core.FluxCard;

/** Percorre a mesma decisão que controla a dica, o botão físico e o servidor. */
public final class ArcanaPedestalFlowTest {
    private static int checks;
    private static void check(boolean condition,String message) {
        checks++;
        if(!condition)throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var fresh=CardAlbum.EMPTY;
        var stands=ArcanaPavilion.drawStands();
        var center=stands.get(1);
        int slot=ArcanaPavilion.drawSlot(center.x(),center.y()+1,center.z());
        check(slot==1,"o alvo real superior abre a primeira visita");
        check(ArcanaPedestalFlow.inspect(-1,fresh,true,0,200).cue()==Cue.NONE,"fora do pedestal nenhum texto");
        check(ArcanaPedestalFlow.inspect(slot,null,true,0,200).cue()==Cue.SYNCING,"antes da sincronização sem ação");
        check(ArcanaPedestalFlow.inspect(slot,fresh,false,0,200).action()==null,"rodada ativa não abre pacote");
        for(int side:new int[]{0,2}){
            var stand=stands.get(side);
            int aimed=ArcanaPavilion.drawSlot(stand.x(),stand.y(),stand.z());
            var hint=ArcanaPedestalFlow.inspect(aimed,fresh,true,0,200);
            check(hint.cue()==Cue.CENTER_ONLY && hint.action()==null,"primeira visita ao lado ensina o centro");
        }

        var initial=ArcanaPedestalFlow.inspect(slot,fresh,true,0,200);
        check(initial.cue()==Cue.OPEN_PACK && initial.action()==Action.OPEN,"primeiro pacote existe e não depende de FC");
        var opened=fresh.change(initial.action(),FluxCard.EXPANSION,0,fresh.revision(),bound->0);
        var draw=opened.album();
        check(opened.cost()==0 && draw.packs()==0 && draw.pending().size()==3,"o fluxo real consome o pacote grátis e revela três");
        for(int i=0;i<3;i++){
            int target=ArcanaPavilion.drawSlot(stands.get(i).x(),stands.get(i).y()+1,stands.get(i).z());
            var waiting=ArcanaPedestalFlow.inspect(target,draw,true,0,19);
            var ready=ArcanaPedestalFlow.inspect(target,draw,true,0,20);
            check(waiting.cue()==Cue.REVEALING && waiting.action()==null,"revelação não aceita escolher antes de pronta");
            check(ready.cue()==Cue.CHOOSE && ready.action()==Action.CHOOSE && ready.value()==i+1,"índice humano e alvo físico concordam");
        }

        var choice=FluxCard.byId(draw.pending().get(2));
        var saved=draw.change(ArcanaPedestalFlow.inspect(2,draw,true,0,20).action(),choice,0,draw.revision(),bound->0).album();
        check(saved.pending().isEmpty()&&saved.owned(choice)==1,"escolhe uma carta desempatada pelo pedestal");
        var shortfall=ArcanaPedestalFlow.inspect(slot,saved,true,CardAlbum.PACK_COST-1,100);
        check(shortfall.cue()==Cue.SHORT_COINS && shortfall.value()==1 && shortfall.action()==null,
                "pedágio mostra exatamente o que falta");
        var payable=ArcanaPedestalFlow.inspect(slot,saved,true,CardAlbum.PACK_COST,100);
        check(payable.cue()==Cue.BUY_DRAW && payable.action()==Action.OPEN&&payable.value()==CardAlbum.PACK_COST,
                "saldo exato abre pela mesma ação existente");
        var paid=saved.change(payable.action(),FluxCard.EXPANSION,CardAlbum.PACK_COST,saved.revision(),bound->0);
        check(paid.cost()==CardAlbum.PACK_COST && paid.album().pending().size()==3,"preço, economia e transação existentes intactos");
        check(ArcanaPedestalFlow.inspect(1,draw,false,0,20).cue()==Cue.ROUND_ACTIVE,"pendência não ignora edição bloqueada");
        System.out.println("Mesa dos Arcanos: "+checks+" verificações (orientação, revelação, escolha e valores legados).");
    }
}
