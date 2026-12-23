import br.com.mineflux.core.*;
import br.com.mineflux.core.SynergyEncounter.*;
import static br.com.mineflux.core.Infinity.*;
import java.util.*;
import java.util.function.Predicate;

public final class SynergyEncounterTest {
    static int checks;
    static final int[] ranks={120,120,120,120,120,120};
    static final P HOME=new P(1050,64,2),FAR=HOME.at(5,0,0);
    static final Owner A=new Owner(new UUID(1,1),"one",1048,3),B=new Owner(new UUID(1,2),"two",1048,3);
    static final Owner FOREIGN=new Owner(new UUID(1,3),"different",1304,3);
    static final String COAL="minecraft:coal_ore",IRON="minecraft:iron_ore";
    static class W implements World{
        final Map<Owner,P> positions=new HashMap<>(Map.of(A,HOME,B,HOME.at(1,0,0),FOREIGN,FAR));
        final Set<P> floors=new HashSet<>(Set.of(HOME,FAR)),stone=new HashSet<>();
        final Map<P,String> veins=new HashMap<>();
        final Map<Owner,Integer> charge=new HashMap<>();final List<P> broken=new ArrayList<>();
        int relocations=0;boolean bag=true;
        public boolean live(Owner o){return positions.containsKey(o);}
        public boolean duo(Owner a,Owner b){return Set.of(a,b).equals(Set.of(A,B));}
        public P feet(Owner o){return positions.get(o);}
        public boolean landing(Owner o,P pos){return floors.contains(pos);}
        public String exposedOre(Owner o,P p){return veins.get(p);}
        public boolean ordinary(Owner o,P p){return stone.contains(p);}
        public boolean fracture(Owner o,P p){if(!bag||!stone.remove(p))return false;broken.add(p);return true;}
        public boolean energy(Owner o){int v=charge.getOrDefault(o,0);if(v>=100)return false;charge.put(o,Math.min(100,v+10));return true;}
        public boolean travel(Owner o,P p){if(!floors.contains(p))return false;positions.put(o,p);relocations++;return true;}
        public void signal(Owner o,P p,Mark mark){}
    }
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);checks++;}
    static Optional<SynergyEncounter> open(W w,Art a,P target,Owner partner){
        return SynergyEncounter.open(w,A,partner,a.mask,0,ranks,100,target,true);
    }
    static void catalog(){
        int doubles=0,triples=0,named=0;
        for(int m=1;m<=63;m++){
            if(Integer.bitCount(m)==2)doubles++;
            if(Integer.bitCount(m)==3)triples++;
            var maybe=Art.from(m);
            if(maybe.isEmpty())continue;named++;
            Art a=maybe.get();
            check(SynergyEncounter.prepared(a,m,0,ranks),"mastered selection");
            if(a.once()!=0)check(!SynergyEncounter.prepared(a,m,a.once(),ranks),"shared use");
            for(int i=0;i<6;i++)if((m&(1<<i))!=0){
                var poor=ranks.clone();poor[i]=119;
                check(!SynergyEncounter.prepared(a,m,0,poor),"specific mastery required");
            }
            check(!SynergyEncounter.prepared(a,m|ALL,0,ranks),"Estalo distinct");
            check(a.cooldown()==(Integer.bitCount(m)==2?24:30),"shared cooldown");
        }
        check(doubles==15 && triples==20 && named==4,"coverage");
        var w=new W();w.veins.put(HOME,IRON);
        check(SynergyEncounter.open(w,A,null,Art.COLLAPSE.mask,0,ranks,100,HOME,false).isEmpty(),"wait for CD");
        check(open(w,Art.LEGION,HOME,FOREIGN).isEmpty(),"nonpair not allowed");
    }
    static void collapse(){
        var w=new W();P ore=HOME.at(-1,-1,0),other=ore.at(5,0,0);
        w.veins.put(ore,IRON);
        for(int i=1;i<5;i++)w.stone.add(ore.at(i,0,0));
        var s=open(w,Art.COLLAPSE,ore,null).orElseThrow();
        s.accepted(w,101,B,1,other,IRON,1);s.tick(w,101);
        check(w.broken.isEmpty(),"wrong actor does not start");
        s.accepted(w,101,A,1,other.at(0,0,1),IRON,1);s.tick(w,101);
        check(w.broken.isEmpty(),"no diagonal tunneling");
        s.accepted(w,102,A,2,other,IRON,1);s.tick(w,102);s.tick(w,102);
        check(w.broken.equals(List.of(other.at(-1,0,0))),"one real cell per 2 ticks");
        w.stone.remove(other.at(-2,0,0));s.tick(w,104);s.tick(w,106);
        check(w.broken.size()==1&&s.ended()&&w.veins.get(ore).equals(IRON),"changed support stops seam, reserves ore");
        var t=open(w,Art.COLLAPSE,ore,null).orElseThrow();w.positions.remove(A);check(!t.openAt(w,103),"removed round cancels");
    }
    static boolean refine(SynergyEncounter s,W w,int now,long seq,P pos,String ore,Predicate<Map<String,Integer>> write){
        return s.refine(w,now,A,seq,pos,ore,Map.of("minecraft:coal",3),1,0,Economy.PRICES,write);
    }
    static void paradox(){
        var w=new W();var s=open(w,Art.PARADOX,null,null).orElseThrow();
        check(!s.choose(w,101,A,null),"no blind recall");
        w.positions.put(A,FAR);
        s.accepted(w,102,A,1,FAR,COAL,1);w.floors.remove(HOME);
        check(!s.choose(w,103,A,null),"blocked anchor refuses");
        w.floors.add(HOME);check(s.choose(w,104,A,null)&&w.feet(A).equals(HOME),"return on choice");
        check(!s.choose(w,105,A,null)&&w.relocations==1,"no second return");
        check(!refine(s,w,106,1,HOME,IRON,v->true),"old received cargo cannot be refined");
        check(!refine(s,w,106,2,HOME,IRON,v->false),"refused transaction does not grant a reward");
        check(refine(s,w,106,2,HOME,IRON,v->v.equals(Map.of("minecraft:raw_gold",1))),"exactly one final unit");
        check(s.ended()&&!refine(s,w,107,3,HOME,IRON,v->true),"no extra grant");
        var t=open(w,Art.PARADOX,null,null).orElseThrow();w.positions.put(A,FAR);t.accepted(w,103,A,1,FAR,COAL,1);
        t.choose(w,104,A,null);check(!refine(t,w,165,2,HOME,IRON,v->true),"residual bonus expires");
    }
    static void legion(){
        var w=new W();var v1=HOME.at(1,-1,0);var v2=HOME.at(2,-1,0);
        var v3=HOME.at(3,-1,0);w.veins.put(v1,COAL);w.veins.put(v2,IRON);w.veins.put(v3,COAL);
        var s=open(w,Art.LEGION,v1,B).orElseThrow();
        s.accepted(w,101,A,1,v1,COAL,1);check(w.charge.isEmpty(),"not the marked miner");
        s.accepted(w,102,B,1,v1,IRON,1);check(w.charge.isEmpty(),"wrong mineral does not trigger");
        s.accepted(w,103,B,2,v1,COAL,1);check(w.charge.equals(Map.of(A,10)),"first passes energy to other");
        check(!s.choose(w,104,A,v1)&&!s.choose(w,104,A,v3),"new position and different mineral required");
        check(s.choose(w,104,A,v2),"hand over");
        s.accepted(w,105,A,2,v2,IRON,1);check(w.charge.equals(Map.of(A,10,B,10)),"second returns energy");
        s.accepted(w,105,A,2,v2,IRON,1);check(w.charge.get(B)==10,"receipt cannot repeat");
        check(s.choose(w,106,B,v3),"last echo");s.accepted(w,107,B,3,v3,COAL,1);
        check(s.ended()&&w.charge.get(A)==20,"capped three pulses");
        var solo=open(w,Art.LEGION,v1,null).orElseThrow();solo.accepted(w,108,A,1,v1,COAL,1);
        check(solo.choose(w,109,A,v2),"solo works with same alternation rule");
        var lost=open(w,Art.LEGION,v1,B).orElseThrow();w.positions.remove(B);check(!lost.openAt(w,105),"disconnected peer unbinds");
    }
    static void rupture(){
        var w=new W();
        var noCommit=open(w,Art.RUPTURE,FAR,null).orElseThrow();
        check(noCommit.choose(w,101,A,null)&&w.feet(A).equals(FAR),"first crossing");
        check(noCommit.choose(w,103,A,null)&&noCommit.ended()&&w.feet(A).equals(HOME)&&w.broken.isEmpty(),"can leave without mining");
        var s=open(w,Art.RUPTURE,FAR,null).orElseThrow();
        w.floors.remove(FAR);check(!s.choose(w,102,A,null),"arrival obstruction revalidated");w.floors.add(FAR);
        check(s.choose(w,103,A,null),"arrival cleared");
        var v=FAR.at(-1,-1,0);
        w.stone.add(v.at(-1,0,0));w.stone.add(v.at(-2,0,0));
        check(refine(s,w,104,1,v,IRON,m->m.equals(Map.of("minecraft:raw_gold",1))),"first ore commits");
        check(!s.choose(w,105,A,null),"harvesting seals the return");
        s.tick(w,105);s.tick(w,106);s.tick(w,107);
        check(w.broken.equals(List.of(v.at(-1,0,0),v.at(-2,0,0))),"two confirmed gangue fracture cells");
        check(!refine(s,w,108,2,v,COAL,m->true)&&!refine(s,w,108,2,v.at(0,0,1),IRON,m->true),"same cell or same ore rejected");
        check(refine(s,w,109,3,v.at(0,0,1),COAL,m->true)&&s.ended(),"second distinct cell finishes");
        w.positions.put(A,HOME);var expiry=open(w,Art.RUPTURE,FAR,null).orElseThrow();
        check(!expiry.choose(w,221,A,null)&&expiry.ended(),"spent rift never reactivates");
    }
    public static void main(String[] args){
        catalog();collapse();paradox();legion();rupture();
        System.out.println("0.50: "+checks+" contract checks; 15 pairs + 20 triples, four distinct working sessions (domain prototype).");
    }
}
