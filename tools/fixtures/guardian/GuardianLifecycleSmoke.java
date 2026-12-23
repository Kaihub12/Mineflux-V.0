package br.com.mineflux.guardian;

import br.com.mineflux.core.SanctuaryTrial.*;
import br.com.mineflux.core.GuardianEncounter;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.net.SanctuaryNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuarySave;
import br.com.mineflux.sanctuary.SanctuaryService;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import br.com.mineflux.registry.ModContent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Executed only in isolated dedicated server source copy, never production JAR.
 * Synthetic players drive real station rays, server event handlers, collision movement
 * and authoritative entity states. Not a human client, not network/GUI/FPS validation. */
public final class GuardianLifecycleSmoke {
    static final String FINISH="GUARDIAN_LIFECYCLE_OK six guardians, twelve styles and replay/lifecycle";
    static final String REOPEN="GUARDIAN_REOPEN_OK no persisted guardian and preserved seals";
    private static MinecraftServer server;
    private static ServerLevel level;
    private static Probe owner, peer;
    private static List<Style> styles=List.of(Style.values());
    private static final Vec3 CENTER=GuardianArena.feet(GuardianArena.CENTER);
    private static int ticks,checks,index,step,stageTicks,negativeTicks,transits,initialSeals;
    private static String phase;
    private static Style active;
    private static Probe participant;
    private static CompoundTag before, peerBefore;
    private static Profile profileBefore;
    private static ArrayDeque<BlockPos> route;
    private static int mode; // 0 victory/replay, 1 unauthorised inputs/logout, 2 revoke, 3 interrupted shutdown, 4 abandon, 5 respawn
    private static boolean sawPhysical,sawWin;
    private static ListTag inventoryBefore,peerInventoryBefore;
    private static int xpBefore,peerXpBefore;
    private static UUID entityId;
    private static int waitForRemoval;
        private static int previousBeat=-1,previousStage=-1;
    private static final class Probe extends FakePlayer {
        int realTransits;
        Probe(ServerLevel l,int n){
            super(l,new GameProfile(UUID.fromString(String.format("a7c05200-276a-41da-9fc2-0000000000%02d",n)),"GuardianQA"+n));
        }
        @Override public void displayClientMessage(Component msg,boolean actionBar){
            // Deliberately avoid faking any client-side effect.
        }
        @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            if(l==serverLevel()){
                // FakePlayer does not acknowledge a client teleport. Observe the exact
                // destination chosen by production; only this path counts as a transit.
                realTransits++;super.teleportTo(l,x,y,z,yaw,pitch);moveTo(x,y,z,yaw,pitch);
                setOnGround(true);
            }
        }
    }
    private static void check(boolean ok,String why){
        if(!ok)throw new IllegalStateException("Guardian QA: "+why);
        System.out.println("GUARDIAN_CHECK_OK "+(++checks)+" "+why);
    }
    private static CompoundTag persisted(Probe p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    private static void rank(Probe p,int n){
        persisted(p).getCompound("mineflux_infinity_v1").putIntArray("manual",new int[]{n,n,n,n,n,n});
    }
    private static int seals(Probe p){return GuardianSave.seals(p.getPersistentData());}
    private static CompoundTag unrelated(Probe p){
        var tag=p.getPersistentData().copy();
        tag.getCompound(Player.PERSISTED_NBT_TAG).remove(GuardianSave.KEY);
        return tag;
    }
    private static void style(Probe p,Style s){
        // Test setup: seed an existing legitimate v0.51 prerequisite state.
        // The unchanged v0.51 gate proves each prerequisite via actual altar/arena.
        // The test never sets a guardian seal or encounter result.
        var data=new CompoundTag();data.putInt("version",1);data.putInt("recorded",63);data.putInt("witnessed",63);
        var equipped=new CompoundTag();
        for(var gem:Gem.values()){
            Style selected=gem==s.gem?s:Arrays.stream(Style.values()).filter(a->a.gem==gem).findFirst().orElseThrow();
            equipped.putString(gem.name(),selected.id());
        }
        data.put("equipped",equipped);persisted(p).put(SanctuarySave.KEY,data);
        rank(p,120);
        check(SanctuaryService.specialization(p,s.gem.bit())==s,"seed existing specialization "+s);
    }
    private static Probe actor(int n,BlockPos pos){
        var p=new Probe(level,n);p.setGameMode(GameType.ADVENTURE);
        Profile.save(p,Profile.EMPTY);
        InfinityService.sync(p,false,false);
        pose(p,pos);level.addNewPlayer(p);
        return p;
    }
    private static void pose(Probe p,BlockPos pos){
        // Used only for fixture setup/admission positioning, never a duel response.
        p.setShiftKeyDown(false);p.setPose(Pose.STANDING);
        p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);p.setOnGround(true);
        p.setDeltaMovement(Vec3.ZERO);
    }
    private static void aim(Probe p,Vec3 target){
        var d=target.subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYRot(yaw);p.setYHeadRot(yaw);p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    private static void station(Probe p)throws Exception{
        var socket=SanctuaryPlan.stations().stream().filter(a->a.id().equals("arena")).findFirst().orElseThrow();
        pose(p,socket.stand());
        aim(p,socket.block().getCenter().add(socket.face().getStepX()*.499,socket.face().getStepY()*.499,socket.face().getStepZ()*.499));
        var hit=p.pick(4.5,1,false);
        if(!(hit instanceof BlockHitResult b)||hit.getType()!=HitResult.Type.BLOCK||!b.getBlockPos().equals(socket.block())||b.getDirection()!=socket.face())
            throw new IllegalStateException("arena station ray occluded: "+hit);
        p.tickCount+=5;
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,socket.block(),(BlockHitResult)hit));
    }
    private static Object session(Probe p)throws Exception{
        Field f=SanctuaryService.class.getDeclaredField("SESSIONS");f.setAccessible(true);
        return ((Map<?,?>)f.get(null)).get(p);
    }
    private static Object sessionField(Probe p,String name)throws Exception{
        var s=session(p);if(s==null)return null;
        var v=s.getClass().getDeclaredField(name);v.setAccessible(true);return v.get(s);
    }
    private static void view(Probe p,int expected,boolean active)throws Exception{
        var s=session(p);if(s==null)throw new IllegalStateException("no open panel session");
        // The same read-only snapshot builder used by production send(). FakePlayer does
        // not have a connected client, so observe the real view and encoded payload only.
        var m=SanctuaryService.class.getDeclaredMethod("view",ServerPlayer.class,s.getClass(),boolean.class);
        m.setAccessible(true);
        var v=(SanctuaryNet.View)m.invoke(null,p,s,true);
        check(v.guardianSeals()==expected&&v.guardianActive()==active&&v.open()&&v.kind().equals("arena"),
                "real arena view shows this actor's seal mask "+expected+" active="+active);
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            SanctuaryNet.View.CODEC.encode(buf,v);
            var decoded=SanctuaryNet.View.CODEC.decode(buf);
            check(decoded.equals(v)&&buf.readableBytes()==0,"view codec roundtrip including private seal fields");
        }finally{buf.release();}
    }
    private static SanctuaryNet.Request request(Probe p,Gem gem)throws Exception{
        var token=(String)sessionField(p,"token");var rev=(Long)sessionField(p,"revision");
        check(token!=null&&!token.isEmpty()&&rev!=null,"real server opened arena session");
        return new SanctuaryNet.Request("guardian",gem.name(),token,rev);
    }
    private static void send(Probe p,SanctuaryNet.Request req){
        p.tickCount+=5;SanctuaryService.request(p,req);
    }
    private static List<GuardianEntity> guardians(){
        // Global query is fixture-only, not production tick logic.
        return level.getEntitiesOfClass(GuardianEntity.class,new AABB(-64,50,-90,64,100,70),g->!g.isRemoved());
    }
    private static boolean floor(BlockPos at){
        if(!level.hasChunkAt(at)||!level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP))return false;
        return level.getBlockState(at).isAir()&&level.getBlockState(at.above()).isAir()
                &&level.getFluidState(at).isEmpty()&&level.getFluidState(at.above()).isEmpty();
    }
    private static ArrayDeque<BlockPos> path(BlockPos from,BlockPos to){
        Map<BlockPos,BlockPos> prev=new HashMap<>();var todo=new ArrayDeque<BlockPos>();todo.add(from);prev.put(from,from);
        while(!todo.isEmpty()&&prev.size()<500){
            var a=todo.removeFirst();if(a.equals(to))break;
            for(var dir:List.of(Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST)){
                var b=a.relative(dir);
                if(b.getX()<-13||b.getX()>13||b.getZ()<-62||b.getZ()>-42||prev.containsKey(b)||!floor(b))continue;
                prev.put(b,a);todo.addLast(b);
            }
        }
        check(prev.containsKey(to),"walkable physical path "+from+" → "+to);
        var out=new ArrayDeque<BlockPos>();for(var at=to;!at.equals(from);at=prev.get(at))out.addFirst(at);
        return out;
    }
    private static boolean move(Probe p,Vec3 target){
        var delta=new Vec3(target.x-p.getX(),0,target.z-p.getZ());double d=delta.horizontalDistance();
        if(d<=.06)return true;
        // Real collision-aware Minecraft movement by the synthetic actor, <= .30 blocks/tick.
        // A transit beat never calls this method; that movement is production-only.
        double length=Math.min(.30,d);
        p.move(MoverType.SELF,delta.scale(length/d));p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);
        return false;
    }
    // Fixture navigation mirrors Vega's independent geometry driver, with physical
    // Minecraft movement and current entity hitboxes. Avoid both endpoints and sweep
    // intersections; a noPhysics model is not permission to walk through its body.
    private static final double GRID=.20,WALK=.20,BRACED_WALK=.12,CUE_REACH=.72;
    private static final int GX0=-30,GX1=30,GZ0=-25,GZ1=35,GW=GX1-GX0+1,GN=GW*(GZ1-GZ0+1);
    private static int nodeId(int x,int z){return (z-GZ0)*GW+x-GX0;}
    private static Vec3 node(int k){return CENTER.add((k%GW+GX0)*GRID,0,(k/GW+GZ0)*GRID);}
    private static Vec3 toward(Vec3 a,Vec3 b,double limit){
        var d=new Vec3(b.x-a.x,0,b.z-a.z);double n=d.horizontalDistance();
        return n<1e-8?a:a.add(d.scale(Math.min(1,limit/n)));
    }
    private static boolean safePathPoint(Vec3 p){
        double x=p.x-CENTER.x,z=p.z-CENTER.z;
        return x>=-6.2&&x<=6.2&&z>=-5.2&&z<=7.2;
    }
    private static boolean bodyOverlap(Probe p,GuardianEntity g,Vec3 destination){
        // Preserve a tiny clearance beyond the sum of actual half widths.
        double pad=(p.getBbWidth()+g.getBbWidth())*.5+.001;
        return Math.abs(destination.x-g.getX())<pad&&Math.abs(destination.z-g.getZ())<pad;
    }
    private static boolean routeClear(Probe p,GuardianEntity g,Vec3 a,Vec3 b){
        return safePathPoint(b)&&!bodyOverlap(p,g,b)&&!bodyOverlap(p,g,toward(a,b,a.distanceTo(b)*.5));
    }
    private static Vec3 detour(Probe p,GuardianEntity g,Vec3 goal,double speed){
        Vec3 start=p.position(),next=toward(start,goal,speed);
        if(routeClear(p,g,start,next)&&!bodyOverlap(p,g,toward(start,goal,2)))return next;
        int sx=Math.clamp((int)Math.round((start.x-CENTER.x)/GRID),GX0,GX1);
        int sz=Math.clamp((int)Math.round((start.z-CENTER.z)/GRID),GZ0,GZ1);
        int first=nodeId(sx,sz),best=first,used=1;int[] prev=new int[GN],fifo=new int[GN];
        Arrays.fill(prev,-1);prev[first]=first;fifo[0]=first;double distance=start.distanceTo(goal);
        for(int read=0;read<used;read++){
            int at=fifo[read];Vec3 point=node(at);
            if(point.distanceTo(goal)<distance){best=at;distance=point.distanceTo(goal);if(distance<=.12)break;}
            int ix=at%GW+GX0,iz=at/GW+GZ0;
            for(int d=0;d<4;d++){
                int x=ix+(d==0?1:d==1?-1:0),z=iz+(d==2?1:d==3?-1:0);
                if(x<GX0||x>GX1||z<GZ0||z>GZ1)continue;
                int k=nodeId(x,z);if(prev[k]>=0||!routeClear(p,g,at==first?start:point,node(k)))continue;
                prev[k]=at;fifo[used++]=k;
            }
        }
        if(best==first)return start;
        while(prev[best]!=first)best=prev[best];
        var step=toward(start,node(best),speed);
        return routeClear(p,g,start,step)?step:start;
    }
    private static boolean walkCue(Probe p,GuardianEntity g,Vec3 goal,boolean braced){
        var start=p.position();
        if(p.getBoundingBox().intersects(g.getBoundingBox()))throw new IllegalStateException("fixture body overlap "+active+" "+p.position()+" "+g.position());
        if(start.distanceToSqr(goal)<=CUE_REACH*CUE_REACH)return true;
        var step=detour(p,g,goal,braced?BRACED_WALK:WALK);
        var delta=step.subtract(start);
        if(delta.horizontalDistanceSqr()>1e-10){
            // Real block collision path; no moveTo here, and no artificial teleport on transit beats.
            p.move(MoverType.SELF,delta);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);
            if(p.getBoundingBox().intersects(g.getBoundingBox()))throw new IllegalStateException("fixture step crossed guardian "+active);
        }
        return p.position().distanceToSqr(goal)<=.06*.06;
    }
    private static void follow(Probe p){
        if(route==null||route.isEmpty())return;
        if(move(p,GuardianArena.feet(route.peekFirst())))route.removeFirst();
    }
    private static void begin(Style s,Probe p,int scenario)throws Exception{
        check(guardians().isEmpty()&&!GuardianService.engaged(p),"no leftover entity/session before "+s);
        participant=p;active=s;mode=scenario;stageTicks=0;negativeTicks=0;waitForRemoval=0;entityId=null;
        previousBeat=-1;previousStage=-1;sawPhysical=false;sawWin=false;
        style(p,s);style(p==owner?peer:owner,s);
        var outside=p==owner?peer:owner;
        pose(outside,new BlockPos(0,65,-44));
        initialSeals=seals(p);before=unrelated(p);profileBefore=Profile.of(p);peerBefore=outside.getPersistentData().copy();
        inventoryBefore=p.getInventory().save(new ListTag());peerInventoryBefore=outside.getInventory().save(new ListTag());
        xpBefore=p.totalExperience;peerXpBefore=outside.totalExperience;
        transits=p.realTransits;
        station(p);var req=request(p,s.gem);
        send(outside,req);
        check(!GuardianService.engaged(outside),"foreign arena token cannot start "+s);
        send(p,req);
        check(GuardianService.engaged(p)&&!GuardianService.engaged(outside),"authorized station accepted "+s);
        // The request accepts at the station, *then* a separate physical route enters the arena.
        check(guardians().isEmpty()&&!GuardianArena.atEntry(p),"reservation does not spawn or warp owner");
        send(p,req);
        check(GuardianService.engaged(p)&&guardians().isEmpty(),"same token replay cannot duplicate reservation");
        // Reopen while reserved: status is personalized, and closing UI does not cancel the lease.
        station(p);view(p,initialSeals,true);
        var again=request(p,s.gem);send(p,new SanctuaryNet.Request("close","",again.token(),again.revision()));
        check(GuardianService.engaged(p)&&guardians().isEmpty(),"closing panel keeps the authorized reservation");
        route=path(p.blockPosition(),GuardianArena.ENTRY);step=1;
    }
    private static boolean waitTransit(Style style,int beat){
        return ((style==Style.LEAP||style==Style.ROUTE)&&beat==1)||(style==Style.REWIND&&beat==2);
    }
    private static boolean crouch(Style style,int beat){
        return (style==Style.FRACTURE&&beat==1)||(style==Style.VEIL&&beat==2)
                ||(style==Style.STRUCTURE&&beat==3)||(style==Style.REWIND&&beat==0);
    }
    private static void interact(Probe p,GuardianEntity g,InteractionHand hand){
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p,hand,g));
    }
    private static void observe(GuardianEntity g){
        check(g.level()==level&&g.gemOrdinal()==active.gem.ordinal()&&GuardianArena.inArena(g.position()),
                "unique physical body for "+active);
        entityId=g.getUUID();sawPhysical=true;
        check(guardians().size()==1,"one actual guardian");
        // Distinct owner cannot acquire a new lease at the station while arena is occupied.
    }
    private static void drive(Probe p,GuardianEntity g){
        if(g.phase()!=GuardianEncounter.RESPONSE)return;
        int beat=g.beat();
        var cue=CENTER.add(g.cueX(),0,g.cueZ());
        boolean low=crouch(active,beat);
        // Real player tick would update pose from sneaking input; FakePlayer.tick is a no-op.
        p.setShiftKeyDown(low);p.setPose(low?Pose.CROUCHING:Pose.STANDING);
        aim(p,g.getBoundingBox().getCenter());
        if(waitTransit(active,beat)){
            // Assert the real service, not the fixture, performs the requested relocation.
            // The core observes actual feet on the following tick.
            return;
        }
        boolean at=walkCue(p,g,cue,low);
        aim(p,g.getBoundingBox().getCenter());
        if(at&&g.position().distanceToSqr(CENTER.add(g.targetX(),0,g.targetZ()))<=.25*.25&&stageTicks%5==0)
            interact(p,g,InteractionHand.MAIN_HAND);
    }
    private static void negative(Probe p,GuardianEntity g){
        if(g.phase()!=GuardianEncounter.RESPONSE)return;
        var cue=CENTER.add(g.cueX(),0,g.cueZ());
        if(!walkCue(p,g,cue,false))return;
        aim(p,g.getBoundingBox().getCenter());
        if(negativeTicks==0)check(g.beat()==0,"negative probe at initial transit click");
        var outside=p==owner?peer:owner;
        // A second visitor can cross the threshold without cancelling a different player's duel.
        move(outside,GuardianArena.feet(GuardianArena.ENTRY));
        if(!GuardianArena.atEntry(outside))return;
        negativeTicks++;
        check(g.beat()==0&&seals(p)==initialSeals,"no accepted invalid input from prior tick");
        // Owner offhand, owner wrong aim, unrelated player event. No one sends an
        // accepted main-hand input. Peer remains outside the arena, so no collision/grief.
        if(negativeTicks<=10){
            interact(p,g,InteractionHand.OFF_HAND);
            aim(p,g.getBoundingBox().getCenter());
            p.setYRot(p.getYRot()+180f);p.setYHeadRot(p.getYRot());
            interact(p,g,InteractionHand.MAIN_HAND);
            aim(outside,g.getBoundingBox().getCenter());
            interact(outside,g,InteractionHand.MAIN_HAND);
            check(g.beat()==0&&seals(p)==initialSeals&&GuardianService.engaged(p),"bystander cannot end lease or prove with invalid click "+negativeTicks);
        }else{
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
            waitForRemoval=1;step=3;
        }
    }
    private static void endCheck(boolean win)throws Exception{
        var p=participant;var outside=p==owner?peer:owner;
        int expected=win?initialSeals|active.gem.bit():initialSeals;
        check(sawPhysical&&(!win||sawWin)&&seals(p)==expected,"physical encounter result "+active+" mask "+expected);
        check(Profile.of(p).equals(profileBefore)&&unrelated(p).equals(before),"no profile/Infinity/Sanctuary/coins/XP mutation "+active);
        check(outside.getPersistentData().equals(peerBefore),"no peer NBT or wallet mutation "+active);
        check(inventoryBefore.equals(p.getInventory().save(new ListTag()))&&peerInventoryBefore.equals(outside.getInventory().save(new ListTag()))
                &&p.totalExperience==xpBefore&&outside.totalExperience==peerXpBefore,"no inventory or vanilla XP reward "+active);
        if(win&&(active==Style.LEAP||active==Style.ROUTE||active==Style.REWIND))
            check(p.realTransits-transits==2,"two authoritative physical traversals "+active);
        check(guardians().isEmpty()&&!GuardianService.engaged(p),"clean lease and entity "+active);
        p.setShiftKeyDown(false);p.setPose(Pose.STANDING);
        if(win){station(p);view(p,expected,false);}
        active=null;step=0;
    }
    private static void play()throws Exception{
        if(step==0){
            if(index==0){
                // Visitor without mastery/record cannot enter even with a valid station token.
                rank(owner,40);station(owner);send(owner,request(owner,Gem.POWER));
                check(!GuardianService.engaged(owner)&&guardians().isEmpty()&&seals(owner)==0,"rank one/no specialization denied");
                style(owner,Style.IMPACT);
                persisted(owner).putString(GuardianSave.KEY,"future data");var old=owner.getPersistentData().copy();
                station(owner);send(owner,request(owner,Gem.POWER));
                check(!GuardianService.engaged(owner)&&old.equals(owner.getPersistentData())&&guardians().isEmpty(),"unsupported guardian save is untouched");
                // Reset fixture corruption only; no mutation of any real player.
                persisted(owner).remove(GuardianSave.KEY);
            }
            if(index<styles.size()){begin(styles.get(index),owner,0);return;}
            if(index==styles.size()){begin(Style.LEAP,peer,1);return;}
            if(index==styles.size()+1){begin(Style.LEAP,peer,2);return;}
            if(index==styles.size()+2){begin(Style.IMPACT,peer,4);return;}
            if(index==styles.size()+3){begin(Style.IMPACT,peer,5);return;}
            if(index==styles.size()+4){begin(Style.IMPACT,peer,6);return;}
            if(index==styles.size()+5){begin(Style.IMPACT,peer,3);return;}
        }
        if(++stageTicks>3900)throw new IllegalStateException("duel timeout "+active+" mode="+mode+" step="+step);
        var list=guardians();
        if(list.size()>1)throw new IllegalStateException("duplicate guardian entity");
        if(step==1){
            if(list.isEmpty()){
                checkReservation();follow(participant);return;
            }
            observe(list.getFirst());step=2;
            if(mode==0){
                // Other participant opens a fresh, legitimate panel/token while the owner is active.
                Probe outside=participant==owner?peer:owner;
                station(outside);view(outside,seals(outside),false);send(outside,request(outside,active.gem));
                check(!GuardianService.engaged(outside)&&guardians().size()==1,"arena lease is exclusive");
                pose(outside,new BlockPos(0,65,-44));
                peerBefore=outside.getPersistentData().copy();
            }
        }
        if(step==2){
            if(list.isEmpty()){
                if(mode!=0||!sawWin||seals(participant)!=(initialSeals|active.gem.bit()))
                    throw new IllegalStateException("entity vanished before proof "+active+" mode "+mode);
                endCheck(true);index++;return;
            }
            var g=list.getFirst();
            if(!g.getUUID().equals(entityId))throw new IllegalStateException("guardian identity changed mid-encounter");
            if(mode==1){negative(participant,g);return;}
            if(mode==2){
                // Revoking real current mastery invalidates the previous snapshot.
                if(g.phase()==GuardianEncounter.RESPONSE){
                    rank(participant,40);waitForRemoval=1;step=3;return;
                }
                return;
            }
            if(mode==4){
                if(g.phase()==GuardianEncounter.RESPONSE){
                    // Leave through the real south threshold; no fake success call.
                    move(participant,GuardianArena.feet(new BlockPos(0,65,-45)));
                    if(!GuardianArena.inside(participant)){waitForRemoval=1;step=3;}
                }
                return;
            }
            if(mode==5){
                if(g.phase()==GuardianEncounter.RESPONSE){
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(participant,false));
                    waitForRemoval=1;step=3;
                }
                return;
            }
            if(mode==6){
                if(g.phase()==GuardianEncounter.RESPONSE){
                    participant.setHealth(0);
                    check(!participant.isAlive(),"synthetic actor actually becomes nonliving");
                    waitForRemoval=1;step=3;
                }
                return;
            }
            if(mode==3){
                if(g.phase()==GuardianEncounter.RESPONSE){
                    check(seals(owner)==63&&seals(peer)==0,"all six unique seals; aborted peers earned none");
                    check(GuardianService.engaged(participant),"interrupt active encounter at shutdown");
                    NbtIo.writeCompressed(owner.getPersistentData().copy(),Path.of("fixture-player.nbt"));
                    finish("PASSED-1",FINISH);return;
                }
                return;
            }
            if(g.phase()==GuardianEncounter.LOST)throw new IllegalStateException("valid physical strategy lost "+active+" stage="+g.stage()+" beat="+g.beat()+" at="+participant.position());
            if(g.phase()==GuardianEncounter.RESPONSE&& (g.beat()!=previousBeat||g.stage()!=previousStage)){
                previousBeat=g.beat();previousStage=g.stage();
                System.out.println("GUARDIAN_BEAT "+active+" "+previousStage+"/"+previousBeat+" body="+g.position()+" cue="+g.cueX()+","+g.cueZ());
            }
            drive(participant,g);
            if(g.phase()==GuardianEncounter.WON){sawWin=true;step=3;}
        }
        if(step==3){
            if(!guardians().isEmpty()||GuardianService.engaged(participant)){
                if(++waitForRemoval>100)throw new IllegalStateException("lease/entity did not clear "+active);
                return;
            }
            if(mode==2)rank(participant,120);
            if(mode==6)participant.setHealth(participant.getMaxHealth());
            endCheck(mode==0);index++;
        }
    }
    private static void checkReservation(){
        if(!GuardianService.engaged(participant))throw new IllegalStateException("armed lease ended before entry "+active);
    }
    private static void finish(String path,String marker)throws Exception{
        Files.writeString(Path.of(path),marker+"\n");
        System.out.println(marker+" checks="+checks);
        var s=server;server=null;s.halt(false);
    }
    public static void run(ServerStartedEvent e){
        try{
            server=e.getServer();phase=System.getenv("MINEFLUX_GUARDIAN_PHASE");
            check(server.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("guardian-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_GUARDIAN_DISPOSABLE")
                    &&(phase.equals("1")||phase.equals("2"))&&!Files.exists(Path.of("PASSED-"+phase)),"disposable guard");
            level=server.getLevel(SanctuaryWorld.LEVEL);
            check(level!=null&&HubManager.ensureBuilt(server)!=null,"same Nexus and sanctuary dimensions");
            check(SanctuaryWorld.ensureScheduled(server),"request existing sanctuary");
        }catch(Exception e1){fail(e1);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||server!=e.getServer())return;
        try{
            if(++ticks>60000)throw new IllegalStateException("guardian fixture global timeout");
            if(SanctuaryWorld.status(level).equals("HELD"))throw new IllegalStateException("sanctuary HELD");
            if(!SanctuaryWorld.isReady(level))return;
            if(owner==null){
                // Fixture-only load residency for registered synthetic actors (no connected clients).
                for(int x=-1;x<=0;x++)for(int z=-4;z<=-3;z++)level.getChunk(x,z);
                GuardianWorldAudit.verify(level);
                check(guardians().isEmpty(),"no guardian loaded before encounter");
                var rogue=new GuardianEntity(ModContent.GUARDIAN.get(),level);
                rogue.moveTo(CENTER.x,CENTER.y,CENTER.z,0,0);
                check(!level.addFreshEntity(rogue)&&level.getEntity(rogue.getUUID())==null&&guardians().isEmpty(),"unauthorized direct entity spawn rejected");
                owner=actor(1,new BlockPos(0,65,-44));peer=actor(2,new BlockPos(2,65,-44));
                if(phase.equals("2")){
                    owner.getPersistentData().merge(NbtIo.readCompressed(Path.of("fixture-player.nbt"),NbtAccounter.create(1024L*1024)));
                    check(seals(owner)==63&&seals(peer)==0&&!GuardianService.engaged(owner),"real gzip NBT preserved, no replay/session");
                    check(guardians().isEmpty(),"interrupted guardian not serialized on restart");
                    station(owner);view(owner,63,false);
                    finish("PASSED-2",REOPEN);return;
                }
            }
            // FakePlayer.tick is a no-op: advance input throttle age once per real world tick.
            owner.tickCount++;peer.tickCount++;
            play();
        }catch(Exception|AssertionError ex){fail(ex);}
    }
    private static void fail(Throwable e){System.err.println("GUARDIAN_LIFECYCLE_FAILED "+e);e.printStackTrace(System.err);throw new IllegalStateException("Guardian dedicated gate",e);}
}
