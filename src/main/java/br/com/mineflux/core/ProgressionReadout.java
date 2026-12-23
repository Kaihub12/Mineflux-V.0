package br.com.mineflux.core;

import java.util.List;
import br.com.mineflux.core.ProgressionCatalog.Effect;
import br.com.mineflux.core.ProgressionCatalog.Node;
import br.com.mineflux.core.ProgressionCatalog.Path;
import br.com.mineflux.core.ProgressionCatalog.Synergy;

/** Describes the server's existing requirements. Never activates a bonus or writes a profile. */
public final class ProgressionReadout {
    public static Gear powerTool(Node node){
        return node.path()!=Path.DESTRUCTION?null:node.effect()==Effect.AREA?Gear.VOLCANIC:Gear.ABYSSAL;
    }
    public static int powerLevel(Node node){
        Gear needed=powerTool(node);
        return needed==null?node.requiredLevel():Math.max(node.requiredLevel(),ProgressionCatalog.requiredLevelGear(needed.id));
    }
    public record Checklist(boolean tool,boolean card,int learned,int needed,int levelGate){
        public boolean enough(int level){return tool&&card&&learned>=needed&&level>=levelGate;}
    }
    public static Checklist requirements(Synergy synergy,ProgressionData profile,String gear,List<String> deck){
        boolean power=synergy.path==Path.DESTRUCTION;
        int count=power?(int)ProgressionCatalog.nodes(synergy.path).stream()
                .filter(n->profile.skillRank(n.id())>0&&profile.level()>=n.requiredLevel()).count():profile.nodesIn(synergy.path);
        return new Checklist(synergy.gearId.equals(gear),deck.contains(synergy.card.id()),count,synergy.requiredNodes,
                power?ProgressionCatalog.requiredLevelGear(synergy.gearId):0);
    }
    private ProgressionReadout(){}
}
