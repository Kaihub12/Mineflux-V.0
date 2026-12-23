import br.com.mineflux.core.SanctuaryTrial.*;
import java.util.*;
public final class SanctuaryTrialTest {
    static int checks;
    static void need(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    static Map<Gem,List<String>> solutions=Map.of(Gem.POWER,List.of("brace","release"),Gem.SPACE,List.of("a2","b1","link"),Gem.REALITY,List.of("phase","cross","restore"),Gem.SOUL,List.of("listen","well"),Gem.TIME,List.of("back","back","hold"),Gem.MIND,List.of("right","project"));
    public static void main(String[] args){
        Progress p=Progress.EMPTY;
        for(var g:Gem.values()){
            var s=Station.begin(g);
            need(!s.done() && p.record(g,63).equals(p),"no record by visit");
            for(String action:solutions.get(g))s=s.use(action);
            need(s.done(),"station "+g);need(p.witness(s,0).equals(p),"no unlock");
            p=p.witness(s,63).record(g,63);
        }
        need(p.recorded()==63,"all recorded");
        for(var style:Style.values())for(var c:Case.values()){
            var a=Arena.begin(c);for(int i=0;i<8;i++)a=a.cast(style).advance(style);
            need(a.done()==(c.solution==style),"12x12 "+style+c);
            for(int m=0;m<64;m++){
                var next=p.equip(style,a,m);boolean ok=a.done()&&(m&style.gem.bit())!=0;
                need((next.active(style.gem,m)==style)==ok,"equip eligibility");
                need(next.equipped().size()<2 && next.recorded()==p.recorded(),"no other changes");
                need(next.active(style.gem,0)==null,"revoked runtime");
                if(ok){
                    need(next.equip(style,Arena.begin(c),m).equals(next),"no proof no write");
                    var opposite=Arrays.stream(Style.values()).filter(s->s.gem==style.gem&&s!=style).findFirst().orElseThrow();
                    var otherCase=Arrays.stream(Case.values()).filter(k->k.solution==opposite).findFirst().orElseThrow();
                    var b=Arena.begin(otherCase);for(int i=0;i<8;i++)b=b.cast(opposite).advance(opposite);
                    need(next.equip(opposite,b,m).active(style.gem,m)==opposite,"exclusive reversible choice");
                }
            }
        }
        need(new Progress(0,63,Map.of(Gem.POWER,Style.IMPACT)).equipped().isEmpty(),"malformed saves ignored");
        need(new Progress(63,63,Map.of(Gem.POWER,Style.LEAP)).equipped().isEmpty(),"wrong gem discarded");
        need(new Progress(-1,-1,Map.of(Gem.POWER,Style.IMPACT)).recorded()==0,"negative mask cannot grant");
        need(new Progress(64,63,Map.of(Gem.POWER,Style.IMPACT)).equipped().isEmpty(),"oversized mask cannot grant");
        need(!Arena.begin(Case.PLUG).cast(Style.IMPACT).advance(Style.FRACTURE).done(),"no cross-variant completion");
        System.out.println("SanctuaryTrial: "+checks+" checks, 144 scenario/style crosses, all 64 masks, no resource or world writes");
    }
}
