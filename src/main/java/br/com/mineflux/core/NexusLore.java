package br.com.mineflux.core;

import java.util.List;

/** Read-only discovery points, no currency, save data, commands or protocol changes. */
public final class NexusLore {
    public record Site(String id,int x,int y,int z){
        public String key(){return "lore.mineflux."+id;}
        public boolean near(double px,double py,double pz){
            double dx=px-x-.5,dy=py-y-.5,dz=pz-z-.5;
            return dx*dx+dy*dy+dz*dz<=36;
        }
    }
    public static final List<Site> SITES=List.of(
        new Site("reactor",-1,64,23),
        new Site("market",NexusMarketDock.X,64,NexusMarketDock.Z-11),
        new Site("workshop",-88,65,10),
        new Site("archive",-20,64,15),
        new Site("portal",88,64,0),
        new Site("garden",61,64,-63)
    );
    public static Site at(int x,int y,int z){
        for(var site:SITES)if(site.x()==x&&site.y()==y&&site.z()==z)return site;
        return null;
    }
    static void build(HubLayout.Sink s){
        for(var site:SITES)s.set(site.x(),site.y(),site.z(),"minecraft:purpur_block");
    }
    private NexusLore(){}
}
