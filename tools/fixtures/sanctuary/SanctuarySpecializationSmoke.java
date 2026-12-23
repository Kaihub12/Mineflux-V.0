package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.core.SanctuaryTrial.*;
import br.com.mineflux.core.ActivePowers.Slot;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.net.SanctuaryNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuarySave;
import br.com.mineflux.sanctuary.SanctuaryService;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static br.com.mineflux.core.Infinity.*;

/** Dedicated QA overlay, compiled ONLY in disposable source copy. Real server event and
 * action handlers, actual mine blocks and NBT with two synthetic actors. Not a client,
 * not human multiplayer, not FPS. Test setup seeds rank 1/2 and controlled ore positions,
 * never simulates a successful power by granting its outcome. */
public final class SanctuarySpecializationSmoke {
    static final String MARKER="SANCTUARY_SPECIALIZATIONS_OK 12 mastery branches and authoritative station/arena gate";
    private static MinecraftServer server;
    private static int ticks,checks;
    private static final Map<Style,CompoundTag> PROVEN=new EnumMap<>(Style.class);
    private static final class Probe extends FakePlayer {
        BlockPos requested; ServerLevel destination; String notice="";
        Probe(ServerLevel l,String id,String name){super(l,new GameProfile(UUID.fromString(id),name));}
        @Override public void displayClientMessage(Component msg,boolean actionBar){
            notice=msg.getString();System.out.println("SANCTUARY_SPEC_NOTICE "+getGameProfile().getName()+" "+notice);
        }
        @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            destination=l;requested=BlockPos.containing(x,y,z);
            // FakePlayer ignores client teleport acknowledgements. For same-world tests
            // move only after production selected the destination; cross-world records only.
            if(l==serverLevel()){super.teleportTo(l,x,y,z,yaw,pitch);moveTo(x,y,z,yaw,pitch);setOnGround(true);}
        }
    }
    private static void check(boolean ok,String what){
        if(!ok)throw new IllegalStateException("Sanctuary specialization fixture: "+what);
        System.out.println("SANCTUARY_SPEC_CHECK_OK "+(++checks)+" "+what);
    }
    private static Probe actor(ServerLevel l,int i,boolean survival){
        var p=new Probe(l,String.format("a7c05100-276a-41da-9fc2-0000000000%02d",i),"FluxSpecQA"+i);
        p.setGameMode(survival?GameType.SURVIVAL:GameType.ADVENTURE);
        var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,1).select(Gear.INDUSTRIAL);
        Profile.save(p,Profile.EMPTY.withGear(gear,0));
        InfinityService.sync(p,false,false);return p;
    }
    private static CompoundTag persisted(Probe p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    private static CompoundTag inf(Probe p){return persisted(p).getCompound("mineflux_infinity_v1");}
    private static void rank(Probe p,int count){inf(p).putIntArray("manual",new int[]{count,count,count,count,count,count});}
    private static MiningRound round(Probe p){return Profile.of(p).round();}
    private static void pose(Probe p,BlockPos feet){
        p.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0f,0f);p.setOnGround(true);
    }
    private static void aim(Probe p,Vec3 point){
        var d=point.subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYRot(yaw);p.setYHeadRot(yaw);p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    private static BlockHitResult ray(Probe p,BlockPos block,Direction face,double range){
        aim(p,block.getCenter().add(face.getStepX()*.499,face.getStepY()*.499,face.getStepZ()*.499));
        var hit=p.pick(range,1,false);
        check(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK&&b.getBlockPos().equals(block)&&b.getDirection()==face,"server ray "+block+" "+face+" hit="+hit.getLocation());
        return (BlockHitResult)hit;
    }
    private static SanctuaryPlan.Socket socket(String id){
        return SanctuaryPlan.stations().stream().filter(s->s.id().equals(id)).findFirst().orElseThrow();
    }
    private static void click(Probe p,String id,InteractionHand hand,boolean authorizedRay){
        var s=socket(id);pose(p,s.stand());var hit=ray(p,s.block(),s.face(),4.5);
        if(!authorizedRay){p.setYRot(p.getYRot()+180f);p.setYHeadRot(p.getYRot());}
        p.tickCount+=5;
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,hand,s.block(),hit));
    }
    private static void click(Probe p,String id){click(p,id,InteractionHand.MAIN_HAND,true);}
    // Read only the real outbound token/revision, which FakePlayer doesn't receive.
    // No setter of SESSION, training, proof or progress is invoked by reflection.
    private static Object session(Probe p)throws Exception{
        Field f=SanctuaryService.class.getDeclaredField("SESSIONS");f.setAccessible(true);
        return ((Map<?,?>)f.get(null)).get(p);
    }
    private static Object field(Probe p,String name)throws Exception{
        var s=session(p);if(s==null)return null;var f=s.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(s);
    }
    private static SanctuaryNet.Request req(Probe p,String action,String arg)throws Exception{
        String token=(String)field(p,"token");
        check(token!=null&&!token.isEmpty(),"real server opened a session for "+action);
        return new SanctuaryNet.Request(action,arg,token,(Long)field(p,"revision"));
    }
    private static void send(Probe p,SanctuaryNet.Request req){p.tickCount+=5;SanctuaryService.request(p,req);}
    private static void act(Probe p,String action,String arg)throws Exception{send(p,req(p,action,arg));}
    private static void tickPlayer(Probe p){p.tickCount=((p.tickCount/5)+1)*5;NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));}
    private static Progress progress(Probe p){return SanctuaryService.load(p);}
    private static void sameProfile(Probe p,Profile prior,String why){
        var after=Profile.of(p);
        check(after.coins()==prior.coins()&&after.round().equals(prior.round())&&after.gear().equals(prior.gear())
                &&after.cards().equals(prior.cards())&&after.progression().equals(prior.progression()),why);
    }
    private static Arena arena(Probe p)throws Exception{return (Arena)field(p,"arena");}
    private static void prepareProof(Probe p,Case c,boolean success)throws Exception{
        act(p,"scenario",c.id());
        for(int i=0;i<6&&!arena(p).done();i++){act(p,"cast","forged");act(p,"advance","forged");}
        check(arena(p).done()==success,"mode/physical arena consequence for "+c.id());
    }
    private static void stations(ServerLevel l,ServerLevel hub)throws Exception{
        var entry=actor(hub,1,true);
        pose(entry,new BlockPos(0,65,34));
        SanctuaryService.request(entry,new SanctuaryNet.Request("enter","","",0));
        check(entry.destination==l&&entry.requested.equals(SanctuaryPlan.ARRIVAL),"normal guide entry chose ready sanctuary");
        var p=actor(l,2,false);var q=actor(l,3,false);
        SanctuaryService.request(q,new SanctuaryNet.Request("enter","","",0));
        check(q.destination==null,"entry button does not teleport from sanctuary");
        var initial=Profile.of(p);var other=Profile.of(q);
        var blocks=new HashMap<BlockPos,BlockState>();
        SanctuaryPlan.get().blocks().keySet().forEach(pos->blocks.put(pos,l.getBlockState(pos)));
        click(p,"power/brace");click(p,"power/release");
        check(progress(p).equals(Progress.EMPTY),"visitor cannot witness by click");
        rank(p,40);
        click(p,"power/brace",InteractionHand.OFF_HAND,true);click(p,"power/brace",InteractionHand.MAIN_HAND,false);
        click(p,"power/release");check(progress(p).witnessed()==0,"offhand and forged ray do not prepare power");
        var solutions=Map.of(Gem.POWER,List.of("brace","release"),Gem.SPACE,List.of("a2","b1","link"),
                Gem.REALITY,List.of("phase","cross","restore"),Gem.SOUL,List.of("listen","well"),
                Gem.TIME,List.of("back","back","hold"),Gem.MIND,List.of("right","project"));
        for(var g:Gem.values()){
            for(String a:solutions.get(g))click(p,g.name().toLowerCase(Locale.ROOT)+"/"+a);
            check((progress(p).witnessed()&g.bit())!=0,"physical chamber witness "+g);
        }
        check(progress(p).recorded()==0&&progress(p).equipped().isEmpty(),"no automatic inscription/equip");
        click(p,"altar/record");
        for(var g:Gem.values()){act(p,"preview",g.name());act(p,"record",g.name());}
        check(progress(p).recorded()==63,"six real altar records");
        act(p,"study","impact");act(p,"attune","impact");
        check(progress(p).equipped().isEmpty()&&((Map<?,?>)field(p,"training")).isEmpty(),"rank one denied training");
        rank(p,120);
        for(var style:Style.values()){
            var previous=progress(p);click(p,"altar/record");
            var replay=req(p,"study",style.id());send(p,replay);
            act(p,"cancel","");send(p,replay);act(p,"attune",style.id());
            check(progress(p).equals(previous)&&!Objects.equals(((Map<?,?>)field(p,"training")).get(style.gem),style),"cancel and stale revision did not choose "+style);
            act(p,"study",style.id());act(p,"attune",style.id());
            check(progress(p).equals(previous),"training not equipped "+style);
            var desired=Arrays.stream(Case.values()).filter(c->c.solution==style).findFirst().orElseThrow();
            var wrong=Arrays.stream(Case.values()).filter(c->c.gem()==style.gem&&c!=desired).findFirst().orElseThrow();
            click(p,"arena");
            var forgedPeer=req(p,"scenario",desired.id());send(q,forgedPeer);
            check(progress(q).equals(Progress.EMPTY)&&session(q)==null,"other visitor cannot use token");
            prepareProof(p,wrong,false);act(p,"equip","");
            check(progress(p).equals(previous),"wrong strategy cannot equip "+style);
            prepareProof(p,desired,true);
            check(progress(p).equals(previous),"correct proof still requires confirmation");
            if(style==Style.IMPACT){
                var stale=req(p,"equip","");act(p,"close","");
                pose(p,socket("arena").stand().offset(-2,0,0));tickPlayer(p);
                check(arena(p).done(),"closed panel preserves nearby proof without ray");
                send(p,stale);check(progress(p).equals(previous),"closed token cannot equip");
                click(p,"arena");check(arena(p).done(),"nearby reopen restores proof");
                act(p,"close","");pose(p,SanctuaryPlan.ARRIVAL);tickPlayer(p);
                check(arena(p)==null,"walking to another district clears closed panel proof");
                click(p,"arena");prepareProof(p,desired,true);
                rank(p,40);act(p,"equip","");check(progress(p).equals(previous),"rank revoked before confirmation");
                rank(p,120);
            }
            var confirm=req(p,"equip","");send(p,confirm);
            check(SanctuaryService.specialization(p,style.gem.bit())==style,"equipped real "+style);
            var now=progress(p);send(p,confirm);check(progress(p).equals(now),"replay cannot grant twice "+style);
            check(now.equipped().size()<=6,"one active per stone");
            PROVEN.put(style,persisted(p).getCompound(SanctuarySave.KEY).copy());
        }
        check(PROVEN.size()==12,"all twelve proven via service");
        sameProfile(p,initial,"sanctuary did not change profile/economy/gear");
        sameProfile(q,other,"visitor's profile unchanged");
        q.requested=null;click(q,"leave");check(q.destination==hub&&q.requested!=null,"physical return chooses safe Nexus");
        for(var e:blocks.entrySet())if(!l.getBlockState(e.getKey()).equals(e.getValue()))throw new IllegalStateException("shared sanctuary voxel mutated "+e.getKey());
        check(true,"shared sanctuary block states unmodified");
        click(p,"altar/record");var obsolete=req(p,"study","impact");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
        check(session(p)==null,"logout revokes all sessions");send(p,obsolete);
        var restored=actor(l,4,false);restored.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted(p).copy());
        check(progress(restored).equals(progress(p)),"actual CompoundTag reload preserves exclusive styles");
        send(restored,obsolete);check(session(restored)==null,"restored user cannot replay old token");
        var malformed=actor(l,5,false);
        var root=persisted(malformed);root.putString(SanctuarySave.KEY,"opaque");
        var frozen=root.copy();rank(malformed,120);frozen=root.copy();
        click(malformed,"altar/record");
        check(progress(malformed).equals(Progress.EMPTY)&&persisted(malformed).equals(frozen),"wrong NBT type preserved");
    }

    private static void choose(Probe p,Style style){
        // Distinct fixtures reuse a synthetic round. Reset CD/used only between named
        // branches, never between the initial successful request and its replay checks.
        GemMasteryService.forget(p);MindSwarm.stop(p);inf(p).remove("until");inf(p).remove("used");
        inf(p).putInt("mask",style.gem.bit());
        persisted(p).put(SanctuarySave.KEY,PROVEN.get(style).copy());rank(p,120);
        check(SanctuaryService.specialization(p,style.gem.bit())==style,"proof snapshot active in real mines "+style);
    }
    private static void tap(Probe p,String id){p.tickCount+=5;InfinityService.handle(p,new InfinityNet.Request(11,id));}
    private static void tap(Probe p){tap(p,round(p).id());}
    private static boolean spent(Probe p){return inf(p).getLong("until")>System.currentTimeMillis();}
    private static void advance(Probe p,int n){for(int i=0;i<n;i++){p.tickCount++;InfinityService.advance(p);}}
    private static void pool(ServerLevel l,BlockPos home){
        for(int x=-8;x<=9;x++)for(int z=-5;z<=5;z++){
            var a=home.offset(x,0,z);l.setBlock(a.below(),Blocks.STONE.defaultBlockState(),3);
            l.setBlock(a,Blocks.AIR.defaultBlockState(),3);l.setBlock(a.above(),Blocks.AIR.defaultBlockState(),3);
        }
    }
    private static void mine(Probe p,BlockPos pos,boolean iron){
        p.serverLevel().setBlock(pos,(iron?Blocks.IRON_ORE:Blocks.COAL_ORE).defaultBlockState(),3);
        int before=round(p).used();check(p.gameMode.destroyBlock(pos)&&p.serverLevel().isEmptyBlock(pos)&&round(p).used()>before,"real accepted manual ore "+pos);
    }
    private static int qty(Probe p,String id){return round(p).resources().getOrDefault(id,0);}
    private static void powers(ServerLevel l,ServerLevel sanctuary)throws Exception{
        var p=actor(l,6,true);var q=actor(l,7,true);
        MineManager.startPair(p,q,MineLayout.Mine.IRON);
        var room=MineManager.chamber(p);var mate=MineManager.chamber(q);
        check(room!=null&&mate!=null&&room.x()==mate.x()&&!round(p).id().equals(round(q).id()),"real isolated pair");
        var home=new BlockPos(room.x(),65,0);pool(l,home);pose(p,home);pose(q,home.offset(-3,0,-3));
        l.addNewPlayer(p);l.addNewPlayer(q);
        check(l.getEntitiesOfClass(ServerPlayer.class,new AABB(home).inflate(7)).containsAll(List.of(p,q)),"both synthetic actors in spatial queries");
        check(MineManager.validLoan(p,p.getMainHandItem())&&MineManager.validLoan(q,q.getMainHandItem()),"bound tools");
        long end=round(p).endsAt(),balance=Profile.of(p).coins(),otherEnd=round(q).endsAt(),otherBalance=Profile.of(q).coins();
        var otherProgression=Profile.of(q).progression();
        var hubActor=actor(server.getLevel(HubManager.HUB),9,true);
        Profile.save(hubActor,Profile.of(hubActor).withRound(round(p)));
        pose(hubActor,new BlockPos(0,65,34));SanctuaryService.request(hubActor,new SanctuaryNet.Request("enter","","",0));
        check(hubActor.destination==null,"active round blocks entry even from Nexus");
        String gold="minecraft:raw_gold",coal="minecraft:coal";var ore=home.offset(0,-1,2);
        choose(p,Style.VEIL);tap(p,round(q).id());check(!spent(p),"other round denied before cooldown");
        tap(p);check(spent(p),"veil armed");int old=round(p).used(),g=qty(p,gold),c=qty(p,coal);
        check(MineManager.collect(p,Map.of(coal,2),ore)==2&&round(p).used()==old+2&&qty(p,gold)==g+1&&qty(p,coal)==c+1,"veil true 1:1 accepted receipt");
        choose(p,Style.STRUCTURE);tap(p);check(spent(p),"structure armed");old=round(p).used();g=qty(p,gold);c=qty(p,coal);
        check(MineManager.collect(p,Map.of(coal,2),ore)==1&&round(p).used()==old+1&&qty(p,gold)==g+1&&qty(p,coal)==c,"structure true 2:1 accepted receipt");
        pool(l,home);pose(p,home);pose(q,home.offset(-3,0,-3));
        choose(p,Style.RESCUE);aim(p,p.getEyePosition().add(0,0,1));int otherEnergy=mate.powers().energy();
        tap(p);check(spent(p),"rescue armed");
        int e0=room.powers().energy();mine(p,ore,false);int e1=room.powers().energy();
        mine(p,ore,false);int e2=room.powers().energy();
        mine(p,ore,true);int e3=room.powers().energy();
        check(e3-e2>e2-e1&&mate.powers().energy()==otherEnergy,"self alternation extra pulse, peer unaffected");
        choose(p,Style.CHOIR);aim(p,p.getEyePosition().add(0,0,1));tap(p);check(!spent(p),"choir rejects missing aimed ally");
        pose(q,home.offset(-3,0,0));aim(p,q.getEyePosition());tap(p);check(spent(p),"choir actual targeted co-miner");
        otherEnergy=mate.powers().energy();mine(p,ore,false);mine(p,ore,true);
        check(mate.powers().energy()>otherEnergy,"choir charged targeted peer after confirmed different ores");
        // Deep narrow former versus shallow wide physical extraction. Protected bedrock stops.
        for(var style:List.of(Style.IMPACT,Style.FRACTURE)){
            choose(p,style);pose(p,home);
            for(int dep=0;dep<4;dep++)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                l.setBlock(ore.offset(x,-dep,z),Blocks.STONE.defaultBlockState(),3);
            l.setBlock(ore.below(3),Blocks.BEDROCK.defaultBlockState(),3);
            ray(p,ore,Direction.UP,4.5);tap(p);check(spent(p),"armed "+style);
            advance(p,35);
            check(l.isEmptyBlock(ore)&&l.getBlockState(ore.below(3)).is(Blocks.BEDROCK),"physical center and protected block "+style);
            if(style==Style.IMPACT)check(l.isEmptyBlock(ore.below(2))&&!l.isEmptyBlock(ore.east().south()),"deep contiguous column, no diagonal");
            else check(l.isEmptyBlock(ore.east().south())&&!l.isEmptyBlock(ore.below(2)),"wide diagonal, shallow depth");
        }
        pool(l,home);choose(p,Style.LEAP);pose(p,home);pose(q,home.offset(-3,0,-3));var longTarget=home.offset(7,0,0);
        ray(p,longTarget.below(),Direction.UP,SanctuaryVariants.stepRange(Style.LEAP,2));p.requested=null;tap(p);
        check(longTarget.equals(p.requested)&&spent(p)&&(inf(p).getInt("used")&SPACE)!=0,"linked leap beyond stock range");
        int cap=round(p).capacity();inf(p).remove("until");tap(p);check(!spent(p)&&round(p).capacity()==cap,"shared once budget, no second jump");
        choose(p,Style.ROUTE);pose(p,home);var blocked=home.offset(3,0,0);pose(q,blocked);
        ray(p,blocked.below(),Direction.UP,SanctuaryVariants.stepRange(Style.ROUTE,2));p.requested=null;tap(p);
        check(spent(p)&&p.requested!=null&&!p.requested.equals(blocked)&&p.requested.distSqr(blocked)==1,"continuous route chose neighboring free, visible floor");
        choose(p,Style.ROUTE);pose(p,home);pose(q,blocked);
        for(var dir:List.of(Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST))l.setBlock(blocked.relative(dir),Blocks.STONE.defaultBlockState(),3);
        // A blocked ray is itself a valid refusal: never search through obstructions to teleport.
        aim(p,blocked.below().getCenter().add(0,.499,0));p.requested=null;tap(p);
        check(!spent(p)&&p.requested==null,"no unsafe fallback when all adjacent routes are blocked");
        // Actual spend writes level game-time, never player age. The cast must use the same domain.
        choose(p,Style.SUSTAIN);long worldTime=l.getGameTime();
        check(room.powers().spend(Slot.TOOL,worldTime,System.currentTimeMillis()),"arm genuine tool cooldown");
        long ready=room.powers().readyAt(Slot.TOOL);int energy=room.powers().energy();var bag=round(p).resources();
        p.requested=null;tap(p);
        check(spent(p)&&room.powers().readyAt(Slot.TOOL)==SanctuaryVariants.sustainedReady(worldTime,ready,2)
                &&room.powers().readyAt(Slot.TOOL)>worldTime&&room.powers().energy()==energy&&p.requested==null
                &&round(p).endsAt()==end&&round(p).resources().equals(bag),"sustain real cooldown only, no time/energy/bag rewind");
        ready=room.powers().readyAt(Slot.TOOL);inf(p).remove("until");tap(p);check(!spent(p)&&ready==room.powers().readyAt(Slot.TOOL),"one time use");
        choose(p,Style.REWIND);pose(p,home);p.tickCount=((p.tickCount/10)+1)*10;InfinityService.advance(p);
        p.tickCount+=60;pose(p,home.offset(3,0,0));p.requested=null;tap(p);
        check(home.equals(p.requested)&&spent(p)&&round(p).endsAt()==end&&round(p).resources().equals(bag),"recomposition real movement only");
        pool(l,home);pose(p,home);pose(q,home.offset(-3,0,-3));
        // Remove competing exposed ores from the synthetic survey volume. Keep normal
        // mineable stone everywhere below the floor; two deliberate ore targets remain.
        for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++)for(int dy=-5;dy<=-1;dy++){
            var at=home.offset(dx,dy,dz);if(room.mineable(at))l.setBlock(at,Blocks.STONE.defaultBlockState(),3);
        }
        var adjacent=ore.east();
        l.setBlock(ore,Blocks.IRON_ORE.defaultBlockState(),3);l.setBlock(adjacent,Blocks.COAL_ORE.defaultBlockState(),3);
        l.setBlock(ore.below(),Blocks.STONE.defaultBlockState(),3);l.setBlock(adjacent.below(),Blocks.STONE.defaultBlockState(),3);
        choose(p,Style.FOCUS);ray(p,ore,Direction.UP,4.5);tap(p);check(spent(p),"focus armed");
        p.tickCount+=MindFlight.IMPACT;MindSwarm.tick(p);
        check(l.isEmptyBlock(ore)&&l.getBlockState(adjacent).is(Blocks.COAL_ORE),"focused type only");
        choose(p,Style.SENSE);l.setBlock(ore,Blocks.IRON_ORE.defaultBlockState(),3);
        aim(p,p.getEyePosition().add(0,2,0));tap(p);check(spent(p),"survey armed with no aimed ore");
        for(int i=0;i<MindFlight.PERIOD*3;i++){p.tickCount++;MindSwarm.tick(p);}
        check(l.isEmptyBlock(ore)&&l.isEmptyBlock(adjacent),"survey harvested multiple exposed ore types");
        choose(q,Style.SUSTAIN);
        // Build a real historical cooldown for a recently-created synthetic actor.
        // Its own tick counter is unrelated to this already-aged world.
        long reference=l.getGameTime(), historical=reference-mate.powers().tool.cooldownTicks-10;
        check(historical>=0&&mate.powers().spend(Slot.TOOL,historical,System.currentTimeMillis()),"historical real cooldown");
        long expired=mate.powers().readyAt(Slot.TOOL);
        check(expired<reference&&q.tickCount<expired,"fixture distinguishes level game-time and player age");
        tap(q);check(!spent(q)&&mate.powers().readyAt(Slot.TOOL)==expired,"expired cooldown not consumed on younger player");
        check(Profile.of(p).coins()==balance&&round(p).endsAt()==end&&round(q).endsAt()==otherEnd
                &&Profile.of(q).coins()==otherBalance&&round(q).used()==0&&Profile.of(q).progression().equals(otherProgression),"all variants leave peer economy/bag/clock/XP alone");
        // Condensation must not borrow from an existing bag or outside the accepted lot.
        choose(p,Style.STRUCTURE);
        int roomLeft=round(p).capacity()-round(p).used();
        check(roomLeft>3,"fixture has room to approach capacity");
        MineManager.collect(p,Map.of(coal,roomLeft-1));int rawGoldBefore=qty(p,gold);
        tap(p);check(spent(p),"condensation armed near full bag");
        MineManager.collect(p,Map.of(coal,2),ore);
        check(qty(p,gold)==rawGoldBefore&&round(p).used()<=round(p).capacity(),"one remaining slot cannot sacrifice two units");
        var outside=actor(sanctuary,8,false);
        persisted(outside).put(SanctuarySave.KEY,PROVEN.get(Style.IMPACT).copy());rank(outside,120);inf(outside).putInt("mask",POWER);
        tap(outside,round(p).id());check(!spent(outside),"power request outside mining dimension refused");
    }
    public static void run(ServerStartedEvent event){
        try{
            var s=event.getServer();
            check(s.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("sanctuary-specialization-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_SANCTUARY_SPECIALIZATIONS_ONLY")
                    &&!Files.exists(Path.of("PASSED")),"disposable guard");
            check(s.getLevel(SanctuaryWorld.LEVEL)!=null&&s.getLevel(MineManager.MINES)!=null,"dimensions");
            check(HubManager.ensureBuilt(s)!=null,"fresh Nexus");
            SanctuaryWorld.ensureScheduled(s);server=s;
        }catch(Exception e){fail(e);}
    }
    public static void tick(ServerTickEvent.Post event){
        if(server==null||server!=event.getServer())return;
        try{
            var l=server.getLevel(SanctuaryWorld.LEVEL);
            String state=SanctuaryWorld.status(l);
            if(state.equals("HELD"))throw new IllegalStateException("sanctuary reservation HELD before specialization test");
            if(++ticks>6000)throw new IllegalStateException("sanctuary never ready: "+state);
            if(!SanctuaryWorld.isReady(l))return;
            stations(l,server.getLevel(HubManager.HUB));powers(server.getLevel(MineManager.MINES),l);
            Files.writeString(Path.of("PASSED"),MARKER+"\n");
            System.out.println(MARKER+" checks="+checks);var s=server;server=null;s.halt(false);
        }catch(Exception|AssertionError e){fail(e);}
    }
    private static void fail(Throwable e){System.err.println("SANCTUARY_SPECIALIZATIONS_FAILED "+e);e.printStackTrace(System.err);throw new IllegalStateException("Dedicated specialization gate",e);}
    private SanctuarySpecializationSmoke(){}
}
