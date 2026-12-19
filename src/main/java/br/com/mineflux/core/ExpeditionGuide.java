package br.com.mineflux.core;

import java.util.List;
import java.util.Optional;

/** Próxima orientação do Guia: não trava etapas e não lê nem grava um perfil. */
public final class ExpeditionGuide {
    public enum Place { OTHER, HUB, MINE }
    public enum Destination { NONE, NEXUS, IRON, MARKET, WORKSHOP, CURATOR, TERMINAL }
    public enum Action { NONE, ENTER_HUB, OPEN_RECEIPT }

    public enum Route {
        ENTER_HUB, SYNC, IRON_FROM_PLAZA, IRON_FROM_DOCK, IRON_AT_TERMINAL, MINE,
        SELL_FROM_TERMINAL, SELL_AT_JUNCTION, SELL_TOWARD_DOCK, SELL_AT_DOCK, SELL_FROM_HUB,
        AFTER_SALE, PREPARE_WORKSHOP, PREPARE_CURATOR, PREPARE_TERMINAL, EXPLORE
    }

    public record Guidance(Route route, Destination destination, Action action, NexusPlan.Node waypoint) {}

    /** Escolha local e opcional vinculada somente ao recibo liquidado que estava aberto. */
    public record Preparation(String receiptId, NexusNavigation.Target target) {}

    public static boolean mayPrepare(Place place,MiningRound round){
        return place==Place.HUB&&round!=null&&round.exists()&&!round.active()&&round.sold()&&round.payout()>0;
    }

    public static Preparation validPreparation(Place place,MiningRound round,Preparation selected){
        if(!mayPrepare(place,round)||selected==null||!round.id().equals(selected.receiptId())
                ||selected.target()==null||!selected.target().preparation())return null;
        return selected;
    }

    public static Preparation togglePreparation(Place place,MiningRound round,Preparation selected,
                                                 String shownReceiptId,NexusNavigation.Target target){
        var current=validPreparation(place,round,selected);
        if(!mayPrepare(place,round)||!round.id().equals(shownReceiptId)||target==null||!target.preparation())return current;
        return current!=null&&current.target()==target?null:new Preparation(shownReceiptId,target);
    }

    /** Objetivo alcançável; uma mina que ainda pode ser liberada não é apresentada como aberta. */
    public static Optional<MineAccessPlan.Entry> galleryRecommendation(MineAccessPlan plan){
        if(plan==null||plan.pendingSale())return Optional.empty();
        return plan.next().filter(entry->entry.readyToEnter()||(!entry.activeRound()&&entry.canUnlock()))
                .or(plan::highestReady);
    }

    private static final Guidance SYNC = new Guidance(Route.SYNC,Destination.NONE,Action.NONE,null);

    /** O minimapa precisa só do destino; não monta um novo passo ou waypoint a cada quadro. */
    public static Destination destination(Place place,MiningRound round){
        return destination(place,round,null);
    }

    public static Destination destination(Place place,MiningRound round,Preparation selected){
        var valid=validPreparation(place,round,selected);
        if(valid!=null)return switch(valid.target()) {
            case WORKSHOP -> Destination.WORKSHOP;
            case CURATOR -> Destination.CURATOR;
            case TERMINAL -> Destination.TERMINAL;
            default -> Destination.NONE;
        };
        if(place==Place.OTHER)return Destination.NEXUS;
        if(place!=Place.HUB || round==null || round.active() || round.sold())return Destination.NONE;
        return round.pending()?Destination.MARKET:Destination.IRON;
    }

    public static Guidance resolve(Place place,MiningRound round,int x,int z) {
        return resolve(place,round,x,z,null);
    }

    public static Guidance resolve(Place place,MiningRound round,int x,int z,Preparation selected) {
        return resolve(place,round,x,z,selected,null);
    }

    public static Guidance resolve(Place place,MiningRound round,int x,int z,Preparation selected,MineLayout.Mine galleryMine) {
        if(place==Place.OTHER){
            var spawn=HubLayout.SPAWN;
            return new Guidance(Route.ENTER_HUB,Destination.NEXUS,Action.ENTER_HUB,new NexusPlan.Node(spawn.x(),spawn.z()));
        }
        if(round==null || round.active()!=(place==Place.MINE))return SYNC;
        if(place==Place.MINE)
            return new Guidance(Route.MINE,Destination.NONE,Action.OPEN_RECEIPT,null);

        var destination=destination(place,round,selected);
        if(destination==Destination.MARKET)return sale(x,z);
        if(round.sold()){
            if(!mayPrepare(place,round))return new Guidance(Route.EXPLORE,Destination.NONE,Action.NONE,null);
            var route=switch(destination){
                case WORKSHOP -> Route.PREPARE_WORKSHOP;
                case CURATOR -> Route.PREPARE_CURATOR;
                case TERMINAL -> Route.PREPARE_TERMINAL;
                default -> Route.AFTER_SALE;
            };
            var marker=validPreparation(place,round,selected);
            var goal=marker==null?null:destination==Destination.TERMINAL&&galleryMine!=null
                    ?NexusNavigation.galleryRoute(galleryMine).approach():NexusNavigation.route(marker.target()).getLast();
            return new Guidance(route,destination,Action.OPEN_RECEIPT,goal);
        }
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
