package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.player.*;
import br.com.mineflux.registry.ModContent;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.*;
import java.util.*;

public final class ProfileLotSmoke {
    static final UUID A=UUID.fromString("124e0000-0000-4000-8000-000000000001"),B=UUID.fromString("124e0000-0000-4000-8000-000000000002");
    static int checks,events;static Probe actor;static MinecraftServer srv;
    static void ck(boolean b,String m){if(!b)throw new AssertionError(m);checks++;System.out.println("PROFILE_LOT_ASSERT "+m);}
    static Path primary(Probe p){return srv.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(p.getUUID()+".dat");}
    static Path previous(Probe p){return primary(p).resolveSibling(p.getUUID()+".dat.previous");}
    static Profile disk(Probe p)throws Exception{
        var tag=NbtIo.readCompressed(primary(p),NbtAccounter.create(1_048_576));return Profile.CODEC.parse(NbtOps.INSTANCE,tag).getOrThrow();
    }
    static final class Probe extends FakePlayer{
        boolean verifyFeedback;int notices;
        Probe(ServerLevel l,UUID id){super(l,new GameProfile(id,"LotQA"+id.toString().substring(35)));}
        @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            ck(l==serverLevel(),"same test dimension");super.teleportTo(l,x,y,z,yaw,pitch);moveTo(x,y,z,yaw,pitch);setOnGround(true);
        }
        @Override public void displayClientMessage(Component msg,boolean actionBar){
            if(verifyFeedback&&msg.getContents() instanceof TranslatableContents t&&t.getKey().equals("msg.mineflux.level_up")){
                notices++;
                try{ck(disk(this).equals(Profile.of(this)),"level-up notification AFTER verified persisted profile");
                    ck(disk(this).masteryBlocks().getOrDefault(Gear.INDUSTRIAL.id,0L)>0,"notice sees merged mastery");}
                catch(Exception e){throw new AssertionError("disk during confirmation",e);}
            }
        }
    }
    public static void onAccepted(MiningResultEvent event){if(event.miner==actor){
        events++;
        // Feedback listeners must now see the complete transaction, including manual mastery.
        if(event.origin==MiningResultEvent.Origin.MANUAL)try{ck(disk(actor).equals(Profile.of(actor)),"accepted event sees full durable state");
            ck(disk(actor).masteryBlocks().getOrDefault(Gear.INDUSTRIAL.id,0L)>0,"accepted event sees mastery");}
        catch(Exception e){throw new AssertionError(e);}
    }}
    static void ore(ServerLevel l,BlockPos at){l.setBlock(at,Blocks.COAL_ORE.defaultBlockState(),3);}
    static void ckMastery(Profile old,Profile next,int gained,boolean manual){
        long value=0;for(var e:next.round().resources().entrySet())value=Economy.saturatedAdd(value,Economy.saturatedMultiply(Economy.PRICES.getOrDefault(e.getKey(),0L),Math.max(0,e.getValue()-old.round().resources().getOrDefault(e.getKey(),0))));
        var key=Gear.INDUSTRIAL.id;
        ck(next.masteryBlocks().getOrDefault(key,0L)==old.masteryBlocks().getOrDefault(key,0L)+(manual?1:0),"manual block mastery only");
        ck(next.masteryOres().getOrDefault(key,0L)==old.masteryOres().getOrDefault(key,0L)+(manual?gained:0),"accepted resource mastery only");
        ck(next.masteryFlux().getOrDefault(key,0L)==old.masteryFlux().getOrDefault(key,0L)+(manual?value:0),"pre-multiplier accepted value only");
    }
    public static void start(ServerStartedEvent event){srv=event.getServer();
        try{
            ck(Path.of(".").toRealPath().getFileName().toString().equals("profile-lot-world")&&Files.readString(Path.of("fixture.guard")).equals("DISPOSABLE_PROFILE_LOT"),"disposable fixture only");
            var l=srv.getLevel(MineManager.MINES);ck(l!=null,"real mines");
            var p=new Probe(l,A);var peer=new Probe(l,B);actor=p;
            p.setGameMode(GameType.SURVIVAL);peer.setGameMode(GameType.SURVIVAL);
            var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,1).select(Gear.INDUSTRIAL);
            var initial=Profile.EMPTY.withCoins(1500).withGear(gear,0).withProgression(new ProgressionData(1,ProgressionCatalog.experienceForNextLevel(1)-1,0,Map.of(),Map.of()));
            Profile.save(p,initial);Profile.save(peer,initial);MineManager.startPair(p,peer,MineLayout.Mine.IRON);
            var chamber=MineManager.chamber(p);var pos=new BlockPos(chamber.x(),65,0);
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){var b=pos.offset(x,0,z);l.setBlockAndUpdate(b.below(),Blocks.STONE.defaultBlockState());l.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());l.setBlockAndUpdate(b.above(),Blocks.AIR.defaultBlockState());}
            p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);p.setOnGround(true);
            peer.moveTo(pos.getX()-2.5,pos.getY(),pos.getZ()-2.5,0,0);peer.setOnGround(true);
            l.addNewPlayer(p);l.addNewPlayer(peer);
            ck(MineManager.validLoan(p,p.getMainHandItem()),"authoritative bound loan");
            var one=pos.east(2).below();var two=pos.west(2).below();var three=pos.south(2).below();
            ck(chamber.mineable(one)&&chamber.mineable(two)&&chamber.mineable(three),"test targets in real mine floor");
            var before=Profile.of(p);var peerBefore=Profile.of(peer);var oldBytes=Files.readAllBytes(primary(p));
            p.verifyFeedback=true;ore(l,one);ck(p.gameMode.destroyBlock(one),"real player manual break");
            var after=Profile.of(p);int gained=after.round().used()-before.round().used();
            ck(gained>0&&after.progression().level()>before.progression().level()&&p.notices>=1,"manual XP and level up");
            ckMastery(before,after,gained,true);ck(disk(p).equals(after),"all fields committed");
            ck(Arrays.equals(oldBytes,Files.readAllBytes(previous(p))),"exact previous generation: ONE commit, not receipt then mastery");
            ck(Profile.of(peer).equals(peerBefore),"partner does not gain resources/XP/mastery");
            p.verifyFeedback=false;before=after;oldBytes=Files.readAllBytes(primary(p));
            ore(l,two);GearMining.breakActive(p,chamber,List.of(two),0);
            after=Profile.of(p);gained=after.round().used()-before.round().used();
            ck(gained>0,"real derived break");ckMastery(before,after,gained,false);
            ck(Arrays.equals(oldBytes,Files.readAllBytes(previous(p))),"one derived commit");
            before=after;
            ck(MineManager.collect(p,new HashMap<>(Map.of("minecraft:coal",1)))==1,"existing synthetic/internal collection");
            after=Profile.of(p);ckMastery(before,after,1,false);
            // Controlled cap: the next real manual break accepts exactly the last available unit.
            var r=after.round();var tight=new MiningRound(r.id(),r.mine(),r.startedAt(),r.endsAt(),r.used()+1,r.mineMultiplier(),r.equipmentMultiplier(),
                r.resources(),r.duration(),r.payout(),r.sold(),r.toolId(),r.toolLevel(),r.cardMultiplier(),r.progressionMultiplier(),r.synergyMultiplier(),r.activeSynergy(),r.exitBonus());
            Profile.save(p,after.withRound(tight));before=Profile.of(p);oldBytes=Files.readAllBytes(primary(p));
            var cap=pos.north(2).below();ore(l,cap);ck(p.gameMode.destroyBlock(cap),"real manual break at capacity boundary");
            after=Profile.of(p);ck(after.round().used()==tight.capacity()&&after.round().used()-before.round().used()==1,"partial accepted quantity clamped to capacity");
            ckMastery(before,after,1,true);ck(Arrays.equals(oldBytes,Files.readAllBytes(previous(p))),"partial lot one commit");
            byte[] full=Files.readAllBytes(primary(p)),fullPrevious=Files.readAllBytes(previous(p));
            ck(MineManager.collect(p,new HashMap<>(Map.of("minecraft:coal",8)))==0,"full bag rejects further units");
            ck(Profile.of(p).equals(after)&&Arrays.equals(full,Files.readAllBytes(primary(p)))&&Arrays.equals(fullPrevious,Files.readAllBytes(previous(p))),"zero accepted: no profile or journal mutation");
            // Restore a synthetic room of 16 only for the following fault injection, so it attempts an accepted lot.
            r=after.round();var roomy=new MiningRound(r.id(),r.mine(),r.startedAt(),r.endsAt(),r.used()+16,r.mineMultiplier(),r.equipmentMultiplier(),r.resources(),r.duration(),
                r.payout(),r.sold(),r.toolId(),r.toolLevel(),r.cardMultiplier(),r.progressionMultiplier(),r.synergyMultiplier(),r.activeSynergy(),r.exitBonus());
            after=after.withRound(roomy);
            // Inject on disk after the session loaded, with a level-up available; mining must not confirm, nor partially award.
            Profile flooded=after.withProgression(new ProgressionData(1,ProgressionCatalog.experienceForNextLevel(1)-1,0,Map.of(),Map.of()));
            Profile.save(p,flooded);byte[] keep=Files.readAllBytes(previous(p));byte[] poison={17,99,4};
            Files.write(primary(p),poison);int priorEvents=events,priorNotices=p.notices;p.verifyFeedback=true;
            ore(l,three);p.gameMode.destroyBlock(three);
            ck(ProfileBoundary.isHeld(p),"failed accepted lot held");
            ck(p.notices==priorNotices&&events==priorEvents,"no level-up or acceptance event after failed joint commit");
            ck(p.getData(ModContent.PROFILE).equals(flooded),"attachment has no partial XP/resources/mastery");
            ck(Arrays.equals(Files.readAllBytes(previous(p)),keep)&&Arrays.equals(Files.readAllBytes(primary(p)),poison),"preserved bytes on fault");
            ck(Profile.of(peer).equals(peerBefore),"other actor unaffected on fault");
            Files.writeString(Path.of("PASSED"),"PROFILE_LOT_DEDICATED_OK "+checks+"\n");
        }catch(Throwable t){t.printStackTrace();}finally{srv.halt(false);}
    }
}
