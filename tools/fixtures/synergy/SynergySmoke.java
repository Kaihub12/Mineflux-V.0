package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.core.SynergyEncounter.Art;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import static br.com.mineflux.core.Infinity.*;

/** QA overlay. All real requests are handled by the server in a private, disposable world.
 * Two synthetic actors; no connected human clients, no FPS or client teleport-ack claim.
 * The fixture supplies controlled ore positions and unlocks to isolate the branches under test. */
public final class SynergySmoke {
    private static int checks;
    private static Miner pendingManual;
    private static Profile beforeManual;
    private static int observedManual;
    private static void atomicMastery(MiningResultEvent e){
        if(e.origin!=MiningResultEvent.Origin.MANUAL||pendingManual==null||e.miner!=pendingManual)return;
        observedManual++;var before=beforeManual;var after=Profile.of(pendingManual);var id=after.round().toolId();
        long value=0;for(var entry:after.round().resources().entrySet())value=Economy.saturatedAdd(value,Economy.saturatedMultiply(
            Economy.PRICES.getOrDefault(entry.getKey(),0L),Math.max(0,entry.getValue()-before.round().resources().getOrDefault(entry.getKey(),0))));
        check(after.masteryBlocks().getOrDefault(id,0L)==before.masteryBlocks().getOrDefault(id,0L)+1
                &&after.masteryOres().getOrDefault(id,0L)==before.masteryOres().getOrDefault(id,0L)+e.accepted
                &&after.masteryFlux().getOrDefault(id,0L)==before.masteryFlux().getOrDefault(id,0L)+value,
                "refinement/normal event observes one manual mastery credit computed from final accepted receipt");
    }
    private static final class Miner extends FakePlayer {
        BlockPos requested;
        String message="";
        Miner(ServerLevel l,String uuid,String name){super(l,new GameProfile(UUID.fromString(uuid),name));}
        @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            check(l==serverLevel(),"test relocation stays in mines");
            requested=BlockPos.containing(x,y,z);
            super.teleportTo(l,x,y,z,yaw,pitch);
            // Official FakePlayer net handler no-ops teleport; observe the real server decision.
            moveTo(x,y,z,yaw,pitch);setOnGround(true);
        }
        @Override public void displayClientMessage(Component chat,boolean actionBar){
            message=chat.getString();
            System.out.println("SYNERGY_MSG "+getGameProfile().getName()+" "+message);
        }
    }
    private static void check(boolean ok,String what){
        if(!ok)throw new IllegalStateException("Synergy gate: "+what);
        System.out.println("SYNERGY_CHECK_OK "+(++checks)+" "+what);
    }
    private static CompoundTag d(Miner p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("mineflux_infinity_v1");}
    private static MiningRound round(Miner p){return Profile.of(p).round();}
    private static String id(Miner p){return round(p).id();}
    private static int qty(Miner p,String resource){return round(p).resources().getOrDefault(resource,0);}
    private static int energy(Miner p){return MineManager.chamber(p).powers().energy();}
    private static void pose(Miner p,BlockPos feet){
        p.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);p.setOnGround(true);
    }
    private static void aim(Miner p,Vec3 point){
        var v=point.subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        p.setYRot(yaw);p.setYHeadRot(yaw); // FakePlayer.tick() does not synchronize head yaw.
        p.setXRot((float)-Math.toDegrees(Math.atan2(v.y,Math.hypot(v.x,v.z))));
    }
    private static void aimAt(Miner p,BlockPos block,double range){
        aim(p,block.getCenter().add(0,.499,0));
        var result=p.pick(range,1,false);
        System.out.println("SYNERGY_RAY expected="+block+" actual="+result.getLocation()+" view="+p.getViewVector(1)
                +" head="+p.getYHeadRot()+" body="+p.getYRot());
        check(result instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK
                && hit.getBlockPos().equals(block)&&hit.getDirection()==Direction.UP,"ray hits intended upper face "+block);
    }
    private static void action(Miner p,int action,String claimedRound){
        p.message="";p.tickCount+=4;
        InfinityService.handle(p,new InfinityNet.Request(action,claimedRound));
        System.out.println("SYNERGY_ACTION "+p.getGameProfile().getName()+" action="+action+" mask="+d(p).getInt("mask")
                +" used="+d(p).getInt("used")+" until="+d(p).getLong("until")
                +" pos="+p.blockPosition()+" requested="+p.requested+" reason="+p.message);
    }
    private static void tap(Miner p){action(p,11,id(p));}
    private static void select(Miner p,Art art){
        // Distinct fixtures share a disposable round: reset only between named scenarios, never inside a replay/limit check.
        SynergyService.forget(p);var tag=d(p);tag.remove("until");tag.remove("used");tag.putInt("mask",art.mask);
    }
    private static void ore(ServerLevel l,BlockPos pos,boolean iron){
        l.setBlock(pos,(iron?Blocks.IRON_ORE:Blocks.COAL_ORE).defaultBlockState(),3);
    }
    private static void manual(Miner p,BlockPos block){
        check(p.getEyePosition().distanceToSqr(block.getCenter())<=36,"synthetic manual ore within reach");
        check(MineManager.validLoan(p,p.getMainHandItem()),"synthetic manual bound loan");
        int before=round(p).used();var profileBefore=Profile.of(p);
        pendingManual=p;beforeManual=profileBefore;observedManual=0;
        try{check(p.gameMode.destroyBlock(block),"manual GameMode break "+block);}
        finally{pendingManual=null;beforeManual=null;}
        check(p.serverLevel().getBlockState(block).isAir()&&round(p).used()>before,"accepted genuine ore receipt "+block);
        check(observedManual==1&&Profile.of(p).masteryBlocks().getOrDefault(profileBefore.round().toolId(),0L)
                ==profileBefore.masteryBlocks().getOrDefault(profileBefore.round().toolId(),0L)+1,
            "no second manual mastery during refinement fallback / derived followups");
    }
    private static void noMove(Miner p,BlockPos wanted){
        p.requested=null;tap(p);
        check(p.requested==null&&p.blockPosition().equals(wanted),"refused branch does not move actor");
    }
    private static void pool(ServerLevel l,BlockPos home){
        for(int x=-4;x<=7;x++)for(int z=-5;z<=5;z++){
            var at=home.offset(x,0,z);l.setBlock(at.below(),Blocks.STONE.defaultBlockState(),3);
            l.setBlock(at,Blocks.AIR.defaultBlockState(),3);l.setBlock(at.above(),Blocks.AIR.defaultBlockState(),3);
        }
    }
    public static void run(ServerStartedEvent e){
        try{
            var srv=e.getServer();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MiningResultEvent.class,SynergySmoke::atomicMastery);
            check(srv.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("synergy-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_SYNERGY_QA_ONLY")&&!Files.exists(Path.of("PASSED")),"disposable guard");
            var l=srv.getLevel(MineManager.MINES);check(l!=null,"mines dimension");
            var p=new Miner(l,"42986fab-be20-45a5-b3f5-e77fb4f00001","FluxSynQA");
            var other=new Miner(l,"42986fab-be20-45a5-b3f5-e77fb4f00002","FluxWitnessQA");
            p.setGameMode(GameType.SURVIVAL);other.setGameMode(GameType.SURVIVAL);
            var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,1).select(Gear.INDUSTRIAL);
            for(var actor:List.of(p,other))Profile.save(actor,Profile.EMPTY.withGear(gear,0));
            MineManager.startPair(p,other,MineLayout.Mine.IRON);
            InfinityService.sync(p,false,false);InfinityService.sync(other,false,false);
            var data=d(p);data.putIntArray("manual",new int[]{120,120,120,120,120,120});
            var c=MineManager.chamber(p);var home=new BlockPos(c.x(),65,0);var far=home.east(4);
            check(c.x()==MineManager.chamber(other).x()&&!id(p).equals(id(other)),"same private slot, different round IDs");
            pool(l,home);pose(p,home);pose(other,home.offset(-3,0,-4));
            // Register both synthetic actors in the actual level, so entity proximity/collision gates are exercised.
            l.addNewPlayer(p);l.addNewPlayer(other);
            check(l.getEntitiesOfClass(ServerPlayer.class,new AABB(home).inflate(7)).containsAll(List.of(p,other)),
                    "two synthetic entities actually visible to server spatial queries");
            check(MineManager.validLoan(p,p.getMainHandItem())&&MineManager.validLoan(other,other.getMainHandItem()),"both bound loans");
            long pEnds=round(p).endsAt(),qEnds=round(other).endsAt();
            long pCoins=Profile.of(p).coins(),qCoins=Profile.of(other).coins();
            var v=home.offset(0,-1,2);var w=v.east(4);
            ore(l,v,true);ore(l,w,false);
            // Colapso: rank gate and another actor's round denied; then one ordinary seam voxel, not the marked ore.
            select(p,Art.COLLAPSE);aimAt(p,v,4.5);
            data.putIntArray("manual",new int[]{40,120,120,120,120,120});tap(p);
            check(data.getLong("until")==0,"rank 1 denied without cooldown");
            data.putIntArray("manual",new int[]{120,120,120,120,120,120});
            action(p,11,id(other));check(data.getLong("until")==0,"other round denied without cooldown");
            tap(p);check(data.getLong("until")>System.currentTimeMillis()&&(data.getInt("used")&SPACE)!=0,"collapse consumes common space budget");
            pose(p,far);manual(p,w);SynergyService.tickPlayer(p);
            check(l.getBlockState(w.west()).isAir()&&l.getBlockState(v).is(Blocks.IRON_ORE),"fracture stops before marked reserve");
            SynergyService.tickPlayer(p);
            check(l.getBlockState(w.west(2)).is(Blocks.STONE),"next fracture cannot run again in same tick");
            // Owning miner changes mask legitimately: no pending cuts or cooldown refund.
            long cd=data.getLong("until");action(p,1,id(p));
            check(data.getLong("until")==cd&&(data.getInt("used")&SPACE)!=0,"cancel by selection keeps spent charge");
            SynergyService.tickPlayer(p);check(l.getBlockState(w.west(2)).is(Blocks.STONE),"cancel stops later cuts");
            // In a new bounded scenario a real synthetic peer stands above the first seam voxel.
            pool(l,home);select(p,Art.COLLAPSE);pose(p,home);pose(other,w.west().above());
            ore(l,v,true);ore(l,w,false);aimAt(p,v,4.5);tap(p);pose(p,far);manual(p,w);
            SynergyService.tickPlayer(p);
            check(l.getBlockState(w.west()).is(Blocks.STONE),"fracture never removes peer's supporting voxel");
            pose(other,home.offset(-3,0,-4));
            // Paradoxo: no return until real harvest; occupied return fails; then exactly one future refinement.
            pool(l,home);select(p,Art.PARADOX);pose(p,home);tap(p);
            check((data.getInt("used")&TIME)!=0,"time budget consumed");
            pose(p,far);noMove(p,far);ore(l,w,false);manual(p,w);
            var originalBag=round(p).resources();pose(other,home);noMove(p,far);
            pose(other,home.offset(-3,0,-4));p.requested=null;tap(p);
            check(home.equals(p.requested)&&round(p).resources().equals(originalBag)&&round(p).endsAt()==pEnds,
                    "safe rewind preserves bag and clock");
            var manualRef=home.offset(0,-1,-2);ore(l,manualRef,false);
            int gold=qty(p,"minecraft:raw_gold");manual(p,manualRef);check(qty(p,"minecraft:raw_gold")==gold+1,"paradox gives one refined unit");
            var secondRef=manualRef.east();ore(l,secondRef,false);manual(p,secondRef);
            check(qty(p,"minecraft:raw_gold")==gold+1,"paradox cannot repeat refinement");
            // Legião: nearby non-consenting actor is not silently linked.
            pool(l,home);select(p,Art.LEGION);pose(p,home);pose(other,home.west(2));other.setShiftKeyDown(false);
            ore(l,v,false);aimAt(p,v,4.5);tap(p);check(data.getLong("until")>System.currentTimeMillis(),"solo legion opens");
            int ep=energy(p);manual(other,v);check(energy(p)==ep,"non-consenting miner cannot recharge solo owner");
            // Re-open an independent scenario with explicit opt-in and server-side directional checks.
            select(p,Art.LEGION);ore(l,v,false);other.setShiftKeyDown(true);aim(other,p.getEyePosition());
            check(other.getLookAngle().dot(p.getEyePosition().subtract(other.getEyePosition()).normalize())>=.85,
                    "peer eyes deliberately on owner");
            aimAt(p,v,4.5);tap(p);check(data.getLong("until")>System.currentTimeMillis(),"duo legion armed");
            ep=energy(p);manual(other,v);check(energy(p)==ep+5,"first peer mark recharges owner exactly one standard pulse");
            var fresh=v.east();ore(l,fresh,true);aimAt(p,fresh,4.5);tap(p);
            int eq=energy(other);manual(p,fresh);check(energy(other)==eq+5,"alternating independent owner powers");
            var last=v.east(2);ore(l,last,false);
            // Peer can choose even without a gauntlet rank; its own round must be present.
            pose(other,home);pose(p,home.west(2));aimAt(other,last,4.5);
            action(other,11,id(p));ep=energy(p);manual(other,last);
            check(energy(p)==ep,"wrong round cannot authorize third mark");
            var trueLast=v.east(3);ore(l,trueLast,false);pose(other,home.east(1));aimAt(other,trueLast,4.5);tap(other);
            ep=energy(p);manual(other,trueLast);check(energy(p)==ep+5,"third and final pulse with correct round");
            other.setShiftKeyDown(false);pose(p,home);pose(other,home.offset(-3,0,-4));
            var extra=v.west();ore(l,extra,true);aimAt(p,extra,4.5);tap(p);
            eq=energy(other);manual(p,extra);check(energy(other)==eq,"no fourth pulse or free restart during cooldown");
            // Rupture: occupied landing denied without moving, then crossed and returned before harvest.
            pool(l,home);select(p,Art.RUPTURE);pose(p,home);
            aimAt(p,far.below(),9);tap(p);check((data.getInt("used")&SPACE)!=0,"rift spends space once");
            pose(other,far);noMove(p,home);pose(other,home.offset(-3,0,-4));
            p.requested=null;tap(p);check(far.equals(p.requested),"cross to selected platform");
            originalBag=round(p).resources();p.requested=null;tap(p);
            check(home.equals(p.requested)&&round(p).resources().equals(originalBag),"return without harvest or reward");
            data.remove("until");aimAt(p,far.below(),9);tap(p);
            check(data.getLong("until")==0,"spent space prevents reopening even after cooldown");
            // Fresh scenario: choose harvest, seam and bounded 1-to-1 refinement; return closes.
            select(p,Art.RUPTURE);pose(p,home);aimAt(p,far.below(),9);tap(p);
            p.requested=null;tap(p);check(far.equals(p.requested),"cross in independent commit scenario");
            var crossing=far.offset(0,-1,-2);ore(l,crossing,false);gold=qty(p,"minecraft:raw_gold");manual(p,crossing);
            check(qty(p,"minecraft:raw_gold")==gold+1,"rift refines first fresh unit");
            SynergyService.tickPlayer(p);check(l.getBlockState(crossing.north()).isAir(),"short fault opens beyond ore");
            noMove(p,far);
            var alternate=crossing.east();ore(l,alternate,true);manual(p,alternate);
            check(qty(p,"minecraft:raw_gold")==gold+2,"rift refines second distinct type");
            var third=alternate.east();ore(l,third,false);manual(p,third);
            check(qty(p,"minecraft:raw_gold")==gold+2,"third lot cannot refine");
            // Outside-chamber refusal cannot reopen, move, credit or modify known peer inventory.
            select(p,Art.PARADOX);pose(p,home);tap(p);var bagOther=round(other).resources();
            pose(p,home.east(MineLayout.ROOM+4));SynergyService.tickPlayer(p);
            p.requested=null;tap(p);check(p.requested==null&&round(other).resources().equals(bagOther),"out-of-room state and peer inventory isolated");
            pose(p,home);
            check(round(p).endsAt()==pEnds&&round(other).endsAt()==qEnds&&Profile.of(p).coins()==pCoins&&Profile.of(other).coins()==qCoins,
                    "all acts preserve clocks and wallet");
            check(round(p).used()<=round(p).capacity()&&round(other).used()<=round(other).capacity()
                    &&energy(p)<=100&&energy(other)<=100,"capacity and energy caps");
            Files.writeString(Path.of("PASSED"),"SYNERGY_OK four integrated handlers; two synthetic participants; no client acknowledgement\n");
            System.out.println("SYNERGY_TOTAL_CHECKS "+checks);
            srv.halt(false);
        }catch(Exception ex){
            System.err.println("SYNERGY_FAILED "+ex);ex.printStackTrace(System.err);
            throw new IllegalStateException("Dedicated synergies gate",ex);
        }
    }
    private SynergySmoke(){}
}
