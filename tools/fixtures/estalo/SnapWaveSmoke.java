package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import static br.com.mineflux.core.Infinity.*;

/** Dedicated QA-only overlay. Real Minecraft/NeoForge and FakePlayers in a new world,
 * actual GameMode.destroyBlock, mining events, ProfileStore and InfinityService.handle.
 * FakePlayer tick/teleport packets are not client acknowledgement or human multiplayer.
 */
public final class SnapWaveSmoke {
    private static final class Probe extends FakePlayer {
        Probe(ServerLevel level,GameProfile profile){super(level,profile);}
        @Override public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){
            if(level!=serverLevel())throw new IllegalStateException("fixture crossed dimension");
            super.teleportTo(level,x,y,z,yaw,pitch);moveTo(x,y,z,yaw,pitch);
        }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component text,boolean actionBar){}
    }
    private static Probe actor,peer;
    private static String round;
    private static BlockPos deny;
    private static int denialCount,allTraces,mindTraces,checks;
    private static final List<SnapWire.Message> outbound=new ArrayList<>();
    private static final Map<BlockPos,Integer> accepted=new LinkedHashMap<>();
    private static boolean armed;
    private SnapWaveSmoke(){}
    private static void check(boolean ok,String label){
        if(!ok)throw new IllegalStateException("Snap fixture: "+label);
        checks++;System.out.println("SNAP_SERVER_CHECK_OK "+label);
    }

    /** QA call site injected AFTER the real PacketDistributor call in disposable SnapNet only.
     * No gameplay event, cancellation or player persistence. Not a network delivery claim.
     * Codec roundtrip on bounded cosmetic message only; no private profile data emitted.
     */
    public static void observePacket(ServerPlayer recipient,SnapWire.Message message){
        if(!armed)return;
        // Do not throw from packet interception (SnapWaveAdapter isolates cosmetic
        // exceptions); save violations and verify from the fixture's main assertions.
        if(recipient!=actor||!recipient.getUUID().equals(message.key().owner())
                ||!UUID.fromString(round).equals(message.key().round())){
            foreignPacket=true;return;
        }
        try{outbound.add(SnapWire.decode(SnapWire.encode(message)));}
        catch(RuntimeException bad){badPacket=true;}
    }
    private static boolean foreignPacket,badPacket;
    /** Count construction of legacy Trace packets in disposable InfinityNet.Trace.
     * All production code, send paths and packet contents otherwise unchanged.
     */
    public static void observeTrace(int gem){
        if(!armed)return;
        if(gem==ALL)allTraces++;
        if(gem==MIND)mindTraces++;
    }
    /** Real post-accepted event observer, only synthetic actor's current round.
     * Maps position to accepted quantity in memory; never changes the event/world.
     */
    public static void observeCollection(MiningResultEvent event){
        if(!armed||event.miner!=actor||!round.equals(event.roundId))return;
        if(event.origin==MiningResultEvent.Origin.DERIVED&&event.accepted>0)
            accepted.merge(event.position.immutable(),event.accepted,Integer::sum);
    }
    /** Dedicated negative test only. Registered HIGHEST on the actual event bus;
     * cancel one preselected candidate after scheduling to exercise true GameMode veto.
     * Not a gameplay observer in the shipped mod.
     */
    public static void veto(BlockEvent.BreakEvent event){
        if(armed&&event.getPlayer()==actor&&deny!=null&&deny.equals(event.getPos())&&GearMining.derived(actor)){
            denialCount++;event.setCanceled(true);
        }
    }
    private static void resetObservations(){
        outbound.clear();accepted.clear();foreignPacket=badPacket=false;
        denialCount=allTraces=mindTraces=0;deny=null;
    }
    private static void cleanObservation(){
        check(!foreignPacket&&!badPacket,"owner-only valid wire messages");
        check(allTraces==0,"no legacy ALL Trace");
    }
    private static CompoundTag data(){
        return actor.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("mineflux_infinity_v1");
    }
    private static MiningRound current(){return Profile.of(actor).round();}
    private static void resetCastForIndependentCase(){
        InfinityService.forget(actor);
        data().remove("until");
        data().putInt("used",SPACE|TIME);
        resetObservations();
    }
    private static void poseAndAim(BlockPos center){
        actor.moveTo(center.getX()+.5,center.getY()+1,center.getZ()+.5,0f,0f);
        actor.setOnGround(true);
        Vec3 delta=center.getCenter().subtract(actor.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,Math.hypot(delta.x,delta.z)));
        actor.setYRot(yaw);actor.setYHeadRot(yaw);actor.setXRot(pitch);
        var hit=actor.pick(actor.blockInteractionRange(),1,false);
        check(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK&&b.getBlockPos().equals(center),"real server raycast origin");
    }
    private static int send(String requestedRound){
        actor.tickCount+=4;
        InfinityService.handle(actor,new InfinityNet.Request(8,requestedRound));
        return actor.tickCount;
    }
    /** FakePlayer.tick intentionally no-op. Invoke real production advance once per
     * synthetic player tick; no manual GearMining call or direct adapter call.
     */
    private static void through(int castTick,int age){
        while(actor.tickCount<castTick+age){actor.tickCount++;InfinityService.advance(actor);}
    }
    private static int totalAccepted(){return accepted.values().stream().mapToInt(Integer::intValue).sum();}
    private static List<SnapWire.Start> starts(){return outbound.stream().filter(m->m instanceof SnapWire.Start).map(m->(SnapWire.Start)m).toList();}
    private static List<SnapWire.Batch> batches(){return outbound.stream().filter(m->m instanceof SnapWire.Batch).map(m->(SnapWire.Batch)m).toList();}
    private static List<SnapWire.End> ends(){return outbound.stream().filter(m->m instanceof SnapWire.End).map(m->(SnapWire.End)m).toList();}
    private static Set<BlockPos> confirmed(){
        var positions=new LinkedHashSet<BlockPos>();
        if(starts().isEmpty()){check(batches().isEmpty(),"no orphan batch");return positions;}
        var start=starts().getFirst();
        for(var batch:batches()){
            check(batch.key().equals(start.key())&&batch.count()<=6&&batch.age()>=18&&batch.age()<=46,"batch key/bounds/age");
            for(int i=0;i<batch.count();i++){
                var p=start.origin().offset(batch.offset(i));
                check(positions.add(new BlockPos(p.x(),p.y(),p.z())),"no repeated confirmed position");
            }
        }
        return positions;
    }
    private static void startContract(BlockPos center,long before,long after,MiningRound previous){
        check(starts().size()==1&&batches().isEmpty()&&ends().isEmpty(),"Start only, before contact");
        var msg=starts().getFirst();
        check(msg.origin().equals(new SnapWire.Point(center.getX(),center.getY(),center.getZ()))
                &&msg.face()==1&&msg.effects()==(ALL&~(SPACE|TIME)),"server-hit face and effective stone mask");
        check(data().getLong("until")>=before+180000&&data().getLong("until")<=after+180000,"existing 180 second cooldown");
        var now=current();
        check(now.capacity()==previous.capacity()&&now.endsAt()==previous.endsAt()
                &&now.resources().equals(previous.resources()),"spent Space/Time not reapplied or premature collection");
    }
    private static void endContract(boolean cancelled,int age){
        check(ends().size()==1&&ends().getFirst().cancelled()==cancelled&&ends().getFirst().age()==age
                &&ends().getFirst().key().equals(starts().getFirst().key()),"exact single End at expected age");
    }
    private static BlockPos o(BlockPos base,int x,int z){return base.offset(x,0,z);}
    private static void quarry(ServerLevel level,BlockPos center,Map<BlockPos,BlockState> placed){
        var room=MineManager.chamber(actor);
        // Fixture-only material arrangement in an already generated disposable
        // private pit. Remove only its known mineable cells in the cast radius.
        for(var mutable:BlockPos.betweenClosed(center.offset(-5,-5,-5),center.offset(5,0,5))){
            var q=mutable.immutable();
            if(room.mineable(q))level.setBlock(q,Blocks.AIR.defaultBlockState(),3);
        }
        for(var entry:placed.entrySet()){
            check(room.mineable(entry.getKey()),"synthetic ore inside official mineable bounds");
            level.setBlock(entry.getKey(),entry.getValue(),3);
        }
        level.setBlock(center.above(),Blocks.AIR.defaultBlockState(),3);
        level.setBlock(center.above(2),Blocks.AIR.defaultBlockState(),3);
        poseAndAim(center);
    }
    private static void peerUnchanged(MiningRound original,long coins){
        check(Profile.of(peer).round().equals(original)&&Profile.of(peer).coins()==coins,"peer round and balance unchanged");
    }
    public static void run(ServerStartedEvent event){
        try{
            var server=event.getServer();
            check(server.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("snap-wave-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_SNAP_QA_ONLY")
                    &&!Files.exists(Path.of("PASSED")),"isolated guard");
            var level=server.getLevel(MineManager.MINES);
            check(level!=null,"actual MINES level");
            actor=new Probe(level,new GameProfile(UUID.fromString("42986faa-be20-45a5-b3f5-e77fb4f05401"),"FluxSnapQA"));
            peer=new Probe(level,new GameProfile(UUID.fromString("42986faa-be20-45a5-b3f5-e77fb4f05402"),"FluxSnapPeerQA"));
            actor.setGameMode(GameType.SURVIVAL);peer.setGameMode(GameType.SURVIVAL);
            var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,1).select(Gear.INDUSTRIAL);
            for(var p:List.of(actor,peer))Profile.save(p,Profile.EMPTY.withGear(gear,0));
            MineManager.startPair(actor,peer,MineLayout.Mine.IRON);
            var room=MineManager.chamber(actor);
            round=current().id();
            check(room!=null&&current().active()&&MineManager.chamber(peer).x()==room.x(),"actual pair round and room");
            check(MineManager.validLoan(actor,actor.getMainHandItem()),"actual bound loan");
            check(room.attributes().luck()==0&&room.attributes().fortuneBonus()==0
                    &&!Economy.PRICES.containsKey("minecraft:cobblestone"),"deterministic base lot");
            peer.moveTo(room.x()+.5,MineLayout.FLOOR+1,7.5,0f,0f);
            var peerRound=Profile.of(peer).round();long peerCoins=Profile.of(peer).coins();
            var center=new BlockPos(room.x(),MineLayout.FLOOR,0);
            var mind=o(center,-1,0);var denied=o(center,-2,0);var stone=o(center,2,0);
            var hit2=o(center,0,2);var hit3=o(center,3,0);
            var coal=Blocks.COAL_ORE.defaultBlockState();
            var blocks=new LinkedHashMap<BlockPos,BlockState>();
            blocks.put(center,coal);blocks.put(mind,coal);blocks.put(denied,coal);
            blocks.put(stone,Blocks.STONE.defaultBlockState());blocks.put(hit2,coal);blocks.put(hit3,coal);
            quarry(level,center,blocks);
            InfinityService.sync(actor,false,false);armed=true;
            // Locked, wrong round, invalid server target: no start, no cooldown.
            send(round);check(outbound.isEmpty()&&data().getLong("until")==0,"locked action refused");
            data().putIntArray("manual",new int[]{40,40,40,40,40,40});
            data().putInt("used",SPACE|TIME);
            check(stage(data().getIntArray("manual"))==6,"synthetic full stage");
            check(actor.blockPosition().equals(center.above())&&!MindFlight.inReach(0,-1,0)
                    &&MindFlight.inReach(-1,-1,0)&&rank(data().getIntArray("manual")[5])==1
                    &&MindFlight.roster(Profile.of(actor).gear(),1).size()==1,
                    "Mind cannot choose column beneath actor; one nearest lateral tool");
            send(peerRound.id());check(outbound.isEmpty()&&data().getLong("until")==0,"foreign round refused");
            level.setBlock(center,Blocks.BEDROCK.defaultBlockState(),3);poseAndAim(center);
            send(round);check(outbound.isEmpty()&&data().getLong("until")==0,"protected target refused");
            level.setBlock(center,coal,3);poseAndAim(center);
            check(current().used()==0,"no rejected action collected");

            // Real Mind flight at age12 is a distinct DERIVED event; it cannot appear
            // as Snap ash. Planned BreakEvent veto is active only for this specific block.
            deny=denied;
            var beforeRound=current();long before=System.currentTimeMillis(),coins=Profile.of(actor).coins();
            int cast=send(round);long after=System.currentTimeMillis();
            startContract(center,before,after,beforeRound);
            through(cast,17);
            check(level.isEmptyBlock(mind)&&accepted.containsKey(mind)&&mindTraces>=1,"real Mind collection before snap contact");
            check(batches().isEmpty()&&ends().isEmpty()&&level.getBlockState(center).is(Blocks.COAL_ORE),"no premature snap damage or ash");
            through(cast,18);
            var proof=confirmed();
            check(proof.equals(Set.of(center,hit2,hit3)),"only actual accepted and removed snap coordinates");
            check(accepted.keySet().equals(Set.of(mind,center,hit2,hit3)),"actual positive receipt set (including separate Mind)");
            for(var q:proof)check(level.isEmptyBlock(q),"confirmed block actually removed");
            check(denialCount==1&&level.getBlockState(denied).is(Blocks.COAL_ORE),"real BreakEvent veto leaves block");
            check(level.isEmptyBlock(stone)&&!accepted.containsKey(stone),"destroyed stone without accepted resources not confirmed");
            check(current().used()==beforeRound.used()+totalAccepted()&&Profile.of(actor).coins()==coins,"real bag delta, no direct currency payout");
            endContract(false,18);cleanObservation();peerUnchanged(peerRound,peerCoins);
            int sent=outbound.size();long until=data().getLong("until");send(round);
            check(outbound.size()==sent&&data().getLong("until")==until,"cooldown replay refused");

            // New orthogonal case on same synthetic round. Remove only the old
            // registered effects and reset fixture cooldown between scenarios.
            resetCastForIndependentCase();
            quarry(level,center,Map.of(center,coal,mind,coal));
            beforeRound=current();before=System.currentTimeMillis();cast=send(round);after=System.currentTimeMillis();
            startContract(center,before,after,beforeRound);
            ItemStack exactLoan=actor.getMainHandItem().copy();
            actor.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            check(!MineManager.validLoan(actor,actor.getMainHandItem()),"loan removal actually invalid");
            through(cast,1);endContract(true,1);
            through(cast,24);
            check(batches().isEmpty()&&accepted.isEmpty()&&current().resources().equals(beforeRound.resources())
                    &&level.getBlockState(center).is(Blocks.COAL_ORE),"cancelled charge did not mine");
            cleanObservation();
            actor.setItemInHand(InteractionHand.MAIN_HAND,exactLoan);
            check(MineManager.validLoan(actor,actor.getMainHandItem()),"same fixture loan restored");

            // Last available bag slot. The age12 Mind destroys zero-price stone;
            // the snap contact fills bag on its very first coal, with >6 queued
            // candidates. Next original advance gate cancels without further mining.
            resetCastForIndependentCase();
            int fill=current().capacity()-current().used()-1;
            check(fill>0&&MineManager.collect(actor,Map.of("minecraft:coal",fill))==fill,"prefill via real collector");
            check(current().used()==current().capacity()-1,"one free bag slot");
            var nearFull=new LinkedHashMap<BlockPos,BlockState>();
            nearFull.put(center,coal);nearFull.put(mind,Blocks.STONE.defaultBlockState());
            for(var q:List.of(o(center,2,0),o(center,3,0),o(center,4,0),
                    o(center,-2,0),o(center,-3,0),o(center,0,2),o(center,0,3)))nearFull.put(q,coal);
            quarry(level,center,nearFull);
            beforeRound=current();before=System.currentTimeMillis();coins=Profile.of(actor).coins();
            cast=send(round);after=System.currentTimeMillis();startContract(center,before,after,beforeRound);
            through(cast,17);
            check(level.isEmptyBlock(mind)&&accepted.isEmpty()&&current().used()==beforeRound.used(),"Mind zero-price stone does not fill bag");
            through(cast,18);
            check(current().used()==current().capacity()&&accepted.equals(Map.of(center,1)),"last slot filled exactly once");
            check(confirmed().equals(Set.of(center))&&level.isEmptyBlock(center)&&ends().isEmpty(),"valid final slot receipt before cancelled remaining queue");
            through(cast,19);endContract(true,19);
            int count=outbound.size();through(cast,65);
            check(outbound.size()==count&&current().used()==current().capacity()&&Profile.of(actor).coins()==coins,
                    "full bag gate stopped queued wave without payout or replay");
            for(var q:nearFull.keySet())if(!q.equals(center)&&!q.equals(mind))
                check(level.getBlockState(q).is(Blocks.COAL_ORE),"queued coal remains after cap");
            cleanObservation();peerUnchanged(peerRound,peerCoins);

            armed=false;deny=null;InfinityService.forget(actor);InfinityService.forget(peer);
            Files.writeString(Path.of("PASSED"),"SNAP_SERVER_OK actual action8; accepted/removal; veto/zero/Mind exclusion; full bag; cancel; two synthetic participants\n");
            System.out.println("SNAP_SERVER_TOTAL_CHECKS "+checks);
            server.halt(false);
        }catch(Exception ex){
            armed=false;System.err.println("SNAP_SERVER_FAILED "+ex);ex.printStackTrace(System.err);
            throw new IllegalStateException("Snap dedicated verification",ex);
        }
    }
}
