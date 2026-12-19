package br.com.mineflux.core;

import java.util.List;

/** Planta da estação: áreas úteis, eixos pedonais e ramal de retorno de carga. */
public final class NexusPlan {
    public static final int ARCHIVE_X=-42, ARCHIVE_Z=8, MARKET_X=43, MARKET_Z=48;
    public static final int SPAWN_Z=34;
    public record Node(int x,int z){}
    record Footprint(int x0,int z0,int x1,int z1,int cut){
        boolean contains(int x,int z,double inset){
            if(x < x0+inset || x > x1-inset || z < z0+inset || z > z1-inset)return false;
            int cornerX=Math.min(x-x0,x1-x),cornerZ=Math.min(z-z0,z1-z);
            return cornerX+cornerZ>=cut+Math.sqrt(2)*inset;
        }
    }
    private static final Footprint LANDING=new Footprint(-12,20,12,41,4);
    static final List<Footprint> FOOTPRINTS=List.of(
            new Footprint(-29,-29,29,29,13),new Footprint(18,29,68,72,7),
            new Footprint(-114,-23,-61,22,7),new Footprint(60,-29,117,29,9),
            new Footprint(-64,-14,-19,28,5),new Footprint(34,-104,87,-51,8));
    static boolean contains(int district,int x,int z,double inset){
        return FOOTPRINTS.get(district).contains(x,z,inset)||(district==0&&LANDING.contains(x,z,inset));
    }

    static final List<Node> SOUTH_APPROACH=List.of(new Node(0,SPAWN_Z),new Node(9,30),new Node(24,19),new Node(33,0));
    static final List<Node> CARGO_RETURN=List.of(new Node(59,0),new Node(59,24),new Node(43,35),new Node(43,38));

    static final List<Node> ARCHIVE_APPROACH=List.of(new Node(0,SPAWN_Z),new Node(-16,25),new Node(-21,16),new Node(-21,8));
    static final List<Node> WORKSHOP_APPROACH=List.of(new Node(0,SPAWN_Z),new Node(-35,34),new Node(-68,34),new Node(-74,14),new Node(-74,0));
    static final List<Node> MARKET_APPROACH=List.of(new Node(0,SPAWN_Z),new Node(22,38),new Node(43,38));

    // Cada sequência é identificável no terreno, sem passar por uma estação vizinha.
    static final List<List<Node>> CORRIDORS=List.of(
            ARCHIVE_APPROACH, // Cartas
            WORKSHOP_APPROACH, // Oficina, pelo sul
            SOUTH_APPROACH, // bifurcação sul do eixo leste
            MARKET_APPROACH, // Mercado e serviços
            CARGO_RETURN); // carga de volta do terminal
    /** Traçado que o gerador e o mapa de bolso compartilham. */
    public static List<List<Node>> walkingLines(){
        var routes=new java.util.ArrayList<List<Node>>();
        routes.add(List.of(new Node(24,0),new Node(88,0)));
        routes.add(List.of(new Node(16,-20),new Node(47,-59)));
        routes.addAll(CORRIDORS);
        return List.copyOf(routes);
    }

    /** Forma real da fundação, não um marcador redondo de distância aproximada. */
    public static boolean islandContains(HubLayout.Sector sector,int x,int z){
        return contains(switch(sector){
            case PLAZA -> 0; case MARKET -> 1; case WORKSHOP -> 2;
            case PORTALS -> 3; case ARCHIVE -> 4; case EVOLUTION -> 5;
        },x,z,0);
    }
    private NexusPlan(){}
}
