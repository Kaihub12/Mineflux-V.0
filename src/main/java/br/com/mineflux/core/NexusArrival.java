package br.com.mineflux.core;

import java.util.HashSet;
import java.util.Map;
import static br.com.mineflux.core.NexusCandidate.*;

/** Limiar do Nexus, entre o túnel de serviço, os mirantes e a praça da Fenda. */
final class NexusArrival {
    private static final String STEEL="polished_deepslate", ARMOR="polished_blackstone_bricks",
            BRASS="waxed_cut_copper", AMBER="ochre_froglight", VIOLET="purple_terracotta";
    private static final double STANDING_EYE=1.62;

    static void build(Sink s){
        southernPassage(s);
        plazaThreshold(s);
        northernIntake(s);
    }

    private static void southernPassage(Sink s){
        for(int z=31;z<=45;z++){
            int soffit=z>=39?7:z>=35?9:12;
            for(int x=-3;x<=3;x++)
                s.set(x,F,z,Math.abs(x)==3?BRASS:Math.abs(x)==2&&z%5==1?AMBER:(z%4==2?STEEL:TILE));
            // Passagem baixa na retaguarda e boca mais alta na saída: a praça aparece em etapas.
            for(int x=-5;x<=5;x++){
                int side=Math.abs(x);
                if(side>=4 || z%4<=1 || z==31 || z==45)
                    s.set(x,F+soffit+(side<=2?1:0),z,side==4?BRASS:ARMOR);
            }
            if(z!=31 && z!=35 && z!=39 && z!=45)continue;
            for(int sign:new int[]{-1,1}){
                int edge=5*sign;
                box(s,4*sign,F-7,z-1,6*sign,F+2,z+1,ARMOR);
                box(s,edge,F+3,z,6*sign,F+soffit,z,STEEL);
                s.set(edge,F+3,z-1,AMBER);
                for(int h=5;h<soffit;h+=3)s.set(edge,F+h,z,BRASS);
            }
        }
    }

    private static void plazaThreshold(Sink s){
        // Soleira escura abre em leque. Dois trilhos violetas apontam para o cristal,
        // enquanto os frisos âmbar continuam no sentido contrário, até o mercado.
        for(int z=13;z<=30;z++){
            for(int x=-4;x<=4;x++){
                int w=Math.abs(x);
                if(w==4 && z<=20)continue; // junta permanece visível na praça do reator
                int rail=z<23?1+(z-13)/7:3;
                String floor=w==rail ? (z<23?VIOLET:((z-23)%5==0?AMBER:BRASS))
                        : z%4==0&&w<rail?STEEL : (w>=3?ARMOR:TILE);
                if(x==-1&&z==23)continue; // bloco da descoberta original, ao lado do guia
                s.set(x,F,z,floor);
            }
        }
        for(int side:new int[]{-1,1}){
            // Alcovas sem degraus: viga lateral e guarda posterior, abertas para a Fenda.
            for(int z=19;z<=25;z++){
                for(int u=5;u<=11;u++){
                    if(u<=7&&z<22)continue; // junta lateral do passeio preservada
                    s.set(side*u,F,z,u==11?BRASS:z==22?STEEL:TILE);
                }
                int edge=12*side;
                s.set(edge,F,z,ARMOR);
                s.set(edge,F+1,z,z==20 || z==25?STEEL:ARMOR);
                if(z==20||z==25)s.set(edge,F+2,z,AMBER);
            }
            for(int u=8;u<=12;u++){
                s.set(side*u,F,26,ARMOR);
                s.set(side*u,F+1,26,u==8||u==12?STEEL:ARMOR);
            }
            for(int u=9;u<=11;u++)s.set(side*u,F,21,VIOLET);
        }
    }

    private static void northernIntake(Sink s){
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
        for(int z=30;z<=45;z++)for(int x=-3;x<=3;x++){
            if(!NexusConnections.stand(world,new P(x,F+1,z)))
                throw new IllegalStateException("Ponte sul interrompida em "+x+","+z);
            for(int h=3;h<=6;h++)if(world.containsKey(new P(x,F+h,z)))
                throw new IllegalStateException("Pé-direito da entrada encoberto em "+x+","+z);
        }
        for(int z=14;z<=29;z++)for(int x=-2;x<=2;x++)
            requireStand(world,x,z);
        for(int side:new int[]{-1,1})for(int u=2;u<=10;u++)for(int z=22;z<=24;z++)
            requireStand(world,u*side,z);

        if(!world.containsKey(new P(0,F+54,-34)))
            throw new IllegalStateException("A tomada norte perdeu a silhueta");
        for(int h=2;h<=26;h++)if(world.containsKey(new P(0,F+h,-33)))
            throw new IllegalStateException("A tomada norte bloqueia a vista da praça");
        validateReveal(world);
        for(int x:new int[]{-9,0,9})validateView(world,x);
        System.out.println("Chegada validada: passagem sul, dois mirantes e Fenda enquadrada a partir da altura dos olhos.");
    }

    private static void requireStand(Map<P,String> world,int x,int z){
        if(!NexusConnections.stand(world,new P(x,F+1,z)))
            throw new IllegalStateException("Percurso de chegada bloqueado em "+x+","+z);
    }

    private record Sample(float x,float y,float z){}

    private static HashSet<Sample> frame(int tick){
        var samples=new HashSet<Sample>();
        LivingCore.draw(tick,(x,y,z,color)->samples.add(new Sample(x,y,z)));
        return samples;
    }

    private static void validateReveal(Map<P,String> world){
        double ey=HubLayout.SPAWN.y()+STANDING_EYE;
        for(int tick=0;tick<LivingCore.PERIOD;tick+=LivingCore.PERIOD/4){
            int behind=0,atMouth=0;
            for(var p:frame(tick)){
                if(openRay(world,.5,ey,55.5,p.x-.5,p.y-ey,p.z-55.5))behind++;
                if(openRay(world,.5,ey,45.5,p.x-.5,p.y-ey,p.z-45.5))atMouth++;
            }
            // Com cabeça erguida, a parte alta era velada atrás da passagem e reaparece na boca.
            if(behind<24 || atMouth-behind<12)
                throw new IllegalStateException("A passagem perdeu a revelação da Fenda: "+behind+" -> "+atMouth);
        }
    }

    private static void validateView(Map<P,String> world,int galleryX){
        var spawn=HubLayout.SPAWN;
        double ex=spawn.x()+.5+galleryX,ey=spawn.y()+STANDING_EYE,ez=spawn.z()+.5;
        // Spawn olha para norte tal qual a chegada do servidor. Nos mirantes olha-se para
        // o extrator. Cone de referência conservador; não pretende imitar o FOV ajustável.
        double yaw=galleryX==0?Math.toRadians(spawn.yaw()):Math.atan2(galleryX,-spawn.z());
        double sin=Math.sin(yaw),cos=Math.cos(yaw);
        for(int tick=0;tick<LivingCore.PERIOD;tick+=LivingCore.PERIOD/4){
            double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
            int inside=0,visible=0;
            for(var p:frame(tick)){
                double dx=p.x-ex,dy=p.y-ey,dz=p.z-ez;
                double depth=-sin*dx+cos*dz,span=cos*dx+sin*dz;
                if(depth<=0||Math.abs(span)>depth*.60||Math.abs(dy)>depth*.50)continue;
                inside++;
                if(!openRay(world,ex,ey,ez,dx,dy,dz))continue;
                visible++;
                low=Math.min(low,p.y);high=Math.max(high,p.y);
            }
            if(visible<24||visible*10<inside*9||high-low<4.5)
                throw new IllegalStateException("Fenda fora da janela de chegada x="+galleryX+" tick="+tick+": "+visible+"/"+inside);
        }
    }

    private static boolean openRay(Map<P,String> world,double ex,double ey,double ez,double dx,double dy,double dz){
        for(int i=1;i<=96;i++){
            double u=i/96.;
            var q=new P((int)Math.floor(ex+dx*u),(int)Math.floor(ey+dy*u),(int)Math.floor(ez+dz*u));
            if(world.containsKey(q))return false;
        }
        return true;
    }

    private NexusArrival(){}
}
