import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ArcanaDeckPreviewTest {
    private static int assertions;

    public static void main(String[] args) {
        var album=new CardAlbum(Map.of("speed",2,"expansion",4,"overload",1),Map.of("expansion",4),
                List.of("speed","expansion","expansion"),4,1,16,List.of("overload","time","echo"));
        var p=ArcanaDeckPreview.placement(album,FluxCard.OVERLOAD,3,4,true);
        check(p.operation()==ArcanaDeckPreview.Operation.EQUIP&&p.target()==3&&p.limit()==4,"append free fourth slot");
        check(p.after().equals(album.moveToDeck("overload",3,4,16)), "exact Curator placement");
        check(p.before()==album&&album.revision()==16&&album.deck().size()==3&&album.pending().size()==3,"no lasting mutation");
        var full=ArcanaDeckPreview.placement(album,FluxCard.OVERLOAD,1,3,true);
        check(full.operation()==ArcanaDeckPreview.Operation.REPLACE&&full.replaced()==FluxCard.EXPANSION,"replacement at full effective limit");
        check(full.before().deck().size()==full.after().deck().size()&&full.after().owned(FluxCard.EXPANSION)==4,
                "replacement doesn't consume outgoing card");
        eq(full.after().sale(),4,"net deck sale uses album method");
        var capacity=ArcanaDeckPreview.compare(full).stream().filter(d->d.metric()==ArcanaDeckPreview.Metric.CAPACITY).findFirst().orElseThrow();
        eq(capacity.before(),album.capacityFactor(),"old capped passives");
        eq(capacity.after(),full.after().capacityFactor(),"new capped passives");

        var capped=new CardAlbum(Map.of("expansion",5,"overload",1),Map.of("expansion",5),
                List.of("expansion","expansion","expansion"),4,0,1,List.of());
        var cappedAfter=ArcanaDeckPreview.placement(capped,FluxCard.OVERLOAD,3,4,true);
        var sameCap=ArcanaDeckPreview.compare(cappedAfter).stream().filter(d->d.metric()==ArcanaDeckPreview.Metric.CAPACITY).findFirst().orElseThrow();
        eq(sameCap.before(),3,"cap already reached with duplicates");
        eq(sameCap.after(),3,"appending another bag effect respects cap");
        check(!sameCap.changes(),"no fictional gain beyond cap");

        check(ArcanaDeckPreview.placement(album,FluxCard.TIME,0,4,true).operation()==ArcanaDeckPreview.Operation.NO_SPARE,
                "unowned can't be equipped");
        check(ArcanaDeckPreview.placement(album,FluxCard.OVERLOAD,0,4,false).operation()==ArcanaDeckPreview.Operation.LOCKED,
                "active round locks preview of actual apply");
        check(ArcanaDeckPreview.placement(album,FluxCard.OVERLOAD,3,3,true).operation()==ArcanaDeckPreview.Operation.INVALID,
                "purchased slot can still be locked by effective cap");
        var compact=ArcanaDeckPreview.placement(new CardAlbum(Map.of("speed",1),Map.of(),List.of(),12,0,1),
                FluxCard.SPEED,6,12,true);
        check(compact.target()==0&&compact.after().deck().equals(List.of("speed")),"click on later empty slot appends in first empty slot");

        var redeem=ArcanaDeckPreview.redeem(album,FluxCard.TIME,4);
        check(redeem.operation()==ArcanaDeckPreview.Operation.REDEEM_EQUIP&&redeem.target()==3,"redemption auto-equips only with space");
        check(redeem.after().copies().get("time")==1&&redeem.after().equipped(FluxCard.TIME)==1,"known redemption adds one copy");
        check(redeem.before().shadows().equals(redeem.after().shadows()),"preview doesn't roll shadow");
        eq(ArcanaDeckPreview.Metric.COSMIC_YIELD.value(redeem.after()),25,"conditional yield");
        var store=ArcanaDeckPreview.redeem(album,FluxCard.TIME,3);
        check(store.operation()==ArcanaDeckPreview.Operation.REDEEM_STORE&&!store.changesDeck()&&store.target()==-1,"full redemption only stores");
        check(store.after().copies().get("time")==1&&store.after().pending().isEmpty()&&ArcanaDeckPreview.compare(store).isEmpty(),
                "owned copy does not imply installed effect");
        check(ArcanaDeckPreview.redeem(album,FluxCard.HERMIT,4).operation()==ArcanaDeckPreview.Operation.INVALID,"only current offers");
        check(ArcanaDeckPreview.redeem(new CardAlbum(Map.of("time",100000),Map.of(),List.of(),4,0,1,List.of("time")),
                FluxCard.TIME,4).operation()==ArcanaDeckPreview.Operation.UNCHANGED,"upper inventory bound");
        check(ArcanaDeckPreview.redeem(new CardAlbum(Map.of(),Map.of(),List.of(),4,0,Long.MAX_VALUE,List.of("time")),
                FluxCard.TIME,4).operation()==ArcanaDeckPreview.Operation.UNCHANGED,"honors revision ceiling");

        var cast=new CardAlbum(Map.of("star",1,"death",1),Map.of(),List.of("star","death"),3,0,1);
        var swap=ArcanaDeckPreview.move(cast,0,1,3,true);
        check(swap.operation()==ArcanaDeckPreview.Operation.REORDER&&!swap.before().deck().equals(swap.after().deck()),"drag reorders");
        check(ActivePower.fromDeck(cast)==ActivePower.GUIDING_STAR&&ActivePower.fromDeck(swap.after())==ActivePower.REBIRTH,
                "order can change initial power without affecting passives");
        check(ArcanaDeckPreview.compare(swap).isEmpty(),"reorder adds no passive changes");
        var remove=ArcanaDeckPreview.move(cast,0,2,3,true);
        check(remove.operation()==ArcanaDeckPreview.Operation.REMOVE&&remove.after().deck().equals(List.of("death"))
                &&ArcanaDeckPreview.compare(remove).getFirst().metric()==ArcanaDeckPreview.Metric.COMBO,"empty destination removes like actual Curator");
        check(ArcanaDeckPreview.move(cast,0,0,3,true).operation()==ArcanaDeckPreview.Operation.UNCHANGED,"drag to self does nothing");
        check(ArcanaDeckPreview.move(cast,0,3,3,true).operation()==ArcanaDeckPreview.Operation.INVALID,"locked target rejected");

        for(FluxCard card:FluxCard.values()){
            var base=new CardAlbum(Map.of(card.id(),3),Map.of(card.id(),3),List.of(card.id(),card.id()),3,1,0);
            var preview=ArcanaDeckPreview.placement(base,card,2,3,true);
            var deltas=ArcanaDeckPreview.compare(preview);
            check(!deltas.isEmpty()&&deltas.stream().allMatch(d->Double.isFinite(d.before())&&Double.isFinite(d.after())),
                    "valid metrics for "+card);
            for(var delta:deltas)check(delta.before()<=delta.after()+1e-9,"additional copy doesn't reduce "+delta.metric());
        }
        for(FluxCard card:List.of(FluxCard.ECHO,FluxCard.ALCHEMY,FluxCard.UNSTABLE)){
            var copies=new ArrayList<String>();
            for(int i=0;i<12;i++)copies.add(card.id());
            var heavy=new CardAlbum(Map.of(card.id(),12),Map.of(card.id(),5),copies,12,0,0);
            eq(heavy.procChance(card),card==FluxCard.ECHO?.5:card==FluxCard.ALCHEMY?.25:.35,"exact proc cap for "+card);
            check(!heavy.proc(card,heavy.procChance(card)),"proc threshold remains exclusive");
            check(heavy.proc(card,Math.nextDown(heavy.procChance(card))),"proc succeeds just below threshold");
        }
        System.out.println("ArcanaDeckPreviewTest: "+assertions+" verificações");
    }

    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
        assertions++;
    }

    private static void eq(double value,double expected,String message){check(Math.abs(value-expected)<1e-9,message);}
}
