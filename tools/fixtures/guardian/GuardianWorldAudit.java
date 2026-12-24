package br.com.mineflux.guardian;

import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Test-only: call once in the disposable Guardian server after READY and before the first duel.
 * This class never spawns a mob, sets a block or writes player data.
 */
public final class GuardianWorldAudit {
    private static void require(boolean v,String what){
        if(!v)throw new IllegalStateException("Guardian world audit: "+what);
    }
    public static void verify(ServerLevel level){
        require(level.dimension().equals(SanctuaryWorld.LEVEL)&&SanctuaryWorld.isReady(level),"not in ready sanctuary");
        require(SanctuaryPlan.get().digest().equals("65b090fd343e420056871e9d5b33be36796864f2a4bd918d7ad63135944ce078"),
                "0.51 owner digest changed");
        require(SanctuaryPlan.get().blocks().size()==21219&&SanctuaryPlan.stations().size()==26,"0.51 district count");
        var key=ResourceLocation.fromNamespaceAndPath("mineflux","guardian");
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElseThrow();
        require(!type.canSerialize(),"actor persists to region entity files");
        Entity probe=type.create(level);require(probe!=null,"registered type failed to instantiate");
        require(!probe.save(new CompoundTag()),"entity serialized despite transient registration");
        require(probe.getBbWidth()>0&&probe.getBbHeight()>1,"invalid physical hitbox");
        int rays=0; int columns=0;
        // The approved arena uses x=-6..6,z=-59..-47. The buffer to its east ends before the plinth.
        for(int x=-6;x<=8;++x)for(int z=-59;z<=-45;++z){
            var floor=new BlockPos(x,64,z); var s=level.getBlockState(floor);
            require((s.is(Blocks.STONE_BRICKS)||s.is(Blocks.SMOOTH_SANDSTONE)||s.is(Blocks.POLISHED_TUFF))&&
                    s.isFaceSturdy(level,floor,Direction.UP)&&s.getFluidState().isEmpty(),"bad support "+floor);
            for(int h=1;h<=6;++h)require(level.isEmptyBlock(floor.above(h)),"clearance "+floor.above(h));
            double cx=x+.5,cz=z+.5;
            require(level.noCollision(new AABB(cx-.3,65,cz-.3,cx+.3,66.8,cz+.3)),"player clearance "+floor);
            probe.setPos(cx,65,cz);
            require(level.noCollision(probe,probe.getBoundingBox()),"guardian body collision "+floor);
            // Distant line of sight is only an occlusion probe; interaction reach is checked separately.
            Vec3 eye=new Vec3(cx,66.62,cz), centre=new Vec3(.5,66.3,-53.5);
            require(level.clip(new ClipContext(eye,centre,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,probe)).getType()==HitResult.Type.MISS,"actor hidden behind geometry from "+floor);
            rays++;columns++;
        }
        require(columns==225&&rays==225,"incomplete sampling");
        require(level.getBlockState(new BlockPos(9,65,-53)).is(Blocks.POLISHED_DEEPSLATE),"bench overwritten");
        System.out.println("GUARDIAN_WORLD_AUDIT_OK digest 0.51, transient entity and 225 verified columns/225 real outline raycasts");
    }
    private GuardianWorldAudit(){}
}

