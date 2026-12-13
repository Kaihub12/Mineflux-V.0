package br.com.mineflux.core;

import java.util.*;
/** Physical target range. All target blocks remain solid; individual drill state is transient. */
public final class TrainingArena {
    public static final int X=-17,Y=HubLayout.FLOOR+1,Z=20;
    public static int target(int x,int y,int z){
        return z==Z&&x>=X&&x<X+TrainingSession.WIDTH&&y>=Y&&y<Y+TrainingSession.HEIGHT
                ?(y-Y)*TrainingSession.WIDTH+x-X:-1;
    }
    public static int x(int index){return X+index%TrainingSession.WIDTH;}
    public static int y(int index){return Y+index/TrainingSession.WIDTH;}
    public static boolean nearby(double x,double y,double z){
        return x>=X-4&&x<=X+TrainingSession.WIDTH+4&&y>=Y-1&&y<=Y+7&&z>=Z-5&&z<=Z+4;
    }
    public enum Control { GEAR,RANK,CARD,MODE,REFILL }
    public static int controlX(Control c){return X+1+c.ordinal();}
    public static int controlZ(){return Z-3;}
    static void build(NexusCandidate.Sink s){
        int f=HubLayout.FLOOR;
        for(int x=X-1;x<=X+TrainingSession.WIDTH;x++){
            s.set(x,f,Z-2,"polished_blackstone_bricks");s.set(x,f,Z-1,"waxed_cut_copper");
            s.set(x,f+6,Z,"waxed_cut_copper");s.set(x,f+7,Z,"sea_lantern");
        }
        for(int i=0;i<TrainingSession.COUNT;i++)s.set(x(i),y(i),Z,"target");
        for(int x:new int[]{X-1,X+TrainingSession.WIDTH})for(int yy=f+1;yy<=f+5;yy++)s.set(x,yy,Z,"polished_deepslate");
        String[] blocks={"iron_block","gold_block","amethyst_block","redstone_block","emerald_block"};
        for(var c:Control.values())s.set(controlX(c),f,controlZ(),blocks[c.ordinal()]);
    }
    // Reuse the former target range as a small open observation garden.
    static void garden(NexusCandidate.Sink s){
        int f=HubLayout.FLOOR;
        for(int x=X-1;x<=X+TrainingSession.WIDTH;x++){
            s.set(x,f,Z-2,"polished_deepslate");
            s.set(x,f,Z-1,"polished_blackstone_bricks");
            s.set(x,f,Z,"polished_deepslate");
        }
        for(int x:new int[]{X-1,X+TrainingSession.WIDTH}){
            s.set(x,f+1,Z,"polished_blackstone");
            s.set(x,f+2,Z,"amethyst_block");
            s.set(x,f+3,Z,"sea_lantern");
        }
        for(int x=X+1;x<X+TrainingSession.WIDTH;x+=2)s.set(x,f,Z-1,"sea_lantern");
        for(var c:Control.values())s.set(controlX(c),f,controlZ(),"polished_deepslate");
    }
    static void validate(Map<NexusCandidate.P,String> world,Set<NexusCandidate.P> reachable){
        for(int i=0;i<TrainingSession.COUNT;i++){
            if(!"target".equals(world.get(new NexusCandidate.P(x(i),y(i),Z))))throw new IllegalStateException("Alvo ausente "+i);
            if(!reachable.contains(new NexusCandidate.P(x(i),Y,Z-1)))throw new IllegalStateException("Alvo sem acesso "+i);
        }
    }
    private TrainingArena(){}
}
