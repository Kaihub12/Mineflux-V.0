package br.com.mineflux.sanctuary;

import br.com.mineflux.core.SanctuaryTrial.*;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.guardian.GuardianService;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.player.Profile;
import br.com.mineflux.net.SanctuaryNet;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-only, bounded per-player training state. No terrain, item, XP or balance writes. */
public final class SanctuaryService {
    private static final Map<ServerPlayer,Session> SESSIONS=new WeakHashMap<>();
    private static final AtomicLong REVISIONS=new AtomicLong();
    private static final Map<ServerPlayer,Integer> ENTRIES=new WeakHashMap<>();
    private static final class Session {
        final Map<Gem,Station> stations=new EnumMap<>(Gem.class);
        final Map<Gem,Style> training=new EnumMap<>(Gem.class);
        String token="",kind="",pending="",feedback="scenario",lastTrialStatus="EMPTY";
        boolean waitingTrial;
        BlockPos pos; long revision; int last=-100; Arena arena;
        void closePanel(){token="";kind="";pending="";pos=null;}
        void close(){closePanel();arena=null;}
    }
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return SESSIONS.keySet().stream().anyMatch(p->p.server==server);}
    public static void register(IEventBus bus){
        bus.addListener(SanctuaryService::use);
        bus.addListener(SanctuaryService::tick);
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{if(e.getEntity() instanceof ServerPlayer p)forget(p,true);});
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{if(e.getEntity() instanceof ServerPlayer p)forget(p,false);});
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->{if(e.getEntity() instanceof ServerPlayer p)forget(p,true);});
    }
    private static boolean supported(ServerPlayer p){return SanctuarySave.supported(p.getPersistentData());}
    public static Progress load(ServerPlayer p){return SanctuarySave.read(p.getPersistentData());}
    private static boolean save(ServerPlayer p,Progress previous,Progress progress){
        return !previous.equals(progress)&&SanctuarySave.write(p.getPersistentData(),progress);
    }
    /** Mine powers read only the persisted proof-bearing choice and current server mastery. */
    public static Style specialization(ServerPlayer p,int gemBit){
        if(Integer.bitCount(gemBit)!=1||gemBit>32||gemBit<1)return null;
        return load(p).active(Gem.values()[Integer.numberOfTrailingZeros(gemBit)],InfinityService.sanctuaryMastery(p));
    }
    private static void tell(ServerPlayer p,String key){p.displayClientMessage(Component.translatable("sanctuary.mineflux.feedback."+key),true);}
    private static boolean inSanctuary(ServerPlayer p){
        var r=Profile.of(p).round();
        return p.serverLevel().dimension().equals(SanctuaryWorld.LEVEL)&&SanctuaryWorld.isReady(p.serverLevel())
                &&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!p.isPassenger()&&!r.active()&&!r.pending();
    }
    private static boolean nearStation(ServerPlayer p,BlockPos pos){
        if(pos==null||!inSanctuary(p)||!p.serverLevel().hasChunkAt(pos)||p.serverLevel().isEmptyBlock(pos)
                ||p.getEyePosition().distanceToSqr(pos.getCenter())>20.25
                ||SanctuaryPlan.stationAt(pos)==null||SanctuaryPlan.stationStand(pos)==null
                ||p.blockPosition().distSqr(SanctuaryPlan.stationStand(pos))>4)return false;
        return p.pick(Math.min(4.5,p.blockInteractionRange()),1,false) instanceof BlockHitResult hit
                &&hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)
                &&hit.getDirection()==SanctuaryPlan.stationFace(pos);
    }
    private static boolean rate(ServerPlayer p,Session s){
        if(p.tickCount-s.last<4)return false;s.last=p.tickCount;return true;
    }
    private static Gem gem(String id){
        for(var g:Gem.values())if(g.name().equalsIgnoreCase(id))return g;return null;
    }
    private static String kind(String id){return id.startsWith("altar/")?"altar":id.equals("arena")?"arena":"";}
    private static void use(PlayerInteractEvent.RightClickBlock e){
        if(e.getEntity() instanceof ServerPlayer p&&!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)){e.setCanceled(true);return;}
        if(!e.getLevel().dimension().equals(SanctuaryWorld.LEVEL))return;
        var id=SanctuaryPlan.stationAt(e.getPos());
        if(id==null)return;
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(e.getHand()!=InteractionHand.MAIN_HAND||!nearStation(p,e.getPos()))return;
        var s=SESSIONS.computeIfAbsent(p,k->new Session());if(!rate(p,s))return;
        if(id.equals("leave")){SanctuaryWorld.leave(p);return;}
        if((GuardianService.engaged(p)||br.com.mineflux.trial.TrialService.engaged(p))&&!id.equals("arena")){tell(p,"guardian_engaged");return;}
        if(!supported(p)){tell(p,"unsupported_save");return;}
        if(id.startsWith("arena/")){tell(p,"arena_walk");return;}
        var k=kind(id);var progress=load(p);
        if(!k.isEmpty()){
            if(k.equals("altar"))s.close();else s.closePanel();
            s.kind=k;s.token=UUID.randomUUID().toString();s.pos=e.getPos().immutable();
            s.feedback=k.equals("altar")?"at_altar":s.arena!=null?s.arena.feedback():"at_arena";send(p,s,true);return;
        }
        String[] parts=id.split("/",2);if(parts.length!=2)return;
        var g=gem(parts[0]);if(g==null)return;
        if(s.arena!=null){s.close();closed(p);}
        int mask=InfinityService.sanctuaryUnlocks(p);
        if((mask&g.bit())==0){tell(p,"look_only");return;}
        s.close();var old=s.stations.computeIfAbsent(g,Station::begin);var next=old.use(parts[1]);
        s.stations.put(g,next);
        save(p,progress,progress.witness(next,mask));
        tell(p,next.feedback());
    }
    public static void request(ServerPlayer p,SanctuaryNet.Request req){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(req.action().equals("enter")){
            var last=ENTRIES.get(p);if(last!=null&&p.tickCount-last<20)return;
            ENTRIES.put(p,p.tickCount);
            var r=Profile.of(p).round();
            if(HubManager.inHub(p)&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!p.isPassenger()&&!r.active()&&!r.pending())SanctuaryWorld.enter(p);
            return;
        }
        var s=SESSIONS.get(p);
        if(s==null||s.token.isEmpty()||!s.token.equals(req.token()))return;
        if(req.action().equals("close")){s.closePanel();return;}
        if(s.revision!=req.revision())return;
        if(!nearStation(p,s.pos)||!supported(p)){s.close();closed(p);return;}
        if(!rate(p,s))return;
        var progress=load(p);int unlocks=InfinityService.sanctuaryUnlocks(p),mastered=InfinityService.sanctuaryMastery(p);
        var g=gem(req.arg());var style=Style.parse(req.arg());var scenario=Case.parse(req.arg());s.feedback="wrong_input";
        if(s.kind.equals("arena")&&req.action().equals("infinite_trial")){
            var selected=br.com.mineflux.trial.TrialService.fromSanctuary(req.arg());
            boolean canWatch=br.com.mineflux.trial.TrialService.canPrepare(p,selected);
            if(br.com.mineflux.trial.TrialService.request(p,selected)){s.waitingTrial=false;s.close();closed(p);return;}
            String status=br.com.mineflux.trial.world.TrialWorld.status(p.server);
            if(canWatch&&!status.equals("HELD")&&!status.equals("READY")&&!status.equals("EMPTY")){
                s.waitingTrial=true;s.feedback="trial_preparing";
            }else if(canWatch&&status.equals("HELD")){s.waitingTrial=false;s.feedback="trial_held";}
            else s.feedback="trial_denied";
            send(p,s,false);return;
        }
        if(br.com.mineflux.trial.TrialService.engaged(p)){s.feedback="trial_denied";send(p,s,false);return;}
        if(s.kind.equals("arena")&&req.action().equals("ascension")){
            if((req.arg().equals("normal")||req.arg().equals("accessible"))
                    &&br.com.mineflux.ascension.AscensionService.request(p,req.arg().equals("accessible"))){s.close();closed(p);return;}
            s.feedback="ascension_denied";send(p,s,false);return;
        }
        if(s.kind.equals("arena")&&req.action().equals("guardian")){
            // Authenticated owner-only fallback when the private view has expired.
            if(br.com.mineflux.ascension.AscensionService.engaged(p)){
                br.com.mineflux.ascension.AscensionService.cancel(p);s.close();closed(p);return;
            }
            if(g!=null&&GuardianService.request(p,g)){s.close();closed(p);return;}
            s.feedback="guardian_denied";send(p,s,false);return;
        }
        if(GuardianService.engaged(p)){s.feedback="guardian_engaged";send(p,s,false);return;}
        if(s.kind.equals("altar")){
            switch(req.action()){
                case "preview" -> {if(g!=null&&(unlocks&progress.witnessed()&g.bit())!=0){s.pending="record/"+g.name();s.feedback="previewing";}else s.feedback="need_witness";}
                case "record" -> {if(g!=null&&s.pending.equals("record/"+g.name())&&(unlocks&g.bit())!=0){save(p,progress,progress.record(g,unlocks));s.pending="";s.feedback="recorded";}else s.feedback="need_witness";}
                case "study" -> {if(progress.eligible(style,mastered)){s.pending="style/"+style.id();s.feedback="study";}else s.feedback="need_mastery";}
                case "attune" -> {if(progress.eligible(style,mastered)&&s.pending.equals("style/"+style.id())){s.training.put(style.gem,style);s.pending="";s.feedback="attuned";}else s.feedback="choose_first";}
                case "cancel" -> {s.pending="";s.feedback="cancelled";}
            }
        }else if(s.kind.equals("arena")){
            if(req.action().equals("scenario")&&scenario!=null){s.arena=Arena.begin(scenario);s.feedback="scenario";}
            else if(req.action().equals("cancel")){s.arena=null;s.feedback="cancelled";}
            else if(s.arena!=null){
                var selected=s.training.get(s.arena.challenge().gem());
                if(!progress.eligible(selected,mastered))s.feedback="need_mastery";
                else switch(req.action()){
                    case "cast" -> {s.arena=s.arena.cast(selected);s.feedback=s.arena.feedback();}
                    case "advance" -> {s.arena=s.arena.advance(selected);s.feedback=s.arena.feedback();}
                    case "equip" -> {
                        var next=progress.equip(selected,s.arena,mastered);
                        if(s.arena.done()&&s.arena.challenge().solution==selected){
                            save(p,progress,next);s.feedback="equipped";s.arena=null;
                        }else s.feedback="need_proof";
                    }
                }
            }
        }
        send(p,s,false);
    }
    private static String encode(Map<Gem,Style> m){
        StringJoiner j=new StringJoiner(",");
        for(var g:Gem.values()){var s=m.get(g);j.add(s==null?"-":s.id());}return j.toString();
    }
    private static SanctuaryNet.View view(ServerPlayer p,Session s,boolean open){
        var prog=load(p);var ar=s.arena;
        return new SanctuaryNet.View(s.token,s.revision,s.kind,open,InfinityService.sanctuaryUnlocks(p),
                InfinityService.sanctuaryMastery(p),prog.witnessed(),prog.recorded(),encode(prog.equipped()),encode(s.training),
                s.pending,ar==null?"":ar.challenge().id(),ar==null?-1:ar.phase(),ar==null?0:ar.x(),s.feedback,br.com.mineflux.guardian.GuardianSave.seals(p.getPersistentData()),GuardianService.engaged(p),
                br.com.mineflux.trial.InfinityTrialSave.routes(p.getPersistentData()),br.com.mineflux.trial.TrialService.engaged(p),br.com.mineflux.trial.world.TrialWorld.status(p.server));
    }
    private static void send(ServerPlayer p,Session s,boolean open){
        s.revision=REVISIONS.incrementAndGet();
        var v=view(p,s,open);
        s.lastTrialStatus=v.trialWorldStatus();
        PacketDistributor.sendToPlayer(p,v);
    }
    private static void closed(ServerPlayer p){
        if(!p.hasDisconnected())PacketDistributor.sendToPlayer(p,new SanctuaryNet.View("",REVISIONS.incrementAndGet(),"",false,0,0,0,0,"","","","",-1,0,"closed",0,false,0,false,"EMPTY"));
    }
    private static void forget(ServerPlayer p,boolean notify){
        if(SESSIONS.remove(p)!=null&&notify)closed(p);
    }
    private static void tick(PlayerTickEvent.Post e){
        if(e.getEntity() instanceof ServerPlayer p&&!br.com.mineflux.hub.LegacyMaintenanceFence.allows(p.server))return;
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%5!=0)return;
        var s=SESSIONS.get(p);if(s==null)return;
        if(!inSanctuary(p)){forget(p,true);return;}
        // No automatic entry. The user who requested preparation gets a single terminal notice.
        // Refresh only an authenticated arena panel on status transitions, never every tick.
        boolean openArena=!s.token.isEmpty()&&s.kind.equals("arena")&&nearStation(p,s.pos);
        if(s.waitingTrial||openArena){
            String status=br.com.mineflux.trial.world.TrialWorld.status(p.server);
            if(s.waitingTrial&&(status.equals("READY")||status.equals("HELD"))){
                s.waitingTrial=false;String notice=status.equals("READY")?"trial_ready":"trial_held";
                if(openArena)s.feedback=notice;
                p.displayClientMessage(Component.translatable("sanctuary.mineflux.feedback."+notice),false);
            }
            if(openArena&&!s.lastTrialStatus.equals(status))send(p,s,false);
            else if(!openArena)s.lastTrialStatus=status;
        }
        if(!s.token.isEmpty()&&!nearStation(p,s.pos)){s.close();closed(p);}
        else if(s.token.isEmpty()&&s.arena!=null
                &&p.position().distanceToSqr(SanctuaryPlan.ARENA_STATION.getCenter())>81.0){
            // Voluntary panel close keeps the local model for inspection, not across districts.
            s.arena=null;closed(p);
        }
    }
    private SanctuaryService(){}
}
