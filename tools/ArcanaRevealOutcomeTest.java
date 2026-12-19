import br.com.mineflux.core.*;
import br.com.mineflux.core.ArcanaRevealOutcome.Placement;
import java.util.List;
import java.util.Map;

public final class ArcanaRevealOutcomeTest {
    private static int checks;
    private static final FluxCard PICK=FluxCard.ECHO;
    private static final List<String> OFFERS=List.of(PICK.id(),FluxCard.EXPANSION.id(),FluxCard.SPEED.id());
    private static void check(boolean pass,String note){checks++;if(!pass)throw new AssertionError(note);}
    private static int noRoll(int bound){throw new AssertionError("a escolha já pronta não deve sortear");}
    private static CardAlbum choose(CardAlbum album,int maxSlots){
        return album.change(CardAlbum.Action.CHOOSE,PICK,0,album.revision(),
                ArcanaRevealOutcomeTest::noRoll,maxSlots,6).album();
    }
    public static void main(String[] args){
        var initial=new CardAlbum(Map.of(PICK.id(),1),Map.of(),List.of(PICK.id()),3,0,40,OFFERS);
        var equip=choose(initial,3);
        var added=ArcanaRevealOutcome.confirm(initial,equip,PICK);
        check(added.placement()==Placement.EQUIPPED&&added.equippedCopies()==2&&added.shadowPosition()==0,
                "nova cópia instalada, não primeiras contagens");
        var limit=choose(initial,1);
        var saved=ArcanaRevealOutcome.confirm(initial,limit,PICK);
        check(saved.placement()==Placement.COLLECTION&&saved.equippedCopies()==1,
                "guardou nova cópia, outra cópia continua equipada");
        var withoutPick=new CardAlbum(Map.of(FluxCard.EXPANSION.id(),1),Map.of(),List.of(FluxCard.EXPANSION.id()),3,0,40,OFFERS);
        var stored=ArcanaRevealOutcome.confirm(withoutPick,choose(withoutPick,1),PICK);
        check(stored.placement()==Placement.COLLECTION&&stored.equippedCopies()==0,
                "a carta guardada pura não tem efeito no deck");
        var first=initial.reveal(FluxCard.SPEED,0);
        var shadow=ArcanaRevealOutcome.confirm(first,choose(first,1).reveal(PICK,0),PICK);
        check(shadow.shadowPosition()==2,"não confunde Sombra na fila com a Sombra da primeira rodada");
        var prior=initial.reveal(PICK,0);
        check(ArcanaRevealOutcome.confirm(prior,choose(prior,1).reveal(PICK,1),PICK).shadowPosition()==1,
                "uma Luz nova não apaga Sombra anterior");
        var purchase=initial.change(CardAlbum.Action.BUY,PICK,10_000,initial.revision(),
                ArcanaRevealOutcomeTest::noRoll,3,6).album();
        check(ArcanaRevealOutcome.confirm(initial,purchase,PICK).placement()==Placement.COLLECTION
                        && purchase.pending().equals(OFFERS),"compra com escolha pendente não consome o pedestal");
        check(ArcanaRevealOutcome.confirm(initial,initial,PICK)==null,"snapshot repetido não confirma");
        check(ArcanaRevealOutcome.confirm(null,equip,PICK)==null,"sem estado inicial não inventa equipamento");
        check(ArcanaRevealOutcome.confirm(initial,equip,FluxCard.SPEED)==null,"não atribui cópia de outra carta");
        check(ArcanaRevealOutcome.confirm(initial,equip.clearDeck(equip.revision()),PICK)==null,
                "não usa snapshot de revisão posterior para inferir a aquisição anterior");
        check(initial.pending().equals(OFFERS)&&initial.owned(PICK)==1&&initial.equipped(PICK)==1,
                "classificação não muda coleção ou deck");
        System.out.println("Resultado dos Arcanos: "+checks+" verificações de confirmação, deck e fila da Sombra.");
    }
}
