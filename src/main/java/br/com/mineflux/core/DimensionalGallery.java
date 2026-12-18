package br.com.mineflux.core;

import java.util.Map;
import static br.com.mineflux.core.NexusCandidate.*;

/** Terminal de oito plataformas; máquinas estruturais distintas acima de uma soleira compatível. */
public final class DimensionalGallery {
    private static final String COLUMN="polished_deepslate", GIRDER="polished_blackstone_bricks",
            AMBER="ochre_froglight", BRASS="waxed_cut_copper", BASALT="smooth_basalt";
    private static final int[] PEAKS={44,48,43,42,50,45,47,56};

    /** d positivo é o fundo técnico da plataforma, longe dos gatilhos. */
    private record Bay(Sink s,int x,int z,int side,String color,String lamp){
        void set(int u,int h,int d,String b){s.set(x+u,F+h,z+side*d,b);}
        void fill(int u,int h,int d,int u2,int h2,int d2,String b){
            box(s,x+u,F+h,z+side*d,x+u2,F+h2,z+side*d2,b);
        }
        void shell(int u,int h,int d,int u2,int h2,int d2){fill(u,h,d,u2,h2,d2,GIRDER);}
        void beam(int u,int h,int d,int u2,int h2,int d2,String b){
            line(s,x+u,F+h,z+side*d,x+u2,F+h2,z+side*d2,b,0);
        }
        void band(int u,int d,int h,String b){fill(u-1,h,d-1,u+1,h,d+1,b);}
    }

    static void build(Sink s){
        for(var mine:MineLayout.Mine.values()){
            var t=MineTheme.of(mine);
            int[] c=MineLayout.portalCenter(mine);
            var b=new Bay(s,c[0],MineLayout.portalPlaneZ(mine),mine.ordinal()<4?-1:1,
                    t.trim.substring(10),t.light.substring(10));
            for(int u:new int[]{-5,5}){
                // Pé amarrado à ilha, sem plataformas suspensas de um bloco.
                b.fill(u,-8,-1,u,13,2,COLUMN);
                b.shell(u,-3,2,u,4,6);
                b.fill(u,5,3,u,14,5,TILE);
                b.beam(u,-7,1,u,-2,7,GIRDER);
            }
            b.shell(-5,13,0,5,14,4);
            b.fill(-4,13,0,4,13,0,b.color);
            switch(mine){
                case IRON -> crane(b);
                case CRYSTAL -> geode(b);
                case MAGMA -> smelter(b);
                case GLACIAL -> condenser(b);
                case RADIOACTIVE -> containment(b);
                case ABYSSAL -> vault(b);
                case COSMIC -> observatory(b);
                case FLUX -> capacitor(b);
            }
            for(int u:new int[]{-5,5}){
                b.set(u,4,0,b.color);
                b.set(u,8,0,b.lamp);
            }
            for(int d=-10;d<=-2;d++)for(int u:new int[]{-2,2})
                b.set(u,0,d,d==-8||d==-3?b.lamp:TILE);
            for(int u=-2;u<=2;u++)b.set(u,0,-5-Math.abs(u),u==0?AMBER:COLUMN);
        }
        for(int x=63;x<=111;x++)for(int z=-3;z<=3;z++){
            int phase=Math.floorMod(x-66,12),w=Math.abs(z);
            s.set(x,F,z,phase==w && w<=2?(w==0?AMBER:COLUMN):w==3?BRASS:w==2?GIRDER:TILE);
        }
    }

    private static void crane(Bay b){
        // Pórtico de escavação: pernas duplas, treliça aberta, carrinho e carga no vão posterior.
        for(int u:new int[]{-5,5}){
            b.shell(u,14,1,u,44,2);
            b.fill(u,13,8,u,44,9,COLUMN);
            for(int h=18;h<=36;h+=6)b.beam(u,h,2,u,h+6,8,BRASS);
            b.fill(u,43,0,u,44,9,BRASS);
        }
        for(int d:new int[]{1,8}){
            b.shell(-5,36,d,5,37,d);
            b.fill(-5,42,d,5,44,d,"yellow_terracotta");
            for(int u=-5;u<=5;u++)b.set(u,38+Math.abs(u)%4,d,BRASS);
        }
        b.shell(-2,34,2,0,37,8);
        b.fill(-1,27,6,-1,33,6,"chain");
        b.fill(-3,24,5,1,26,7,"raw_iron_block");
        b.set(-1,34,5,AMBER);
    }

    private static void geode(Bay b){
        // Geodo lapidado: costelas de calcita de trás a frente e facetas escalonadas.
        for(int d:new int[]{0,4,8}){
            for(int sign:new int[]{-1,1}){
                b.fill(sign*5,14,d,sign*5,24,d,COLUMN);
                b.beam(sign*5,24,d,sign*3,38,d,"calcite");
                b.beam(sign*3,38,d,0,46-d/4,d,"calcite");
            }
        }
        for(int u=-4;u<=4;u++){
            int h=45-4*Math.abs(u);
            b.fill(u,h-2,1,u,h-2,8,"purple_stained_glass");
            b.fill(u,h-1,1,u,h-1,8,darkCrystal(u));
        }
        b.fill(0,44,0,0,48,6,"amethyst_block");
        b.fill(-1,33,5,1,39,7,"amethyst_block");
        b.set(0,35,4,b.lamp);
    }

    private static String darkCrystal(int u){return Math.abs(u)>=3?"smooth_basalt":"amethyst_block";}

    private static void smelter(Bay b){
        // Caldeira maciça baixa com degraus de chapa; chaminés gêmeas com bocas profundas.
        for(int h=15;h<=25;h++){
            int w=h<=19?5:h<=23?4:3;
            b.fill(-w,h,1,w,h,8,h%5==0?"red_nether_bricks":GIRDER);
            if(h>=17&&h<=23)for(int u=-2;u<=2;u++)b.set(u,h,0,h%3==0?"red_nether_bricks":"orange_stained_glass");
        }
        for(int u:new int[]{-3,3}){
            b.fill(u-1,24,4,u+1,40,7,"red_nether_bricks");
            b.band(u,6,29,BRASS); b.band(u,6,35,BRASS);
            for(int dx=-1;dx<=1;dx++)for(int dd=-1;dd<=1;dd++)if(dx!=0||dd!=0)
                b.fill(u+dx,41,6+dd,u+dx,43,6+dd,GIRDER);
            b.set(u,39,5,"shroomlight");
        }
        for(int m:new int[]{-5,5})b.fill(m,15,0,m,22,3,"polished_blackstone_bricks");
    }

    private static void condenser(Bay b){
        // Quatro aletas de perfis alternados, com tirantes de grafite e dutos de retorno.
        for(int i=0;i<4;i++){
            int d=2+i*2,head=26+i*3;
            for(int u=-5;u<=5;u++){
                int h=head+Math.max(0,2+u);
                b.fill(u,h-3,d,u,h,d,i%2==0?"blue_ice":"packed_ice");
                if(h>34)b.set(u,h,d,"snow_block");
                b.fill(u,18+Math.abs(u),d,u,19+Math.abs(u),d,COLUMN);
                if(Math.abs(u)>=3)b.beam(u,19+Math.abs(u),d,u,h-4,d,(i+u)%2==0?"packed_ice":"light_blue_stained_glass");
            }
        }
        for(int u:new int[]{-5,5}){
            b.fill(u,23,0,u,24,8,COLUMN);
            b.beam(u,24,0,u,40,8,BRASS);
            b.set(u,22,0,b.lamp);
        }
        b.fill(-3,19,0,3,20,1,"blue_ice");
    }

    private static void containment(Bay b){
        // Vaso baixo blindado e torre de exaustão assimétrica; a cor fica dentro da máquina.
        for(int h=15;h<=31;h++){
            int w=h<=17||h>=29?3:5;
            for(int u=-w;u<=w;u++)for(int d=2;d<=8;d++)
                if(Math.abs(u)==w||d==2||d==8||h==15||h==31)
                    b.set(u,h,d,h%7==0?"yellow_terracotta":GIRDER);
        }
        b.fill(-2,21,2,1,26,2,"lime_stained_glass");
        b.fill(-2,21,5,1,26,5,b.color); b.set(-1,25,3,b.lamp);
        b.fill(3,22,4,5,43,8,COLUMN);
        b.shell(2,42,3,5,44,9);
        b.fill(4,44,5,4,49,7,"iron_block");
        b.fill(3,50,4,5,50,8,GIRDER);
        b.set(4,46,4,AMBER);
        for(int u=-5;u<=5;u++)b.set(u,16,0,(u&3)<2?"yellow_terracotta":"black_terracotta");
    }

    private static void vault(Bay b){
        // Quatro nervuras de escavação cada vez mais altas e um recorte negro entre os megalitos.
        for(int i=0;i<4;i++){
            int d=2*i,head=29+5*i;
            for(int sign:new int[]{-1,1}){
                b.fill(sign*5,14,d,sign*5,head-7,d,i%2==0?BASALT:"obsidian");
                b.beam(sign*5,head-7,d,sign*2,head-1,d,"obsidian");
                b.beam(sign*5,head-6,d,sign*2,head,d,BASALT);
                b.fill(sign*2,head-3,d,sign,head,d+1,BASALT);
                if(i==3)b.fill(sign*2,head,d,sign*2,head+1,d+1,GIRDER);
                b.set(sign*4,head-5,d,b.lamp);
            }
        }
        b.fill(-1,16,6,1,40,9,"obsidian");
        b.fill(0,26,5,0,35,5,"crying_obsidian");
    }

    private static void observatory(Bay b){
        // Telescópio aberto no quadrante: dois grandes ovais vazados, sem disco de vidro sólido.
        b.shell(-5,14,1,5,17,6);
        for(int u:new int[]{-5,5}){
            b.fill(u,18,3,u,34,6,COLUMN);
            b.beam(u,29,5,u,36,9,"purpur_pillar");
        }
        for(int d:new int[]{2,6}){
            for(int h=20;h<=46;h++)for(int u=-5;u<=5;u++){
                double r=Math.hypot(u/5.0,(h-33)/13.0);
                if(r>=.82&&r<=1.03)b.set(u,h,d,(h+u)%9==0?b.color:"purpur_pillar");
            }
        }
        for(int h:new int[]{29,34,40})for(int u:new int[]{-5,5})b.fill(u,h,2,u,h,6,COLUMN);
        b.fill(-1,46,2,1,47,6,COLUMN);
        b.beam(0,24,6,3,37,9,GIRDER); b.set(0,46,1,b.lamp);
    }

    private static void capacitor(Bay b){
        // Garfo de contenção dividido no alto, com isoladores dentro das garras.
        for(int sign:new int[]{-1,1}){
            int u=4*sign;
            b.fill(u-sign,14,3,u+sign,51,7,GIRDER);
            for(int h=19;h<=47;h+=7)b.band(u,3,h,b.color);
            b.beam(u,44,2,u-2*sign,51,2,BRASS);
            b.fill(u,51,2,u+sign,55,8,COLUMN);
            b.fill(u+sign,55,4,u+sign,56,6,b.color);
            b.set(u,49,3,b.lamp);
        }
        b.fill(-4,33,5,4,35,6,BRASS);
        b.fill(-1,27,4,1,39,7,COLUMN);
        b.fill(0,28,3,0,37,3,"cyan_stained_glass");
        b.set(0,32,3,b.lamp);
    }

    static void validate(Map<P,String> world){
        for(var mine:MineLayout.Mine.values()){
            int x=MineLayout.portalCenter(mine)[0],z=MineLayout.portalPlaneZ(mine),side=Integer.signum(z);
            int top=0;
            for(int u=-5;u<=5;u++)for(int d=0;d<=9;d++)for(int h=15;h<=60;h++)
                if(world.containsKey(new P(x+u,F+h,z+side*d)))top=Math.max(top,h);
            if(top!=PEAKS[mine.ordinal()])
                throw new IllegalStateException("Perfil vertical do terminal "+mine+": "+top);
            for(int u=-4;u<=4;u++)for(int h=1;h<=12;h++)
                if(world.containsKey(new P(x+u,F+h,z)))
                    throw new IllegalStateException("Projeção encoberta "+mine);
        }
    }
    private DimensionalGallery(){}
}
