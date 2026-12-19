package br.com.mineflux.core;

import java.util.*;

/** Regressão das instruções visuais: os mesmos destinos que menu, gerador e volta de mina. */
public final class NexusJourneyTest {
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static long pos(int x,int y,int z){return ((long)(x+512)<<20)|((long)(z+512)<<10)|y;}
    private static boolean stand(Set<Long> solid,HubLayout.Point p){
        return solid.contains(pos(p.x(),p.y()-1,p.z())) && !solid.contains(pos(p.x(),p.y(),p.z()))
                && !solid.contains(pos(p.x(),p.y()+1,p.z()));
    }
    private static double facing(HubLayout.Point p,double dx,double dz){
        double yaw=Math.toRadians(p.yaw());
        return (-Math.sin(yaw)*dx+Math.cos(yaw)*dz)/Math.hypot(dx,dz);
    }
    public static void main(String[] args){
        var spawn=HubLayout.Sector.PLAZA.pos;
        var archive=HubLayout.Sector.ARCHIVE.pos;
        var market=HubLayout.Sector.MARKET.pos;
        var go=HubLayout.Sector.PORTALS.pos;
        var back=NexusNavigation.MINE_RETURN;
        check(spawn.equals(HubLayout.SPAWN),"atalho da praça não aponta para o spawn");
        check(archive.x()<spawn.x() && archive.z()<spawn.z() &&
                facing(spawn,archive.x()-spawn.x(),archive.z()-spawn.z())>Math.cos(Math.toRadians(50)),
                "entrada do pavilhão não está à frente/esquerda na chegada");
        check(market.x()>spawn.x() && market.z()>archive.z(),"doca deveria ficar do outro lado da chegada");
        check(go.x()==back.x() && go.y()==back.y() && go.z()==back.z(),"volta de mina trocou a plataforma");
        check(facing(go,1,0)>.99 && facing(back,-1,0)>.99,"ida e volta deveriam estar viradas para lados opostos");
        check(MineLayout.hubPortal(back.x(),back.y(),back.z())==null,"retorno dispara outra rodada");
        Set<Long> blocks=new HashSet<>();
        HubLayout.build((x,y,z,id)->{
            if(y<HubLayout.FLOOR || y>HubLayout.FLOOR+4)return;
            long key=pos(x,y,z);
            if(id.equals("minecraft:air")||id.equals("air"))blocks.remove(key);else blocks.add(key);
        });
        for(var sector:HubLayout.Sector.values()){
            var p=sector.pos;
            check(stand(blocks,p),"destino sem piso ou obstruído: "+sector+" "+p);
            check(NexusPlan.islandContains(sector,p.x(),p.z()),"destino fora da própria fundação: "+sector+" "+p);
        }
        // Primeiro segmento do desembarque antes da bifurcação: não usar o próprio gatilho de Ferro.
        for(int x=back.x();x>=60;x--){
            var p=new HubLayout.Point(x,back.y(),back.z(),back.yaw());
            check(stand(blocks,p),"corredor inicial de retorno obstruído: "+p);
            check(MineLayout.hubPortal(p.x(),p.y(),p.z())==null,"a venda passaria sobre um portal");
        }
        for(int size:new int[]{40,56}){
            var art=NexusNavigation.chart(size);
            var pins=art.stream().filter(i->i.w()==3&&i.h()==3).toList();
            check(pins.size()==6,"seis destinos no minimapa, tamanho "+size);
            for(var sector:HubLayout.Sector.values()){
                var p=sector.pos;int x=NexusNavigation.project(p.x(),size),z=NexusNavigation.project(p.z(),size);
                check(pins.stream().filter(i->i.x()+1==x&&i.z()+1==z).count()==1,"pin fora do destino "+sector);
            }
            for(var i:art)check(Math.abs(i.x())<=size/2 && Math.abs(i.z())<=size/2,"pintura fora do minimapa");
            // Exige que cada dobra do percurso real, inclusive ramais assimétricos, seja desenhada.
            for(var route:NexusPlan.walkingLines())for(var point:route){
                int x=NexusNavigation.project(point.x(),size),z=NexusNavigation.project(point.z(),size);
                check(art.stream().anyMatch(i->i.w()==1&&i.h()==1&&i.argb()==0xFF9396AE&&i.x()==x&&i.z()==z),
                        "minimapa perdeu segmento "+point);
            }
        }
        System.out.println("Jornada do Nexus: 6 destinos seguros, pavilhão à frente/esquerda, saída voltada para o ramal sem portal e minimapa nas larguras 40/56.");
    }
    private NexusJourneyTest(){}
}
