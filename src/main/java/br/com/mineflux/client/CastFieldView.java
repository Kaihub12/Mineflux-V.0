package br.com.mineflux.client;

import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.Infinity;
import br.com.mineflux.core.PowerField;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.InfinityNet.Trace;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** One local, transient stage, driven exclusively by the server-confirmed gesture. Never raycasts for a hit. */
final class CastFieldView {
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int PAIR_TICKS=2;
    private record Cue(WeakReference<ClientLevel> level,Trace trace,long tick) {}
    private record Anchor(Vec3 origin,Vec3 forward,double axialScale,Vec3 impactNormal) {}
    private static Cue pending;
    private static WeakReference<ClientLevel> world=new WeakReference<>(null);
    private static String round="";
    private static long start;
    private static int mask,segment;
    private static Trace contact;
    private static Anchor released;

    static void reset(){
        pending=null;world.clear();round="";mask=0;segment=0;contact=null;released=null;
    }
    private static String currentRound(Minecraft mc){
        var m=ClientHandlers.mining;
        return mc.level!=null && mc.level.dimension()==MineManager.MINES && mc.player!=null && mc.player.isAlive()
                && !mc.player.isSpectator() && m!=null && m.round().active()?m.round().id():null;
    }
    static void trace(Minecraft mc,Trace v){
        // Delayed Trace describes a selected block. A zero-delay Trace is a mined block, never a new cast.
        if(v.delay()<=0 || v.gem()!=Infinity.POWER || !v.round().equals(currentRound(mc)))return;
        long now=mc.level.getGameTime();
        // The normal server order is Trace → View. Still tolerate a short reversed delivery,
        // only for the currently confirmed cast, before release, in this exact world/round.
        if(mask!=0 && contact==null && released==null && world.get()==mc.level && round.equals(v.round())
                && now>=start && now-start<=PAIR_TICKS && matches(v,mask)){
            contact=v;pending=null;return;
        }
        pending=new Cue(new WeakReference<>(mc.level),v,now);
    }
    private static boolean matches(Trace v,int gesture){
        return (gesture&Infinity.POWER)!=0 && v.gem()==(gesture==Infinity.ALL?Infinity.ALL:Infinity.POWER)
                && v.delay()==Infinity.travelTicks(gesture);
    }
    static void confirm(Minecraft mc,int next,int limit){
        // A seating animation can supersede a cast, but is never a second cast.
        if(next<=0 || next==Infinity.ALL || limit==0){reset();return;}
        String id=currentRound(mc);
        if(id==null){reset();return;}
        long now=mc.level.getGameTime();
        if(mask==next && world.get()==mc.level && now==start && round.equals(id))return;
        Trace target=null;
        if(pending!=null && pending.level.get()==mc.level && now>=pending.tick && now-pending.tick<=PAIR_TICKS){
            Trace v=pending.trace;
            if(id.equals(v.round()) && matches(v,next))target=v;
        }
        pending=null;world=new WeakReference<>(mc.level);round=id;start=now;mask=next;segment=0;released=null;contact=target;
    }
    static void tick(Minecraft mc){
        if(mask==0 && pending==null)return;
        String id=currentRound(mc);
        if(id==null || GemTrace.limit(mc)==0){reset();return;}
        long now=mc.level.getGameTime();
        if(pending!=null && (pending.level.get()!=mc.level || now<pending.tick || now-pending.tick>PAIR_TICKS
                || !id.equals(pending.trace.round())))pending=null;
        if(mask!=0 && (world.get()!=mc.level || !round.equals(id) || now<start || now-start>=ArsenalMotion.LENGTH)){
            mask=0;contact=null;released=null;segment=0;world.clear();round="";
        }
    }
    static boolean visible(Minecraft mc){
        return mask!=0 && mc.level!=null && world.get()==mc.level && round.equals(currentRound(mc))
                && mc.getCameraEntity()==mc.player && !mc.player.isInvisible() && !mc.player.isUsingItem()
                && mc.player.getOffhandItem().isEmpty() && mc.level.getGameTime()>=start
                && mc.level.getGameTime()-start<ArsenalMotion.LENGTH && GemTrace.limit(mc)>0;
    }
    /** Only replace the overlapping wind-up particles. All delay-zero mining receipts remain drawn. */
    static boolean replaces(Trace v,Minecraft mc){return v==contact && visible(mc);}

    static int frameLimit(Minecraft mc){
        boolean high=GemTrace.limit(mc)>=16 && mc.options.particles().get()!=ParticleStatus.DECREASED;
        return high?PowerField.MAX:PowerField.LOW;
    }
    static int render(RenderLevelStageEvent e,int available){
        var mc=Minecraft.getInstance();
        if(!visible(mc))return 0;
        double age=mc.level.getGameTime()-start+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        int bit=ArsenalMotion.gesture(mask,age);
        if(bit==0)return 0;
        double phase=age*(mask==Infinity.ALL?1:Integer.bitCount(mask))%ArsenalMotion.LENGTH;
        if(available<=0)return 0;
        if(segment!=bit){segment=bit;released=null;}
        Anchor anchor=released;
        if(anchor==null){
            var hand=GemTrace.wrist(e.getCamera());
            // Only Power (or the single snap), not later letters of a combination, points to a block.
            Vec3 delta=null, normal=null;
            if(contact!=null && (bit==Infinity.POWER || bit==Infinity.ALL)){
                normal=Vec3.atLowerCornerOf(contact.face().getNormal());
                delta=Vec3.atCenterOf(contact.pos()).add(normal.scale(.54)).subtract(hand);
            }
            // Server range is short; cap visual extension even if a mod changes the reach attribute.
            boolean aim=delta!=null && delta.lengthSqr()>.0025 && delta.lengthSqr()<=144;
            anchor=new Anchor(hand,aim?delta.normalize():mc.player.getViewVector(e.getPartialTick().getGameTimeDeltaPartialTick(false)),
                    aim?delta.length()/PowerField.contactDepth(bit):1.,
                    aim && bit==Infinity.POWER?normal:null);
            // Let the wind-up follow the wrist, then let go: turning the camera does not turn a released field.
            if(phase>=(bit==Infinity.ALL?18:12))released=anchor;
        }
        PowerFieldRenderer.draw(e,anchor.origin,anchor.forward,UP,bit,phase,available,anchor.axialScale,anchor.impactNormal);
        return available; // Conservatively charge the existing field's whole reservation.
    }
    private CastFieldView(){}
}

