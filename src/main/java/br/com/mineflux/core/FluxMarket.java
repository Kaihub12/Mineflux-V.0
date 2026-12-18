package br.com.mineflux.core;
import static br.com.mineflux.core.NexusCandidate.*;
/** Open market with separate vendor counters and a central exchange pavilion. */
public final class FluxMarket {
    static void build(Sink s){NexusDistricts.market(s);}
    // Geometria histórica: usada somente pelo cálculo da migração.
    static void buildV29(Sink s){
        int z=93;
        ring(s,0,F,z,19,GOLD);ring(s,0,F,z,15,GLASS);
        for(int side:new int[]{-1,1})for(int row=0;row<3;row++){
            int cx=side*13,cz=z-12+row*12;
            stall(s,cx,cz,side,new String[]{"red_wool","cyan_wool","purple_wool"}[row],new String[]{"raw_iron_block","amethyst_block","raw_gold_block"}[row]);
        }
        // Eight-column exchange, open under the roof, not a solid kiosk.
        disc(s,0,F,z,7,TILE);ring(s,0,F,z,6,GOLD);
        for(int i=0;i<8;i++){double a=i*Math.PI/4;int x=(int)Math.round(5*Math.cos(a)),k=z+(int)Math.round(5*Math.sin(a));
            box(s,x,F+1,k,x,F+6,k,DARK);s.set(x,F+5,k,LIGHT);s.set(x,F+6,k,GOLD);}
        for(int y=0;y<5;y++)ring(s,0,F+7+y,z,7-y,y%2==0?TILE:GOLD);
        disc(s,0,F+12,z,2,PURPLE);s.set(0,F+13,z,LIGHT);
        for(int x=-2;x<=2;x++){s.set(x,F+1,z+3,"barrel");s.set(x,F+2,z+3,x%2==0?GOLD:LIGHT);}
        for(int x:new int[]{-19,19})for(int k:new int[]{86,100}){box(s,x-1,F+1,k-1,x+1,F+1,k+1,"moss_block");lamp(s,x,F+2,k);}
        // Wide front entrance and merchant interaction space, discovery kept free.
        for(int x=-3;x<=3;x++)for(int k=77;k<=85;k++)box(s,x,F+1,k,x,F+3,k,"air");
        box(s,16,F+1,107,18,F+2,107,"air");
    }
    private static void stall(Sink s,int x,int z,int side,String cloth,String ore){
        for(int a:new int[]{-3,3})for(int b:new int[]{-3,3}){box(s,x+a,F+1,z+b,x+a,F+5,z+b,"spruce_log");s.set(x+a,F+4,z+b,"lantern");}
        for(int a=-4;a<=4;a++)for(int b=-4;b<=4;b++)s.set(x+a,F+6+(4-Math.abs(b))/3,z+b,Math.abs(a)==4||Math.abs(b)==4?"spruce_planks":a%2==0?cloth:"white_wool");
        for(int b:new int[]{-3,3})s.set(x-side*3,F+5,z+b,"lantern");
        for(int b=-2;b<=2;b++)s.set(x+side*2,F+3,z+b,b%2==0?"glass":"air");
        box(s,x+side,F+1,z-2,x+side*3,F+1,z+2,"barrel");
        for(int b=-2;b<=2;b++)s.set(x+side*2,F+2,z+b,b%2==0?ore:GOLD);
        s.set(x-side*3,F+3,z-3,LIGHT);
    }
    private FluxMarket(){}
}
