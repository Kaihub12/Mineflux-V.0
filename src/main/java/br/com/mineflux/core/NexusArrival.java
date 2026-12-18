package br.com.mineflux.core;

import java.util.Map;
import static br.com.mineflux.core.NexusCandidate.*;

/** Sala de chegada da ponte sul e tomada norte, enquadrando o reator sem ocupar sua praça. */
final class NexusArrival {
    private static final String STEEL="polished_deepslate", ARMOR="polished_blackstone_bricks",
            BRASS="waxed_cut_copper", AMBER="ochre_froglight";

    static void build(Sink s){
        for(int z=31;z<=45;z++){
            // Travessas embutidas no tabuleiro: o miolo do caminho não tem degraus nem blocos altos.
            for(int x=-3;x<=3;x++){
                int w=Math.abs(x);
                s.set(x,F,z,w==3?BRASS:w==2&&z%5==1?AMBER:z%4==2?STEEL:TILE);
            }
            // Longarinas de teto com janelas abertas em direção ao Nexus.
            for(int x:new int[]{-6,-4,4,6})s.set(x,F+17,z,x%3==0?ARMOR:BRASS);
            if((z-31)%7!=0)continue;
            for(int sign:new int[]{-1,1}){
                int x=5*sign;
                box(s,x-sign,F-10,z-1,x+sign,F+2,z+1,ARMOR);
                box(s,x,F+3,z,x+sign,F+16,z,STEEL);
                line(s,x,F+10,z,3*sign,F+17,z,BRASS,0);
                s.set(x,F+7,z,AMBER);
            }
            box(s,-6,F+18,z-1,6,F+19,z+1,ARMOR);
            for(int x=-4;x<=4;x++)s.set(x,F+18,z,Math.abs(x)==3?AMBER:BRASS);
        }

        // Tomada simétrica norte: a pedra externa apoia ombreiras, e a faixa baixa do céu fica livre.
        for(int sign:new int[]{-1,1}){
            int x=20*sign;
            box(s,x-sign*2,F-14,-36,x+sign*2,F+29,-32,ARMOR);
            for(int h=3;h<=30;h+=9)box(s,x-sign*2,F+h,-32,x+sign*2,F+h,-31,STEEL);
            line(s,x,F+27,-34,12*sign,F+43,-34,STEEL,1);
            line(s,x+sign,F+30,-33,12*sign,F+46,-33,ARMOR,1);
            line(s,x+sign,F+32,-32,12*sign,F+47,-32,BRASS,0);
            box(s,11*sign,F+33,-36,13*sign,F+48,-32,ARMOR);
            line(s,11*sign,F+44,-33,6*sign,F+52,-33,BRASS,0);
            line(s,12*sign,F+45,-34,6*sign,F+51,-34,STEEL,1);
            s.set(x,F+29,-31,AMBER);
            s.set(12*sign,F+44,-31,AMBER);
        }
        box(s,-6,F+51,-35,6,F+53,-32,ARMOR);
        box(s,-5,F+54,-34,5,F+54,-33,BRASS);
        box(s,-2,F+49,-34,2,F+50,-33,STEEL);
        s.set(0,F+49,-32,AMBER);
    }

    static void validate(Map<P,String> world){
        for(int z=31;z<=45;z++)for(int x=-3;x<=3;x++){
            if(!NexusConnections.stand(world,new P(x,F+1,z)))
                throw new IllegalStateException("Ponte sul interrompida em "+x+","+z);
            for(int h=3;h<=9;h++)if(world.containsKey(new P(x,F+h,z)))
                throw new IllegalStateException("Pé-direito da entrada encoberto em "+x+","+z);
        }
        if(!world.containsKey(new P(0,F+54,-34)))
            throw new IllegalStateException("A tomada norte perdeu a silhueta");
        for(int h=2;h<=26;h++)if(world.containsKey(new P(0,F+h,-33)))
            throw new IllegalStateException("A tomada norte bloqueia a vista da praça");
    }

    private NexusArrival(){}
}
