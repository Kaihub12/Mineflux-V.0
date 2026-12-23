import br.com.mineflux.core.*;
import br.com.mineflux.core.ProgressionCatalog.Path;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import java.util.*;

public final class R1ProgressionReadoutTest {
    public static void main(String[] args){
        int checks=0;
        for(Synergy s:Synergy.values())for(int lvl:new int[]{1,9,14,22,35})for(boolean gear:new boolean[]{false,true})
        for(boolean card:new boolean[]{false,true})for(int n:new int[]{0,1,2,4,8}){
            Map<String,Integer> nodes=new HashMap<>();
            for(int i=0;i<n;i++)nodes.put(ProgressionCatalog.nodes(s.path).get(i).id(),1);
            var profile=new ProgressionData(lvl,0,0,nodes,Map.of());
            String equipped=gear?s.gearId:"";
            var loadout=gear?new GearLoadout(equipped,Map.of(equipped,1)):GearLoadout.EMPTY;
            var deck=card?List.of(s.card.id()):List.<String>of();
            var album=new CardAlbum(Map.of(s.card.id(),1),Map.of(),deck,3,1,0,List.of(),FluxBuilds.EMPTY);
            var shown=ProgressionReadout.requirements(s,profile,equipped,deck);
            boolean server=MiningAttributes.activeSynergy(profile,loadout,album)==s;
            if(server!=shown.enough(lvl)||gear!=shown.tool()||card!=shown.card())
                throw new AssertionError(s+" level="+lvl+" nodes="+n+" shown="+shown+" server="+server);
            checks++;
        }
        var area=ProgressionCatalog.nodes(Path.DESTRUCTION).getFirst();
        var chain=ProgressionCatalog.nodes(Path.DESTRUCTION).get(1);
        if(ProgressionReadout.powerTool(area)!=Gear.VOLCANIC||ProgressionReadout.powerTool(chain)!=Gear.ABYSSAL
            ||ProgressionReadout.powerLevel(chain)!=Math.max(chain.requiredLevel(),ProgressionCatalog.requiredLevelGear(Gear.ABYSSAL.id)))
            throw new AssertionError("owned talent's activation requirements differ from mining");
        System.out.println("R1 progression: "+checks+" checklist comparisons against actual server mechanics; learned/inactive gear and level checked");
    }
}
