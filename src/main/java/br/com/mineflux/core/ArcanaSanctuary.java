package br.com.mineflux.core;

import java.util.*;
/** Templo gótico modular: arquitetura estática, sem NPC, economia ou lógica de cartas. */
public final class ArcanaSanctuary {
    static final int X=-61,Z=-77,F=NexusCandidate.F;
    static final String DARK="deepslate_bricks", TILE="deepslate_tiles", BLACK="polished_blackstone_bricks", GOLD="waxed_cut_copper", LIGHT="sea_lantern", PURPLE="purple_stained_glass", AM="amethyst_block", QUARTZ="smooth_quartz", GILT="gold_block";
    // Numeração de Marselha preservada; ordem das vitrines não altera IDs do álbum.
    public record Exhibit(FluxCard card,int x,int y,int z,int side) {}
    public static final List<Exhibit> EXHIBITS=Arrays.stream(FluxCard.values())
        .sorted(Comparator.comparingInt(FluxCard::arcanaNumber))
        .map(c->{int i=c.arcanaNumber(),side=i<11?-1:1;return new Exhibit(c,X+side*15,F+5,Z-15+(i%11)*3,side);}).toList();
    public static String rarityGlass(FluxCard card){
        return switch(card.rarity){case 0->"light_gray_stained_glass";case 1->"lime_stained_glass";
            case 2->"light_blue_stained_glass";case 3->"purple_stained_glass";case 4->"orange_stained_glass";
            case 5->"magenta_stained_glass";default->"cyan_stained_glass";};
    }
    static void put(NexusCandidate.Sink s,int x,int y,int z,String b){s.set(X+x,F+y,Z+z,b);}
    static void box(NexusCandidate.Sink s,int x,int y,int z,int a,int b,int c,String m){NexusCandidate.box(s,X+x,F+y,Z+z,X+a,F+b,Z+c,m);}
    static int archHalf(int y,int width,int spring){return y<=spring?width:Math.max(0,width-(y-spring+1)/2);}
    static void floor(NexusCandidate.Sink s){
        box(s,-18,1,-16,18,1,16,TILE);
        for(int x=-16;x<=16;x++)for(int z=-15;z<=15;z++){
            if(Math.abs(x)==15||Math.abs(z)==14)put(s,x,1,z,GOLD);
            else if(Math.abs(x)<=2)put(s,x,1,z,Math.abs(x)==2?GOLD:Math.floorMod(z,5)==0?LIGHT:"purple_wool");
            else if((x+z)%9==0)put(s,x,1,z,BLACK);
        }
        // Degrau único, corredor frontal no piso antigo e abertura de sete blocos.
        box(s,-5,1,17,5,1,18,TILE);
        for(int x:new int[]{-6,6}){box(s,x,1,16,x,1,19,GOLD);put(s,x,2,18,LIGHT);}
    }
    static void walls(NexusCandidate.Sink s){
        for(int side:new int[]{-1,1}){
            box(s,side*17,2,-16,side*17,17,16,DARK);
            for(int z:new int[]{-12,-6,0,6,12}){
                for(int y=8;y<=15;y++)for(int d=-2;d<=2;d++)if(Math.abs(d)<=archHalf(y,2,12))put(s,side*17,y,z+d,Math.abs(d)==archHalf(y,2,12)||y==8?GOLD:(y+z+d)%4==0?"magenta_stained_glass":PURPLE);
                box(s,side*18,2,z-1,side*18,12,z+1,BLACK);put(s,side*18,13,z,GOLD);put(s,side*18,14,z,LIGHT);
            }
            box(s,side*16,17,-16,side*16,17,16,GOLD);
        }
        box(s,-17,2,-16,17,22,-16,DARK);
        // Nave frontal: fachada espessa, portal ogival e roseta solar.
        box(s,-17,2,16,17,24,16,DARK);
        for(int y=2;y<=13;y++){int a=archHalf(y,5,4);for(int x=-a;x<=a;x++){
            if(Math.abs(x)==a||y==13){put(s,x,y,16,GOLD);put(s,x,y,15,BLACK);}else{put(s,x,y,16,"air");put(s,x,y,15,"air");}
        }}
        for(int side:new int[]{-1,1}){
            for(int y=5;y<=18;y++)for(int dx=-3;dx<=3;dx++){int a=archHalf(y,3,12);if(Math.abs(dx)>a)continue;int x=side*10+dx;String m=Math.abs(dx)==a||y==5?GOLD:((dx*dx+(y-11)*(y-11)<6)?LIGHT:PURPLE);put(s,x,y,16,m);put(s,x,y,15,m);}
            for(int x:new int[]{side*6,side*14}){box(s,x,2,17,x,14,17,BLACK);box(s,x,15,17,x,18,17,GOLD);put(s,x,19,17,AM);}
        }
        for(int x=-5;x<=5;x++)for(int y=14;y<=24;y++){double r=Math.hypot(x,y-19);if(r>5.1)continue;String m=r>=4.1?GOLD:r<1.6?LIGHT:Math.abs(x)<=.5||y==19||Math.abs(Math.abs(x)-Math.abs(y-19))<.5?GILT:"magenta_stained_glass";put(s,x,y,16,m);put(s,x,y,15,m);}
        // Vitrais no fundo, observáveis da nave.
        for(int x0:new int[]{-9,0,9})for(int y=8;y<=20;y++)for(int dx=-3;dx<=3;dx++){int a=archHalf(y,3,14);if(Math.abs(dx)>a)continue;put(s,x0+dx,y,-16,Math.abs(dx)==a||y==8?GOLD:(x0==0?"cyan_stained_glass":PURPLE));}
    }
    static void roof(NexusCandidate.Sink s){
        // Cobertura contínua de duas águas com nervuras e espigões; não há buracos na nave.
        for(int x=-18;x<=18;x++){int y=18+(18-Math.abs(x))*2/3;for(int z=-17;z<=17;z++)put(s,x,y,z,z%6==0||x==0?GOLD:TILE);if(x>-18&&x<18)for(int z:new int[]{-16,16})for(int h=18;h<y;h++)if(h>24||Math.abs(x)>5)put(s,x,h,z,DARK);}
        // Nervuras interiores altas, sem invadir o corredor.
        for(int z:new int[]{-10,-2,6})for(int side:new int[]{-1,1}){
            box(s,side*12,2,z,side*12,14,z,BLACK);put(s,side*12,15,z,GOLD);
            for(int x=0;x<=12;x++){int y=16+(12-x)/2;put(s,side*x,y,z,GOLD);}
        }
        for(int side:new int[]{-1,1})for(int z:new int[]{-15,15}){
            int x=side*17;
            box(s,x-2,2,z-2,x+2,25,z+2,DARK);
            for(int y=4;y<25;y+=5){box(s,x-2,y,z-2,x+2,y,z+2,TILE);put(s,x,y+1,z+2,GOLD);}
            for(int y=13;y<=21;y++){put(s,x,y,z+2,PURPLE);put(s,x+side*2,y,z,PURPLE);}
            box(s,x-2,26,z-2,x+2,26,z+2,GOLD);box(s,x-1,27,z-1,x+1,29,z+1,BLACK);box(s,x,30,z,x,34,z,AM);put(s,x,35,z,LIGHT);
        }
        box(s,0,31,-16,0,35,-16,GOLD);put(s,0,36,-16,AM);
        box(s,-1,29,16,1,31,16,BLACK);box(s,0,32,16,0,35,16,GOLD);put(s,0,36,16,AM);
    }
    static void cards(NexusCandidate.Sink s){
        // 11 vitrines de cada lado da nave; cada uma tem moldura, base e padrão de vitral.
        for(int i=0;i<22;i++){
            int side=i<11?-1:1,z=-15+(i%11)*3,x=side*15;
            for(int y=3;y<=7;y++)for(int dz=-1;dz<=1;dz++)put(s,x,y,z+dz,Math.abs(dz)==1||y==3||y==7?GOLD:((i>>(y-4)&1)==1?LIGHT:rarityGlass(EXHIBITS.get(i).card())));
            put(s,x-side,2,z,BLACK);put(s,x,8,z,rarityGlass(EXHIBITS.get(i).card()));
            if(i==12){put(s,x,7,z,GILT);put(s,x,8,z,AM);}
        }
    }
    static void altar(NexusCandidate.Sink s){
        box(s,-4,2,-12,4,2,-8,BLACK);box(s,-3,3,-11,3,3,-9,GOLD);box(s,-2,4,-11,2,4,-9,QUARTZ);put(s,0,5,-10,AM);
        for(int side:new int[]{-1,1}){box(s,side*6,2,-12,side*6,4,-12,BLACK);put(s,side*6,5,-12,LIGHT);}
        // Monumento do Enforcado: figura invertida estilizada, sustentada pelo tornozelo em travessa.
        box(s,-4,8,-14,-4,20,-14,BLACK);box(s,4,8,-14,4,20,-14,BLACK);box(s,-4,20,-14,4,20,-14,GOLD);
        box(s,0,16,-13,0,19,-13,QUARTZ);box(s,0,15,-13,2,15,-13,QUARTZ);box(s,2,15,-13,2,17,-13,QUARTZ);box(s,-1,12,-13,1,14,-13,AM);put(s,0,11,-13,QUARTZ);put(s,0,10,-13,GILT);
        for(int x=-3;x<=3;x++)for(int y=9;y<=15;y++)if(Math.abs(Math.hypot(x,y-12)-3)<.45)put(s,x,y,-14,LIGHT);
        // Local reservado ao Curador: piso sinalizado, sem criar entidade neste protótipo.
        for(int x=6;x<=8;x++)for(int z=-6;z<=-4;z++)put(s,x,1,z,(x==7&&z==-5)?LIGHT:GOLD);
    }
    static void build(NexusCandidate.Sink s){NexusDistricts.archive(s);}
    // Geometria histórica: usada somente pelo cálculo da migração.
    static void buildV29(NexusCandidate.Sink s){floor(s);walls(s);roof(s);cards(s);altar(s);library(s);}
    static void library(NexusCandidate.Sink s){
        for(int side:new int[]{-1,1})for(int z=-12;z<=12;z+=6){
            for(int y=3;y<=6;y++)put(s,side*16,y,z,y%2==0?"chiseled_bookshelf":"bookshelf");
            put(s,side*16,7,z,QUARTZ);put(s,side*16,8,z,LIGHT);
        }
        for(int z=-8;z<=8;z+=8){for(int x=-4;x<=4;x++)put(s,x,19,z,Math.abs(x)==4?GOLD:LIGHT);}
        for(int z=-12;z<=12;z+=4)for(int x:new int[]{-5,5})put(s,x,1,z,LIGHT);
    }
    static List<NexusCandidate.P> goals(){var a=new ArrayList<NexusCandidate.P>();a.add(new NexusCandidate.P(X,F+2,Z+14));a.add(new NexusCandidate.P(X,F+2,Z-6));a.add(new NexusCandidate.P(X+7,F+2,Z-5));for(int i=0;i<22;i++)a.add(new NexusCandidate.P(X+(i<11?-13:13),F+2,Z-15+(i%11)*3));return a;}
    static void validate(Map<NexusCandidate.P,String> w){
        for(int i=0;i<22;i++){int side=i<11?-1:1,z=-15+(i%11)*3;if(!GOLD.equals(w.get(new NexusCandidate.P(X+side*15,F+3,Z+z))))throw new IllegalStateException("Vitrine ausente: "+EXHIBITS.get(i).card().title);}
        if(!QUARTZ.equals(w.get(new NexusCandidate.P(X,F+19,Z-13)))||!GILT.equals(w.get(new NexusCandidate.P(X,F+10,Z-13))))throw new IllegalStateException("Monumento ausente");
        System.out.println("Santuário: 22 vitrines, monumento invertido, altar e ponto do Curador validados.");
    }
}
