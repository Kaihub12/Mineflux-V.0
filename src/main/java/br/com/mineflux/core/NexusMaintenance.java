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
        if(previous>0&&previous<11)HubLayout.clearLegacy(sink);
        if(previous==11)HubLayout.clearProvisionalDistricts(sink);
        if(previous==11||previous==12)HubLayout.clearProvisionalEvolution(sink);
        if(previous>=11){var erase=(NexusCandidate.Sink)(x,y,z,material)->sink.set(x,y,z,"minecraft:air");FluxReactor.clearOldRotors(erase);ArcaneWorkshop.clearOldRotors(erase);}
        if(previous>0&&previous<25)FluxReactor.clearV24((x,y,z,b)->sink.set(x,y,z,"minecraft:air"));
        if(previous>=19)NexusSkyline.clearV19((x,y,z,b)->sink.set(x,y,z,"minecraft:air"));
        if(previous>=11)TrainingArena.build((x,y,z,b)->sink.set(x,y,z,"minecraft:air"));
        HubLayout.build(sink);
    }
    public static int portalBudget(int intensity){return switch(Math.max(0,Math.min(3,intensity))){case 0->0;case 1->4;case 2->7;default->10;};}
    public static boolean visibleTrack(double distanceSquared,boolean active){return distanceSquared<=(active?72*72:56*56);}
    private NexusMaintenance(){}
}
