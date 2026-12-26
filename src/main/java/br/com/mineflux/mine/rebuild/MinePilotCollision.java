package br.com.mineflux.mine.rebuild;
import br.com.mineflux.core.mapdraft.MinePilotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.phys.AABB;

/** Physical registry collision oracle. Not a human controls or movement simulation. */
public final class MinePilotCollision {
    private static final double HALF=.299,HEIGHT=1.8,EPS=1e-5;
    private MinePilotCollision(){}
    private static boolean loaded(ServerLevel l,BlockPos p){return l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    private static boolean inside(MinePilotPlan p,MinePilotLayout.Foot f){
        var b=p.manifest().playerBounds();
        return f.x()>=b.xMin()&&f.x()<=b.xMax()&&f.y()>=b.yMin()&&f.y()+HEIGHT<=b.yMax()&&f.z()>=b.zMin()&&f.z()<=b.zMax();
    }
    private static AABB body(MinePilotPlan p,MinePilotLayout.Foot f,double y){
        double x=p.lease().chamberX()+f.x()+.5,z=f.z()+.5;
        return new AABB(x-HALF,y+EPS,z-HALF,x+HALF,y+HEIGHT,z+HALF);
    }
    public static boolean clear(ServerLevel l,MinePilotPlan p,MinePilotLayout.Foot f){
        if(!l.dimension().equals(MinePilotLease.LEVEL)||!inside(p,f))return false;
        var pos=BlockPos.containing(p.lease().chamberX()+f.x()+.5,f.y(),f.z()+.5);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(!loaded(l,pos.offset(x,0,z)))return false;
        return l.noCollision(body(p,f,f.y()));
    }
    public static boolean safeFoot(ServerLevel l,MinePilotPlan p,MinePilotLayout.Foot f){
        if(!clear(l,p,f))return false;
        var base=BlockPos.containing(p.lease().chamberX()+f.x()+.5,f.y()-EPS,f.z()+.5);
        if(!loaded(l,base)||!l.getFluidState(base).isEmpty())return false;
        double plane=f.y()-base.getY();
        for(AABB b:l.getBlockState(base).getCollisionShape(l,base).toAabbs())
            if(Math.abs(b.maxY-plane)<EPS&&b.minX<=.5-HALF+EPS&&b.maxX>=.5+HALF-EPS
                &&b.minZ<=.5-HALF+EPS&&b.maxZ>=.5+HALF-EPS)return true;
        return false;
    }
    public static boolean ladder(ServerLevel l,MinePilotPlan p,int x,int y,int z,String facing){
        if(!clear(l,p,new MinePilotLayout.Foot(x,y*2,z)))return false;
        var pos=new BlockPos(p.lease().chamberX()+x,y,z);var state=l.getBlockState(pos);
        if(!(state.getBlock() instanceof LadderBlock))return false;
        var dir=state.getValue(LadderBlock.FACING);
        var backing=pos.relative(dir.getOpposite());
        return dir.getName().equals(facing)&&loaded(l,backing)&&state.canSurvive(l,pos)&&l.getBlockState(backing).isFaceSturdy(l,backing,dir);
    }
    public static boolean backedHatch(ServerLevel l,MinePilotPlan p,MinePilotLayout.Hatch h){
        if(!safeFoot(l,p,h.base())||!safeFoot(l,p,h.approach())||!clear(l,p,h.top()))return false;
        for(int y=(int)h.base().y();y<(int)h.top().y();y++)if(!ladder(l,p,h.base().x(),y,h.base().z(),h.facing()))return false;
        return true;
    }
    /** Adjacent half-step, actual endpoint support and swept body at higher landing height. */
    public static boolean step(ServerLevel l,MinePilotPlan p,MinePilotLayout.Foot a,MinePilotLayout.Foot b){
        if(Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z())!=1||Math.abs(a.feet2()-b.feet2())>1||!safeFoot(l,p,a)||!safeFoot(l,p,b))return false;
        double y=Math.max(a.y(),b.y());var u=body(p,a,y);var v=body(p,b,y);
        return l.noCollision(new AABB(Math.min(u.minX,v.minX),y+EPS,Math.min(u.minZ,v.minZ),Math.max(u.maxX,v.maxX),y+HEIGHT,Math.max(u.maxZ,v.maxZ)));
    }
}
