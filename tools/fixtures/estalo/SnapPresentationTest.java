import br.com.mineflux.core.*;
import java.util.*;
import static br.com.mineflux.core.Infinity.*;

/** Pure baseline + preflight fixture, no actual NeoForge, game mode, saves, FPS or network I/O. */
public final class SnapPresentationTest {
    long checks;
    void need(boolean value,String assertion){if(!value)throw new AssertionError(assertion);checks++;}
    void bounded(float v){need(Float.isFinite(v)&&v>=0&&v<=1,"channel");}
    record Sprite(double x,double y,double z,double rad,int rgb,double alpha,int kind,double ang){}
    List<Sprite> draw(int bx,int by,int bz,double age,int quota,boolean confirmed,boolean reduced){
        List<Sprite> list=new ArrayList<>();
        int n=SnapMotion.acceptedAsh(bx,by,bz,age,quota,confirmed,reduced,(x,y,z,r,c,a,k,t)->list.add(new Sprite(x,y,z,r,c,a,k,t)));
        need(n==list.size()&&n>=0&&n<=Math.min(SnapMotion.MAX_PER_BLOCK,Math.max(0,quota)),"geometry budget");
        for(var s:list){
            need(Math.abs(s.x)<=.90&&Math.abs(s.y)<=.90&&Math.abs(s.z)<=.90,"ash cell-relative bound");
            need(s.rad>0&&s.rad<=.30&&Double.isFinite(s.ang)&&s.alpha>0&&s.alpha<=1,"ash finite");
            need(s.kind==PowerField.SHARD||s.kind==PowerField.ASH,"only ash/fragment; no phantom blocks");
        }
        return list;
    }
    void motions(){
        int[] bits={POWER,SPACE,REALITY,SOUL,TIME,MIND};
        need(SnapMotion.CONTACT==Infinity.travelTicks(ALL)&&SnapMotion.CONTACT==18,"impact sync with actual source");
        for(int spent:new int[]{0,SPACE,TIME,SPACE|TIME}){
            var cast=new GauntletCast(ALL,spent);
            need(cast.impactTicks()==SnapMotion.CONTACT&&cast.gesture()==ALL,"no change in actual cast delay or gesture");
            need(Infinity.cooldown(ALL)==180,"base cooldown unchanged");
            var red=SnapMotion.sample(2,cast.effects(),true,true);
            for(int i=0;i<3200;i++){
                var f=SnapMotion.sample(i*.01,cast.effects(),false,true);
                need(f.beat()!=SnapMotion.Beat.IDLE&&f.effects()==(ALL&~spent),"validated effective mask retained");
                bounded(f.gather());bounded(f.pinch());bounded(f.crest());
                need(red.equals(SnapMotion.sample(i*.01,cast.effects(),true,true)),"reduced static pose all frames");
                for(int b:bits){
                    bounded(f.appliedLight(b));bounded(f.idleLight(b));bounded(f.channel(b));
                    need(f.idleLight(b)>.0,"all six seated stones visible");
                    need((spent&b)==0 || (f.appliedLight(b)==0 && f.channel(b)==0),"spent not silently reapplied");
                    need(red.channel(b)==0&&red.crest()==0,"reduced no energy motion");
                }
            }
            need(SnapMotion.sample(17.99,cast.effects(),false,true).beat()==SnapMotion.Beat.BRACE,"brace immediately before impact");
            need(SnapMotion.sample(18,cast.effects(),false,true).beat()==SnapMotion.Beat.RELEASE,"release exactly 18");
            need(SnapMotion.sample(32,cast.effects(),false,true).beat()==SnapMotion.Beat.IDLE,"pose recovery 32");
        }
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-1,32,200}) need(SnapMotion.sample(invalid,ALL,false,true).beat()==SnapMotion.Beat.IDLE,"malformed age inert");
        for(int invalid:new int[]{-1,0,SPACE,64,127})need(SnapMotion.sample(18,invalid,false,true).beat()==SnapMotion.Beat.IDLE,"malformed mask inert");
        need(SnapMotion.sample(18,ALL,false,false).beat()==SnapMotion.Beat.IDLE,"local key press alone inert");
    }
    void batches(){
        var world=new Object();
        var actor=UUID.randomUUID();
        String round="01234567-0000-0000-0000-012345678901";
        var scope=new SnapAcceptedBatch.Scope(actor,round,world,17);
        var other=new SnapAcceptedBatch.Scope(UUID.randomUUID(),round,world,17);
        var previous=new SnapAcceptedBatch.Scope(actor,round,world,16);
        var otherWorld=new SnapAcceptedBatch.Scope(actor,round,new Object(),17);
        var otherRound=new SnapAcceptedBatch.Scope(actor,"other",world,17);
        var b=new SnapAcceptedBatch(scope,List.of(1L,2L,3L,4L,5L,6L));
        for(var s:List.of(other,previous,otherWorld,otherRound)){b.collection(s,1,true,8);b.removal(s,2);}
        b.removal(scope,1);
        b.collection(scope,2,true,8);
        b.collection(scope,3,false,8);b.removal(scope,3);
        b.collection(scope,4,true,0);b.removal(scope,4);
        b.collection(scope,5,true,8);b.collection(scope,5,true,8);b.removal(scope,5);b.removal(scope,5);
        b.removal(scope,6);b.collection(scope,6,true,1);
        b.collection(scope,700,true,10);b.removal(scope,700);
        need(b.seal(scope).equals(List.of(5L,6L)),"intersection only; cross-world owner round cast and positions ignored, deduped");
        b.collection(scope,1,true,100);b.removal(scope,1);
        need(b.seal(scope).isEmpty(),"closed/late callback does not replay");
        b=new SnapAcceptedBatch(scope,List.of(1L));b.collection(scope,1,true,4);b.removal(scope,1);b.abort();
        need(b.seal(scope).isEmpty(),"abort no visual");
        b=new SnapAcceptedBatch(scope,List.of(1L));b.collection(scope,1,true,4);b.removal(scope,1);
        need(b.seal(other).isEmpty()&&b.seal(scope).isEmpty(),"sealed by invalid scope fails closed");
        for(var invalid:List.of(List.of(1L,1L),List.of(1L,2L,3L,4L,5L,6L,7L))){
            try{new SnapAcceptedBatch(scope,invalid);throw new AssertionError("malformed batch accepted");}catch(IllegalArgumentException ok){checks++;}
        }
        // Exact budget envelope as actual source: due after18, 0..172 planned, max6 candidates per tick.
        // Eligibility/removal and collection are externally supplied booleans. No claim about actual MineManager.
        var rng=new Random(1054);
        for(int trial=0;trial<1000;trial++){
            int planned=rng.nextInt(173), maxValid=rng.nextInt(planned+1);
            Set<Long> valid=new HashSet<>(), emitted=new HashSet<>();
            int attempts=0;
            for(int index=0;index<planned && index<maxValid;index+=6){
                int count=Math.min(6,Math.min(planned,maxValid)-index);
                var points=new ArrayList<Long>();for(int j=0;j<count;j++)points.add((long)(index+j));
                b=new SnapAcceptedBatch(scope,points);
                for(long pos:points){
                    attempts++;
                    boolean collected=rng.nextBoolean(), removed=rng.nextBoolean();
                    if(collected)b.collection(scope,pos,true,1+rng.nextInt(64));
                    if(removed)b.removal(scope,pos);
                    if(collected&&removed)valid.add(pos);
                }
                var got=b.seal(scope);
                need(got.size()<=6,"batch result capacity");
                for(long p:got)need(emitted.add(p),"no replicated receipt");
            }
            need(attempts<=planned&&planned<=172&&emitted.equals(valid),"randomised source-conditioned proof");
        }
    }
    void ashBudget(){
        // Multiple simultaneous eligible cosmetics must share baseline GemTraceBudget. This fixture
        // does not alter the production budget allocator. Integration must use a single allocator.
        var budget=new GemTraceBudget();
        int[] need=new int[80], allocated=new int[80];
        Arrays.fill(need,4);
        for(int t=0;t<45;t++){
            int cap=GemTraceBudget.limit(3,true,false,t%2==0);
            int limit=budget.distribute(need,allocated,54,cap);
            int cost=0;
            for(int i=0;i<54;i++)cost+=draw(i,64,-2,1.24,allocated[i],true,false).size();
            need(cost<=limit&&limit<=cap&&cap<=24,"shared pool for simultaneous accepted cells");
        }
        for(int detail:new int[]{0,1,2,4,24,96,100000})
            for(int i=0;i<900;i++){
                var a=draw(-12345,10,991,i*.01,detail,true,false);
                var b=draw(-12345,10,991,i*.01,detail,true,false);
                need(a.equals(b),"same receipt deterministic");
                need(draw(-12345,10,991,i*.01,detail,true,true).isEmpty(),"reduced no world effect");
                need(draw(-12345,10,991,i*.01,detail,false,false).isEmpty(),"planned/denied candidate has no ash");
            }
        for(double invalid:new double[]{Double.NaN,-1,9,32,Double.POSITIVE_INFINITY})need(draw(1,1,1,invalid,24,true,false).isEmpty(),"late/invalid TTL inert");
    }
    public static void main(String[] args){var t=new SnapPresentationTest();t.motions();t.batches();t.ashBudget();
        System.out.println("SnapPresentationTest passed: "+t.checks+" assertions (pure Java 21); no runtime or actual saves");}
}
