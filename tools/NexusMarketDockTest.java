import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.NexusStations;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/** Checa a volta do terminal e a operação do cais usando a geometria efetivamente exportada. */
public final class NexusMarketDockTest {
    private static final int F=HubLayout.FLOOR;
    private static final String AIR="minecraft:air";
    private record P(int x,int y,int z){}
    private record Tile(int x,int z){}
    private record Step(Tile p,int blocks){}
    private static final int[][] DIRS={{1,0},{-1,0},{0,1},{0,-1}};

    public static void main(String[] args){
        Map<P,String> hub=new HashMap<>();
        HubLayout.build((x,y,z,b)->{
            if(x<20||x>112||z< -5||z>67||y<F||y>F+32)return;
            var p=new P(x,y,z);
            if(AIR.equals(b))hub.remove(p);else hub.put(p,b);
        });
        var portal=HubLayout.Sector.PORTALS.pos;
        var merchant=HubLayout.Role.MERCHANT.pos;
        require(merchant.x()==43&&merchant.z()==37&&merchant.y()==F+1,"Mercador deve estar na recepção");
        var both=new Tile[]{new Tile(portal.x(),portal.z()),new Tile(59,0),new Tile(59,24),
                new Tile(43,35),new Tile(merchant.x(),merchant.z())};
        int routed=0;
        for(int i=0;i<both.length-1;i++)routed+=distance(hub,both[i],both[i+1]);
        int direct=distance(hub,both[0],both[both.length-1]);
        require(routed<100&&direct<=routed,"volta plana pela Doca passou de 99 blocos: "+routed);
        for(int x=56;x<=62;x++)for(int z=7;z<=21;z++)
            require(walk(hub,new Tile(x,z)),"pórtico ocupa o tabuleiro x/z "+x+"/"+z);
        for(int x=32;x<=43;x++)for(int z=36;z<=40;z++)
            require(walk(hub,new Tile(x,z)),"entrada oeste cruza balcão x/z "+x+"/"+z);
        String[] ids={"sell","bag","receipt","balance","album","talents"};
        for(int i=0;i<ids.length;i++){
            var s=NexusStations.byIndex(i);
            require(s.id().equals(ids[i])&&s.index()==i,"ID ou índice da estação mudou");
            require(!AIR.equals(at(hub,s.x(),s.y(),s.z())),"faltou balcão "+s.id());
            require(distance(hub,both[4],new Tile(s.approachX(),s.approachZ()))>=0,"balcão isolado "+s.id());
        }
        require(!AIR.equals(at(hub,60,F+28,54))&&!AIR.equals(at(hub,37,F+11,48)),"cais sem torre ou carga");
        System.out.printf("Doca: %d passos planos pelo corredor marcado (%d no caminho mínimo), seis serviços sem salto.%n",routed,direct);
    }
    private static int distance(Map<P,String> hub,Tile start,Tile end){
        var pending=new ArrayDeque<Step>();var visited=new HashSet<Tile>();
        require(walk(hub,start)&&walk(hub,end),"ponto fora do piso "+start+" -> "+end);
        pending.add(new Step(start,0));visited.add(start);
        while(!pending.isEmpty()){
            Step step=pending.remove();
            if(step.p.equals(end))return step.blocks;
            for(int[] d:DIRS){
                Tile n=new Tile(step.p.x+d[0],step.p.z+d[1]);
                if(walk(hub,n)&&visited.add(n))pending.add(new Step(n,step.blocks+1));
            }
        }
        throw new AssertionError("sem rota plana "+start+" -> "+end);
    }
    private static boolean walk(Map<P,String> hub,Tile tile){
        int x=tile.x,z=tile.z;
        return !AIR.equals(at(hub,x,F,z))&&AIR.equals(at(hub,x,F+1,z))&&AIR.equals(at(hub,x,F+2,z))
                && MineLayout.hubPortal(x,F+1,z)==null;
    }
    private static String at(Map<P,String> hub,int x,int y,int z){return hub.getOrDefault(new P(x,y,z),AIR);}
    private static void require(boolean b,String msg){if(!b)throw new AssertionError(msg);}
}
