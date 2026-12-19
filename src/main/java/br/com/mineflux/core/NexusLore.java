package br.com.mineflux.core;

import java.util.List;

/** Descoberta somente de leitura: nenhuma moeda, pacote novo ou dado salvo. */
public final class NexusLore {
    public record Site(String id,int x,int y,int z,int dx,int dz){
        public String key(){return "lore.mineflux."+id;}
        public String block(){return "district_seal_"+id;}
        public boolean hasApron(){return dx!=0 || dz!=0;}
        public int apronX(){return x+dx;}
        public int apronZ(){return z+dz;}
        public boolean matches(int bx,int by,int bz){
            return by==y && ((bx==x && bz==z) || (bx==apronX() && bz==apronZ()));
        }
        public boolean near(double px,double py,double pz){
            double ax=px-x-.5, ay=py-y-.5, az=pz-z-.5;
            return ay*ay + Math.min(ax*ax+az*az,(ax-dx)*(ax-dx)+(az-dz)*(az-dz)) <= 36;
        }
    }
    // Três âncoras antigas ficam sob NPCs. Repetir o baixo-relevo dois blocos
    // antes do atendimento mantém a leitura e o clique fora da hitbox, sem mover o serviço.
    public static final List<Site> SITES=List.of(
        new Site("reactor",-1,64,23,0,0),
        new Site("market",NexusMarketDock.X,64,NexusMarketDock.Z-11,0,-2),
        new Site("workshop",-88,65,10,0,0),
        new Site("archive",-20,64,15,0,0),
        new Site("portal",88,64,0,-2,0),
        new Site("garden",61,64,-63,0,2)
    );
    public static Site at(int x,int y,int z){
        for(var site:SITES)if(site.matches(x,y,z))return site;
        return null;
    }
    static void build(HubLayout.Sink s){
        for(var site:SITES){
            String block="mineflux:"+site.block();
            s.set(site.x(),site.y(),site.z(),block);
            if(site.hasApron())s.set(site.apronX(),site.y(),site.apronZ(),block);
        }
    }
    private NexusLore(){}
}
