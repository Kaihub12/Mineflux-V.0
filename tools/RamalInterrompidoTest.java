import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.util.HashMap;
import java.util.Map;

/** Prova identidade e enquadramento dos vestígios na saída efetiva dos dois geradores. */
public final class RamalInterrompidoTest {
    private record P(int x,int y,int z){}
    private record Eye(double x,double y,double z){}
    private static final String AIR="minecraft:air", STEEL="minecraft:polished_andesite",
        CARGO="minecraft:raw_iron_block";
    private static final String SHAPE="#....##..#.#..#.####";

    public static void main(String[] args){
        Map<P,String> hub=new HashMap<>(),iron=new HashMap<>();
        HubLayout.build((x,y,z,b)->{
            if(x>=-103&&x<=-72&&z>=-3&&z<=14&&y>=64&&y<=75)put(hub,x,y,z,b);
        });
        var mine=MineLayout.Mine.IRON;
        MineLayout.buildRoom(mine,(x,y,z,b)->put(iron,x,y,z,b));
        int f=HubLayout.FLOOR;
        check(SHAPE.equals(shape(hub,-97,f+1,12,-1)),"sem a mandíbula no berço da Oficina");
        check(SHAPE.equals(shape(iron,mine.originX()+7,MineLayout.FLOOR,-15,1)),"peça da Ferro não encaixa");
        check(at(hub,-97,f+6,12).equals(AIR),"berço da Oficina deveria estar vazio");
        check(at(iron,mine.originX()+7,f+5,-15).equals(CARGO),"peça da Ferro perdeu a carga");
        check(at(hub,-95,f+1,10).equals("mineflux:flux_beam")
                && !at(hub,-94,f+1,10).equals("mineflux:flux_beam"),
            "o trilho precisa terminar antes do berço");
        for(int x=-103;x<=-74;x++)for(int z=-1;z<=1;z++)
            check(at(hub,x,f+2,z).equals(AIR)&&at(hub,x,f+3,z).equals(AIR),"bloqueou corredor da Oficina");
        // Portal entra em (0,65,10), voltado ao norte. Modelo conservador: qualquer bloco opaco interrompe.
        var p=mine.spawn();
        int revealed=visibleMarks(iron,new Eye(p.x()+.5,p.y()+1.62,p.z()+.5),mine.originX()+7,f,-15,+.52);
        check(at(hub,-77,f+1,10).equals("minecraft:yellow_terracotta")
            && at(hub,-77,f+2,10).equals(AIR)&&at(hub,-77,f+3,10).equals(AIR),"acesso opcional deve estar livre");
        int hubRevealed=visibleMarks(hub,new Eye(-77.5,f+3.62,10.5),-97,f+1,12,-.02);
        check(revealed>=8,"a peça não pode exigir desvio na mina (pontos visíveis: "+revealed+")");
        check(hubRevealed>=8,"o berço não está visível do corredor (pontos visíveis: "+hubRevealed+")");
        System.out.println("Ramal Interrompido: uma assinatura em dois lugares, "+hubRevealed+"/"+revealed+
            " células visíveis nos pontos de prova e corredor principal livre.");
    }

    private static void put(Map<P,String> map,int x,int y,int z,String state){
        var p=new P(x,y,z);
        if(AIR.equals(state))map.remove(p);else map.put(p,state);
    }
    private static String at(Map<P,String> map,int x,int y,int z){return map.getOrDefault(new P(x,y,z),AIR);}
    private static String shape(Map<P,String> map,int x,int y,int z,int right){
        var out=new StringBuilder();
        for(int h=7;h>=4;h--)for(int u=-2;u<=2;u++)
            out.append(STEEL.equals(at(map,x+u*right,y+h,z))?'#':'.');
        return out.toString();
    }
    private static int visibleMarks(Map<P,String> map,Eye origin,int x,int y,int z,double front){
        int n=0;
        for(int h=7;h>=4;h--)for(int u=-2;u<=2;u++){
            if(!STEEL.equals(at(map,x+u,y+h,z)))continue;
            double tx=x+u+.5,ty=y+h+.5,tz=z+front;
            boolean clear=true;
            int steps=(int)Math.ceil(Math.sqrt(Math.pow(tx-origin.x,2)+Math.pow(ty-origin.y,2)+
                Math.pow(tz-origin.z,2))*16);
            for(int i=1;i<steps;i++){
                double a=(double)i/steps;
                int px=(int)Math.floor(origin.x+(tx-origin.x)*a),py=(int)Math.floor(origin.y+(ty-origin.y)*a),
                    pz=(int)Math.floor(origin.z+(tz-origin.z)*a);
                if(px==x+u&&py==y+h&&pz==z)break;
                String b=at(map,px,py,pz);
                if(!AIR.equals(b)&&!b.contains("glass")){clear=false;break;}
            }
            if(clear)n++;
        }
        return n;
    }
    private static void check(boolean ok,String description){if(!ok)throw new AssertionError(description);}
}
