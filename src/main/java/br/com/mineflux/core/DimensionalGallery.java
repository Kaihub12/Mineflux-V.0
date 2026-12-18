package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Estação de linhas dimensionais. A geometria termina fora da projeção: só o display animado ocupa o vão. */
public final class DimensionalGallery {
    private static final String COLUMN="polished_deepslate", GIRDER="polished_blackstone_bricks", AMBER="ochre_froglight";

    /** Coordenadas locais: d positivo aponta para fora da plataforma. */
    private record Bay(Sink s,int x,int z,int side,String color,String lamp){
        void set(int u,int h,int d,String b){s.set(x+u,F+h,z+side*d,b);}
        void fill(int u,int h,int d,int u2,int h2,int d2,String b){
            box(s,x+u,F+h,z+side*d,x+u2,F+h2,z+side*d2,b);
        }
        void shell(int u,int h,int d,int u2,int h2,int d2){fill(u,h,d,u2,h2,d2,GIRDER);}
    }

    static void build(Sink s){
        for(var mine:MineLayout.Mine.values()){
            var t=MineTheme.of(mine);
            int[] c=MineLayout.portalCenter(mine);
            var b=new Bay(s,c[0],MineLayout.portalPlaneZ(mine),mine.ordinal()<4?-1:1,
                    t.trim.substring("minecraft:".length()),t.light.substring("minecraft:".length()));
            for(int sign:new int[]{-1,1}){
                int u=5*sign;
                b.fill(u,1,0,u,13,2,COLUMN);
                b.shell(u,1,2,u,5,4);      // sapata e apoio recuado
                b.fill(u,6,2,u,10,2,TILE);
            }
            header(b,mine);
            for(int u:new int[]{-5,5}){
                b.set(u,4,0,b.color);     // A alvenaria nunca encobre a placa de interação.
                b.set(u,8,0,b.lamp);
            }
            // Bifurcação tátil, cor da linha e cinco blocos de aproximação. Nunca usar magma/gelo no piso.
            for(int d=-10;d<=-2;d++){
                b.set(-2,0,d,d==-8||d==-3?b.lamp:TILE);
                b.set( 2,0,d,d==-8||d==-3?b.lamp:TILE);
            }
            for(int u=-2;u<=2;u++)b.set(u,0,-5-Math.abs(u),u==0?AMBER:COLUMN);
        }
        // Via transversal. As setas âmbar apontam para oeste, saída de volta ao reator.
        for(int x=66;x<=110;x++)for(int z=-2;z<=2;z++){
            int phase=Math.floorMod(x-66,12),w=Math.abs(z);
            s.set(x,F,z,phase==w?(w==0?AMBER:COLUMN):w==2?GIRDER:TILE);
        }
    }

    private static void header(Bay b,MineLayout.Mine mine){
        switch(mine){
            case IRON -> { // Ponte rolante: duas vigas paralelas ligadas por treliça.
                b.shell(-5,13,0,5,13,2); b.shell(-5,17,0,5,17,2);
                for(int u=-5;u<=5;u++){
                    b.set(u,14+Math.abs(Math.floorMod(u+5,6)-3),1,"polished_andesite");
                    if(Math.abs(u)==5)b.fill(u,14,1,u,16,1,COLUMN);
                }
            }
            case CRYSTAL -> { // Ogiva de geodo com nervura clara.
                for(int u=-5;u<=5;u++){
                    int h=14+5-Math.abs(u);
                    b.fill(u,h-1,0,u,h,2,"calcite"); b.set(u,h,0,b.color);
                }
                b.fill(0,20,1,0,22,1,"amethyst_block");
            }
            case MAGMA -> { // Capela de fundição, duas chaminés sobre o capuz.
                for(int u=-5;u<=5;u++){
                    int h=14+(5-Math.abs(u))/2;
                    b.fill(u,13,0,u,h,2,GIRDER); b.set(u,h,0,"red_nether_bricks");
                }
                for(int u:new int[]{-3,3}){
                    b.shell(u,16,1,u,19,2); b.fill(u-1,20,1,u+1,20,2,"nether_bricks"); b.set(u,19,1,b.lamp);
                }
            }
            case GLACIAL -> { // Dentes de gelo presos à mesma travessa traseira.
                b.fill(-5,15,0,5,16,2,"packed_ice");
                for(int u=-5;u<=5;u++){
                    int h=(u+6)%3==0?3:(u+6)%3==1?1:0;
                    b.fill(u,15,0,u,16+h,1,"blue_ice");
                    if(Math.abs(u)>=4)b.fill(u,12,1,u,14,1,"packed_ice");
                }
            }
            case RADIOACTIVE -> { // Câmara de descontaminação: viga vedada e torre de pressão lateral.
                b.fill(-5,13,0,5,15,3,GIRDER);
                for(int u=-5;u<=5;u++)b.set(u,14,0,(u&3)<2?"yellow_concrete":"black_concrete");
                b.shell(3,16,1,5,20,3); b.fill(4,16,0,4,19,0,b.color); b.set(4,20,0,b.lamp);
                b.fill(2,21,1,5,21,3,COLUMN);
            }
            case ABYSSAL -> { // Cofre escavado, três arcos que recuam no basalto.
                for(int d=0;d<5;d+=2)for(int u=-5;u<=5;u++){
                    int h=13+(5-Math.abs(u))/2+d/2;
                    b.fill(u,h,d,u,h+1,d+1,d==2?"smooth_basalt":"obsidian");
                    if(Math.abs(u)==5)b.fill(u,1,d,u,h,d,"smooth_basalt");
                }
                b.set(0,16,0,"crying_obsidian");
            }
            case COSMIC -> { // Lente do observatório em seu berço. Contorno vazado, não uma esfera sólida.
                b.shell(-5,13,0,5,14,2);
                for(int u=-4;u<=4;u++)for(int h=14;h<=22;h++){
                    int du=Math.abs(u),dv=Math.abs(h-18);
                    if(Math.max(du,dv)<=4 && ((Math.max(du,dv)==4 && Math.min(du,dv)<=1)||du+dv==6))
                        b.fill(u,h,0,u,h,1,"purpur_pillar");
                }
                b.set(0,22,0,b.lamp); b.set(0,14,0,b.color);
            }
            case FLUX -> { // Duas bobinas seguram a chave central do circuito.
                b.fill(-5,13,0,5,14,2,GIRDER);
                for(int sign:new int[]{-1,1}){
                    int u=4*sign;b.fill(u,15,1,u,20,2,COLUMN);
                    for(int h=15;h<=19;h+=2)b.fill(u-1,h,0,u+1,h,2,b.color);
                }
                b.fill(-4,21,1,4,21,2,GIRDER);b.fill(0,18,1,0,20,1,COLUMN);b.set(0,18,0,b.lamp);
            }
        }
    }
    private DimensionalGallery(){}
}
