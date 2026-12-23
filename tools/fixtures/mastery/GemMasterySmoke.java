package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import static br.com.mineflux.core.Infinity.*;

/** QA overlay compiled only in a disposable build; absent from the published JAR. */
public final class GemMasterySmoke {
    // NeoForge's FakePlayer network listener intentionally ignores all teleport packets.
    // Record the real server decision and apply it to this synthetic actor only for subsequent scenarios.
    // This tests destination selection, NOT client acknowledgement or LAN movement.
    private static final class Probe extends FakePlayer {
        BlockPos requested;
        String lastMessage="";
        @Override public void displayClientMessage(net.minecraft.network.chat.Component message,boolean actionBar){
            lastMessage=message.getString();
            System.out.println("GEM_MASTERY_NOTICE "+lastMessage);
        }
        Probe(net.minecraft.server.level.ServerLevel level,GameProfile profile){super(level,profile);}
        @Override public void teleportTo(net.minecraft.server.level.ServerLevel level,double x,double y,double z,float yaw,float pitch){
            if(level!=serverLevel())throw new IllegalStateException("fixture attempted cross-dimensional move");
            requested=BlockPos.containing(x,y,z);
            super.teleportTo(level,x,y,z,yaw,pitch);
            moveTo(x,y,z,yaw,pitch);
        }
    }
    private static void check(boolean ok,String label){
        if(!ok)throw new IllegalStateException("Mastery fixture: "+label);
        System.out.println("GEM_MASTERY_CHECK_OK "+label);
    }
    private static CompoundTag data(ServerPlayer p){
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("mineflux_infinity_v1");
    }
    private static void pose(ServerPlayer p,BlockPos feet){
        p.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0f,0f);p.setOnGround(true);
    }
    private static void aim(ServerPlayer p,Vec3 to){
        var d=to.subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYRot(yaw);
        // A real client/server tick synchronizes its head. FakePlayer.tick() is a no-op.
        p.setYHeadRot(yaw);
        p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    private static void send(ServerPlayer p,int action,String round){
        p.tickCount+=4;
        InfinityService.handle(p,new InfinityNet.Request(action,round));
        if(p instanceof Probe probe)System.out.println("GEM_MASTERY_ACTION "+action+" mask="+data(p).getInt("mask")+" used="+data(p).getInt("used")+" pos="+p.blockPosition()+" requested="+probe.requested+" last="+probe.lastMessage);
    }
    private static void select(ServerPlayer p,int gem){
        // Orthogonal test cases use the same synthetic save; reset CD between cases, never between replay checks.
        var d=data(p);d.remove("until");d.putInt("mask",gem);
    }
    public static void run(ServerStartedEvent e){
        try {
            var srv=e.getServer();
            check(srv.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("gem-mastery-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_GEM_QA_ONLY")&&!Files.exists(Path.of("PASSED")),"disposable guard");
            var l=srv.getLevel(MineManager.MINES);check(l!=null,"mines dimension");
            var p=new Probe(l,new GameProfile(UUID.fromString("42986faa-be20-45a5-b3f5-e77fb4f00001"),"FluxMasteryQA"));
            var mate=new Probe(l,new GameProfile(UUID.fromString("42986faa-be20-45a5-b3f5-e77fb4f00002"),"FluxPeerQA"));
            p.setGameMode(GameType.SURVIVAL);mate.setGameMode(GameType.SURVIVAL);
            var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,1).select(Gear.INDUSTRIAL);
            for(var person:List.of(p,mate))Profile.save(person,Profile.EMPTY.withGear(gear,0));
            MineManager.startPair(p,mate,MineLayout.Mine.IRON); // actual private chamber, individually bound tools and clocks
            var room=MineManager.chamber(p);var r=Profile.of(p).round();String id=r.id();
            check(room!=null && r.active() && room.x()==MineManager.chamber(mate).x(),"paired room");
            check(MineManager.validLoan(p,p.getMainHandItem()),"real loan");
            InfinityService.sync(p,false,false);
            send(p,11,id);check(data(p).getLong("until")==0,"locked player must not spend");
            var d=data(p);d.putIntArray("manual",new int[]{120,120,120,120,120,120});
            var start=new BlockPos(room.x(),65,0); var second=start.offset(3,0,0);
            for(int dx=-3;dx<6;dx++)for(int z=-4;z<=4;z++){
                var pos=start.offset(dx,0,z);l.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
                l.setBlock(pos,Blocks.AIR.defaultBlockState(),3);l.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
            }
            pose(p,start);pose(mate,start.offset(-3,0,3));
            select(p,REALITY);
            send(p,11,Profile.of(mate).round().id());check(d.getLong("until")==0,"another miner's round was accepted");
            send(p,11,id);check(d.getLong("until")>System.currentTimeMillis(),"refinement not armed");
            var incoming=new LinkedHashMap<String,Integer>();incoming.put("minecraft:coal",2);
            int before=Profile.of(p).round().used();
            check(MineManager.collect(p,incoming,start.below())==2,"refined quantity");
            var after=Profile.of(p).round();
            check(after.used()==before+2 && after.resources().getOrDefault("minecraft:raw_gold",0)==1
                    && after.resources().getOrDefault("minecraft:coal",0)==1,"1:1 receipt");
            check(Profile.of(mate).round().used()==0,"peer bag changed");
            var ordinary=new LinkedHashMap<String,Integer>();ordinary.put("minecraft:coal",2);
            MineManager.collect(p,ordinary);
            check(Profile.of(p).round().resources().getOrDefault("minecraft:raw_gold",0)==1,"derived refined");
            long ends=r.endsAt(),coins=Profile.of(p).coins();
            int capacity=r.capacity();var bag=Profile.of(p).round().resources();
            select(p,SPACE);pose(p,start);p.requested=null;aim(p,second.below().getCenter().add(0,.499,0));
            var castHit=p.pick(GemMastery.stepRange(2),1,false);
            System.out.println("GEM_MASTERY_SPACE_PROBE expected="+second+" pos="+p.blockPosition()+" eye="+p.getEyePosition()+" look="+p.getLookAngle()
                    +" hit="+castHit.getType()+" loc="+castHit.getLocation()
                    +" block="+(castHit instanceof net.minecraft.world.phys.BlockHitResult b?b.getBlockPos()+" face="+b.getDirection():"none")
                    +" loaded="+l.hasChunkAt(second)+" base="+l.getBlockState(second.below())+" floor="+l.getBlockState(second.below()).isFaceSturdy(l,second.below(),net.minecraft.core.Direction.UP)
                    +" air="+l.isEmptyBlock(second)+"/"+l.isEmptyBlock(second.above())
                    +" noCollision="+l.noCollision(p,p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(second.getBottomCenter())));
            check(castHit instanceof net.minecraft.world.phys.BlockHitResult floorHit && castHit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK && floorHit.getBlockPos().equals(second.below()) && floorHit.getDirection()==net.minecraft.core.Direction.UP,"space fixture ray hits intended floor");
            send(p,11,id);
            check(second.equals(p.requested) && p.blockPosition().equals(second) && (d.getInt("used")&SPACE)!=0,"safe step");
            d.remove("until");send(p,7,id);
            check(Profile.of(p).round().capacity()==capacity && d.getLong("until")==0,"shared space round budget");
            select(p,TIME);p.requested=null;
            p.tickCount=((p.tickCount/10)+1)*10;
            pose(p,start);InfinityService.advance(p);
            p.tickCount+=60;pose(p,second);send(p,11,id);
            check(start.equals(p.requested) && p.blockPosition().equals(start) && (d.getInt("used")&TIME)!=0,"position recalled");
            check(Profile.of(p).round().endsAt()==ends && Profile.of(p).coins()==coins && Profile.of(p).round().resources().equals(bag),"rewound resources or clock");
            select(p,SOUL);
            aim(p,p.getEyePosition().add(0,0,1));send(p,11,id);
            check(d.getLong("until")>System.currentTimeMillis(),"solo bond");
            int energy=room.powers().energy();
            GemMasteryService.acceptedOre(p,Profile.of(p).round(),"minecraft:coal_ore",start);
            GemMasteryService.acceptedOre(p,Profile.of(p).round(),"minecraft:coal_ore",start);
            check(room.powers().energy()==energy,"repeating same ore charged bond");
            GemMasteryService.acceptedOre(p,Profile.of(p).round(),"minecraft:iron_ore",start);
            check(room.powers().energy()>energy && room.powers().energy()<=100,"alternation did not charge");
            var ore=start.offset(0,-1,2);var avoid=ore.east();
            l.setBlock(ore,Blocks.IRON_ORE.defaultBlockState(),3);l.setBlock(avoid,Blocks.COAL_ORE.defaultBlockState(),3);
            select(p,MIND);aim(p,ore.getCenter().add(0,.49,0));send(p,11,id);
            check(d.getLong("until")>System.currentTimeMillis(),"focused mind not armed");
            p.tickCount+=MindFlight.IMPACT;MindSwarm.tick(p);
            check(l.getBlockState(ore).isAir() && l.getBlockState(avoid).is(Blocks.COAL_ORE),"selective mind extraction");
            MindSwarm.stop(p);
            select(p,POWER);
            for(int y=0;y<3;y++)for(int a=-1;a<=1;a++)for(int z=-1;z<=1;z++)
                l.setBlock(ore.offset(a,-y,z),Blocks.STONE.defaultBlockState(),3);
            l.setBlock(ore.below(2),Blocks.BEDROCK.defaultBlockState(),3);
            aim(p,ore.getCenter().add(0,.49,0));send(p,11,id);
            check(d.getLong("until")>System.currentTimeMillis(),"fracture armed");
            for(int dt=0;dt<30;dt++){p.tickCount++;InfinityService.advance(p);}
            check(l.getBlockState(ore).isAir() && l.getBlockState(ore.below()).isAir() && l.getBlockState(ore.below(2)).is(Blocks.BEDROCK),"fault did not honor strata limit");
            check(Profile.of(mate).round().resources().isEmpty(),"peer bag modified");
            Files.writeString(Path.of("PASSED"),"GEM_MASTERY_OK six server techniques; two synthetic participants\n");
            srv.halt(false);
        }catch(Exception ex){
            System.err.println("GEM_MASTERY_FAILED "+ex);
            ex.printStackTrace(System.err);
            throw new IllegalStateException("Gem Mastery dedicated verification",ex);
        }
    }
    private GemMasterySmoke(){}
}
