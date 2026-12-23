package br.com.mineflux.core;

/** Indicações locais; a distância é ao próximo ponto, não a duração ou a rota completa. */
public final class MineWayfinding {
    private static final int DECK = MineLayout.FLOOR + 1;
    private static final int RIM = MineLayout.PIT + 2;
    private static final double PIT_EDGE = MineLayout.PIT + .5;

    public enum Target { EXIT, EXIT_RIM, EXIT_LADDER, VEIN, SAMPLE }
    public enum Direction { FRONT, FRONT_RIGHT, RIGHT, BACK_RIGHT, BACK, BACK_LEFT, LEFT, FRONT_LEFT,
        UP, DOWN, NEAR }
    public record Point(double x, double y, double z) {}
    public record Marker(Target target, Direction direction, int blocks, Point next, int minY, int maxY) {}
    private static final Direction[] COMPASS = {Direction.FRONT, Direction.FRONT_RIGHT, Direction.RIGHT,
            Direction.BACK_RIGHT, Direction.BACK, Direction.BACK_LEFT, Direction.LEFT, Direction.FRONT_LEFT};

    public static Marker resolve(int chamberX, boolean extract, int veinZone, int sample,
                                 double x, double y, double z, float yaw) {
        return resolve(-1,chamberX,extract,veinZone,sample,x,y,z,yaw);
    }

    public static Marker resolve(int mineId,int chamberX, boolean extract,int veinZone,int sample,
                                 double x,double y,double z,float yaw) {
        if(chamberX==Integer.MIN_VALUE||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                ||!Float.isFinite(yaw))return null;
        var from=new Point(x,y,z);
        double cx=chamberX+.5, cz=.5, lx=x-cx, lz=z-cz;
        if(Math.abs(lx)>MineLayout.ROOM+1||Math.abs(lz)>MineLayout.ROOM+1
                ||y<MineLayout.FLOOR-MineLayout.DEPTH||y>MineLayout.CEIL+2)return null;
        if(extract){
            var next=MineWorkfaces.ladderExit(mineId,(int)Math.floor(x)-chamberX,(int)Math.floor(z),y);
            if(next!=null){
                double tx=cx+next.x(),tz=cz+next.z();
                boolean aligned=Math.hypot(tx-x,tz-z)<=.34;
                if(aligned && MineWorkfaces.onHatch(mineId,next.x(),next.z()))return new Marker(Target.EXIT_LADDER,Direction.UP,(int)Math.ceil(DECK-y),new Point(x,DECK,z),0,0);
                return measure(Target.EXIT_LADDER,from,new Point(tx,y,tz),yaw,0,0);
            }
            if(y>=DECK){
                var deck=MineWorkfaces.deckExit(mineId,(int)Math.floor(x)-chamberX,(int)Math.floor(z));
                if(deck!=null){
                    var target=deck.z()==MineLayout.ROOM-2 && Math.abs(deck.x())<=1?Target.EXIT:Target.EXIT_RIM;
                    return measure(target,from,new Point(cx+deck.x(),DECK,cz+deck.z()),yaw,0,0);
                }
            }
            return exit(from,yaw,cx,cz,lx,lz);
        }
        if(veinZone>=0&&veinZone<4){
            int localX=(int)Math.floor(x)-chamberX, localZ=(int)Math.floor(z);
            var next=MineDynamics.zoneAt(localX,localZ)==veinZone?from
                    :new Point(cx+MineDynamics.zoneCenterX(veinZone),y,cz+MineDynamics.zoneCenterZ(veinZone));
            return measure(Target.VEIN,from,next,yaw,0,0);
        }
        if(StrataSample.active(sample)&&!StrataSample.complete(sample))return strata(from,yaw,sample);
        return null;
    }

    private static Marker exit(Point from,float yaw,double cx,double cz,double lx,double lz){
        double y=from.y();
        if(y<DECK){
            // Alvo horizontal até entrar na coluna da escada; aí a mesma indicação manda subir.
            int ladderZ=lz<0?-MineLayout.PIT:MineLayout.PIT;
            double z=cz+ladderZ;
            if(Math.hypot(lx,from.z()-z)<=.7)
                return measure(Target.EXIT_LADDER,from,new Point(from.x(),DECK,from.z()),yaw,0,0);
            return measure(Target.EXIT_LADDER,from,new Point(cx,y,z),yaw,0,0);
        }
        if(lz>=PIT_EDGE){
            // O gatilho cobre os três blocos do centro da faixa sul.
            double exitX=cx+Math.clamp(Math.round(lx),-1,1);
            return measure(Target.EXIT,from,new Point(exitX,DECK,cz+MineLayout.ROOM-2),yaw,0,0);
        }
        int side=lx<0?-1:1;
        Point next;
        if(Math.abs(lx)>=PIT_EDGE){
            next=new Point(cx+side*RIM,DECK,cz+RIM);
        } else if(lz<=-PIT_EDGE){
            next=new Point(cx+side*RIM,DECK,cz-RIM);
        } else if(Math.abs(lx)>Math.abs(lz)){
            // Quem está sobre minério ainda íntegro procura a borda próxima, não atravessa o poço.
            next=new Point(cx+side*RIM,DECK,from.z());
        } else {
            next=new Point(from.x(),DECK,cz+(lz<0?-RIM:RIM));
        }
        return measure(Target.EXIT_RIM,from,next,yaw,0,0);
    }

    private static Marker strata(Point from,float yaw,int sample){
        int y=(int)Math.floor(from.y()), best=Integer.MAX_VALUE, bestY=y, minY=y, maxY=y;
        for(int band=0;band<3;band++) {
            if((sample&(1<<band))!=0)continue;
            int high=MineLayout.FLOOR-(band*MineLayout.DEPTH+2)/3;
            int low=MineLayout.FLOOR-((band+1)*MineLayout.DEPTH+2)/3+1;
            int nearest=Math.clamp(y,low,high), gap=Math.abs(y-nearest);
            if(gap<best){best=gap;bestY=nearest;minY=low;maxY=high;}
        }
        // A Amostra exige um minério dentro da faixa; não há coordenada de minério prometida.
        var next=best==0?from:new Point(from.x(),from.y()+bestY-y,from.z());
        return measure(Target.SAMPLE,from,next,yaw,minY,maxY);
    }

    private static Marker measure(Target target,Point from,Point to,float yaw,int minY,int maxY){
        double dx=to.x()-from.x(), dy=to.y()-from.y(), dz=to.z()-from.z();
        double horizontal=Math.hypot(dx,dz);
        if(horizontal<=.36){
            var direction=dy>.36?Direction.UP:dy<-.36?Direction.DOWN:Direction.NEAR;
            int distance=direction==Direction.NEAR?0:(int)Math.ceil(Math.abs(dy));
            return new Marker(target,direction,distance,to,minY,maxY);
        }
        double angle=Math.toRadians(yaw), s=Math.sin(angle), c=Math.cos(angle);
        double front=-s*dx+c*dz, right=-c*dx-s*dz;
        int octant=(int)Math.round(Math.atan2(right,front)/(Math.PI/4));
        return new Marker(target,COMPASS[Math.floorMod(octant,8)],(int)Math.ceil(horizontal),to,minY,maxY);
    }

    private MineWayfinding() {}
}
