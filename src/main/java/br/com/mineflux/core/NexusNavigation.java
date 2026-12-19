package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;

/** Mesmo traçado nos pés do jogador e no mapa de bolso (norte para cima). */
public final class NexusNavigation {
    private NexusNavigation() {}
    private static final int EXTENT = HubLayout.HALF * 2;
    private static final List<List<NexusPlan.Node>> WALKS = NexusPlan.walkingLines();
    public record Ink(int x, int z, int w, int h, int argb) {}

    public record GalleryRoute(MineLayout.Mine mine, NexusStations.Station station, List<NexusPlan.Node> points,
                               List<String> symbol) {
        public NexusPlan.Node approach(){return points.getLast();}
        public int consultationY(){return station.y()-2;}
        public boolean north(){return station.approachZ()<0;}
        public int bay(){return mine.ordinal()%4+1;}
    }

    public enum Target {
        FIRST_MINE(0xFFB9F7FF), SELL(0xFFFFD188),
        WORKSHOP(0xFFFFB278), CURATOR(0xFFE4C1FF), TERMINAL(0xFF98F8CF);
        private final int color;
        Target(int color) { this.color=color; }
        public int color() { return color; }
        public boolean preparation() {
            return switch(this) { case WORKSHOP,CURATOR,TERMINAL -> true; default -> false; };
        }
    }

    /** A saída de uma rodada usa a mesma plataforma, de frente para o ramal de retorno.
     * O atalho normal do menu continua voltado para dentro do Terminal. */
    public static final HubLayout.Point MINE_RETURN = makeReturn();
    private static HubLayout.Point makeReturn() {
        var landing = HubLayout.Sector.PORTALS.pos;
        return new HubLayout.Point(landing.x(), landing.y(), landing.z(), 90.0f);
    }

    private static final List<NexusPlan.Node> FIRST_MINE_ROUTE = firstMine();
    private static final List<NexusPlan.Node> SELL_ROUTE = sell();
    private static final List<NexusPlan.Node> WORKSHOP_ROUTE = prepare(NexusPlan.WORKSHOP_APPROACH,HubLayout.Role.ENGINEER.pos);
    private static final List<NexusPlan.Node> CURATOR_ROUTE = prepare(NexusPlan.ARCHIVE_APPROACH,HubLayout.Role.CURATOR.pos);
    private static final List<NexusPlan.Node> TERMINAL_ROUTE = List.copyOf(SELL_ROUTE.reversed());
    private static final Map<MineLayout.Mine,GalleryRoute> GALLERY = galleryRoutes();

    public static GalleryRoute galleryRoute(MineLayout.Mine mine){return GALLERY.get(mine);}

    private static Map<MineLayout.Mine,GalleryRoute> galleryRoutes(){
        var out=new EnumMap<MineLayout.Mine,GalleryRoute>(MineLayout.Mine.class);
        for(var station:NexusStations.ALL){
            if(station.kind()!=NexusStations.Kind.PORTAL)continue;
            var mine=MineLayout.Mine.byId(station.index());
            // Deixe o ramal da Doca pelo corredor central e termine no ponto de consulta, não na soleira.
            var points=new ArrayList<>(TERMINAL_ROUTE.subList(0,TERMINAL_ROUTE.size()-1));
            // Um bloco mais à direita evita a moldura que cobre a parte alta do pilar.
            int consultationX=station.approachX()+1;
            points.add(new NexusPlan.Node(consultationX,0));
            points.add(new NexusPlan.Node(consultationX,station.approachZ()));
            out.put(mine,new GalleryRoute(mine,station,List.copyOf(points),DimensionalGallery.symbol(mine)));
        }
        return Map.copyOf(out);
    }

    /** Eixos sinalizados, do ponto de chegada ao destino; não tenta recalcular um GPS. */
    public static List<NexusPlan.Node> route(Target target) {
        return switch(target) {
            case FIRST_MINE -> FIRST_MINE_ROUTE;
            case SELL -> SELL_ROUTE;
            case WORKSHOP -> WORKSHOP_ROUTE;
            case CURATOR -> CURATOR_ROUTE;
            case TERMINAL -> TERMINAL_ROUTE;
        };
    }

    private static List<NexusPlan.Node> firstMine() {
        var nodes=new ArrayList<>(NexusPlan.SOUTH_APPROACH);
        int[] iron=MineLayout.portalCenter(MineLayout.Mine.IRON);
        nodes.add(new NexusPlan.Node(iron[0],0)); // deixa o eixo do Terminal no portal certo
        nodes.add(new NexusPlan.Node(iron[0],iron[1]));
        return List.copyOf(nodes);
    }

    private static List<NexusPlan.Node> sell() {
        var nodes=new ArrayList<NexusPlan.Node>();
        nodes.add(node(MINE_RETURN));
        // O último nó do corredor já fica depois da recepção; pare diante do Mercador.
        nodes.addAll(NexusPlan.CARGO_RETURN.subList(0,NexusPlan.CARGO_RETURN.size()-1));
        nodes.add(node(HubLayout.Role.MERCHANT.pos));
        return List.copyOf(nodes);
    }

    private static List<NexusPlan.Node> prepare(List<NexusPlan.Node> branch,HubLayout.Point host){
        var nodes=new ArrayList<NexusPlan.Node>();
        nodes.add(node(HubLayout.Role.MERCHANT.pos));
        nodes.addAll(NexusPlan.MARKET_APPROACH.reversed());
        nodes.addAll(branch.subList(1,branch.size())); // não repete a praça
        nodes.add(node(host));
        return List.copyOf(nodes);
    }

    private static NexusPlan.Node node(HubLayout.Point p) {
        return new NexusPlan.Node(p.x(),p.z());
    }

    /** Deslocamento, em pixels, desde o centro do mapa. Também usado no ponto do jogador. */
    public static int project(double block, int size) {
        return (int)Math.round(block * size / EXTENT);
    }

    private static int pinColor(HubLayout.Sector sector) {
        return switch(sector) {
            case PLAZA -> 0xFF67E8F9;
            case MARKET -> 0xFFFFC96A;
            case WORKSHOP -> 0xFFFF9E5B;
            case ARCHIVE -> 0xFFC5A1FF;
            case PORTALS -> 0xFF6BCFF8;
            case EVOLUTION -> 0xFF92E9AC;
        };
    }

    // Montado apenas quando a largura lógica muda, nunca puxa chunks ou entidades.
    public static List<Ink> chart(int size) { return chart(size,null); }

    public static List<Ink> chart(int size, Target target) { return chart(size,target,null); }

    public static List<Ink> chart(int size,Target target,MineLayout.Mine mine) {
        GalleryRoute gallery=target==Target.TERMINAL&&mine!=null?galleryRoute(mine):null;
        List<NexusPlan.Node> focused=target==null?List.of():gallery==null?route(target):gallery.points();
        if (size < 16 || size > 128) throw new IllegalArgumentException("Tamanho de planta inválido");
        List<Ink> out = new ArrayList<>();
        int half=size/2;
        var sectors=HubLayout.Sector.values();
        for (int z=-half; z<=half; z++) {
            int start=0;
            boolean open=false;
            int wz=(int)Math.round(z * (double) EXTENT / size);
            for(int x=-half; x<=half+1; x++) {
                boolean floor=false;
                if(x<=half) {
                    int wx=(int)Math.round(x * (double) EXTENT / size);
                    for (var sector:sectors) if(NexusPlan.islandContains(sector,wx,wz)){floor=true;break;}
                }
                if(floor && !open){start=x;open=true;}
                else if(!floor && open){out.add(new Ink(start,z,x-start,1,0xFF33364A));open=false;}
            }
        }
        for(var walk:WALKS) paintWalk(out,walk,size,0xFF9396AE);
        if(target!=null) {
            var active = new ArrayList<Ink>();
            paintWalk(active,focused,size,target.color());
            // A silhueta escura isola o eixo ativo do tabuleiro e das outras linhas.
            for(var p:active) out.add(new Ink(p.x()-1,p.z()-1,3,3,0xFF111820));
            out.addAll(active);
        }
        // Marca o destino que o jogador de fato visita, não coordenadas de uma versão anterior.
        for(var sector:sectors){
            var p=sector.pos;
            int x=project(p.x(),size), z=project(p.z(),size);
            out.add(new Ink(x-2,z-2,5,5,0xFF19152A));
            out.add(new Ink(x-1,z-1,3,3,pinColor(sector)));
        }
        if(target!=null) {
            var goal=focused.getLast();
            int x=project(goal.x(),size),z=project(goal.z(),size);
            // Alvo com quatro dentes; não é necessário distinguir as rotas apenas pela cor.
            out.add(new Ink(x-2,z-2,5,5,0xFF111820));
            if(gallery==null)out.add(new Ink(x-1,z-1,3,3,target.color()));
            else {
                // Losango com interior vazio distingue a baia de um setor sem depender da cor.
                out.add(new Ink(x-1,z,1,1,target.color()));out.add(new Ink(x+1,z,1,1,target.color()));
                out.add(new Ink(x,z-1,1,1,target.color()));out.add(new Ink(x,z+1,1,1,target.color()));
            }
            out.add(new Ink(x-3,z,1,1,target.color()));
            out.add(new Ink(x+3,z,1,1,target.color()));
            out.add(new Ink(x,z-3,1,1,target.color()));
            out.add(new Ink(x,z+3,1,1,target.color()));
        }
        return List.copyOf(out);
    }

    private static void paintWalk(List<Ink> out,List<NexusPlan.Node> walk,int size,int color) {
        for(int i=1;i<walk.size();i++) {
            var a=walk.get(i-1); var b=walk.get(i);
            int ax=project(a.x(),size),az=project(a.z(),size),bx=project(b.x(),size),bz=project(b.z(),size);
            int steps=Math.max(1,Math.max(Math.abs(ax-bx),Math.abs(az-bz)));
            for(int k=0;k<=steps;k++) {
                int x=ax+(int)Math.round((bx-ax)*k/(double)steps),z=az+(int)Math.round((bz-az)*k/(double)steps);
                out.add(new Ink(x,z,1,1,color));
            }
        }
    }
}
