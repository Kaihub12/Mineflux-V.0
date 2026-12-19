package br.com.mineflux.core;

import java.util.List;

/** Próxima orientação do Guia: não trava etapas e não lê nem grava um perfil. */
public final class ExpeditionGuide {
    public enum Place { OTHER, HUB, MINE }
    public enum Destination { NONE, NEXUS, IRON, MARKET }
    public enum Action { NONE, ENTER_HUB, OPEN_RECEIPT }

    public enum Route {
        ENTER_HUB, SYNC, IRON_FROM_PLAZA, IRON_FROM_DOCK, IRON_AT_TERMINAL, MINE,
        SELL_FROM_TERMINAL, SELL_AT_JUNCTION, SELL_TOWARD_DOCK, SELL_AT_DOCK, SELL_FROM_HUB, AFTER_SALE, EXPLORE
    }

    public record Guidance(Route route, Destination destination, Action action, NexusPlan.Node waypoint) {}

    private static final Guidance SYNC = new Guidance(Route.SYNC,Destination.NONE,Action.NONE,null);

    /** O minimapa precisa só do destino; não monta um novo passo ou waypoint a cada quadro. */
    public static Destination destination(Place place,MiningRound round){
        if(place==Place.OTHER)return Destination.NEXUS;
        if(place!=Place.HUB || round==null || round.active() || round.sold())return Destination.NONE;
        return round.pending()?Destination.MARKET:Destination.IRON;
    }

    public static Guidance resolve(Place place,MiningRound round,int x,int z) {
        if(place==Place.OTHER){
            var spawn=HubLayout.SPAWN;
            return new Guidance(Route.ENTER_HUB,Destination.NEXUS,Action.ENTER_HUB,new NexusPlan.Node(spawn.x(),spawn.z()));
        }
        if(round==null || round.active()!=(place==Place.MINE))return SYNC;
        if(place==Place.MINE)
            return new Guidance(Route.MINE,Destination.NONE,Action.OPEN_RECEIPT,null);

        if(destination(place,round)==Destination.MARKET)return sale(x,z);
        if(round.sold())
            return round.mine()==MineLayout.Mine.IRON.ordinal()
                    ?new Guidance(Route.AFTER_SALE,Destination.NONE,Action.OPEN_RECEIPT,null)
                    :new Guidance(Route.EXPLORE,Destination.NONE,Action.NONE,null);
        return iron(x,z);
    }

    private static Guidance iron(int x,int z) {
        List<NexusPlan.Node> route=NexusNavigation.route(NexusNavigation.Target.FIRST_MINE);
        List<NexusPlan.Node> dock=NexusNavigation.route(NexusNavigation.Target.SELL);
        if(NexusPlan.islandContains(HubLayout.Sector.PORTALS,x,z))
            return new Guidance(Route.IRON_AT_TERMINAL,Destination.IRON,Action.NONE,route.getLast());
        var junction=dock.get(1);
        var turn=dock.get(2);
        if(z>=junction.z()+5 && nearSegment(junction,turn,x,z)){
            return new Guidance(Route.IRON_FROM_DOCK,Destination.IRON,Action.NONE,junction);
        }
        if(NexusPlan.islandContains(HubLayout.Sector.MARKET,x,z) || nearSegment(turn,dock.get(3),x,z)){
            // O ramal de carga também é caminhável ao contrário; sua primeira curva já existe.
            return new Guidance(Route.IRON_FROM_DOCK,Destination.IRON,Action.NONE,turn);
        }
        if(x>=route.get(3).x()-2 && Math.abs(z-route.get(3).z())<=5){
            // O terminal começa depois de um vão: não mande voltar ao nó que já ficou atrás.
            return new Guidance(Route.IRON_FROM_PLAZA,Destination.IRON,Action.NONE,route.get(route.size()-2));
        }
        return new Guidance(Route.IRON_FROM_PLAZA,Destination.IRON,Action.NONE,
                x>=route.get(2).x()-3 && z<=route.get(2).z()+4 ? route.get(3)
                        : x>=route.get(1).x()-3 && z<=route.get(1).z()+3 ? route.get(2) : route.get(1));
    }

    private static boolean nearSegment(NexusPlan.Node a,NexusPlan.Node b,int x,int z){
        double dx=b.x()-a.x(),dz=b.z()-a.z();
        double px=x-a.x(),pz=z-a.z();
        double t=(px*dx+pz*dz)/(dx*dx+dz*dz);
        return t>=0 && t<=1 && (px-dx*t)*(px-dx*t)+(pz-dz*t)*(pz-dz*t)<=25;
    }

    private static Guidance sale(int x,int z) {
        List<NexusPlan.Node> route=NexusNavigation.route(NexusNavigation.Target.SELL);
        var junction=route.get(1);
        var turn=route.get(2);
        var buyer=route.getLast();
        Route step;
        NexusPlan.Node waypoint;
        if(NexusPlan.islandContains(HubLayout.Sector.MARKET,x,z)){
            step=Route.SELL_AT_DOCK;
            waypoint=buyer;
        } else if(x>junction.x()+4 && Math.abs(z)<=20){
            step=Route.SELL_FROM_TERMINAL;
            waypoint=junction;
        } else if(x>=junction.x()-6 && z<turn.z()-3 && z>=junction.z()-5){
            step=Route.SELL_AT_JUNCTION;
            waypoint=turn;
        } else if(x>=buyer.x()-3 && z>=turn.z()-4 && z<=buyer.z()+4){
            step=Route.SELL_TOWARD_DOCK;
            waypoint=route.get(3);
        } else {
            step=Route.SELL_FROM_HUB;
            waypoint=buyer;
        }
        return new Guidance(step,Destination.MARKET,Action.OPEN_RECEIPT,waypoint);
    }

    private ExpeditionGuide(){}
}
