package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Cais do retorno. A doca não altera vendas, permissões, teleporte nem identificadores de estação. */
final class NexusMarketDock {
    static final int X=NexusPlan.MARKET_X, Z=NexusPlan.MARKET_Z;
    private static final String FRAME="polished_blackstone_bricks", STEEL="polished_deepslate",
        BEAM="polished_basalt", AMBER="ochre_froglight", STRIPE="yellow_terracotta", WOOD="dark_oak_planks";
    private static final String[] ORE={"raw_iron_block","amethyst_block","raw_gold_block"};

    static int row(int group){return Z-5+group*8;}

    static void build(Sink s){
        apron(s);
        receiving(s);
        stalls(s);
        gantry(s);
        returnGate(s);
    }

    /** Vem do terminal pelo norte ou da parte oeste da praça. Os caminhos desembocam no mesmo pátio. */
    private static void apron(Sink s){
        for(int x=X-19;x<=X+19;x++)for(int z=Z-16;z<=Z+16;z++){
            int u=x-X,v=z-Z;
            if(Math.abs(u)>17&&Math.abs(v)>12&&!(u>0&&v>=13&&x<=61&&z<=63))continue;
            String b=Math.abs(u)==19 || Math.abs(v)==16?FRAME:Math.abs(u)==7?BEAM:TILE;
            if(z>=35&&z<=41&&x<X) b=z==36||z==40?STEEL:Math.floorMod(x,5)==0?TILE:BEAM;
            if(Math.abs(u)<=3|| z>=35&&z<=41&&x<X)
                if(Math.abs(u)==2||z==36||z==40)b=Math.floorMod(x+z,6)==0?AMBER:STEEL;
            s.set(x,F,z,b);
        }
        // Laterais da carga começam no mesmo plano da travessia, sem degraus funcionais.
        for(int z=42;z<=63;z++)for(int side:new int[]{-1,1}){
            int x=X+side*8;
            s.set(x,F,z,z%8==2?AMBER:FRAME);
            s.set(x+side,F,z,z%4==1?WOOD:STEEL);
        }
    }

    /** Dois funis de recepção abraçam a entrada: venda à frente, estações só nos flancos. */
    private static void receiving(Sink s){
        for(int x:new int[]{X-8,X+8}){
            box(s,x-1,F-5,32,x+1,F+2,33,FRAME);
            box(s,x,F+3,32,x,F+9,33,BEAM);
            line(s,x,F+6,33,x+(x<X?4:-4),F+9,35,STRIPE,0);
            s.set(x,F+4,34,AMBER);
            box(s,x-1,F+8,33,x+1,F+10,40,STEEL);
        }
        box(s,X-8,F+9,35,X+8,F+10,36,FRAME);
        for(int x=X-4;x<=X+4;x++)s.set(x,F+9,35,x==X||Math.abs(x-X)==4?AMBER:STRIPE);
        // Uma braçadeira amarra três travessas ao poste de retorno; abertura visível, sem segunda parede.
        for(int z=35;z<=41;z++)for(int x:new int[]{X-5,X+5})s.set(x,F+10,z,BEAM);
    }

    private static void stalls(Sink s){
        for(int side:new int[]{-1,1})for(int r=0;r<3;r++){
            int x=X+side*15,z=row(r);
            box(s,x-1,F+1,z-1,x+1,F+1,z+1,FRAME);
            for(int dz=-1;dz<=1;dz++)s.set(x,F+2,z+dz,dz==0?ORE[r]:WOOD);
            // Parte de trás do balcão, longe do ponto de atendimento voltado ao corredor.
            int wall=x+side*3;
            box(s,wall,F+1,z-2,wall,F+6,z+2,STEEL);
            for(int h=3;h<=5;h++)for(int q=-1;q<=1;q++)
                s.set(wall,F+h,z+q,h==5?STRIPE:h==4&&q==0?AMBER:BEAM);
            box(s,x,F+7,z-2,wall,F+8,z+2,FRAME);
            s.set(x-side,F+7,z,AMBER);
            s.set(x-side,F,z,STEEL);
            if(r<2)box(s,wall,F+3,z+3,wall,F+6,z+4,WOOD);
        }
        // Marquise oeste comprida, mantendo o acesso da Praça aberto em z35..41.
        for(int z=42;z<=62;z++)for(int x=25;x<=35;x++){
            int h=10+(x-25)/3;
            if(x==30||x==31)s.set(x,F+h,z,"tinted_glass");
            else s.set(x,F+h,z,z%8==2?BEAM:TILE);
            if((z==42||z==50||z==58)&&x==26)box(s,x,F+1,z,x,F+h,z,FRAME);
        }
    }

    /** Torre baixa e lança oblíqua; a carga inerte fica acima das pessoas, não é uma máquina interativa. */
    private static void gantry(Sink s){
        for(int z:new int[]{49,57}){
            box(s,60,F-8,z-1,62,F+17,z+1,FRAME);
            box(s,59,F+4,z,60,F+5,z,AMBER);
        }
        box(s,59,F+17,48,63,F+21,58,STEEL);
        box(s,59,F+22,52,62,F+25,56,"tinted_glass");
        box(s,58,F+26,51,63,F+27,57,FRAME);
        s.set(60,F+28,54,AMBER);
        for(int n=0;n<=32;n++){
            int x=62-n,z=53-n/6,y=F+19+n/7;
            box(s,x,y,z,x,y,z+2,FRAME);
            box(s,x,y+4,z,x,y+4,z+2,BEAM);
            for(int side:new int[]{0,2})s.set(x,y+1+n%4,z+side,STRIPE);
            if(n%7==0)box(s,x,y+1,z+1,x,y+3,z+1,STEEL);
        }
        for(int x:new int[]{36,38})box(s,x,F+13,49,x,F+21,49,"chain");
        box(s,35,F+11,48,39,F+12,50,FRAME);
        box(s,36,F+12,49,38,F+14,49,"raw_iron_block");
        s.set(37,F+11,48,AMBER);
    }

    /** Nome visual do Cais antes de dobrar: apoios fora do tabuleiro do Atlas, vão livre de 7 por 5. */
    private static void returnGate(Sink s){
        for(int x:new int[]{54,64}){
            box(s,x,F-8,14,x,F+2,18,FRAME);
            box(s,x,F+3,15,x,F+8,17,STEEL);
            line(s,x,F-3,16,x+(x<59?2:-2),F-2,16,BEAM,0);
            s.set(x,F+4,14,AMBER);s.set(x,F+4,18,AMBER);
        }
        box(s,54,F+7,15,64,F+8,16,FRAME);
        for(int x=55;x<=63;x++)s.set(x,F+7,14,x%4==0?AMBER:x%2==1?STRIPE:BEAM);
        // O perfil do berço, largo no topo e com a parte inferior aberta, repete a boca da Doca.
        box(s,57,F+8,15,61,F+9,16,BEAM);
        s.set(59,F+9,14,AMBER);
    }

    private NexusMarketDock(){}
}
