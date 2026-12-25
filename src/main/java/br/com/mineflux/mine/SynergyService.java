package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.core.SynergyEncounter.*;
import br.com.mineflux.net.PowerState;
import br.com.mineflux.player.Profile;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static br.com.mineflux.core.Infinity.*;

/** Adapter for 0.50. All coordinates and confirmations are derived on the server. No persistent world edits
 * except ordinary mining resolved by GearMining. One live session per participant; no per-tick global scans. */
final class SynergyService {
    static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return ROUNDS.keySet().stream().anyMatch(p->p.server==server);}
    private static final Map<ServerPlayer,Live> ROUNDS=new WeakHashMap<>();
    record Contact(UUID session,long seq,P where,String ore){}
    private static final class Live implements World{
        final ServerPlayer caster,peer;final Owner a,b;final Art art;
        final UUID stamp=UUID.randomUUID();SynergyEncounter rules;long seq;
        Live(ServerPlayer p,ServerPlayer peer,Art art){caster=p;this.peer=peer;a=key(p);b=key(peer);this.art=art;}
        private ServerPlayer resolve(Owner o){return a.equals(o)?caster:b.equals(o)?peer:null;}
        private static Owner key(ServerPlayer p){
            var c=MineManager.chamber(p);return new Owner(p.getUUID(),Profile.of(p).round().id(),c.x(),c.cycle());
        }
        Owner keyFor(ServerPlayer p){return p==caster?a:b;}
        public boolean live(Owner o){
            var p=resolve(o);if(p==null)return false;
            var c=MineManager.chamber(p);var r=Profile.of(p).round();
            return c!=null && c.x()==o.roomX() && c.cycle()==o.cycle() && r.id().equals(o.round())
                && GemMasteryService.allowed(p,c,r,System.currentTimeMillis());
        }
        public boolean duo(Owner left,Owner right){
            var p=resolve(left);var q=resolve(right);
            if(p==null||q==null||p==q||p.serverLevel()!=q.serverLevel())return false;
            var x=MineManager.chamber(p);var y=MineManager.chamber(q);
            return x!=null&&y!=null&&x.x()==y.x()&&x.resistance()==y.resistance()&&x.dynamics()==y.dynamics();
        }
        public P feet(Owner o){return point(resolve(o).blockPosition());}
        public boolean landing(Owner o,P pos){
            var p=resolve(o);return live(o) && !p.isPassenger() && GemMasteryService.safe(p,MineManager.chamber(p),block(pos));
        }
        private boolean legal(Owner o,P pos){
            if(!live(o))return false;
            var p=resolve(o);var c=MineManager.chamber(p);var bp=block(pos);
            return c.mineable(bp)&&p.serverLevel().hasChunkAt(bp)&&GearMining.eligible(p,c,bp,null);
        }
        public String exposedOre(Owner o,P pos){
            if(!legal(o,pos))return null;
            var p=resolve(o);var bp=block(pos);var level=p.serverLevel();
            var id=BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp).getBlock()).toString();
            if(!GemMastery.ore(id))return null;
            for(var side:Direction.values()){var neighbor=bp.relative(side);
                if(level.hasChunkAt(neighbor)&&level.isEmptyBlock(neighbor))return id;}
            return null;
        }
        public boolean ordinary(Owner o,P pos){
            if(!legal(o,pos))return false;
            var p=resolve(o);var bp=block(pos);
            // Do not cut a block that supports either participant, even if their feet overlap only a corner.
            if(!p.serverLevel().getEntitiesOfClass(ServerPlayer.class,new net.minecraft.world.phys.AABB(bp.above()),
                other->other.isAlive()&&!other.isSpectator()).isEmpty())return false;
            return !GearMining.isOre(p,MineManager.chamber(p),bp);
        }
        public boolean fracture(Owner o,P pos){
            if(!ordinary(o,pos))return false;
            var p=resolve(o);boolean[] hit={false};
            GearMining.breakActive(p,MineManager.chamber(p),List.of(block(pos)),POWER,accepted->hit[0]=true);
            return hit[0];
        }
        public boolean travel(Owner o,P pos){
            if(!landing(o,pos))return false;
            var p=resolve(o);var bp=block(pos);var from=p.blockPosition();
            p.teleportTo(p.serverLevel(),bp.getX()+.5,bp.getY(),bp.getZ()+.5,p.getYRot(),p.getXRot());
            // The server must actually have moved the player before committing the branch.
            // A refused/cancelled teleport cannot grant the refiner or close the return.
            if(!p.blockPosition().equals(bp))return false;
            p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
            InfinityService.impact(p,o.round(),from,art==Art.PARADOX?TIME:SPACE);return true;
        }
        public boolean energy(Owner o){
            if(!live(o))return false;
            var p=resolve(o);var powers=MineManager.chamber(p).powers();int before=powers.energy();
            powers.recharge(System.currentTimeMillis());
            if(powers.energy()<=before)return false;
            PowerState.send(p,o.round(),powers);return true;
        }
        public void signal(Owner o,P pos,Mark kind){
            var p=resolve(o);if(p==null)return;
            int color=switch(kind){
                case ANCHORED->TIME;case CHARGED->SOUL;case DESTINATION->SPACE;
                case SELECTED,READY->art==Art.LEGION?MIND:art==Art.PARADOX?TIME:POWER;
                case COMMITTED,ENDED->art==Art.COLLAPSE?POWER:REALITY;
            };
            InfinityService.impact(p,o.round(),block(pos),color);
            String name=kind.name().toLowerCase(Locale.ROOT);
            if(art==Art.LEGION && kind==Mark.SELECTED && rules==null && peer!=caster && p==caster)name="partner";
            say(p,"signal."+art.name().toLowerCase(Locale.ROOT)+"."+name,
                direction(p,pos),(int)Math.round(Math.sqrt(feet(o).d2(pos))),Component.keybind("key.mineflux.infinity_tech"));
        }
    }
    private static P point(BlockPos p){return new P(p.getX(),p.getY(),p.getZ());}
    private static BlockPos block(P p){return new BlockPos(p.x(),p.y(),p.z());}
    private static long tick(ServerPlayer p){return p.serverLevel().getGameTime();}
    static void say(ServerPlayer p,String key,Object... args){
        p.displayClientMessage(Component.translatable("infinity.mineflux.synergy."+key,args),true);
    }
    private static Component direction(ServerPlayer p,P t){
        double dx=t.x()+.5-p.getX(),dz=t.z()+.5-p.getZ(),dy=t.y()-p.getY();
        String d;
        if(dx*dx+dz*dz<2.25)d=Math.abs(dy)<1.6?"here":dy>0?"up":"down";
        else {
            double a=Math.toDegrees(Math.atan2(-dx,dz))-p.getYRot();a=(a%360+360)%360;
            d=(a<45||a>=315)?"ahead":a<135?"right":a<225?"back":"left";
        }
        return Component.translatable("infinity.mineflux.synergy.dir."+d);
    }
    private static P target(ServerPlayer p,boolean floor){
        double range=floor?9:Math.min(6,p.blockInteractionRange());
        if(!(p.pick(range,1,false) instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK
                ||(floor&&hit.getDirection()!=Direction.UP))return null;
        return point(floor?hit.getBlockPos().above():hit.getBlockPos());
    }
    private static ServerPlayer willingPartner(ServerPlayer p){
        var c=MineManager.chamber(p);
        for(var other:p.serverLevel().getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(6),v->v!=p&&v.isShiftKeyDown())){
            if(p.distanceToSqr(other)>36||!other.hasLineOfSight(p))continue;
            var m=MineManager.chamber(other);
            if(m==null||m.x()!=c.x()||m.dynamics()!=c.dynamics()||m.resistance()!=c.resistance()
                    ||!GemMasteryService.allowed(other,m,Profile.of(other).round(),System.currentTimeMillis()))continue;
            if(other.getLookAngle().dot(p.getEyePosition().subtract(other.getEyePosition()).normalize())>=.85)return other;
        }
        return p;
    }
    static void forget(ServerPlayer p){
        var l=ROUNDS.remove(p);
        if(l!=null){ROUNDS.remove(l.caster,l);ROUNDS.remove(l.peer,l);}
    }
    static void selectionChanged(ServerPlayer p,int newMask){
        var l=ROUNDS.get(p);
        if(l!=null && l.caster==p && l.art.mask!=newMask){
            forget(p);say(p,"cancel_selection");
            if(l.peer!=p)say(l.peer,"cancel_peer");
        }
    }
    static void tickPlayer(ServerPlayer p){
        var l=ROUNDS.get(p);if(l==null||p!=l.caster)return;
        l.rules.tick(l,tick(p));if(l.rules.ended())forget(p);
    }
    static boolean continueIfLive(ServerPlayer p){
        var l=ROUNDS.get(p);if(l==null)return false;
        if(!l.rules.openAt(l,tick(p))){forget(p);return false;}
        boolean changed=l.rules.choose(l,tick(p),l.keyFor(p),l.art==Art.LEGION?target(p,false):null);
        if(!changed)say(p,"hint."+l.art.name().toLowerCase(Locale.ROOT));
        if(l.rules.ended())forget(p);
        return true;
    }
    private static boolean hasPowerBank(ServerPlayer p){
        var c=MineManager.chamber(p);
        return c!=null && (c.powers().tool!=ActivePower.NONE || c.powers().card!=ActivePower.NONE);
    }
    static boolean open(ServerPlayer p,Art art,int mask,int spent,int[] counts){
        ServerPlayer peer=art==Art.LEGION?willingPartner(p):p;
        if(ROUNDS.containsKey(peer)){say(p,"busy");return false;}
        // All participants alternate as energy recipients. Never spend a cast on a missing bank.
        if(art==Art.LEGION && (!hasPowerBank(p)||!hasPowerBank(peer))){say(p,"no_bank");return false;}
        var l=new Live(p,peer,art);
        var aim=art==Art.PARADOX?null:target(p,art==Art.RUPTURE);
        var result=SynergyEncounter.open(l,l.a,l.b,mask,spent,counts,tick(p),aim,true);
        if(result.isEmpty()){say(p,"hint."+art.name().toLowerCase(Locale.ROOT));return false;}
        l.rules=result.get();ROUNDS.put(p,l);if(peer!=p)ROUNDS.put(peer,l);return true;
    }
    static Contact contact(ServerPlayer p,BlockPos bp,String ore){
        var l=ROUNDS.get(p);var c=MineManager.chamber(p);
        if(l==null||c==null||!GemMastery.ore(ore)||!c.mine().generates(ore)
                ||!c.mineable(bp)||!l.rules.openAt(l,tick(p)))return null;
        return new Contact(l.stamp,++l.seq,point(bp),ore);
    }
    static void accepted(ServerPlayer p,Contact contact,int qty){
        var l=ROUNDS.get(p);if(l==null||contact==null||!l.stamp.equals(contact.session()))return;
        l.rules.accepted(l,tick(p),l.keyFor(p),contact.seq,contact.where,contact.ore,qty);
        if(l.rules.ended())forget(p);
    }
    static boolean refine(ServerPlayer p,Contact k,MiningRound r,Map<String,Integer> ordinary,Predicate<Map<String,Integer>> store){
        var l=ROUNDS.get(p);if(k==null||l==null||!l.stamp.equals(k.session()))return false;
        boolean result=l.rules.refine(l,tick(p),l.keyFor(p),k.seq,k.where,k.ore,ordinary,
            r.capacity()-r.used(),r.mine(),MiningConfig.prices(),store);
        if(l.rules.ended())forget(p);
        return result;
    }
    private SynergyService(){}
}
