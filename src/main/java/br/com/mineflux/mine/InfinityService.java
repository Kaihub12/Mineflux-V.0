package br.com.mineflux.mine;

import br.com.mineflux.core.Infinity;
import br.com.mineflux.core.GauntletAppearance;
import br.com.mineflux.core.GauntletCast;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.net.PowerState;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import static br.com.mineflux.core.Infinity.*;

/** Uma luva vinculada ao jogador. A tela só solicita ações, nunca fornece alvos ou níveis. */
public final class InfinityService {
    private static final String KEY="mineflux_infinity_v1";
    private static final Map<ServerPlayer,Integer> LAST=new WeakHashMap<>();
    // Limite de divulgação: o inventário privado vai só ao dono; observadores recebem um rig inofensivo.
    private static final Map<ServerPlayer,GauntletAppearance> APPEARANCE=new WeakHashMap<>();
    private static InfinityNet.Appearance wire(ServerPlayer actor,GauntletAppearance view){
        long tick=actor.serverLevel().getGameTime();
        return new InfinityNet.Appearance(actor.serverLevel().dimension().location(),actor.getUUID(),
                view.stage(),view.armed(),view.activeGesture(tick),view.elapsed(tick));
    }
    static void startedTracking(ServerPlayer viewer,ServerPlayer actor){
        if(viewer.level()!=actor.level())return;
        var view=APPEARANCE.get(actor);
        if(view==null){
            var d=data(actor);
            view=new GauntletAppearance(stage(counts(d)),d.getInt("mask")!=0,0,0);
        }
        PacketDistributor.sendToPlayer(viewer,wire(actor,view));
    }
    static void refreshAppearance(ServerPlayer actor){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(actor))return;
        cancelSnapVisual(actor);
        APPEARANCE.remove(actor);
        sync(actor,false,false);
    }
    private static void syncAppearance(ServerPlayer actor,int stage,boolean armed,int gesture){
        var previous=APPEARANCE.get(actor);
        if(gesture==0 && previous!=null && previous.stage()==stage && previous.armed()==armed)return;
        long tick=actor.serverLevel().getGameTime();
        int active=gesture!=0?gesture:previous!=null?previous.activeGesture(tick):0;
        long start=gesture==0 && previous!=null?previous.started():tick;
        var view=new GauntletAppearance(stage,armed,active,start);
        APPEARANCE.put(actor,view);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(actor,wire(actor,view));
    }
    private record Wave(String round,ArrayDeque<BlockPos> blocks,int due,int gem,boolean snap,SnapWaveAdapter.Session visual){}
    static void impact(ServerPlayer p,String round,BlockPos pos,int gem){
        PacketDistributor.sendToPlayer(p,new InfinityNet.Trace(round,pos,net.minecraft.core.Direction.UP,gem,0));
    }
    private static final Map<ServerPlayer,Wave> WAVES=new WeakHashMap<>();
    /** Visual-only cleanup can be used on dimension/respawn/death transitions. */
    static void cancelSnapVisual(ServerPlayer p){
        var wave=WAVES.get(p);
        if(wave!=null&&wave.visual()!=null)wave.visual().end(p,true);
        SnapWaveAdapter.cancelCurrent(p);
    }
    private static void cancelWave(ServerPlayer p){
        cancelSnapVisual(p);
        WAVES.remove(p);
    }
    private static final Map<ServerPlayer,net.minecraft.server.level.ServerBossEvent> BARS=new WeakHashMap<>();
    static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return WAVES.keySet().stream().anyMatch(p->p.server==server)||BARS.keySet().stream().anyMatch(p->p.server==server);}
    static void forget(ServerPlayer p){
        MindSwarm.stop(p);
        GemMasteryService.forget(p);
        SynergyService.forget(p);
        var bar=BARS.remove(p);
        if(bar!=null)bar.removeAllPlayers();
        cancelWave(p);
    }
    static void advance(ServerPlayer p){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!MineManager.inMines(p)){forget(p);return;}
        MindSwarm.tick(p);
        SynergyService.tickPlayer(p);
        var c=MineManager.chamber(p);
        if(c==null || !p.isAlive() || !c.contains(p)){forget(p);return;}
        boolean sample=false;
        if(p.tickCount%br.com.mineflux.core.GemMastery.SAMPLE_PERIOD==0){
            var held=data(p);
            sample=held.getInt("mask")==TIME && br.com.mineflux.core.GemMastery.eligible(TIME,counts(held));
        }
        GemMasteryService.tick(p,c,sample);
        var wave=WAVES.get(p);
        if(wave!=null){
            var r=Profile.of(p).round();
            if(p.isSpectator() || p.isCreative() || c.powers().cosmic.blocked(System.currentTimeMillis()) || !r.active() || !r.id().equals(wave.round()) || !MineManager.validLoan(p,p.getMainHandItem())
                    ||r.used()>=r.capacity() || System.currentTimeMillis()>=r.endsAt()
                    ||c.powers().aspect.suppressDerived(System.currentTimeMillis()))cancelWave(p);
            else if(p.tickCount>=wave.due()){
                List<BlockPos> batch=new ArrayList<>(6);
                while(batch.size()<6&&!wave.blocks().isEmpty())batch.add(wave.blocks().removeFirst());
                boolean last=wave.blocks().isEmpty();
                if(last)WAVES.remove(p); // preserve original final-batch timing
                if(wave.snap())SnapWaveAdapter.breakBatch(p,c,wave.round(),batch,wave.visual(),last);
                else GearMining.breakActive(p,c,batch,wave.gem());
            }
        }
        if(p.tickCount%20!=0)return;
        var d=data(p);
        var n=counts(d);
        int i=stage(n);
        boolean trial=d.getInt("trial")>0 && d.getLong("deadline")>System.currentTimeMillis()
                && Profile.of(p).round().id().equals(d.getString("activeRound"));
        if(!trial && (i==6 || c.mine().ordinal()!=i+2)){
            var bar=BARS.remove(p);
            if(bar!=null)bar.removeAllPlayers();
            return;
        }
        var bar=BARS.computeIfAbsent(p,player->{
            var b=new net.minecraft.server.level.ServerBossEvent(Component.empty(),
                    net.minecraft.world.BossEvent.BossBarColor.YELLOW,net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
            b.addPlayer(player);
            return b;
        });
        if(trial){
            bar.setName(Component.translatable("infinity.mineflux.clock",d.getInt("trial"),
                    Math.max(0,(d.getLong("deadline")-System.currentTimeMillis()+999)/1000)));
            bar.setProgress(d.getInt("trial")/30f);
        }else{
            bar.setName(n[i]==39?Component.translatable("infinity.mineflux.seal",seal(i)):
                    Component.translatable("infinity.mineflux.guardian",Component.translatable("infinity.mineflux.guard"+i),40-n[i]));
            bar.setProgress((40-n[i])/40f);
        }
    }
    private static CompoundTag data(ServerPlayer p){
        var root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG))root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var keep=root.getCompound(Player.PERSISTED_NBT_TAG);
        if(!keep.contains(KEY))keep.put(KEY,new CompoundTag());
        return keep.getCompound(KEY);
    }
    static boolean grantGems(ServerPlayer player,int target){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return false;
        var d=data(player);
        var values=counts(d);
        boolean first=stage(values)==0;
        if(!br.com.mineflux.core.AdminProgress.gems(values,target))return false;
        d.putIntArray("manual",values);
        if(first)d.putInt("mask",POWER);
        sync(player,false,true);
        return true;
    }
    public static int sanctuaryUnlocks(ServerPlayer p){return Infinity.available(sanctuaryCounts(p));}
    /** Read-only current selection for an optional arena. Malformed fields fail closed. */
    public static int sanctuarySelected(ServerPlayer p){
        var root=p.getPersistentData();
        var tag=net.minecraft.nbt.Tag.TAG_COMPOUND;
        if(!root.contains(Player.PERSISTED_NBT_TAG))return 0;
        if(!root.contains(Player.PERSISTED_NBT_TAG,tag))return -1;
        var keep=root.getCompound(Player.PERSISTED_NBT_TAG);
        if(!keep.contains(KEY))return 0;
        if(!keep.contains(KEY,tag))return -1;
        var d=keep.getCompound(KEY);
        if(!d.contains("mask"))return 0;
        return d.contains("mask",net.minecraft.nbt.Tag.TAG_INT)?d.getInt("mask"):-1;
    }
    public static int sanctuaryMastery(ServerPlayer p){
        int[] n=sanctuaryCounts(p);int mask=0;
        for(int bit=1;bit<=32;bit<<=1)if(br.com.mineflux.core.GemMastery.eligible(bit,n))mask|=bit;
        return mask;
    }
    private static int[] sanctuaryCounts(ServerPlayer p){
        return counts(p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY));
    }
    private static int[] counts(CompoundTag d){return Arrays.copyOf(d.getIntArray("manual"),6);}
    private static void tell(ServerPlayer p,String key,Object... args){
        p.displayClientMessage(Component.translatable("infinity.mineflux."+key,args),true);
    }
    public static void sync(ServerPlayer p,boolean open,boolean pulse){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        sync(p,open,pulse,0);
    }
    private static void sync(ServerPlayer p,boolean open,boolean pulse,int gesture){
        var d=data(p);
        int wait=(int)Math.clamp((d.getLong("until")-System.currentTimeMillis()+999)/1000,0,180);
        int[] n=counts(d);
        syncAppearance(p,stage(n),d.getInt("mask")!=0,gesture);
        PacketDistributor.sendToPlayer(p,new InfinityNet.View(n,d.getInt("mask"),wait,d.getInt("prestige"),d.getInt("path"),open,pulse,gesture));
    }
    private static Component seal(int i){return Component.translatable("block.minecraft."+Infinity.seal(i));}
    static void tick(ServerPlayer p){
        var d=data(p);
        if(d.getInt("trial")<=0 || !Profile.of(p).round().id().equals(d.getString("activeRound")))return;
        long left=d.getLong("deadline")-System.currentTimeMillis();
        if(left<=0){d.putInt("trial",0);tell(p,"failed");return;}

    }
    static void collect(ServerPlayer p,MiningRound r,String block,BlockPos pos,boolean transmuted){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        var d=data(p);
        var counts=counts(d);
        int i=Infinity.next(counts,r.mine());
        if(i>=0 && accepts(i,counts[i],block)){
            int previous=rank(counts[i]);
            counts[i]++;
            d.putIntArray("manual",counts);
            if(counts[i]==39)tell(p,"seal",seal(i));
            else if(counts[i]<39 && counts[i]%10==0)tell(p,"guardian",Component.translatable("infinity.mineflux.guard"+i),40-counts[i]);
            if(rank(counts[i])!=previous){
                if(stage(counts)==1 && i==0 && previous==0)d.putInt("mask",POWER);
                tell(p,"evolved",Component.translatable("infinity.mineflux.gem"+i),rank(counts[i]));
                sync(p,false,true);
                p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,1.3f);
            }
        }
        if(stage(counts)==0)impact(p,r.id(),pos,0);
        if(!r.id().equals(d.getString("activeRound")))return;
        GemMasteryService.acceptedOre(p,r,block,pos);
        if(transmuted)impact(p,r.id(),pos,REALITY);
        if(d.getInt("soul")>0){
            impact(p,r.id(),pos,SOUL);
            d.putInt("soul",d.getInt("soul")-1);
            var c=MineManager.chamber(p);
            if(c!=null && c.powers().recharge(System.currentTimeMillis()))PowerState.send(p,r.id(),c.powers());
        }
        if(r.mine()==7 && stage(counts)==6 && d.getInt("trial")>0 && d.getLong("deadline")>=System.currentTimeMillis()){
            int left=d.getInt("trial")-1;
            d.putInt("trial",left);
            if(left==0){
                if(!d.contains("path"))d.putInt("path",1);
                d.putInt("prestige",Math.min(99999,d.getInt("prestige")+1));
                sync(p,false,true);
                tell(p,"won",d.getInt("prestige"));
            }else if(left%5==0)tell(p,"left",left);
        }
    }
    static boolean transmute(ServerPlayer p,MiningRound r,Map<String,Integer> drops){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return false;
        var d=data(p);
        if(!r.id().equals(d.getString("activeRound")) || d.getInt("reality")<=0 || drops.isEmpty())return false;
        d.putInt("reality",d.getInt("reality")-1);
        MineEvents.addRareDrop(drops,r.mine());
        return true;
    }
    public static void handle(ServerPlayer p,InfinityNet.Request request){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        int tick=p.tickCount;
        Integer last=LAST.get(p);
        if(last!=null && tick-last<3)return;
        LAST.put(p,tick);
        int action=request.action();
        if(action==0){sync(p,true,false);return;}
        var d=data(p);
        int[] n=counts(d);
        if(action>=1 && action<=6){
            int mask=d.getInt("mask")^(1<<(action-1));
            if(mask==0 || valid(mask,n)){
                d.putInt("mask",mask);
                SynergyService.selectionChanged(p,mask);
            }
            sync(p,true,false);
            return;
        }
        if(action==10 && d.getInt("prestige")>0 && !Profile.of(p).round().active()){
            d.putInt("path",d.getInt("path")%3+1);
            sync(p,true,false);
            return;
        }
        if((action<7 || action>9) && action!=11)return;
        var profile=Profile.of(p);
        var round=profile.round();
        var c=MineManager.chamber(p);
        long now=System.currentTimeMillis();
        if(!MineManager.inMines(p)||!p.isAlive()||p.isCreative()||p.isSpectator()||c==null||!c.contains(p)
                ||!round.active()||!round.id().equals(request.round())||now>=round.endsAt()
                ||!MineManager.validLoan(p,p.getMainHandItem())||c.powers().cosmic.blocked(now)
                ||c.powers().aspect.suppressPower(now)||c.powers().aspect.suppressDerived(now)){
            tell(p,"mine");return;
        }
        if(!round.id().equals(d.getString("activeRound"))){
            d.putString("activeRound",round.id());
            for(String key:List.of("trial","deadline","used","soul","reality"))d.remove(key);
        }
        if(action==9){
            if(stage(n)<6||round.mine()!=7||d.contains("deadline")){tell(p,"trial_rule");return;}
            d.putLong("deadline",now+90000);
            d.putInt("trial",30);
            tell(p,"start");return;
        }
        if(action==11 && SynergyService.continueIfLive(p))return;
        boolean snap=action==8;
        int mask=snap?ALL:d.getInt("mask");
        if(snap?stage(n)!=6:!valid(mask,n)){tell(p,"select");return;}
        if(now<d.getLong("until")){tell(p,"wait",(d.getLong("until")-now+999)/1000);return;}
        var cast=new GauntletCast(mask,d.getInt("used"));
        int effects=cast.effects();
        if(effects==0){tell(p,"spent");return;}
        if(action==11 && Integer.bitCount(mask)>1){
            var named=br.com.mineflux.core.SynergyEncounter.Art.from(mask);
            if(named.isEmpty()){SynergyService.say(p,"ordinary");return;}
            var art=named.get();
            if(!br.com.mineflux.core.SynergyEncounter.prepared(art,mask,d.getInt("used"),n)){SynergyService.say(p,"requirements");return;}
            if(!SynergyService.open(p,art,mask,d.getInt("used"),n))return;
            // No additive cast: this spends the normal cast's opportunity/budget, not two sets of effects.
            GemMasteryService.normal(p,mask);
            if((mask&REALITY)!=0)d.remove("reality");
            if((mask&SOUL)!=0)d.remove("soul");
            if((mask&POWER)!=0)cancelWave(p);
            if((mask&MIND)!=0)MindSwarm.stop(p);
            d.putInt("used",d.getInt("used")|art.once());
            d.putLong("until",now+1000L*art.cooldown());
            sync(p,false,true,cast.gesture());
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.7f,1.16f);
            MineManager.show(p,false);return;
        }
        if(action==11){
            if(!br.com.mineflux.core.GemMastery.eligible(mask,n)){tell(p,"mastery.locked");return;}
            String refusal=GemMasteryService.cast(p,c,round,mask,rank(n[Integer.numberOfTrailingZeros(mask)]));
            if(refusal!=null){tell(p,refusal);return;}
            // A specialized use shares the normal cooldown and the once-per-round options.
            if(mask==REALITY)d.remove("reality");
            if(mask==SOUL)d.remove("soul");
            if(mask==POWER)cancelWave(p);
            d.putInt("used",d.getInt("used")|(mask&(SPACE|TIME)));
            int wait=cooldown(mask);d.putLong("until",now+1000L*wait);
            tell(p,"mastery.used"+Integer.numberOfTrailingZeros(mask),wait);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.75f,1.35f);
            sync(p,false,true,cast.gesture());
            MineManager.show(p,false);return;
        }
        List<BlockPos> targets=List.of();
        BlockPos origin=null;
        net.minecraft.core.Direction face=net.minecraft.core.Direction.UP;
        if((effects&POWER)!=0){
            if(!(p.pick(p.blockInteractionRange(),1,false) instanceof BlockHitResult hit)
                    || hit.getType()!=HitResult.Type.BLOCK || !GearMining.eligible(p,c,hit.getBlockPos(),null)){
                MineManager.hint(p,"power_invalid_target");return;
            }
            var center=hit.getBlockPos();
            origin=center.immutable();
            face=hit.getDirection();
            int blast=radius(rank(n[0]));
            if((effects&(SPACE|TIME))!=0)blast++;
            int radius=snap?5:blast;
            var blocks=new ArrayList<BlockPos>();
            for(var pos:BlockPos.betweenClosed(center.offset(-radius,-radius,-radius),center.offset(radius,radius,radius))){
                if(c.mineable(pos)&&GearMining.eligible(p,c,pos,null))blocks.add(pos.immutable());
            }
            blocks.sort(Comparator.comparingInt(center::distManhattan));
            int side=2*radius(rank(n[0]))+1;
            int limit=snap?172:side*side*side;
            if(!snap && pair(effects,POWER,SPACE))limit+=8;
            if(!snap && pair(effects,POWER,TIME))limit+=6;
            targets=blocks.stream().limit(limit).toList();
        }
        GemMasteryService.normal(p,effects);
        if((effects&SPACE)!=0)round=round.dimensionalStorage(storage(rank(n[1]))+(d.getInt("path")==2?Math.min(5,d.getInt("prestige"))*4:0)+(pair(effects,SPACE,SOUL)?10:0));
        if((effects&TIME)!=0)round=round.extend(1000L*(seconds(rank(n[4]))+(d.getInt("path")==3?Math.min(5,d.getInt("prestige")):0)+(pair(effects,TIME,REALITY)?3:0)));
        if(round!=profile.round())Profile.save(p,profile.withRound(round));
        if((effects&REALITY)!=0)d.putInt("reality",2+rank(n[2])+(pair(effects,REALITY,MIND)?2:0));
        if((effects&SOUL)!=0)d.putInt("soul",3+rank(n[3])*2+(pair(effects,SOUL,MIND)?4:0));
        d.putInt("used",d.getInt("used")|(effects&(SPACE|TIME)));
        int wait=cooldown(mask)-(snap && d.getInt("path")==1?Math.min(5,d.getInt("prestige"))*5:0);
        d.putLong("until",now+1000L*wait);
        if((effects&MIND)!=0)MindSwarm.summon(p,rank(n[5]));
        if(!targets.isEmpty()){
            int delay=cast.impactTicks();
            int gem=snap?ALL:POWER;
            // A replacement keeps the original single wave slot; only action 8
            // has a bounded server-confirmed presentation envelope.
            cancelWave(p);
            var visual=snap?SnapWaveAdapter.begin(p,c,round.id(),origin,face,effects,tick):null;
            WAVES.put(p,new Wave(round.id(),new ArrayDeque<>(targets),tick+delay,gem,snap,visual));
            if(!snap)PacketDistributor.sendToPlayer(p,new InfinityNet.Trace(round.id(),targets.getFirst(),face,gem,delay));
        }
        // O gesto confirmado e os traços locais obedecem às preferências de movimento.
        // Um segundo jato vanilla aqui duplicaria a emissão, fora da cota do cliente.
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8f,snap?.65f:1.55f);
        if((effects&MIND)!=0 && !snap)tell(p,"domination",rank(n[5]),wait);
        else tell(p,snap?"snap":"cast",wait);
        sync(p,false,true,cast.gesture());
        MineManager.show(p,false);
    }
    private InfinityService(){}
}
