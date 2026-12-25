package br.com.mineflux.ascension;
import br.com.mineflux.core.SanctuaryTrial;
import br.com.mineflux.core.ascension.AscensionEncounter;
import br.com.mineflux.core.ascension.AscensionEncounter.*;
import br.com.mineflux.guardian.*;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.net.SanctuaryNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.sanctuary.*;
import br.com.mineflux.trial.TrialService;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.MoverType;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Isolated dedicated server gate, not a multiplayer client or human playtest. */
public final class AscensionLeaseSmoke {
    private static MinecraftServer server;
    private static ServerLevel level;
    private static Probe owner, visitor;
    private static CompoundTag beforeOwner,beforeVisitor;
    private static int time,stage,wait;
    private static Vec3 expectedVisitor;
    private static final boolean JOURNEY="journey".equals(System.getenv("MINEFLUX_ASCENSION_MODE"));
    private static final String OK=JOURNEY?"ASCENSION_JOURNEY_DEDICATED_OK":"ASCENSION_LEASE_DEDICATED_OK";
    private static ArrayDeque<BlockPos> entryPath;
    private static Profile beforeProfile;
    private static ListTag beforeInventory;
    private static int beforeXp,hold;
    private static Phase previous;
    private static Mark previousMark;
    private static int previousSeals=-1;
    private static boolean won;
    private static final TicketType<UUID> TICKET=TicketType.create("mineflux_ascension_lease_fixture",Comparator.<UUID>naturalOrder());
    private static final UUID OWNER_TICKET=UUID.fromString("00000000-0000-0000-0000-00000000a550");
    private static final List<ChunkPos> FOOTPRINT=List.of(new ChunkPos(-1,-4),new ChunkPos(-1,-3),new ChunkPos(0,-4),new ChunkPos(0,-3));
    private static boolean pinned;
    private static void pin(){
        if(pinned)return;
        for(var c:FOOTPRINT)level.getChunkSource().addRegionTicket(TICKET,c,0,OWNER_TICKET);
        pinned=true;
    }
    private static void release(){
        if(!pinned)return;
        pinned=false;
        for(var c:FOOTPRINT)level.getChunkSource().removeRegionTicket(TICKET,c,0,OWNER_TICKET);
    }
    private static final class Probe extends FakePlayer {
        Probe(ServerLevel l,String name,int id){super(l,new GameProfile(new UUID(0xA550L,id),name));}
        @Override public void displayClientMessage(Component ignored,boolean bar){}
    }
    private static void require(boolean test,String detail){
        if(!test)throw new IllegalStateException("Ascension lease: "+detail);
    }
    private static Probe actor(String name,int id,double x,double z){
        var p=new Probe(level,name,id);
        p.setGameMode(GameType.ADVENTURE);
        Profile.save(p,Profile.EMPTY);InfinityService.sync(p,false,false);
        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("mineflux_infinity_v1")
                .putIntArray("manual",new int[]{120,120,120,120,120,120});
        set(p,x,z);level.addNewPlayer(p);return p;
    }
    private static void set(Probe p,double x,double z){p.moveTo(x,65,z,0,0);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);}
    private static Object field(Object owner,String name)throws Exception{
        Field f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);
    }
    private static SanctuaryNet.Request panel(Probe p,String action,String arg)throws Exception{
        var socket=SanctuaryPlan.socketAt(SanctuaryPlan.ARENA_STATION);
        set(p,socket.stand().getX()+.5,socket.stand().getZ()+.5);
        var d=socket.block().getCenter().add(socket.face().getStepX()*.499,socket.face().getStepY()*.499,socket.face().getStepZ()*.499).subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYRot(yaw);p.setYHeadRot(yaw);p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
        if(!(p.pick(4.5,1,false) instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK||
                !hit.getBlockPos().equals(socket.block())||hit.getDirection()!=socket.face())throw new IllegalStateException("wrong real station ray");
        p.tickCount+=5;NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,socket.block(),hit));
        // A FakePlayer has no client connection for reading the actual outbound session credentials.
        // Observe only the credentials; never alter session, lease, entity or terminal state.
        var f=SanctuaryService.class.getDeclaredField("SESSIONS");f.setAccessible(true);
        Object s=((Map<?,?>)f.get(null)).get(p);
        var req=new SanctuaryNet.Request(action,arg,(String)field(s,"token"),(long)field(s,"revision"));
        p.tickCount+=5;return req;
    }
    private static void press(Probe p,String kind,String arg)throws Exception{
        SanctuaryService.request(p,panel(p,kind,arg));
    }
    private static java.util.List<GuardianEntity> actors(){
        return level.getEntitiesOfClass(GuardianEntity.class,new AABB(-14,60,-64,14,74,-43),g->!g.isRemoved());
    }
    private static void aim(Probe p,Vec3 target){
        var d=target.subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYRot(yaw);p.setYHeadRot(yaw);
        p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    private static boolean floor(BlockPos feet){
        return feet.getY()==65&&level.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4)!=null
            &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)
            &&level.getFluidState(feet.below()).isEmpty()&&level.getBlockState(feet).isAir()
            &&level.getBlockState(feet.above()).isAir();
    }
    private static ArrayDeque<BlockPos> path(BlockPos from,BlockPos to){
        Map<BlockPos,BlockPos> prev=new HashMap<>();var q=new ArrayDeque<BlockPos>();q.add(from);prev.put(from,from);
        while(!q.isEmpty()){
            var a=q.removeFirst();if(a.equals(to))break;
            for(var d:List.of(Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH)){
                var b=a.relative(d);if(b.getX()<-11||b.getX()>11||b.getZ()<-59||b.getZ()>-44||prev.containsKey(b)||!floor(b))continue;
                prev.put(b,a);q.add(b);
            }
        }
        require(prev.containsKey(to),"actual walkable path from station to entry");
        var out=new ArrayDeque<BlockPos>();for(var at=to;!at.equals(from);at=prev.get(at))out.addFirst(at);
        return out;
    }
    private static Vec3 mark(Mark m){return new Vec3(AscensionGate.CX+m.x,AscensionGate.CY,AscensionGate.CZ+m.z);}
    private static Vec3 toward(Vec3 a,Vec3 b,double lim){
        var d=new Vec3(b.x-a.x,0,b.z-a.z);double n=d.horizontalDistance();
        return n<1e-8?a:a.add(d.scale(Math.min(1,lim/n)));
    }
    private static boolean step(Probe p,Vec3 dst){
        Vec3 a=p.position(),d=dst.subtract(a);
        p.move(MoverType.SELF,d);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);
        return p.position().distanceToSqr(dst)<.01;
    }
    private static boolean nearBody(Probe p,GuardianEntity g,Vec3 dst){
        double pad=(p.getBbWidth()+g.getBbWidth())*.5+.02;
        return Math.abs(dst.x-g.getX())<pad&&Math.abs(dst.z-g.getZ())<pad;
    }
    private static boolean clearPath(Probe p,GuardianEntity g,Vec3 a,Vec3 b){
        return GuardianArena.inArena(b)&&!nearBody(p,g,b)&&!nearBody(p,g,toward(a,b,a.distanceTo(b)*.5))
            &&!nearBody(p,g,a);
    }
    // Same bounded sub-block routing convention as the existing 0.52 guardian fixture.
    private static final int AX=-30,BX=30,AZ=-25,BZ=35,W=BX-AX+1,N=W*(BZ-AZ+1);
    private static int node(int x,int z){return (z-AZ)*W+x-AX;}
    private static Vec3 point(int k){return new Vec3(AscensionGate.CX+(k%W+AX)*.2,65,AscensionGate.CZ+(k/W+AZ)*.2);}
    private static Vec3 detour(Probe p,GuardianEntity g,Vec3 goal){
        Vec3 start=p.position(),next=toward(start,goal,.18);
        if(clearPath(p,g,start,next)&&!nearBody(p,g,toward(start,goal,1.6)))return next;
        int sx=Math.clamp((int)Math.round((start.x-AscensionGate.CX)/.2),AX,BX);
        int sz=Math.clamp((int)Math.round((start.z-AscensionGate.CZ)/.2),AZ,BZ);
        int first=node(sx,sz),best=first,used=1;int[] parent=new int[N],fifo=new int[N];
        Arrays.fill(parent,-1);parent[first]=first;fifo[0]=first;double dist=start.distanceTo(goal);
        for(int i=0;i<used;i++){
            int a=fifo[i];Vec3 pt=point(a);if(pt.distanceTo(goal)<dist){best=a;dist=pt.distanceTo(goal);if(dist<=.11)break;}
            int x=a%W+AX,z=a/W+AZ;
            for(int d=0;d<4;d++){
                int nx=x+(d==0?1:d==1?-1:0),nz=z+(d==2?1:d==3?-1:0);
                if(nx<AX||nx>BX||nz<AZ||nz>BZ)continue;
                int k=node(nx,nz);
                if(parent[k]>=0||!clearPath(p,g,a==first?start:pt,point(k)))continue;
                parent[k]=a;fifo[used++]=k;
            }
        }
        if(best==first)return start;
        while(parent[best]!=first)best=parent[best];
        var d=toward(start,point(best),.18);return clearPath(p,g,start,d)?d:start;
    }
    private static Snapshot observe(Probe p)throws Exception{
        var f=AscensionService.class.getDeclaredField("LEASES");f.setAccessible(true);
        Object l=((Map<?,?>)f.get(null)).get(level);
        if(l==null)return null;
        Object e=field(l,"encounter");
        return e instanceof AscensionEncounter a?a.view():null;
    }
    private static void floorClick(Probe p,Mark m){
        var v=mark(m);var feet=BlockPos.containing(v.x,64,v.z);
        if(p.pick(4.5,1,false) instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
                &&hit.getDirection()==Direction.UP&&hit.getBlockPos().equals(feet))
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,feet,hit));
    }
    private static CompoundTag noProof(Probe p){
        var copy=p.getPersistentData().copy();
        copy.getCompound(Player.PERSISTED_NBT_TAG).remove(AscensionSave.KEY);return copy;
    }
    private static void playJourney()throws Exception{
        if(stage==2){
            require(AscensionService.engaged(owner),"entry reservation intact while walking");
            if(actors().isEmpty()){
                if(!entryPath.isEmpty()){
                    var q=entryPath.peekFirst();var target=new Vec3(q.getX()+.5,q.getY(),q.getZ()+.5);
                    if(owner.position().distanceToSqr(target)<.003)entryPath.removeFirst();
                    else step(owner,toward(owner.position(),target,.18));
                }
                return;
            }
            require(actors().size()==1,"exactly one physical guardian");stage=3;
        }
        if(stage==4){
            require(AscensionSave.proofs(owner.getPersistentData())==1,"proof remains through cleanup");
            if(AscensionService.engaged(owner)||!actors().isEmpty()){require(++wait<90,"no lingering guardian after proof");return;}
            require(won,"terminal observed");
            require(noProof(owner).equals(beforeOwner)&&beforeProfile.equals(Profile.of(owner)),
                "no unrelated profile or persistent data mutation");
            require(owner.totalExperience==beforeXp&&beforeInventory.equals(owner.getInventory().save(new ListTag())),
                "no inventory/vanilla XP rewards from this recognition");
            finish();return;
        }
        var v=observe(owner);
        require(v!=null&&actors().size()==1,"real encounter observed until terminal");
        require(v.phase()!=Phase.FAILED&&v.phase()!=Phase.CANCELLED,"normal real route did not fail "+v+" at "+owner.position());
        if(v.phase()==Phase.COMPLETE){
            require(v.seals()==3&&v.activeExit()==Route.BREACH&&AscensionSave.proofs(owner.getPersistentData())==1,
                "three physical seals plus real final route and one proof");
            won=true;stage=4;wait=0;return;
        }
        var guardian=actors().getFirst();
        Mark target=v.phase()==Phase.PACT?Mark.SE:v.objective();
        require(target!=null,"runtime objective available");
        if(v.phase()!=previous||v.seals()!=previousSeals||target!=previousMark){
            System.out.println("ASCENSION_JOURNEY "+v.phase()+" seals="+v.seals()+" target="+target);
            previous=v.phase();previousSeals=v.seals();previousMark=target;hold=0;
        }
        Vec3 goal=mark(target);
        if(owner.position().distanceToSqr(goal)>.07*.07){
            hold=0;var dst=detour(owner,guardian,goal);
            require(!nearBody(owner,guardian,dst),"never cross physical guardian");
            if(dst.distanceToSqr(owner.position())>1e-10)step(owner,dst);
            return;
        }
        if(v.phase()==Phase.PACT||v.phase()==Phase.OPEN&&!v.reading())aim(owner,goal.add(0,-.001,0));
        else aim(owner,guardian.getBoundingBox().getCenter());
        hold++;
        if(v.phase()==Phase.PACT&&hold>=5&&time%5==0)floorClick(owner,target);
        if(v.phase()==Phase.OPEN&&v.reading()&&hold>=2&&time%5==0)
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(owner,InteractionHand.MAIN_HAND,guardian));
    }
    private static void finish()throws Exception{
        release();Files.writeString(Path.of(OK),OK+"\n");System.out.println(OK);var current=server;server=null;current.halt(false);
    }
    public static void run(ServerStartedEvent e){
        try{
            require(e.getServer().isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("ascension-lease-world")
                &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_ASCENSION_DISPOSABLE")
                &&!Files.exists(Path.of(OK)),"disposable guard");
            server=e.getServer();level=server.getLevel(SanctuaryWorld.LEVEL);
            require(level!=null&&SanctuaryWorld.ensureScheduled(server),"sanctuary build scheduled");
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||e.getServer()!=server)return;
        try{
            require(++time<12000&&!SanctuaryWorld.status(level).equals("HELD"),"fixture timeout or unsafe world");
            if(!SanctuaryWorld.isReady(level))return;
            if(stage==0){
                // FakePlayers do not supply real client view-distance tickets.
                // Keep all four inspected chunks resident throughout the fixture; no forced getChunk.
                pin();
                if(FOOTPRINT.stream().anyMatch(c->level.getChunkSource().getChunkNow(c.x,c.z)==null))return;
                require(GuardianArena.canContinue(level),"all four real arena chunks loaded");
                owner=actor("AscOwner",1,8.5,-52.5);
                if(JOURNEY){
                    beforeOwner=noProof(owner);beforeProfile=Profile.of(owner);
                    beforeInventory=owner.getInventory().save(new ListTag());beforeXp=owner.totalExperience;
                    press(owner,"ascension","normal");
                    require(AscensionService.engaged(owner)&&actors().isEmpty(),"reservation without oracular teleport or premature manifestation");
                    entryPath=path(owner.blockPosition(),GuardianArena.ENTRY);stage=2;return;
                }
                visitor=actor("AscGuest",2,-2.5,-54.5);
                beforeOwner=owner.getPersistentData().copy();beforeVisitor=visitor.getPersistentData().copy();
                require(InfinityService.sanctuaryUnlocks(owner)==63,"six legitimate stones seeded");
                press(owner,"ascension","normal");
                require(AscensionService.engaged(owner)&&!AscensionService.engaged(visitor)&&actors().isEmpty(),"real panel armed owner only");
                require(GuardianService.qaArenaReserved(level),"QA transport guard sees real Ascension reservation before spawn");
                // Verify same owner cannot enter the separate 0.53 trial concurrently even from a fresh panel.
                press(owner,"infinite_trial","none");
                require(!TrialService.engaged(owner)&&AscensionService.engaged(owner),"same owner cannot start overlapping trial");
                // Server directs only fixture spawn, not game logic. Position is a normal admitted non-central entry point.
                set(owner,.5,-47.0);expectedVisitor=visitor.position();stage=1;return;
            }
            if(JOURNEY){playJourney();return;}
            if(stage==1){
                if(actors().isEmpty()){require(++wait<20,"visitor must not prevent spawn or strand entry");return;}
                require(actors().size()==1&&AscensionService.owns(level,actors().getFirst()),"single physical owned guardian");
                require(expectedVisitor.equals(visitor.position()),"observer not forcibly moved");
                // Legacy and Ascension rules must not be conflated.
                require(!GuardianArena.canEnter(owner),"legacy entry stays strict while occupied");
                var g=actors().getFirst();var next=g.position().add(.15,0,0);
                set(visitor,next.x,next.z);expectedVisitor=visitor.position();
                require(!GuardianArena.canStep(level,g,next),"legacy swept query still sees visitor");
                require(GuardianArena.canStepFor(level,g,next,owner),"private swept query remains physically safe with a visiting player");
                // Reset guest via fixture setup, never by encounter or teleport authority.
                set(visitor,-3.5,-55.5);expectedVisitor=visitor.position();
                var stale=new Probe(level,"AscOld",1);
                AscensionService.cancel(stale);AscensionService.cancel(visitor);
                require(AscensionService.engaged(owner)&&actors().size()==1,"stale session and guest cannot close owner lease");
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));
                require(!AscensionService.busy(level)&&actors().isEmpty(),"owner logout removes lease and guardian");
                require(!GuardianService.qaArenaReserved(level),"QA transport guard releases only when actual lease closed");
                require(beforeOwner.equals(owner.getPersistentData())&&beforeVisitor.equals(visitor.getPersistentData()),"no proof/resources changed on interruption");
                require(expectedVisitor.equals(visitor.position()),"cleanup does not move visitor");
                // Panel reentry tests actual availability, not a reflection of lease bookkeeping.
                press(visitor,"ascension","accessible");
                require(AscensionService.engaged(visitor)&&!AscensionService.engaged(owner),"peer can acquire freed arena");
                require(GuardianService.qaArenaReserved(level),"QA transport guard follows new real participant");
                AscensionService.cancel(visitor);
                require(!AscensionService.busy(level)&&actors().isEmpty(),"final cleanup");
                finish();
            }
        }catch(Exception|AssertionError ex){release();throw new IllegalStateException("Ascension real dedicated gate",ex);}
    }
    public static void stop(ServerStoppingEvent e){if(server==e.getServer())release();}
    private AscensionLeaseSmoke(){}
}
