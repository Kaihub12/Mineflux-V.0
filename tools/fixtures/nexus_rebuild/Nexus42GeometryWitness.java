package br.com.mineflux.hub.rebuild;

import br.com.mineflux.core.*;
import br.com.mineflux.core.world.NexusWorldContract;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Opt-in DISPOSABLE NeoForge server fixture; overlay into test-only checkout.
 * Called by Sol's guarded harness, never registered in production.
 * `prepared` requires server registry loaded; `verifyLive` after all sectors staged
 * and durable, once immediate and again after true server ticks/restart. This fixture
 * verifies real BlockStates, vanilla shape updates, Actual BlockHitResult, feet/body.
 * Temporarily loads only new-dimension chunks for independent test audit; runtime
 * adapter never synchronously requests chunks.
 */
public final class Nexus42GeometryWitness{
    static final String DIGEST="1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f";
    private static void require(boolean b,String text){if(!b)throw new IllegalStateException("NEXUS42_GEOMETRY_WITNESS "+text);}
    public static void prepared(Nexus42GeometryAdapter.PlanData plan){
        require(plan.planIdentity().digest().equals(DIGEST)&&plan.blockCount()==244208&&plan.sectorCount()==110,"identity");
        require(NexusWorldContract.digest(plan.normalizedDigest()),"normalized state identity");
        int total=0,leaves=0,walls=0,signs=0;
        Set<BlockPos> seen=new HashSet<>();
        for(int i=0;i<plan.sectorCount();i++){
            var sector=plan.sector(i);require(plan.chunkAt(i).equals(sector.chunk()),"chunk ordering");
            if(i>0){var prev=plan.chunkAt(i-1);var here=plan.chunkAt(i);
                require(prev.x<here.x||prev.x==here.x&&prev.z<here.z,"deterministic sector order");}
            for(var cell:sector.cells()){
                total++;var pos=cell.pos();var state=cell.state();
                require(seen.add(pos),"duplicate position");
                require(state.equals(plan.expectedAt(pos))&&!state.isAir()&&!state.is(Blocks.GRASS_BLOCK)&&state.getFluidState().isEmpty(),"stable expected state");
                if(state.getBlock() instanceof LeavesBlock){
                    require(state.getValue(LeavesBlock.PERSISTENT),"persistent foliage");
                    require(state.getValue(LeavesBlock.DISTANCE)>=1&&state.getValue(LeavesBlock.DISTANCE)<=7,"leaf distance");
                    leaves++;
                }
                if(state.getBlock() instanceof WallBlock)walls++;
                if(state.getBlock() instanceof WallSignBlock){require(cell.signKey()!=null,"sign metadata");signs++;}
            }
        }
        require(total==244208&&leaves>9000&&walls==1352&&signs==8,"complete fixture counts");
        System.out.println("NEXUS42_REGISTRY_PREFLIGHT_OK "+total+" cells "+leaves+" leaves "+walls+" walls "+signs+" signs normalized "+plan.normalizedDigest());
    }
    /** Actual game world audit. Do not call against a user's save. */
    public static void verifyLive(ServerLevel l,Nexus42GeometryAdapter.PlanData plan){
        require(l!=null&&l.getServer().isSameThread()&&l.dimension().location().toString().equals(NexusWorldContract.NEXUS)
                &&l.players().isEmpty(),"disposable new-dimension server-thread witness");
        // Require caller's disposable marker alongside the server world folder; no test
        // fixture can attach to production merely because the dimension name matches.
        var root=l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
        var marker=System.getenv("MINEFLUX_NEXUS42_GEOMETRY_WORLD");
        require(marker!=null,"missing explicit disposable world opt-in");
        var expected=java.nio.file.Path.of(marker).toAbsolutePath().normalize();
        require(root.equals(expected)&&java.nio.file.Files.isRegularFile(root.resolve("nexus42-geometry-disposable.guard"),
                java.nio.file.LinkOption.NOFOLLOW_LINKS),"disposable world marker mismatch");
        // Test-only synchronous chunk loads; do NOT copy into production tick/admission.
        int exact=0,signs=0,walls=0;
        for(int i=0;i<plan.sectorCount();i++){
            var sect=plan.sector(i);var c=l.getChunk(sect.chunk().x,sect.chunk().z);
            require(c.getBlockEntitiesPos().equals(sect.signs()),"BE footprint "+sect.chunk());
            int[] n={0};
            for(var section:c.getSections())section.getStates().count((state,num)->{if(!state.is(Blocks.AIR))n[0]+=num;});
            require(n[0]==sect.cells().size(),"nonair footprint "+sect.chunk());
            for(var e:sect.cells()){
                var state=c.getBlockState(e.pos());require(state.equals(e.state()),"eventual state "+e.pos());
                exact++;
                if(e.signKey()!=null){
                    require(c.getBlockEntity(e.pos()) instanceof SignBlockEntity sign&&sign.isWaxed()
                            &&Component.translatable(e.signKey()).equals(sign.getFrontText().getMessage(1,false)),
                            "waxed localized sign "+e.pos());signs++;
                    var side=state.getValue(WallSignBlock.FACING);var behind=e.pos().relative(side.getOpposite());
                    require(l.getBlockState(behind).isFaceSturdy(l,behind,side),"actual sign backing "+e.pos());
                }
                if(state.getBlock() instanceof WallBlock){
                    require(Block.updateFromNeighbourShapes(state,l,e.pos()).equals(state),"actual neighbor-normal wall "+e.pos());
                    require(state.getCollisionShape(l,e.pos()).bounds().maxY>=1.499,"wall collision "+e.pos());
                    walls++;
                }
            }
        }
        // Exact native stair profile at the five-wide Recanto entrance.
        for(int x=-63;x<=-59;x++){
            var pos=new BlockPos(x,65,-60);var state=l.getBlockState(pos);
            require(state.is(Blocks.STONE_BRICK_STAIRS)&&state.getValue(net.minecraft.world.level.block.StairBlock.FACING)==Direction.NORTH
                    &&state.getFluidState().isEmpty(),"recanto stair state "+pos);
            var boxes=state.getCollisionShape(l,pos).toAabbs();
            double south=0,north=0;
            for(var shape:boxes){
                if(shape.minX<.5&&shape.maxX>.5){
                    if(shape.minZ<.75&&shape.maxZ>.75)south=Math.max(south,shape.maxY);
                    if(shape.minZ<.25&&shape.maxZ>.25)north=Math.max(north,shape.maxY);
                }
            }
            require(Math.abs(south-.5)<1e-6&&Math.abs(north-1)<1e-6,"recanto .5 step profile "+pos);
            require(l.noCollision(new AABB(x+.2,65.5001,-59.47,x+.8,67.4501,-58.87)),"recanto low step headroom "+pos);
            require(l.noCollision(new AABB(x+.2,66.0001,-60.12,x+.8,67.9501,-59.52)),"recanto high step headroom "+pos);
        }
        System.out.println("RECANTO_NATIVE_STAIR_PROFILE_OK 5 lanes, north high/south low, headroom");
        var probe=new FakePlayer(l,new com.mojang.authlib.GameProfile(UUID.fromString("a4669e87-cf25-4cf8-ab2b-420000000042"),"Nexus42GeometryQA"));
        int rays=0;
        for(var station:NexusStations.ALL){
            var p=new BlockPos(station.approachX(),station.approachY(),station.approachZ());floor(l,p);
            var target=new BlockPos(station.x(),station.y(),station.z());var eye=new Vec3(p.getX()+.5,p.getY()+1.62,p.getZ()+.5);
            var hit=l.clip(new ClipContext(eye,Vec3.atCenterOf(target),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,probe));
            require(hit.getType()==HitResult.Type.BLOCK&&target.equals(hit.getBlockPos()),"real interaction ray "+station.id()+"/"+station.index()+" got "+hit.getBlockPos());rays++;
        }
        for(var r:HubLayout.Role.values())floor(l,new BlockPos(r.pos.x(),r.pos.y(),r.pos.z()));
        for(var view:plan.inspectionPoints())floor(l,BlockPos.containing(view.x(),view.y(),view.z()));
        // Sample actual solid collision along the existing orbit; no static entity spawn.
        double r=NexusMotion.AMBER_SEED.size()/2;int poses=0;
        for(int t=0;t<360;t+=5)for(int age:new int[]{-1,0,24,48,72,95}){
            var p=TreeArrival.seed(t,age);
            require(l.noCollision(new AABB(p.x()-r,p.y()-r,p.z()-r,p.x()+r,p.y()+r,p.z()+r)),
                    "real seed path "+t+"/"+age);poses++;
        }
        require(exact==244208&&signs==8&&rays==46,"all fixture evidence");
        System.out.println("NEXUS42_LIVE_SHAPES_OK "+exact+" exact "+walls+" neighbor walls "+signs+" signs "+rays+" real rays "+poses+" seed samples");
    }
    private static void floor(ServerLevel l,BlockPos p){
        require(l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP),"real support "+p);
        require(l.noCollision(new AABB(p.getX()+.2,p.getY(),p.getZ()+.2,p.getX()+.8,p.getY()+1.95,p.getZ()+.8)),"actual player body "+p);
    }
    private Nexus42GeometryWitness(){}
}
