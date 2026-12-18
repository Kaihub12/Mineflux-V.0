package br.com.mineflux.core;

import java.util.*;
import java.nio.charset.StandardCharsets;

/** Identidade estável dos serviços e plano de migração, independente do Minecraft. */
public final class NexusMaintenance {
    public enum Kind { NPC, GEAR, PORTAL, ARCANA, SIGN }
    public record Anchor(Kind kind,int index,int x,int y,int z) {
        public String tag(){return "mineflux_anchor_"+kind.name().toLowerCase(Locale.ROOT)+"_"+index;}
        public UUID uuid(int generation){return UUID.nameUUIDFromBytes(("mineflux:hub:"+generation+":"+tag()).getBytes(StandardCharsets.UTF_8));}
    }
    public static final List<Anchor> ANCHORS=anchors();
    private static List<Anchor> anchors(){
        var out=new ArrayList<Anchor>();
        for(var role:HubLayout.Role.values()){var p=role.pos;out.add(new Anchor(Kind.NPC,role.ordinal(),p.x(),p.y(),p.z()));}
        for(var d:HubLayout.gearDisplays())out.add(new Anchor(Kind.GEAR,d.gear().ordinal(),d.x(),d.y(),d.z()));
        for(var m:MineLayout.Mine.values()){var c=MineLayout.portalCenter(m);out.add(new Anchor(Kind.PORTAL,m.ordinal(),c[0],HubLayout.FLOOR+7,MineLayout.portalPlaneZ(m)));}
        for(var e:ArcanaSanctuary.EXHIBITS)out.add(new Anchor(Kind.ARCANA,e.card().ordinal(),e.x(),e.y(),e.z()));
        for(var station:NexusStations.signedStations())
            out.add(new Anchor(Kind.SIGN,NexusStations.ALL.indexOf(station),station.x(),station.y()+2,station.z()));
        return List.copyOf(out);
    }
    public static void migration(int previous,HubLayout.Sink sink){
        if(previous<0||previous>HubLayout.VERSION)throw new IllegalArgumentException("Layout incompatível: "+previous);
        if(previous==HubLayout.VERSION)return;
        if(previous>=29)throw new IllegalArgumentException("Migração v"+previous+" requer comparação com o estado atual do mundo.");
        legacyCleanup(previous,sink);
        HubLayout.build(sink);
    }
    /** Compatibilidade das versões 1–28. Não executar no Nexus v29 já salvo. */
    public static void legacyCleanup(int previous,HubLayout.Sink sink){
        if(previous<0 || previous>=29)throw new IllegalArgumentException("Versão legada inválida.");
        if(previous>0&&previous<11)HubLayout.clearLegacy(sink);
        if(previous==11)HubLayout.clearProvisionalDistricts(sink);
        if(previous==11||previous==12)HubLayout.clearProvisionalEvolution(sink);
        NexusCandidate.Sink erase=(x,y,z,material)->sink.set(x,y,z,"minecraft:air");
        if(previous>=11&&previous<=24)LegacyReactorV24.clear(previous,erase);
        if(previous>=12 && previous<=26){
            // O pórtico antigo abria o corredor depois de erguer as paredes.
            // Respeitar a última escrita evita limpar os vãos usados pelos jogadores.
            var occupied=new LinkedHashSet<NexusCandidate.P>();
            NexusCandidate.Sink record=(x,y,z,b)->{
                if(y<=HubLayout.FLOOR)return;
                var p=new NexusCandidate.P(x,y,z);
                if(b.equals("air"))occupied.remove(p);
                else occupied.add(p);
            };
            LegacyWorkshop.build(record);
            if(previous>=24)LegacyWorkshop.trim(record);
            for(var p:occupied)erase.set(p.x(),p.y(),p.z(),"air");
        }
        if(previous==27 || previous==28)FluxReactor.legacyCrystal(erase);
        if(previous==26)LegacyReactorV26.clear(erase);
        if(previous==25)LegacyReactorV25.clear(erase);
        if(previous>=11&&previous<24){
            ArcaneWorkshop.clearOldRotors(erase);
            if(previous>=19)NexusSkyline.clearV19(erase);
            TrainingArena.build(erase);
        }
    }
    public static int portalBudget(int intensity){return switch(Math.max(0,Math.min(3,intensity))){case 0->0;case 1->4;case 2->7;default->10;};}
    public static boolean visibleTrack(double distanceSquared,boolean active){return distanceSquared<=(active?72*72:56*56);}
    private NexusMaintenance(){}
}
