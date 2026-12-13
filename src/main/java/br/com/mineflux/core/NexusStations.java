package br.com.mineflux.core;

import java.util.*;

/** Coordenadas de serviço compartilhadas por HUD, servidor, testes e preview. Sem estado econômico. */
public final class NexusStations {
    public enum Kind { SELL, BAG, RECEIPT, BALANCE, ALBUM, TALENTS, WORKSHOP, GEAR, ARCANA, PORTAL, NAVIGATION, TRAINING, TRAINING_CONTROL }
    public record Station(String id,Kind kind,int index,int x,int y,int z,int approachX,int approachY,int approachZ){
        public String key(){return "station.mineflux."+id;}
        public boolean near(double px,double py,double pz){
            double dx=px-(x+.5),dy=py-(y+.5),dz=pz-(z+.5);
            return dx*dx+dy*dy+dz*dz<=36;
        }
    }
    public static final List<Station> ALL=build();
    private static List<Station> build(){
        List<Station> result=new ArrayList<>();int f=HubLayout.FLOOR;
        Kind[] kinds={Kind.SELL,Kind.BAG,Kind.RECEIPT,Kind.BALANCE,Kind.ALBUM,Kind.TALENTS};
        for(int i=0;i<6;i++){int side=i<3?-1:1,z=81+(i%3)*12;
            result.add(new Station(kinds[i].name().toLowerCase(Locale.ROOT),kinds[i],i,side*15,f+2,z,side*12,f+1,z));}
        result.add(new Station("forge",Kind.WORKSHOP,0,-96,f+3,2,-96,f+2,0));
        result.add(new Station("modules",Kind.WORKSHOP,1,-80,f+3,2,-80,f+2,0));
        for(var d:HubLayout.gearDisplays())result.add(new Station("gear",Kind.GEAR,d.gear().ordinal(),d.x()-1,f+3,d.z(),d.x()+1,f+2,d.z()));
        for(var e:ArcanaSanctuary.EXHIBITS)result.add(new Station("arcana",Kind.ARCANA,e.card().ordinal(),e.x(),e.y(),e.z(),e.x()-e.side()*2,f+2,e.z()));
        for(var mine:MineLayout.Mine.values()){
            int[] c=MineLayout.portalCenter(mine);int z=MineLayout.portalPlaneZ(mine),side=mine.ordinal()<4?-1:1;
            result.add(new Station("portal",Kind.PORTAL,mine.ordinal(),c[0]-5,f+4,z,c[0]-3,f+1,z-side*3));
        }
        result.add(new Station("navigation",Kind.NAVIGATION,0,0,f,23,0,f+1,23));
        result.add(new Station("navigation",Kind.NAVIGATION,0,-3,f,23,-3,f+1,23));
        for(var c:TrainingArena.Control.values())result.add(new Station("arena_"+c.name().toLowerCase(Locale.ROOT),Kind.TRAINING_CONTROL,c.ordinal(),TrainingArena.controlX(c),f,TrainingArena.controlZ(),TrainingArena.controlX(c),f+1,TrainingArena.controlZ()-1));
        return List.copyOf(result);
    }
    public static Station at(int x,int y,int z){
        for(var s:ALL){
            if(s.x()!=x)continue;
            if(s.kind()==Kind.ARCANA){if(Math.abs(s.z()-z)<=1&&Math.abs(s.y()-y)<=2)return s;}
            else if(s.kind()==Kind.GEAR){if(s.z()==z&&Math.abs(s.y()-y)<=1)return s;}
            else if(s.kind()==Kind.PORTAL){if(s.z()==z&&y>=HubLayout.FLOOR+2&&y<=HubLayout.FLOOR+7)return s;}
            else if(s.z()==z&&s.y()==y)return s;
        }
        return null;
    }
    public static Station byIndex(int index){return index>=0&&index<ALL.size()?ALL.get(index):null;}
    public static List<Station> signedStations(){return ALL.stream().filter(s->switch(s.kind()){
        case SELL,BAG,RECEIPT,BALANCE,ALBUM,TALENTS,WORKSHOP,TRAINING,TRAINING_CONTROL -> true;
        default -> false;
    }).toList();}
    public static Station gear(int ordinal){return ALL.stream().filter(s->s.kind()==Kind.GEAR&&s.index()==ordinal).findFirst().orElse(null);}
    public static boolean nearWorkshop(double x,double y,double z){
        return ALL.stream().anyMatch(s->(s.kind()==Kind.GEAR||s.kind()==Kind.WORKSHOP)&&s.near(x,y,z));
    }
    static void validate(Map<NexusCandidate.P,String> world,Set<NexusCandidate.P> reachable){
        for(var s:ALL){
            var target=new NexusCandidate.P(s.x,s.y,s.z);
            if(!world.containsKey(target))throw new IllegalStateException("Estação sem bloco "+s);
            // Accept any reachable standing tile within 3.5 blocks of the target, within normal interaction reach.
            boolean access=reachable.stream().anyMatch(p->{
                double dx=p.x()-s.x,dy=p.y()+1.5-s.y,dz=p.z()-s.z;
                return dx*dx+dy*dy+dz*dz<=12.25;
            });
            if(!access)throw new IllegalStateException("Estação inacessível "+s);
        }
    }
    private NexusStations(){}
}
