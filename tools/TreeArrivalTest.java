import br.com.mineflux.core.*;
import java.util.*;

/** Contrato da aproximação, da trajetória baixada e do recorte de migração. */
public final class TreeArrivalTest {
    record Cell(int x,int y,int z) {}
    static void check(boolean pass,String msg){if(!pass)throw new AssertionError(msg);}
    public static void main(String[] args){
        var state=new TreeArrival();
        state.update(1000,14*14);
        check(state.age(1000)==-1,"Disparou antes da chegada");
        state.update(1001,12*12);
        check(state.age(1001)==0,"Chegada não disparou");
        state.update(1200,9*9);
        check(state.age(1200)==-1,"Repetiu sem sair");
        state.update(1201,20*20);
        state.update(1202,10*10);
        check(state.age(1202)==0,"Retorno não rearmou");
        state.reset();
        check(state.age(1202)==-1,"Trocou mundo mas guardou a animação");

        var blocks=new HashMap<Cell,String>();
        HubLayout.build((x,y,z,b)->{
            if(x>=18 && x<=46 && y>=55 && y<=80 && z>=-26 && z<=-6)
                blocks.put(new Cell(x,y,z),b);
        });
        var t=NexusMotion.AMBER_SEED;
        double r=t.size()/2+.035;
        int poses=0;
        for(int tick=0;tick<360;tick++)for(int age=-1;age<TreeArrival.DURATION;age++){
            var p=TreeArrival.seed(tick,age);
            check(p.y()>=70.5 && p.y()<=76,"Altura do cubo");
            for(int x=(int)Math.floor(p.x()-r);x<=(int)Math.floor(p.x()+r);x++)
                for(int y=(int)Math.floor(p.y()-r);y<=(int)Math.floor(p.y()+r);y++)
                    for(int z=(int)Math.floor(p.z()-r);z<=(int)Math.floor(p.z()+r);z++){
                        var c=new Cell(x,y,z);
                        check(blocks.getOrDefault(c,"minecraft:air").equals("minecraft:air"),"Cubo atravessa "+c);
                    }
            poses++;
        }
        for(int i=0;i<TreeArrival.ROOT_PATH.length;i++){
            var p=TreeArrival.ROOT_PATH[i];
            check(blocks.get(new Cell(p[0],64,p[1])).endsWith("dark_oak_wood"),"Pulso fora da raiz");
            check(TreeArrival.pulseIndex(16+4*i,3)==i,"Raiz fora de ordem");
        }
        check(TreeArrival.pulseIndex(80,3)==-1&&TreeArrival.pulseIndex(24,0)==-1,"Efeito excedeu orçamento");
        for(int z=-12;z<=-11;z++)for(int x=28;x<=32;x++){
            String feet=blocks.getOrDefault(new Cell(x,65,z),"minecraft:air");
            check(feet.equals("minecraft:air")||feet.equals("minecraft:moss_carpet"),"Acesso à copa obstruído");
            check(blocks.getOrDefault(new Cell(x,66,z),"minecraft:air").equals("minecraft:air"),"Teto do acesso");
            check(!blocks.getOrDefault(new Cell(x,64,z),"minecraft:air").equals("minecraft:air"),"Acesso sem piso");
        }
        final int[] changed={0},water={0};
        NexusSnapshots.changes(37,sink->NexusSnapshots.baseline(38,sink),(x,y,z,b,a)->{
            check(x>=20&&x<=42&&y>=56&&y<=66&&z>=-22&&z<=-7,"Migração fora da praça: "+x+","+y+","+z);
            check(!a.equals("minecraft:air") || x==29&&y==66&&z==-11&&b.equals("mineflux:flux_conduit"),"Removeu geometria fora da abertura");
            if(a.contains("waterlogged=true"))water[0]++;
            changed[0]++;
        });
        check(water[0]==9&&changed[0]>50,"Bacia ou raízes incompletas");
        System.out.println("Árvore da Vida: "+poses+" poses, "+changed[0]+" mudanças locais, "+water[0]+" lajes com água; chegada e retorno sem repetição.");
    }
}
