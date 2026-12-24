package br.com.mineflux.trial.world;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Disposable real-server geometry audit. No production map or human player inputs. */
public final class TrialWorldAudit {
    public static final String DIGEST="19be6419cea2bcf26ed387da03d1de9944e4f9e0e8bc753a7efc64890ad3bbde";
    static void require(boolean v,String s){if(!v)throw new IllegalStateException("trial world audit "+s);}
    private static String id(ServerLevel l,BlockPos p){return BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).toString();}
    public static void verify(ServerLevel l)throws Exception{
        require(TrialWorld.isReady(l)&&TrialPlan.get().digest().equals(DIGEST),"not ready/fingerprint");
        Map<BlockPos,String> expected=new HashMap<>();
        try(var in=TrialWorldAudit.class.getResourceAsStream("/data/mineflux/trial/voxels.tsv")){
            require(in!=null,"packaged plan");
            for(String row:new String(in.readAllBytes(),StandardCharsets.UTF_8).split("\\R")){
                if(row.isBlank())continue;var p=row.split("\\t",4);
                var pos=new BlockPos(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));
                require(expected.put(pos,"minecraft:"+p[3])==null,"duplicate plan voxel");
            }
        }
        require(expected.size()==6856,"approved authored count");
        int nonAirTotal=0;
        // This test intentionally loads chunks synchronously AFTER READY to independently inspect actual state.
        // Not the production tick path. All actual section counts must equal the expected rectangle.
        for(int cx=0;cx<2;cx++)for(int cz=0;cz<4;cz++){
            var c=l.getChunk(cx,cz);
            require(c.getBlockEntitiesPos().isEmpty(),"unexpected block entity "+cx+":"+cz);
            int[] n={0};
            for(var s:c.getSections())if(!s.hasOnlyAir())s.getStates().count((state,count)->{if(!state.isAir())n[0]+=count;});
            nonAirTotal+=n[0];
        }
        require(nonAirTotal==6856,"world contains unplanned nonair material");
        for(var e:expected.entrySet())require(id(l,e.getKey()).equals(e.getValue()),"registry/state "+e.getKey());
        Set<BlockPos> walk=new HashSet<>();
        int safe=0;
        for(int x=0;x<32;x++)for(int z=0;z<64;z++){
            var ground=new BlockPos(x,64,z);var feet=ground.above();
            if(!expected.containsKey(ground)||expected.containsKey(feet)||expected.containsKey(feet.above())||expected.containsKey(feet.above(2)))continue;
            require(l.getBlockState(ground).isFaceSturdy(l,ground,Direction.UP)&&l.getBlockState(ground).getFluidState().isEmpty(),"support "+ground);
            require(l.isEmptyBlock(feet)&&l.isEmptyBlock(feet.above())&&l.isEmptyBlock(feet.above(2)),"actual headroom "+feet);
            double px=x+.5,pz=z+.5;
            require(l.noCollision(new AABB(px-.3,65,pz-.3,px+.3,66.8,pz+.3)),"player body collision "+feet);
            walk.add(feet);safe++;
        }
        var entry=new BlockPos(15,65,4);var q=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();
        require(walk.contains(entry),"entry not on supported floor");q.add(entry);seen.add(entry);
        while(!q.isEmpty()){
            var here=q.removeFirst();
            for(var dir:List.of(Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST)){
                var p=here.relative(dir);if(walk.contains(p)&&seen.add(p))q.add(p);
            }
        }
        require(seen.equals(walk)&&safe==1667,"actual flat-floor reachability "+safe+"/"+seen.size());
        int[][] targets={{15,7},{7,16},{23,16},{15,23},{7,31},{23,31},{7,37},{23,37},{15,41},
            {7,49},{7,55},{23,49},{23,55},{15,60}};
        var probe=new FakePlayer(l,new com.mojang.authlib.GameProfile(UUID.fromString("de6c9d0a-53a0-447b-8b00-000000000053"),"TrialGeometryQA"));
        int rays=0;
        require(TrialWorld.safeLanding(l,probe,entry)&&TrialWorld.safeLanding(l,probe,new BlockPos(15,65,60)),"entry/exit landing");
        require(!TrialWorld.safeLanding(l,probe,new BlockPos(0,65,0))&&!TrialWorld.safeLanding(l,probe,new BlockPos(-1,65,4)),"unsafe landing allowed");
        for(var t:targets){
            var b=new BlockPos(t[0],64,t[1]);
            require(TrialPlan.isAction(b,Direction.UP)&&!TrialPlan.isAction(b,Direction.NORTH)&&!TrialPlan.isAction(b.above(),Direction.UP),"action face/height "+b);
            for(var stand:List.of(b.offset(0,1,1),b.offset(1,1,0))){
                require(seen.contains(stand)&&TrialWorld.safeLanding(l,probe,stand),"action approach "+stand);
                probe.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
                var eye=probe.getEyePosition();var hitAt=b.getCenter().add(0,.49,0);
                require(eye.distanceToSqr(hitAt)<=20.25,"reachable real outline "+b);
                var hit=l.clip(new ClipContext(eye,hitAt,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,probe));
                require(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(b)&&hit.getDirection()==Direction.UP,"real outline blocked "+b+" from "+stand);
                rays++;
            }
        }
        require(rays==28&&TrialPlan.actions().size()==14,"complete physical action matrix");
        System.out.println("TRIAL_WORLD_AUDIT_OK "+expected.size()+" physical blocks, "+safe+" connected AABBs, "+rays+" real raycasts");
    }
    private TrialWorldAudit(){}
}
