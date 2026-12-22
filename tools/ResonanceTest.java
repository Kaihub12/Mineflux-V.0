import br.com.mineflux.core.*;
import static br.com.mineflux.core.Resonance.*;
import static br.com.mineflux.core.Gear.*;
import java.util.*;
public class ResonanceTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        var all=GearLoadout.EMPTY;
        for(var g:Gear.values()){
            check(choose(g,GearLoadout.EMPTY,false)==PULSE);
            all=all.withLevel(g,1);
        }
        check(choose(null,all,true)==PULSE);
        check(choose(VOLCANIC,all,true)==PRESSURE && choose(VOLCANIC,all,false)==THERMAL);
        check(choose(CRYSTAL,all,true)==PRISM && choose(CRYSTAL,all,false)==THERMAL);
        check(choose(PLASMA,all,false)==GRAVITY && choose(ABYSSAL,all,true)==GRAVITY);
        check(choose(INDUSTRIAL,all,true)==PRESSURE && choose(QUANTUM,all,false)==PRISM);
        for(int mask=0;mask<64;mask++){
            var owned=GearLoadout.EMPTY;
            for(var g:Gear.values())if((mask&(1<<g.ordinal()))!=0)owned=owned.withLevel(g,1);
            for(var g:Gear.values())if(owned.level(g)>0)for(boolean ore:new boolean[]{false,true}){
                var reaction=choose(g,owned,ore);
                var partner=reaction.partner(g);
                if(reaction==PULSE)check(partner==null);
                else check(partner!=null && partner!=g && owned.level(partner)>0 && reaction.partner(partner)==g);
            }
        }
        for(var r:Resonance.values()){
            var pattern=r.pattern();
            check(pattern.size()>=4 && pattern.size()<=24 && new HashSet<>(pattern).size()==pattern.size());
            check(pattern.equals(r.pattern()));
            for(var p:pattern)check(Math.abs(p.x())+Math.abs(p.y())+p.z()>0
                    && Math.abs(p.x())<=3 && Math.abs(p.y())<=3 && p.z()>=0 && p.z()<=3);
            if(args.length>0)for(var p:pattern)System.out.println(r+" "+p.x()+" "+p.y()+" "+p.z());
            else System.out.println(r+" / "+pattern.size()+" alvos");
        }
    }
}
