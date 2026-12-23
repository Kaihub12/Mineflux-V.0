import br.com.mineflux.core.SanctuaryTrial;
import br.com.mineflux.core.SanctuaryTrial.*;
import java.util.*;
/** Independent regression from 0.51 design contract. Tests real Java core, not UI or server permission checks. */
public final class SanctuaryCrossQA {
    static int count;
    static void check(boolean ok,String label){count++;if(!ok)throw new AssertionError(label);}
    static final Map<Gem,List<String>> STEPS=Map.of(
        Gem.POWER,List.of("brace","release"), Gem.SPACE,List.of("a2","b1","link"),
        Gem.REALITY,List.of("phase","cross","restore"), Gem.SOUL,List.of("listen","well"),
        Gem.TIME,List.of("back","back","hold"),Gem.MIND,List.of("right","project"));
    static final Map<Case,Style> WINNER=Map.ofEntries(
        Map.entry(Case.PLUG,Style.IMPACT),Map.entry(Case.SEAM,Style.FRACTURE),
        Map.entry(Case.SPAN,Style.LEAP),Map.entry(Case.RELAY,Style.ROUTE),
        Map.entry(Case.BARRIER,Style.VEIL),Map.entry(Case.FLOOR,Style.STRUCTURE),
        Map.entry(Case.LOST,Style.RESCUE),Map.entry(Case.CHOIR,Style.CHOIR),
        Map.entry(Case.STRAIN,Style.SUSTAIN),Map.entry(Case.RUIN,Style.REWIND),
        Map.entry(Case.APERTURE,Style.FOCUS),Map.entry(Case.DARK,Style.SENSE));
    static Station solved(Gem g){var s=Station.begin(g);for(var a:STEPS.get(g))s=s.use(a);return s;}
    static Arena solve(Case c,Style style){var a=Arena.begin(c);for(int i=0;i<8;i++)a=a.cast(style).advance(style);return a;}
    static void checkMalformed(){
        for(int bad:new int[]{-1,Integer.MIN_VALUE,Integer.MAX_VALUE}){
            var a=new Progress(bad,bad,Map.of(Gem.POWER,Style.IMPACT));
            check(a.active(Gem.POWER,63)==null,"invalid persisted mask must never auto-equip "+bad);
            check(!a.eligible(Style.IMPACT,63),"invalid persisted mask must never auto-record "+bad);
            var b=new Progress(1,bad,Map.of(Gem.POWER,Style.IMPACT));
            check(b.active(Gem.POWER,63)==null,"invalid recorded mask must not grant an equipped branch "+bad);
        }
    }
    public static void main(String[] args){
        for(var c:Case.values())for(var s:Style.values()){
            var trial=solve(c,s);
            check(trial.done()==(WINNER.get(c)==s),"wrong/foreign style can complete "+c+"/"+s);
            if(trial.done())check(trial.advance(s)==trial&&trial.cast(s)==trial,"complete replay changed state");
        }
        for(int unlocked=0;unlocked<64;unlocked++)for(var g:Gem.values()){
            var zero=Progress.EMPTY;var ceremony=solved(g);
            var observed=zero.witness(ceremony,unlocked);
            check(observed.recorded()==0,"witness auto-recorded");
            boolean ok=(unlocked&g.bit())!=0;
            check(observed.witnessed()==(ok?g.bit():0),"station granted without gem");
            check(zero.record(g,unlocked).equals(zero),"visit permitted recording");
            var recorded=observed.record(g,unlocked);
            check(recorded.recorded()==(ok?g.bit():0),"altar effective without authorization");
            check(observed.record(g,unlocked&~g.bit()).recorded()==0,"revoked altar preview");
            for(var mode:Style.values())if(mode.gem==g){
                Case c=WINNER.entrySet().stream().filter(e->e.getValue()==mode).findFirst().orElseThrow().getKey();
                Arena proof=solve(c,mode);
                check(recorded.equip(mode,Arena.begin(c),63).equals(recorded),"equipped through no proof");
                check(recorded.equip(mode,proof,unlocked&~g.bit()).equals(recorded),"equipped after revocation");
                for(var other:Style.values())if(other.gem==g&&other!=mode){
                    check(recorded.equip(other,proof,63).equals(recorded),"different case proof activated alternate style");
                }
                var equipped=recorded.equip(mode,proof,unlocked);
                check((equipped.active(g,unlocked)==mode)==ok,"legitimate equip mismatch");
                check(equipped.active(g,unlocked&~g.bit())==null,"revocation did not disable style");
                check(equipped.recorded()==recorded.recorded(),"equipping changed witness/record");
                if(ok){
                    var other=Arrays.stream(Style.values()).filter(s->s.gem==g&&s!=mode).findFirst().orElseThrow();
                    var otherCase=WINNER.entrySet().stream().filter(e->e.getValue()==other).findFirst().orElseThrow().getKey();
                    var switched=equipped.equip(other,solve(otherCase,other),unlocked);
                    check(switched.active(g,unlocked)==other && switched.equipped().size()==1,"equipped both exclusive modes");
                    check(equipped.active(g,unlocked)==mode,"mutation changed existing instance");
                }
            }
        }
        System.out.println("SANCTUARY_CROSS_CORE valid checks "+count);
        checkMalformed();
        System.out.println("SANCTUARY_CROSS_CORE total "+count+" including malformed persisted states; no server or save");
    }
}

