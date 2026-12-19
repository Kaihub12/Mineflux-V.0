package br.com.mineflux.core;

import java.util.*;

/** Exercita a composição final do HUB, não só os desenhos isolados. Sem dependências do cliente. */
public final class PortalFieldworkTest {
    record Block(int x,int y,int z){}
    static final int F=HubLayout.FLOOR;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static double sq(double d){return d*d;}

    // Raios entre o olho na via central e o centro da amostra; vidro conta como oclusor.
    // É uma verificação geométrica conservadora, não substitui aceitar a cena no cliente.
    static boolean visible(Map<Block,String> world,double x,double y,double z,Block target){
        double dx=target.x+.5-x,dy=target.y+.5-y,dz=target.z+.5-z;
        int n=(int)Math.ceil(16*Math.sqrt(sq(dx)+sq(dy)+sq(dz)));
        for(int i=0;i<=n;i++){
            double t=i/(double)n;
            Block cell=new Block((int)Math.floor(x+dx*t),(int)Math.floor(y+dy*t),(int)Math.floor(z+dz*t));
            if(cell.equals(target))return true;
            if(world.containsKey(cell))return false;
        }
        return false;
    }

    public static void main(String[] args){
        Map<Block,String> world=new HashMap<>();
        HubLayout.build((x,y,z,b)->{
            if(x<59||x>114||Math.abs(z)>14||y<F||y>F+14)return;
            var p=new Block(x,y,z);
            if(b.equals("minecraft:air"))world.remove(p);else world.put(p,b);
        });
        Set<Set<Block>> silhouettes=new HashSet<>();
        Set<Block> occupied=new HashSet<>();
        int added=0, inlays=0, viewed=0;
        for(var mine:MineLayout.Mine.values()){
            int cx=MineLayout.portalCenter(mine)[0], plane=MineLayout.portalPlaneZ(mine),
                sg=Integer.signum(plane);
            Map<Block,String> relief=new HashMap<>();
            PortalFieldwork.build(mine,(x,y,z,b)->{
                int u=Math.abs(x-cx),d=(z-plane)*sg;
                check((y==F&&u==5 || y>=F+5&&y<=F+11&&u>=4&&u<=5)
                    && d>=-7 && d<=-1 && !(u==4&&d>=-1),"Fora da moldura: "+mine+" "+x+","+y+","+z);
                // Blocos comuns; sem ação, drops de rodada, loot, líquido, tick ou entidade adicionados.
                check(!b.contains(":")&&!b.contains("[")&&!Set.of("lava","water","chest","spawner","air",
                    "magma_block","fire","powder_snow","budding_amethyst","sculk_catalyst").contains(b),"Material dinâmico: "+b);
                Block p=new Block(x,y,z);
                check(relief.putIfAbsent(p,b)==null&&occupied.add(p),"Colisão de cenários "+mine+" "+p);
            });
            Set<Block> shape=new HashSet<>();
            int[] sideVisible={0,0};
            int floor=0;
            for(var e:relief.entrySet()){
                var p=e.getKey();String resolved=NexusMaterials.at(p.x,p.y,p.z,"minecraft:"+e.getValue());
                check(resolved.equals(world.get(p)),"A composição encobriu "+mine+" "+p+" "+resolved+" por "+world.get(p));
                if(p.y==F){floor++;continue;}
                int d=(p.z-plane)*sg;
                shape.add(new Block(p.x-cx,p.y-F,d));
                // Não conta pedaços presos à coluna original ou presos atrás da projeção.
                if(d<=-3&&visible(world,cx+.5,F+2.62,sg*2+.5,p))
                    sideVisible[p.x<cx?0:1]++;
            }
            check(floor==14,"Faixa incompleta "+mine);
            check(silhouettes.add(Set.copyOf(shape)),"Cenário repetido só com paleta diferente: "+mine);
            check(sideVisible[0]>=4&&sideVisible[1]>=4,"Leitura lateral insuficiente "+mine+" "+Arrays.toString(sideVisible));
            for(int u=-2;u<=2;u++)for(int z=0;z<=11;z++){
                var feet=new Block(cx+u,F+1,sg*z);
                check(world.containsKey(new Block(feet.x,F,feet.z))&&!world.containsKey(feet)&&
                    !world.containsKey(new Block(feet.x,feet.y+1,feet.z)),"Passagem de aproximação cortada em "+feet);
                if(z==11)check(MineLayout.hubPortal(feet.x,feet.y,feet.z)==mine,"Entrada deslocada "+mine);
            }
            for(int u=-4;u<=4;u++)for(int h=1;h<=12;h++)
                check(!world.containsKey(new Block(cx+u,F+h,plane)),"Tela bloqueada "+mine);
            System.out.printf("%s: %d células altas; visíveis do corredor (esq./dir.) %d/%d.%n",
                mine,shape.size(),sideVisible[0],sideVisible[1]);
            added+=shape.size();inlays+=floor;viewed+=sideVisible[0]+sideVisible[1];
        }
        System.out.printf("Galeria: oito silhuetas; %d amostras altas, %d incrustações de piso, %d faces alcançadas pela linha de visão.%n",
            added,inlays,viewed);
    }
}
