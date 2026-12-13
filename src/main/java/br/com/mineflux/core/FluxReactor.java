package br.com.mineflux.core;

import java.util.*;
/** Static block architecture. No gameplay or Minecraft entity changes. */
public final class FluxReactor {
    static final int F=NexusCandidate.F;
    static final String DARK="deepslate_bricks", TILE="deepslate_tiles", TRIM="waxed_cut_copper", TEAL="waxed_oxidized_cut_copper", LIGHT="sea_lantern", AMETHYST="amethyst_block", PURPLE="purple_stained_glass", MAGENTA="magenta_stained_glass", BLACK="polished_blackstone_bricks";
    static void put(NexusCandidate.Sink s,int x,int y,int z,String m){s.set(x,F+y,z,m);}
    static void disc(NexusCandidate.Sink s,int y,int r,String m){NexusCandidate.disc(s,0,F+y,0,r,m);}
    static void ring(NexusCandidate.Sink s,int y,int r,String m){NexusCandidate.ring(s,0,F+y,0,r,m);}
    static void box(NexusCandidate.Sink s,int x,int y,int z,int X,int Y,int Z,String m){NexusCandidate.box(s,x,F+y,z,X,F+Y,Z,m);}
    // Two concentric promenades; lower level stays accessible from all five radial routes.
    static void plaza(NexusCandidate.Sink s){
        for(int x=-23;x<=23;x++)for(int z=-23;z<=23;z++){
            double r=Math.hypot(x,z);if(r>22.5)continue;
            if(r>=19.5){put(s,x,0,z,r>21.5?TRIM:TILE);if(r>20.5&&r<21.5&&Math.floorMod(x+z,5)==0)put(s,x,0,z,LIGHT);}
            else if(r>=12.5){
                double angle=Math.atan2(z,x);
                put(s,x,0,z,Math.abs(r-16)<.65?(Math.floorMod(x+z,3)==0?LIGHT:TEAL):
                    Math.abs(Math.sin(angle*8))<.12?TRIM:Math.floorMod(x+z,7)==0?BLACK:TILE);
            }
        }
        // Five radial conductors embedded in the floor, not barriers on the walkway.
        for(var a:NexusConnections.ISLANDS){if(a.x()==0&&a.z()==0)continue;double len=Math.hypot(a.x(),a.z()),ux=a.x()/len,uz=a.z()/len;
            for(int t=12;t<=29;t++)for(int w=-1;w<=1;w++){
                int x=(int)Math.round(ux*t-uz*w),z=(int)Math.round(uz*t+ux*w);
                put(s,x,0,z,w==0?(t%3==0?LIGHT:PURPLE):TRIM);
            }
        }
        disc(s,1,12,BLACK);disc(s,2,10,TILE);disc(s,3,8,TRIM);disc(s,4,6,BLACK);
        ring(s,1,12,TRIM);ring(s,2,10,LIGHT);ring(s,3,8,TEAL);ring(s,4,5,LIGHT);disc(s,4,3,PURPLE);
        // Accessible stepped dais, a central lower cap separated from the levitating crystal.
        for(int k=0;k<4;k++){double a=Math.PI/4+k*Math.PI/2;int x=(int)Math.round(9*Math.cos(a)),z=(int)Math.round(9*Math.sin(a));put(s,x,3,z,LIGHT);}
    }
    static void crystal(NexusCandidate.Sink s){
        for(int y=8;y<=35;y++){
            double t=y<=21?(y-8)/13.0:(35-y)/14.0;
            double r=.5+7.5*t;
            for(int x=-9;x<=9;x++)for(int z=-9;z<=9;z++){
                double shape=Math.max(Math.abs(x),Math.abs(z))+.48*Math.min(Math.abs(x),Math.abs(z));
                if(shape>r)continue;
                String m=shape>r-1.0?(Math.floorMod(x+z+y,5)==0?MAGENTA:
                    Math.floorMod(x-z+y,7)==0?"cyan_stained_glass":PURPLE):AMETHYST;
                if(shape>r-1.0&&y%6==0&&Math.floorMod(x+z,3)==0)m=LIGHT;
                if(Math.abs(x)<=1&&Math.abs(z)<=1&&y%4==0)m=LIGHT;
                put(s,x,y,z,m);
            }
        }
        // Detached shards outside the main gem; no entity animation assumed.
        for(int k=0;k<6;k++){
            double a=k*Math.PI/3+.23;int cx=(int)Math.round(11*Math.cos(a)),cz=(int)Math.round(11*Math.sin(a)),cy=17+(k%3)*4;
            for(int dy=-3;dy<=3;dy++)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(Math.abs(x)+Math.abs(z)+Math.abs(dy)<=3)put(s,cx+x,cy+dy,cz+z,dy%2==0?AMETHYST:PURPLE);
        }
    }
    // Continuous voxel ring in a tilted plane. Dense sampling fills diagonals.
    static void hoop(NexusCandidate.Sink s,double ax,double az,double tilt,int radius,int centerY){
        double ca=Math.cos(ax),sa=Math.sin(ax),ct=Math.cos(tilt),st=Math.sin(tilt);
        for(int i=0;i<1440;i++){
            double t=i*Math.PI*2/1440;
            for(int r=radius-1;r<=radius+1;r++)for(int thickness=-1;thickness<=1;thickness++){
                double u=r*Math.cos(t),v=r*Math.sin(t),x=u*ca-v*ct*sa,z=u*sa+v*ct*ca,y=v*st+thickness;
                String m=r==radius-1?(i/45%2==0?LIGHT:TEAL):r==radius+1?(i/90%2==0?TRIM:BLACK):TILE;
                put(s,(int)Math.round(x),(int)Math.round(centerY+y),(int)Math.round(z),m);
            }
        }
    }
    static void pylons(NexusCandidate.Sink s){
        for(int k=0;k<4;k++){
            double a=Math.PI/4+k*Math.PI/2;int x=(int)Math.round(16*Math.cos(a)),z=(int)Math.round(16*Math.sin(a));
            box(s,x-2,1,z-2,x+2,2,z+2,BLACK);box(s,x-1,3,z-1,x+1,12,z+1,DARK);
            for(int y=3;y<=12;y++){put(s,x+2,y,z,y%3==0?LIGHT:TRIM);put(s,x-2,y,z,y%3==0?LIGHT:TEAL);put(s,x,y,z+2,TRIM);put(s,x,y,z-2,TRIM);}
            box(s,x-2,13,z-2,x+2,13,z+2,TRIM);box(s,x-1,14,z-1,x+1,16,z+1,TEAL);put(s,x,17,z,LIGHT);
            // Inward angled arms attach near the lower gyroscope shell.
            int tx=(int)Math.round(13*Math.cos(a)),tz=(int)Math.round(13*Math.sin(a));
            NexusCandidate.line(s,x,F+14,z,tx,F+21,tz,TRIM,1);
        }
    }
    static void build(NexusCandidate.Sink s){plaza(s);crystal(s);pylons(s);hoop(s,0,0,Math.PI/2,19,21);}
    static void clearOldRotors(NexusCandidate.Sink s){hoop(s,Math.PI/2,0,Math.PI/2,19,21);hoop(s,Math.PI/4,0,Math.PI/7,17,21);}
    static void validate(Map<NexusCandidate.P,String> world){
        // No connection between crystal and pedestal along center; upper crown reaches +42.
        if(world.containsKey(new NexusCandidate.P(0,F+6,0))||world.containsKey(new NexusCandidate.P(0,F+7,0)))throw new IllegalStateException("Cristal sem suspensão");
        if(!AMETHYST.equals(world.get(new NexusCandidate.P(0,F+21,0))))throw new IllegalStateException("Núcleo ausente");
        int max=world.keySet().stream().filter(p->Math.hypot(p.x(),p.z())<=23).mapToInt(NexusCandidate.P::y).max().orElseThrow();
        if(max!=F+42)throw new IllegalStateException("Altura do reator: "+max);
        for(var a:NexusConnections.ISLANDS){if(a.x()==0&&a.z()==0)continue;double len=Math.hypot(a.x(),a.z());int x=(int)Math.round(a.x()/len*25),z=(int)Math.round(a.z()/len*25);if(!NexusConnections.stand(world,new NexusCandidate.P(x,F+1,z)))throw new IllegalStateException("Acesso radial bloqueado");}
        System.out.println("Reator validado: altura 42 blocos, núcleo suspenso, cinco acessos radiais livres.");
    }
}
