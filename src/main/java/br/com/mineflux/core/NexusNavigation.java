package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.List;

/** Mesmo traçado nos pés do jogador e no mapa de bolso (norte para cima). */
public final class NexusNavigation {
    private NexusNavigation() {}
    private static final int EXTENT = HubLayout.HALF * 2;
    private static final List<List<NexusPlan.Node>> WALKS = NexusPlan.walkingLines();
    public record Ink(int x, int z, int w, int h, int argb) {}

    /** A saída de uma rodada usa a mesma plataforma, de frente para o ramal de retorno.
     * O atalho normal do menu continua voltado para dentro do Terminal. */
    public static final HubLayout.Point MINE_RETURN = makeReturn();
    private static HubLayout.Point makeReturn() {
        var landing = HubLayout.Sector.PORTALS.pos;
        return new HubLayout.Point(landing.x(), landing.y(), landing.z(), 90.0f);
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
    public static List<Ink> chart(int size) {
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
        for(var walk:WALKS) for(int i=1;i<walk.size();i++){
            var a=walk.get(i-1); var b=walk.get(i);
            int ax=project(a.x(),size),az=project(a.z(),size),bx=project(b.x(),size),bz=project(b.z(),size);
            int steps=Math.max(1,Math.max(Math.abs(ax-bx),Math.abs(az-bz)));
            for(int k=0;k<=steps;k++){
                int x=ax+(int)Math.round((bx-ax)*k/(double)steps), z=az+(int)Math.round((bz-az)*k/(double)steps);
                out.add(new Ink(x,z,1,1,0xFF9396AE));
            }
        }
        // Marca o destino que o jogador de fato visita, não coordenadas de uma versão anterior.
        for(var sector:sectors){
            var p=sector.pos;
            int x=project(p.x(),size), z=project(p.z(),size);
            out.add(new Ink(x-2,z-2,5,5,0xFF19152A));
            out.add(new Ink(x-1,z-1,3,3,pinColor(sector)));
        }
        return List.copyOf(out);
    }
}
