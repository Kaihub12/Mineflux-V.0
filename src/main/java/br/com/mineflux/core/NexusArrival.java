package br.com.mineflux.core;

import java.util.HashSet;
import java.util.Map;
import static br.com.mineflux.core.NexusCandidate.*;

/** Plataforma de chegada: o primeiro quadro é aberto, com escolhas de caminho antes da Fenda. */
final class NexusArrival {
    private static final String STEEL="polished_deepslate", ARMOR="polished_blackstone_bricks",
            BRASS="waxed_cut_copper", AMBER="ochre_froglight", VIOLET="purple_terracotta";
    private static final double STANDING_EYE=1.62;

    static void build(Sink s){
        landing(s);
        northernIntake(s);
    }

    private static void landing(Sink s){
        // O patamar é um nó aberto em três direções, não uma porta escondida atrás do spawn.
        for(int z=21;z<=40;z++)for(int x=-8;x<=8;x++){
            if(!NexusPlan.contains(0,x,z,0))continue;
            int w=Math.abs(x);
            String floor=z<=29 ? (w==4?VIOLET:w<4?TILE:STEEL)
                    : (w==7 && (z==30||z==38)?AMBER:w>=7?ARMOR:Math.floorMod(z,4)==0?STEEL:TILE);
            s.set(x,F,z,floor);
        }
        // Flancos da bifurcação: entrada violeta para oeste, aço e âmbar para o terminal.
        for(int i=0;i<=8;i++){
            s.set(-5-i,F,32-i/2,i==0||i==6?PURPLE:"purple_terracotta");
            s.set(5+i,F,32-i/2,i==0||i==6?AMBER:BRASS);
        }
        // A borda atrás do primeiro spawn protege o vazio sem fechar as duas rotas laterais.
        for(int x=-6;x<=6;x++){
            s.set(x,F,40,ARMOR);
            s.set(x,F+1,40,x==0||Math.abs(x)==6?STEEL:ARMOR);
            if(Math.abs(x)==6)s.set(x,F+2,40,AMBER);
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
        for(int z=24;z<=37;z++)for(int x=-2;x<=2;x++)requireStand(world,x,z);
        for(int x=-5;x<=5;x++)requireStand(world,x,34);
        if(!world.containsKey(new P(0,F+54,-34)))
            throw new IllegalStateException("A tomada norte perdeu a silhueta");
        for(int h=2;h<=26;h++)if(world.containsKey(new P(0,F+h,-33)))
            throw new IllegalStateException("A tomada norte bloqueia a vista da praça");
        for(int x:new int[]{-5,0,5})validateView(world,x);
        validateArchiveView(world);
        System.out.println("Chegada validada: plataforma aberta, Fenda à frente e losango do Arquivo à esquerda.");
    }

    private static void validateArchiveView(Map<P,String> world){
        var spawn=HubLayout.SPAWN;
        var beacon=new P(NexusPlan.ARCHIVE_X+22,F+13,NexusPlan.ARCHIVE_Z);
        if(!"pearlescent_froglight".equals(world.get(beacon)))
            throw new IllegalStateException("Marco do Arquivo ausente");
        double ex=spawn.x()+.5,ey=spawn.y()+STANDING_EYE,ez=spawn.z()+.5;
        double dx=beacon.x()+.5-ex,dy=beacon.y()+.5-ey,dz=beacon.z()+.5-ez;
        double yaw=Math.toRadians(spawn.yaw());
        double depth=-Math.sin(yaw)*dx+Math.cos(yaw)*dz, left=Math.cos(yaw)*dx+Math.sin(yaw)*dz;
        if(depth<=0||left<=0||left>depth||Math.abs(dy)>depth*.65)
            throw new IllegalStateException("O losango não está à frente e à esquerda no primeiro quadro");
        for(int i=1;i<128;i++){
            double t=i/128.;
            var p=new P((int)Math.floor(ex+dx*t),(int)Math.floor(ey+dy*t),(int)Math.floor(ez+dz*t));
            if(p.equals(beacon))break;
            if(world.containsKey(p))throw new IllegalStateException("Vista do Arquivo ocluída em "+p);
        }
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

    private static void validateView(Map<P,String> world,int galleryX){
        var spawn=HubLayout.SPAWN;
        double ex=spawn.x()+.5+galleryX,ey=spawn.y()+STANDING_EYE,ez=spawn.z()+.5;
        // Spawn olha para norte tal qual a chegada do servidor. Nas duas bifurcações olha-se para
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
