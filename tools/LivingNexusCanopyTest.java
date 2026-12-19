import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.LivingCore;
import br.com.mineflux.core.LivingNexusCanopy;
import br.com.mineflux.core.NexusPlan;
import br.com.mineflux.core.NexusSnapshots;

import java.util.*;

/** Vistas geométricas na altura dos olhos e proteção do volume da Garden 2.
 * Não equivale a renderizar no cliente ou medir FPS. */
public final class LivingNexusCanopyTest {
    private record P(int x,int y,int z) {}
    private static final int SIDE=257;
    private static final BitSet base=new BitSet(130*SIDE*SIDE);
    private static final Map<P,String> tree=new LinkedHashMap<>();
    private static int index(int x,int y,int z){return (y*SIDE+z+128)*SIDE+x+128;}
    private static boolean occupied(int x,int y,int z){return base.get(index(x,y,z));}
    private static void check(boolean ok,String info){if(!ok) throw new AssertionError(info);}

    private static boolean sight(int eyeX,double x,double y,double z,boolean before,boolean towardTree){
        double ex=eyeX+.5, ey=HubLayout.SPAWN.y()+1.62, ez=HubLayout.SPAWN.z()+.5;
        int steps=4*(int)Math.ceil(Math.max(Math.abs(x-ex),Math.max(Math.abs(y-ey),Math.abs(z-ez))));
        var target=new P((int)Math.floor(x),(int)Math.floor(y),(int)Math.floor(z));
        for(int i=0;i<=steps;i++){
            double q=i/(double)steps;
            var p=new P((int)Math.floor(ex+(x-ex)*q),(int)Math.floor(ey+(y-ey)*q),(int)Math.floor(ez+(z-ez)*q));
            if(towardTree && p.equals(target)) return true;
            if(occupied(p.x,p.y,p.z) || !before && tree.containsKey(p)) return false;
        }
        return true;
    }

    public static void main(String[] args) {
        HubLayout.Sink read=(x,y,z,s)->base.set(index(x,y,z),!s.equals("minecraft:air"));
        if(HubLayout.VERSION==36) HubLayout.build(read); else NexusSnapshots.baseline(36,read);
        LivingNexusCanopy.build((x,y,z,s)->{
            var p=new P(x,y,z);
            check(!s.equals("minecraft:air")&&!occupied(x,y,z),"Perda de bloco da Garden 2 em "+p);
            check(y<65 || y>68 || !occupied(x,64,z),"Volume de circulação da Garden 2 ocupado em "+p);
            check(!s.contains("leaves") || s.contains("persistent=true"),"Folha temporária");
            check(tree.put(p,s)==null,"Emissão duplicada em "+p);
        });
        if(HubLayout.VERSION>36) {
            // Detecta árvores nunca ligadas ao gerador e props posteriores que a substituam.
            var actual=new HashMap<P,String>();
            HubLayout.build((x,y,z,s)->{
                if(x<5||x>51||z< -32||z>0||y<50||y>104)return;
                var p=new P(x,y,z);
                if(tree.containsKey(p)) actual.put(p,s);
            });
            var expected=new HashMap<>(tree);
            LivingNexusCanopy.buildCourt((x,y,z,s)->{
                var p=new P(x,y,z);
                if(expected.containsKey(p))expected.put(p,s);
            });
            check(expected.equals(actual),"Árvore incompleta no gerador usado pelo jogo");
        }
        var second=new LinkedHashMap<P,String>();
        LivingNexusCanopy.build((x,y,z,s)->second.put(new P(x,y,z),s));
        check(second.equals(tree),"Árvore não determinística");
        check(tree.size()>850&&tree.size()<3600,"Escala inesperada "+tree.size());

        int contact=0;
        int[][] dirs={{-1,0,0},{1,0,0},{0,-1,0},{0,1,0},{0,0,-1},{0,0,1}};
        var queue=new ArrayDeque<P>();var seen=new HashSet<P>();
        queue.add(new P(LivingNexusCanopy.ROOT_X,65,LivingNexusCanopy.ROOT_Z));
        while(!queue.isEmpty()){
            var p=queue.removeFirst();
            if(!tree.containsKey(p)||!seen.add(p))continue;
            for(var d:dirs){
                var n=new P(p.x+d[0],p.y+d[1],p.z+d[2]);
                if(occupied(n.x,n.y,n.z)) contact++;
                if(!seen.contains(n) && tree.containsKey(n))queue.add(n);
            }
        }
        check(seen.size()==tree.size(),"Partes flutuando sem contato: "+
                tree.keySet().stream().filter(p->!seen.contains(p)).limit(12).toList());
        check(contact>=6,"Sem apoio físico na fundação");
        int green=0, amber=0, bark=0;
        for(var e:tree.entrySet()){
            var p=e.getKey();var s=e.getValue();
            // Cone horizontal conservador de +-43 graus na entrada.
            double depth=HubLayout.SPAWN.z()-p.z;
            if(p.x/depth>.94 || (p.y-66.)/depth>.62)continue;
            if(!sight(0,p.x+.5,p.y+.5,p.z+.5,false,true))continue;
            if(s.contains("leaves"))green++;
            if(s.contains("honeycomb")||s.contains("shroomlight")||s.contains("yellow_stained_glass"))amber++;
            if(s.contains("wood"))bark++;
        }
        check(green>=48 && amber>=5 && bark>=12,"Árvore não legível do spawn: "+green+"/"+amber+"/"+bark);
        // O anel tem volume para o cubo, incluindo altura e uma volta completa;
        // o pivô e as caixas não dependem da presença de entidades no mundo.
        int orbitalViews=0;
        for(int t=0;t<360;t++){
            double a=Math.toRadians(t);
            double x=LivingNexusCanopy.ORBIT_X+Math.cos(a)*LivingNexusCanopy.ORBIT_RADIUS;
            double z=LivingNexusCanopy.ORBIT_Z+Math.sin(a)*LivingNexusCanopy.ORBIT_RADIUS;
            double y=LivingNexusCanopy.ORBIT_Y;
            for(int px=(int)Math.floor(x-.52);px<=Math.floor(x+.52);px++)
                for(int pz=(int)Math.floor(z-.52);pz<=Math.floor(z+.52);pz++)
                    for(int py=(int)Math.floor(y-.97);py<=Math.floor(y+.97);py++)
                        check(!occupied(px,py,pz)&&!tree.containsKey(new P(px,py,pz)),"Órbita bloqueada");
            if(sight(0,x,y,z,false,false))orbitalViews++;
        }
        check(orbitalViews>=65,"Cubo invisível na chegada: "+orbitalViews);
        final int[] crystal={0};
        for(int origin:new int[]{-5,0,5})for(int tick:new int[]{0,30,60,90})
            LivingCore.draw(tick,(x,y,z,c)->{
                if(sight(origin,x,y,z,true,false)){
                    crystal[0]++;
                    check(sight(origin,x,y,z,false,false),"Cristal encoberto pela árvore");
                }
            });
        check(crystal[0]>=80,"Teste sem amostra suficiente da Fenda");
        var archiveX=NexusPlan.ARCHIVE_X+22;
        check(sight(0,archiveX+.5,77.5,NexusPlan.ARCHIVE_Z+.5,false,true),"Losango do Arquivo encoberto");
        for(var route:NexusPlan.walkingLines())for(int i=1;i<route.size();i++){
            var src=route.get(i-1);var dst=route.get(i);
            int ticks=Math.max(1,(int)Math.ceil(Math.hypot(dst.x()-src.x(),dst.z()-src.z())*2));
            for(int j=0;j<=ticks;j++){
                int x=(int)Math.round(src.x()+(dst.x()-src.x())*j/(double)ticks);
                int z=(int)Math.round(src.z()+(dst.z()-src.z())*j/(double)ticks);
                for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=65;y<=68;y++)
                    check(!tree.containsKey(new P(x+dx,y,z+dz)),"Aproximação de serviço bloqueada");
            }
        }
        System.out.printf("Árvore: %d blocos conexos; %d faces de apoio, zero substituições. "+
                "Primeiro quadro: %d folhas, %d acentos âmbar, %d blocos de tronco visíveis; "+
                "cubo visível em %d/360 ângulos. %d amostras da Fenda preservadas.%n",
                tree.size(),contact,green,amber,bark,orbitalViews,crystal[0]);
    }
    private LivingNexusCanopyTest(){}
}
