package br.com.mineflux.trial;

import br.com.mineflux.core.trial.ConfluenceTrial;
import br.com.mineflux.core.trial.ConfluenceTrial.Phase;
import br.com.mineflux.trial.world.TrialWorld;
import br.com.mineflux.core.SanctuaryTrial.*;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.net.SanctuaryNet;
import br.com.mineflux.net.TrialNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuarySave;
import br.com.mineflux.sanctuary.SanctuaryService;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Dedicated QA overlay compiled only in a disposable project. Two synthetic actors
 * exercise actual server registrations, station packet, floor ray, physical walking,
 * world transition and gzip player NBT. Not real GUI, client network or human playtest.
 * No call to core.act/award and no access to the service's private encounter state.
 */
public final class TrialLifecycleSmoke {
    static final String FINISH="INFINITY_TRIAL_LIFECYCLE_OK two routes and replay/lifecycle";
    static final String REOPEN="INFINITY_TRIAL_REOPEN_OK preserved proofs and safe interrupted return";
    private static final BlockPos ENTRY=new BlockPos(15,65,4);
    private static final BlockPos[] PLATES={floor(7,31),floor(23,31),floor(7,37),floor(23,37)};
    private static final BlockPos BENCH_WAIT=new BlockPos(0,65,-44);
    private static MinecraftServer server;
    private static ServerLevel sanctuary,trial;
    private static Probe owner,peer;
    private static int ticks,checks,scenario,step,elapsed,ix,clickWait;
    private static int maskBefore,peerMask;
    private static String phase;
    private static boolean trialScheduled;
    private static ConfluenceTrial.Snapshot previous;
    private static ArrayDeque<BlockPos> path;
    private static BlockPos destination;
    private static boolean sawTrial,sawMark,invalidChecked,sawTimeout;
    private static State expected,otherExpected;
    private static SanctuaryNet.Request oldRequest;
    private record Leg(BlockPos at,BlockPos target,int progress,Phase expectedPhase,boolean style) {}
    private static List<Leg> legs=List.of();
    private record State(Profile profile,CompoundTag data,ListTag inventory,int xp) {}
    // FakePlayer shares an unconnected dummy Connection. NeoForge's real dimension
    // transfer consults channel attributes; attach one real in-process Netty channel
    // to this synthetic fixture only. No socket, login, client or negotiated payloads.
    private static io.netty.channel.embedded.EmbeddedChannel fixtureChannel;
    // FakePlayers do not maintain normal client chunk tracking. Keep only the
    // same bounded fixture regions resident, with their own QA-only tickets.
    private static final TicketType<ChunkPos> QA_RESIDENT=TicketType.create(
            "mineflux_trial_qa_resident",Comparator.comparingLong(ChunkPos::toLong),0);
    private record Resident(ServerLevel level,ChunkPos chunk) {}
    private static final Set<Resident> RESIDENTS=new LinkedHashSet<>();
    private static int residentsWait;
    private static void pin(ServerLevel level,int x,int z){
        var chunk=new ChunkPos(x,z);var r=new Resident(level,chunk);
        if(!RESIDENTS.contains(r)){
            level.getChunkSource().addRegionTicket(QA_RESIDENT,chunk,0,chunk);
            RESIDENTS.add(r);
        }
    }
    private static boolean residentsReady(){
        for(var r:RESIDENTS)
            if(r.level().getChunkSource().getChunkNow(r.chunk().x,r.chunk().z)==null)return false;
        return !RESIDENTS.isEmpty();
    }
    private static void releaseResidents(){
        for(var r:RESIDENTS)r.level().getChunkSource().removeRegionTicket(QA_RESIDENT,r.chunk(),0,r.chunk());
        RESIDENTS.clear();
    }
    private static void diagnosePath(BlockPos start,BlockPos goal,int visited){
        System.err.println("INFINITY_TRIAL_PATH_DIAG visited="+visited+" start="+start+" goal="+goal);
        for(int cx=0;cx<=1;cx++)for(int cz=0;cz<=3;cz++)
            System.err.println("INFINITY_TRIAL_CHUNK "+cx+","+cz+" full="+(trial.getChunkSource().getChunkNow(cx,cz)!=null));
        // Never load missing chunks while diagnosing the failure.
        var points=new LinkedHashSet<BlockPos>();points.add(start);points.add(goal);
        if(start.equals(ENTRY)&&goal.equals(feet(7,11))){
            int[][] route={{14,4},{13,4},{12,4},{11,4},{11,5},{11,6},{11,7},
                {10,7},{9,7},{8,7},{7,7},{7,8},{7,9},{7,10}};
            for(var p:route)points.add(feet(p[0],p[1]));
        }
        for(var p:points){
            boolean full=trial.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
            if(!full){System.err.println("INFINITY_TRIAL_CELL "+p+" unloaded");continue;}
            var floor=trial.getBlockState(p.below());
            System.err.println("INFINITY_TRIAL_CELL "+p+" loaded="+trial.hasChunkAt(p)
                    +" floor="+floor+" sturdy="+floor.isFaceSturdy(trial,p.below(),Direction.UP)
                    +" feet="+trial.getBlockState(p)+" head="+trial.getBlockState(p.above())
                    +" fluids="+trial.getFluidState(p)+","+trial.getFluidState(p.above()));
        }
    }
    private static void closeFixtureChannel(){
        if(fixtureChannel!=null&&fixtureChannel.isOpen()){
            boolean pending=fixtureChannel.finishAndReleaseAll();
            if(pending||fixtureChannel.isOpen())throw new IllegalStateException("fixture transport did not close empty");
        }
    }
    private static void attachFixtureChannel(FakePlayer p){
        var dummy=p.connection.getConnection();
        if(dummy.channel()==null){
            if(fixtureChannel!=null)throw new IllegalStateException("synthetic shared connection changed");
            fixtureChannel=new io.netty.channel.embedded.EmbeddedChannel(dummy);
        }
        if(dummy.channel()!=fixtureChannel || !fixtureChannel.isActive())
            throw new IllegalStateException("synthetic connection not attached to fixture channel");
    }
    private static final class Probe extends FakePlayer {
        int transits;
        Probe(ServerLevel l,int n) {
            super(l,new GameProfile(UUID.fromString(String.format("a7c05300-276a-41da-9fc2-0000000000%02d",n)),
                    "TrialQA"+n));
            attachFixtureChannel(this);
        }
        @Override public void displayClientMessage(Component msg,boolean actionBar) {}
        @Override public void teleportTo(ServerLevel dest,double x,double y,double z,float yaw,float pitch) {
            // FakePlayer's network handler does not ack position. Execute actual
            // ServerPlayer dimension transfer; only update local feet when the
            // production call selected this destination AND actual transfer succeeded.
            super.teleportTo(dest,x,y,z,yaw,pitch);
            if(serverLevel()!=dest)throw new IllegalStateException("synthetic actor failed real server dimension transfer");
            transits++;
            moveTo(x,y,z,yaw,pitch);setOnGround(true);setDeltaMovement(Vec3.ZERO);
        }
    }
    private static void check(boolean ok,String what) {
        if(!ok)throw new IllegalStateException("Infinity Trial QA: "+what);
        System.out.println("INFINITY_TRIAL_CHECK_OK "+(++checks)+" "+what);
    }
    private static BlockPos floor(int x,int z){return new BlockPos(x,64,z);}
    private static BlockPos feet(int x,int z){return new BlockPos(x,65,z);}
    private static Vec3 center(BlockPos p){return new Vec3(p.getX()+.5,p.getY(),p.getZ()+.5);}
    private static CompoundTag persisted(Probe p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    private static int marks(Probe p){return InfinityTrialSave.routes(p.getPersistentData());}
    private static void rank(Probe p,int n){persisted(p).getCompound("mineflux_infinity_v1").putIntArray("manual",new int[]{n,n,n,n,n,n});}
    private static void pose(Probe p,BlockPos pos){
        p.setShiftKeyDown(false);p.setPose(Pose.STANDING);
        var c=center(pos);p.moveTo(c.x,c.y,c.z,0,0);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);
    }
    private static void aim(Probe p,Vec3 target){
        var d=target.subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYRot(yaw);p.setYHeadRot(yaw);
        p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    private static Probe spawn(ServerLevel l,int n,BlockPos at,boolean seed){
        var p=new Probe(l,n);p.setGameMode(GameType.ADVENTURE);pose(p,at);l.addNewPlayer(p);
        if(seed){
            Profile.save(p,Profile.EMPTY.withCoins(37_215L+n).withVisited().withPreviousMode(GameType.SURVIVAL.getId()));
            InfinityService.sync(p,false,false);
            rank(p,120);
            // Legitimate prerequisite profile only; actual v0.51/52 acceptance is
            // exercised separately. Never seed the mark or active proof.
            var infinity=persisted(p).getCompound("mineflux_infinity_v1");
            infinity.putInt("prestige",5);infinity.putInt("path",2);
            infinity.putInt("trial",19);infinity.putLong("deadline",123456789L);
            infinity.putString("activeRound","old-flux-round");
            var progress=new CompoundTag();progress.putInt("version",1);
            progress.putInt("witnessed",63);progress.putInt("recorded",63);
            var equipped=new CompoundTag();
            for(var gem:Gem.values())equipped.putString(gem.name(),
                    Arrays.stream(Style.values()).filter(s->s.gem==gem).findFirst().orElseThrow().id());
            progress.put("equipped",equipped);persisted(p).put(SanctuarySave.KEY,progress);
            // Legacy Guardian state is a sentinel, not an authorization shortcut.
            var guardian=new CompoundTag();guardian.putInt("version",1);guardian.putInt("seals",21);
            persisted(p).put("mineflux_guardian_v1",guardian);
            persisted(p).putString("fixture_other_mod","intact");
            p.getInventory().setItem(7,new ItemStack(Items.DIAMOND,7));p.totalExperience=91+n;
        }
        return p;
    }
    private static State state(Probe p){
        var data=p.getPersistentData().copy();
        data.getCompound(Player.PERSISTED_NBT_TAG).remove(InfinityTrialSave.KEY);
        return new State(Profile.of(p),data,p.getInventory().save(new ListTag()),p.totalExperience);
    }
    private static void unchanged(Probe p,State old,String label){
        check(state(p).equals(old),label+" legacy/profile, coins, XP, inventory, Sanctuary, Guardian and old trial");
    }
    private static void station(Probe p){
        var a=SanctuaryPlan.stations().stream().filter(s->s.id().equals("arena")).findFirst().orElseThrow();
        check(p.serverLevel()==sanctuary,"station only in Sanctuary");
        pose(p,a.stand());
        aim(p,a.block().getCenter().add(a.face().getStepX()*.499,a.face().getStepY()*.499,a.face().getStepZ()*.499));
        var ray=p.pick(4.5,1,false);
        check(ray instanceof BlockHitResult r&&ray.getType()==HitResult.Type.BLOCK
                &&r.getBlockPos().equals(a.block())&&r.getDirection()==a.face(),"real arena ray");
        p.tickCount+=5;
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,
                a.block(),(BlockHitResult)ray));
    }
    private static Object session(Probe p)throws Exception{
        Field f=SanctuaryService.class.getDeclaredField("SESSIONS");f.setAccessible(true);
        return ((Map<?,?>)f.get(null)).get(p);
    }
    private static SanctuaryNet.View view(Probe p)throws Exception{
        var s=session(p);if(s==null)throw new IllegalStateException("no real station session");
        var m=SanctuaryService.class.getDeclaredMethod("view",ServerPlayer.class,s.getClass(),boolean.class);
        m.setAccessible(true);
        var v=(SanctuaryNet.View)m.invoke(null,p,s,true);
        check(v.open()&&v.kind().equals("arena")&&v.trialRoutes()==marks(p)
                &&v.trialActive()==TrialService.engaged(p),"private arena status");
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            SanctuaryNet.View.CODEC.encode(buf,v);
            check(v.equals(SanctuaryNet.View.CODEC.decode(buf))&&buf.readableBytes()==0,"view codec round trip");
        }finally{buf.release();}
        return v;
    }
    private static void trialView(Probe p,ConfluenceTrial.Snapshot s){
        var v=TrialService.view(p);
        check(v!=null&&v.active()&&v.phase().equals(s.phase().name())&&v.route().equals(s.route().name())
                &&v.plates().equals(s.plates())&&v.routeMedals()==marks(p),"actual owner-only trial payload");
        check(TrialService.view(peer)==null,"foreign actor has no private trial payload");
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            TrialNet.View.CODEC.encode(buf,v);
            check(v.equals(TrialNet.View.CODEC.decode(buf))&&buf.readableBytes()==0,"trial codec round trip");
        }finally{buf.release();}
    }
    private static void exit(Probe p){
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            TrialNet.Exit.CODEC.encode(buf,new TrialNet.Exit());
            check(new TrialNet.Exit().equals(TrialNet.Exit.CODEC.decode(buf))&&buf.readableBytes()==0,
                    "exit packet carries no client-supplied score");
            // Same server-side function called by the verified payload handler.
            TrialService.cancel(p);
        }finally{buf.release();}
    }
    private static SanctuaryNet.Request request(Probe p,String style)throws Exception{
        var v=view(p);
        check(!v.token().isEmpty(),"server issued token");
        return new SanctuaryNet.Request("infinite_trial",style,v.token(),v.revision());
    }
    private static void send(Probe p,SanctuaryNet.Request r){p.tickCount+=5;SanctuaryService.request(p,r);}
    private static boolean passable(BlockPos p){
        return p.getY()==65&&p.getX()>=0&&p.getX()<=30&&p.getZ()>=0&&p.getZ()<=62
                &&trial.hasChunkAt(p)&&trial.getBlockState(p.below()).isFaceSturdy(trial,p.below(),Direction.UP)
                &&trial.getBlockState(p).isAir()&&trial.getBlockState(p.above()).isAir()
                &&trial.getFluidState(p).isEmpty()&&trial.getFluidState(p.above()).isEmpty();
    }
    private static ArrayDeque<BlockPos> search(BlockPos start,BlockPos goal){
        var prev=new HashMap<BlockPos,BlockPos>();var q=new ArrayDeque<BlockPos>();
        prev.put(start,start);q.add(start);
        while(!q.isEmpty()&&prev.size()<=2048){
            var a=q.remove();if(a.equals(goal))break;
            for(var dir:List.of(Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST)){
                var b=a.relative(dir);
                if(!prev.containsKey(b)&&passable(b)){prev.put(b,a);q.add(b);}
            }
        }
        if(!prev.containsKey(goal))diagnosePath(start,goal,prev.size());
        check(prev.containsKey(goal),"walkable path "+start+" -> "+goal);
        var out=new ArrayDeque<BlockPos>();
        for(var a=goal;!a.equals(start);a=prev.get(a))out.addFirst(a);
        return out;
    }
    private static boolean walk(Probe p,BlockPos target){
        if(p.position().distanceToSqr(center(target))<=.07*.07)return true;
        if(!target.equals(destination)||path==null||path.isEmpty()){
            destination=target;path=search(p.blockPosition(),target);
        }
        var next=path.isEmpty()?target:path.peek();
        var delta=center(next).subtract(p.position());
        double dist=delta.horizontalDistance();
        if(dist<=.06){if(!path.isEmpty())path.remove();return false;}
        var move=new Vec3(delta.x,0,delta.z).scale(Math.min(.30,dist)/dist);
        var before=p.position();p.move(MoverType.SELF,move);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);
        if(p.position().distanceToSqr(before)<.000001)
            throw new IllegalStateException("fixture movement blocked "+before+" -> "+next);
        return false;
    }
    private static BlockHitResult ray(Probe p,BlockPos at){
        aim(p,new Vec3(at.getX()+.5,at.getY()+.999,at.getZ()+.5));
        var ray=p.pick(4.5,1,false);
        check(ray instanceof BlockHitResult h&&h.getType()==HitResult.Type.BLOCK
                &&h.getBlockPos().equals(at)&&h.getDirection()==Direction.UP,"actual floor ray "+at);
        return (BlockHitResult)ray;
    }
    private static void click(Probe p,BlockPos at,InteractionHand hand,BlockHitResult hit){
        p.tickCount+=5;
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,hand,at,hit));
    }
    private static Leg move(int x,int z,int progress){
        return new Leg(feet(x,z),null,progress,null,false);
    }
    private static Leg action(BlockPos at,Phase next){
        return new Leg(at.above().south(),at,-1,next,false);
    }
    private static List<Leg> itinerary(boolean b){
        var out=new ArrayList<Leg>();
        int x=b?23:7;
        out.add(move(x,11,-1));out.add(action(floor(x,16),null));out.add(action(floor(15,23),Phase.TEAR));
        // Independent explicit local circuit solution, no core solution oracle.
        // The B route uses the server-authorized, distinct IMPACTO style:
        // crouch-turn TL and BL together, then solve the remaining differences.
        if(b)out.add(new Leg(PLATES[0].above().south(),PLATES[0],-1,null,true));
        int[] rotations=b?new int[]{2,1,2,0}:new int[]{3,1,0,1};
        for(int i=0;i<4;i++)for(int j=0;j<rotations[i];j++)out.add(action(PLATES[i],null));
        out.add(action(floor(15,41),Phase.EXODUS));
        out.add(move(x,49,1));out.add(move(x,55,2));out.add(move(15,60,3));
        return List.copyOf(out);
    }
    private static boolean sameProgress(ConfluenceTrial.Snapshot a,ConfluenceTrial.Snapshot b){
        return a!=null&&b!=null&&a.phase()==b.phase()&&a.route()==b.route()
                &&a.shelter()==b.shelter()&&a.progress()==b.progress()&&a.plates().equals(b.plates())
                &&a.styleUsed()==b.styleUsed();
    }
    private static void drive(Probe p){
        var s=TrialService.snapshot(p);
        if(s==null)return;
        if(s.phase()==Phase.FAILED||s.phase()==Phase.CANCELLED)
            throw new IllegalStateException("valid path terminated: "+s);
        if(previous==null||s.phase()!=previous.phase()||s.progress()!=previous.progress()||!s.plates().equals(previous.plates())){
            System.out.println("INFINITY_TRIAL_BEAT "+scenario+" "+s.phase()+" "+s.route()+" "+s.shelter()
                    +" "+s.progress()+" "+s.plates()+" position="+p.position());
            previous=s;
        }
        if(s.phase()==Phase.COMPLETE){sawMark=true;trialView(p,s);return;}
        if(ix>=legs.size())return;
        var leg=legs.get(ix);
        if(!walk(p,leg.at()))return;
        if(leg.target()==null){
            // Deliberately wait for the pressure wave inside the second
            // shelter before exposing the echo during the final walkway.
            boolean safeWave = leg.progress()!=2 || s.pressureTicks()>140;
            if(leg.progress()<0||(leg.progress()<=2&&s.progress()>=leg.progress()&&safeWave)){
                ix++;destination=null;path=null;
            }
            return;
        }
        if(clickWait>0){clickWait--;return;}
        var at=leg.target();
        p.setShiftKeyDown(leg.style());p.setPose(leg.style()?Pose.CROUCHING:Pose.STANDING);
        var hit=ray(p,at);
        if(!invalidChecked){
            // Actual owner-offhand, incorrect ray and a bystander event. Client
            // supplied coordinates are accurate, but only valid server ray may act.
            click(p,at,InteractionHand.OFF_HAND,hit);
            check(sameProgress(s,TrialService.snapshot(p)),"offhand cannot progress");
            p.setYRot(p.getYRot()+180f);p.setXRot(-60f);
            click(p,at,InteractionHand.MAIN_HAND,hit);
            check(sameProgress(s,TrialService.snapshot(p)),"forged hit with wrong ray cannot progress");
            click(peer,at,InteractionHand.MAIN_HAND,hit);
            check(sameProgress(s,TrialService.snapshot(p)),"foreign actor cannot progress");
            invalidChecked=true;clickWait=6;return;
        }
        click(p,at,InteractionHand.MAIN_HAND,hit);
        var next=TrialService.snapshot(p);
        check(next!=null,"nonterminal action keeps session");
        if(leg.style()){
            check(next.style()==ConfluenceTrial.Style.IMPACTO&&next.styleUsed()
                    &&next.plates().equals(List.of(1,0,1,0)),"real crouch IMPACTO changes two circuit plates");
            p.setShiftKeyDown(false);p.setPose(Pose.STANDING);
        }
        if(leg.expectedPhase()!=null)check(next.phase()==leg.expectedPhase(),"proper phase after confirmed ray "+leg.expectedPhase());
        else check(!sameProgress(s,next),"valid floor interaction changes real state "+at);
        clickWait=6;ix++;destination=null;path=null;
    }
    private static void begin(int id,String mode) throws Exception{
        check(!TrialService.engaged(owner)&&!TrialService.engaged(peer),"no orphan reservation scenario "+id);
        elapsed=0;ix=0;step=1;clickWait=0;sawTrial=false;sawMark=false;invalidChecked=false;sawTimeout=false;
        destination=null;path=null;previous=null;legs=itinerary(id==1);
        maskBefore=marks(owner);peerMask=marks(peer);expected=state(owner);otherExpected=state(peer);
        check(owner.serverLevel()==sanctuary&&peer.serverLevel()==sanctuary,"participants at Sanctuary");
        // Must never move another player as part of admission.
        station(owner);oldRequest=request(owner,mode);
        var wrong=new SanctuaryNet.Request(oldRequest.action(),oldRequest.arg(),oldRequest.token(),oldRequest.revision()-1);
        send(owner,wrong);check(!TrialService.engaged(owner),"stale revision rejected");
        send(peer,oldRequest);check(!TrialService.engaged(peer),"foreign token rejected");
        send(owner,oldRequest);
        check(TrialService.engaged(owner)&&!TrialService.engaged(peer),"only owner reserves trial");
        send(owner,oldRequest);
        check(TrialService.engaged(owner),"replay does not duplicate or cancel reservation");
    }
    private static boolean inTrial(Probe p){return p.serverLevel()==trial;}
    private static void entryReady()throws Exception{
        if(!inTrial(owner)){
            check(TrialService.engaged(owner),"reservation retained while loading");
            if(elapsed>220)throw new IllegalStateException("entry did not arrive within bounded reserve");
            return;
        }
        if(TrialService.snapshot(owner)==null)return;
        check(trial.getEntity(owner.getUUID())==owner,"real player registered in destination");
        check(owner.blockPosition().distSqr(ENTRY)<=4,"production chose actual entry landing");
        check(!inTrial(peer),"peer not teleported");
        trialView(owner,TrialService.snapshot(owner));
        station(peer);send(peer,request(peer,"none"));
        check(!TrialService.engaged(peer)&&TrialService.engaged(owner)&&!inTrial(peer),"exclusive lease denies valid competing user");
        pose(peer,BENCH_WAIT);
        sawTrial=true;step=2;
        if(scenario==0){
            // An administratively moved unrelated actor cannot join the private
            // proof or cancel its owner. Use a legal nearby actual landing.
            BlockPos other=ENTRY.east();
            check(TrialWorld.safeLanding(trial,peer,other),"safe fixture intruder landing");
            peer.teleportTo(trial,other.getX()+.5,other.getY(),other.getZ()+.5,0,0);
            check(inTrial(peer)&&!TrialService.engaged(peer)&&TrialService.engaged(owner),
                    "externally moved visitor earns no lease and cannot revoke owner");
            step=5;
        }
    }
    private static void confirmReturn(boolean won,int bit){
        check(sawTrial&&!TrialService.engaged(owner)&&!inTrial(owner),"lease cleared and owner outside trial");
        check(owner.serverLevel()==sanctuary||HubManager.inHub(owner)||owner.serverLevel()==server.overworld(),
                "return to actual known safe world");
        check(marks(owner)==(won?maskBefore|bit:maskBefore),"correct permanent unique mark after "+scenario);
        check(marks(peer)==peerMask,"other player's marks intact");
        unchanged(owner,expected,"owner");
        unchanged(peer,otherExpected,"peer");
        if(owner.serverLevel()!=sanctuary)throw new IllegalStateException("expected available Sanctuary primary return");
        step=0;scenario++;
    }
    private static Probe restore(ServerLevel l,int n,CompoundTag data){
        var p=new Probe(l,n);
        p.load(data.copy());
        l.addNewPlayer(p);
        return p;
    }
    private static void login(Probe p){NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));}
    private static void logout(Probe p){NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));}
    private static void play()throws Exception{
        if(step==0){
            if(scenario==0){
                // Denied low stage and unsupported future NBT, with genuine panel.
                rank(owner,0);station(owner);send(owner,request(owner,"none"));
                check(!TrialService.engaged(owner),"rank-zero trial denial");
                rank(owner,120);
                persisted(owner).putString(InfinityTrialSave.KEY,"future save");
                var raw=owner.getPersistentData().copy();
                station(owner);send(owner,request(owner,"none"));
                check(!TrialService.engaged(owner)&&owner.getPersistentData().equals(raw),"deny unsupported data unchanged");
                persisted(owner).remove(InfinityTrialSave.KEY); // fixture-only artificial corruption cleanup
            }
            begin(scenario,(scenario==1||scenario==8)?"impact":"none");
        }
        elapsed++;
        if(elapsed>8200)throw new IllegalStateException("lifecycle scenario timed out "+scenario+" step "+step);
        if(step==1){entryReady();return;}
        if(step==5){
            check(TrialService.engaged(owner)&&inTrial(owner),"visitor eviction cannot cancel actual owner");
            if(inTrial(peer))return;
            check(peer.serverLevel()==sanctuary&&marks(peer)==peerMask,"visitor returned safely without proof");
            pose(peer,BENCH_WAIT.east(2));
            step=2;
        }
        if(step==2){
            if(scenario<=2){
                drive(owner);
                if(!TrialService.engaged(owner)||!inTrial(owner)){
                    step=3;
                    return;
                }
                if(sawMark||marks(owner)!=maskBefore)step=3;
                return;
            }
            if(scenario==3){
                exit(owner);step=3;return;
            }
            if(scenario==4){
                // Logout posts actual production event; restore a new instance of
                // same UUID in saved trial dimension and fire ordinary login.
                logout(owner);
                check(!TrialService.engaged(owner),"logout revokes owner");
                var saved=owner.saveWithoutId(new CompoundTag());
                var l=owner.serverLevel();l.removePlayerImmediately(owner,Entity.RemovalReason.DISCARDED);
                owner=restore(l,1,saved);login(owner);step=3;return;
            }
            if(scenario==5){
                owner.setHealth(0);
                check(!owner.isAlive(),"synthetic player actually nonliving");
                step=4;return;
            }
            if(scenario==6){
                // External relocation: production must not drag this actor back.
                var a=owner;var to=SanctuaryPlan.ARRIVAL;
                a.teleportTo(sanctuary,to.getX()+.5,to.getY(),to.getZ()+.5,0,0);
                step=3;return;
            }
            if(scenario==7){
                // Wait actual world ticks without input until phase-I timeout;
                // cannot accelerate the runtime clock or set a failure outcome.
                if(!TrialService.engaged(owner)||!inTrial(owner)){step=3;return;}
                if(TrialService.snapshot(owner)!=null&&TrialService.snapshot(owner).phase()==Phase.FAILED){
                    sawTimeout=TrialService.snapshot(owner).notice()==ConfluenceTrial.Notice.TIMEOUT;
                    step=3;
                }
                return;
            }
            if(scenario==8){
                rank(owner,40); // retains all six unlocked, loses active specialization
                step=3;return;
            }
            if(scenario==9){
                check(marks(owner)==3&&marks(peer)==0,"both route marks and no bystander mark");
                check(TrialService.engaged(owner)&&inTrial(owner),"interrupt active attempt at shutdown");
                NbtIo.writeCompressed(owner.saveWithoutId(new CompoundTag()),Path.of("fixture-owner.nbt"));
                NbtIo.writeCompressed(peer.saveWithoutId(new CompoundTag()),Path.of("fixture-peer.nbt"));
                finish("PASSED-1",FINISH);return;
            }
        }
        if(step==4){
            check(!owner.isAlive(),"production did not resurrect dead player");
            if(TrialService.engaged(owner))return;
            // FakePlayer has no actual death/respawn protocol. Restore living
            // replacement at the engine's safe Sanctuary spawn and send event.
            // Explicitly keep prohibition on reward; no claim of natural client respawn.
            var saved=owner.saveWithoutId(new CompoundTag());saved.putFloat("Health",owner.getMaxHealth());
            owner.serverLevel().removePlayerImmediately(owner,Entity.RemovalReason.DISCARDED);
            owner=new Probe(sanctuary,1);owner.load(saved);pose(owner,SanctuaryPlan.ARRIVAL);sanctuary.addNewPlayer(owner);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(owner,false));
            step=3;return;
        }
        if(step==3){
            if(TrialService.engaged(owner)||inTrial(owner))return;
            if(scenario==8)rank(owner,120); // restore fixture prerequisite only, after lease ended
            int bit=scenario==1?2:1;
            boolean won=scenario<=2;
            if(won)check(sawMark,"positive outcome physically confirmed even for replay");
            if(scenario==7)check(sawTimeout,"actual phase timeout observed");
            if(scenario==6)check(owner.serverLevel()==sanctuary
                    &&owner.blockPosition().equals(SanctuaryPlan.ARRIVAL),
                    "external movement was not overridden");
            confirmReturn(won,bit);
        }
    }
    private static void finish(String file,String marker)throws Exception{
        check(server.saveEverything(false,true,true),"save world");
        releaseResidents();
        closeFixtureChannel();
        Files.writeString(Path.of(file),marker+"\n");
        System.out.println(marker+" checks="+checks);
        var s=server;server=null;s.halt(false);
    }
    public static void run(ServerStartedEvent e){
        try{
            server=e.getServer();phase=System.getenv("MINEFLUX_INFINITY_TRIAL_PHASE");
            check(server.isDedicatedServer()
                    &&Path.of(".").toRealPath().getFileName().toString().equals("infinity-trial-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_INFINITY_TRIAL_DISPOSABLE")
                    &&("1".equals(phase)||"2".equals(phase))&&!Files.exists(Path.of("PASSED-"+phase)),
                    "disposable guard");
            sanctuary=server.getLevel(SanctuaryWorld.LEVEL);trial=server.getLevel(TrialWorld.DIMENSION);
            check(sanctuary!=null&&trial!=null&&HubManager.ensureBuilt(server)!=null,"separate managed worlds");
            // Both managed generators deliberately share a serialized build budget.
            // TrialWorld refuses a new job while Sanctuary is preparing/verifying.
            // Exercise that rejection, then start TrialWorld on a later READY tick.
            trialScheduled=false;
            check(SanctuaryWorld.ensureScheduled(server),"prepare actual Sanctuary dimension");
            if(!SanctuaryWorld.isReady(sanctuary))
                check(!TrialWorld.ensureScheduled(server),"Trial preparation blocked by active Sanctuary job");
        }catch(Exception e1){fail(e1);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||server!=e.getServer())return;
        try{
            if(++ticks>45000)throw new IllegalStateException("lifecycle global timeout");
            if(SanctuaryWorld.status(sanctuary).equals("HELD")||TrialWorld.status(server).equals("HELD"))
                throw new IllegalStateException("world held");
            if(!SanctuaryWorld.isReady(sanctuary))return;
            if(!trialScheduled){
                check(TrialWorld.ensureScheduled(server),"prepare actual Trial dimension after Sanctuary READY");
                trialScheduled=true;
            }
            if(!TrialWorld.isReady(server))return;
            if(owner==null){
                // Neither actor is a real network client; wait for FULL chunks
                // under a bounded fixture ticket instead of one-time getChunk().
                for(int x=-1;x<=0;x++)for(int z=-4;z<=-3;z++)pin(sanctuary,x,z);
                for(int x=0;x<=1;x++)for(int z=0;z<=3;z++)pin(trial,x,z);
                pin(sanctuary,SanctuaryPlan.ARRIVAL.getX()>>4,SanctuaryPlan.ARRIVAL.getZ()>>4);
                if(!residentsReady()){
                    if(++residentsWait>600)throw new IllegalStateException("fixture bounded FULL residency timeout: "+RESIDENTS.size());
                    return;
                }
                check(RESIDENTS.size()>=12&&RESIDENTS.size()<=13,"bounded fixture residency ready");
                if("2".equals(phase)){
                    owner=restore(trial,1,NbtIo.readCompressed(Path.of("fixture-owner.nbt"),NbtAccounter.create(1024L*1024)));
                    peer=restore(sanctuary,2,NbtIo.readCompressed(Path.of("fixture-peer.nbt"),NbtAccounter.create(1024L*1024)));
                    check(marks(owner)==3&&marks(peer)==0,"real compressed complete player NBT reopens");
                    check(!TrialService.engaged(owner)&&!TrialService.engaged(peer),"no persisted active attempt");
                    expected=state(owner);otherExpected=state(peer);
                    login(owner);login(peer);
                }else{
                    owner=spawn(sanctuary,1,BENCH_WAIT,true);peer=spawn(sanctuary,2,BENCH_WAIT.east(2),true);
                }
            }
            owner.tickCount++;peer.tickCount++;
            if("2".equals(phase)){
                if(inTrial(owner)||TrialService.engaged(owner))return;
                check(owner.serverLevel()==sanctuary&&!inTrial(peer),"safe interrupted return after JVM restart");
                unchanged(owner,expected,"reopened owner");unchanged(peer,otherExpected,"reopened peer");
                check(marks(owner)==3&&marks(peer)==0,"reopen cannot duplicate or erase marks");
                station(owner);view(owner);
                finish("PASSED-2",REOPEN);return;
            }
            play();
        }catch(Exception|AssertionError ex){fail(ex);}
    }
    private static void fail(Throwable e){
        System.err.println("INFINITY_TRIAL_LIFECYCLE_FAILED "+e);e.printStackTrace(System.err);
        try{releaseResidents();}catch(RuntimeException cleanup){e.addSuppressed(cleanup);}
        try{closeFixtureChannel();}catch(RuntimeException cleanup){e.addSuppressed(cleanup);}
        throw new IllegalStateException("Infinity Trial lifecycle dedicated gate",e);
    }
}
