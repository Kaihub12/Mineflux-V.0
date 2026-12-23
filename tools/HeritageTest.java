import br.com.mineflux.core.*;
import java.util.*;

/** O layout 39 só ocupa vazios, com suporte no mundo 38 e sem bloquear serviços. */
public class HeritageTest {
    record P(int x,int y,int z) {}
    public static void main(String[] args){
        Set<P> added=new HashSet<>(),support=new HashSet<>();
        NexusSnapshots.changes(38,sink->NexusSnapshots.baseline(39,sink),(x,y,z,old,next)->{
            if(!old.equals("minecraft:air")||next.equals(old))throw new AssertionError(old+" -> "+next);
            var p=new P(x,y,z);
            if(!added.add(p))throw new AssertionError(p);
            for(var a:NexusMaintenance.ANCHORS)
                if(x==a.x()&&z==a.z()&&Math.abs(y-a.y())<=1)throw new AssertionError(a);
        });
        if(added.size()!=350)throw new AssertionError(added.size());
        NexusSnapshots.baseline(38,(x,y,z,b)->{
            if(y>=64&&!b.equals("minecraft:air"))support.add(new P(x,y,z));
        });
        int n=added.size();
        while(!added.isEmpty()){
            int before=added.size();
            for(var p:new ArrayList<>(added))for(int s:new int[]{-1,1})
                if(support.contains(new P(p.x+s,p.y,p.z))||support.contains(new P(p.x,p.y+s,p.z))||support.contains(new P(p.x,p.y,p.z+s))){
                    support.add(p);added.remove(p);break;
                }
            if(before==added.size())throw new AssertionError("Sem apoio "+added);
        }
        System.out.println("Nexus 38 → 39: "+n+" adições conectadas, sem substituição ou remoção.");
    }
}
