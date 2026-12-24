package br.com.mineflux.client;

import br.com.mineflux.mine.MineManager;
import br.com.mineflux.core.GemTraceBudget;
import br.com.mineflux.core.StoneReceipt;
import br.com.mineflux.core.GemSignature;
import br.com.mineflux.core.GauntletWrist;
import br.com.mineflux.net.InfinityNet.Trace;
import java.util.ArrayDeque;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;
import static br.com.mineflux.core.Infinity.*;
import static java.lang.Math.*;

/** Efeitos locais da manopla. Somente o servidor escolhe o alvo e confirma a quebra. */
public final class GemTrace {
    private static final class Pulse {
        final Trace trace;
        final long start;
        final int seed;
        final br.com.mineflux.net.InfinityNet.Flight mindPlan;
        int materialQuota;
        boolean checkedEcho;
        Vec3 echo;
        Pulse(Trace trace,long start){
            this.trace=trace;this.start=start;this.seed=Long.hashCode(trace.pos().asLong());
            this.mindPlan=MindProjection.planFor(trace);
        }
    }
    private static int materialCost;
    private static java.lang.ref.WeakReference<net.minecraft.client.multiplayer.ClientLevel> pulseWorld=
            new java.lang.ref.WeakReference<>(null);
    private static final ArrayDeque<Pulse> pulses=new ArrayDeque<>();
    private static final GemTraceBudget budget=new GemTraceBudget();
    private static final int[] needs=new int[GemTraceBudget.MAX_PULSES], quotas=new int[GemTraceBudget.MAX_PULSES];
    private static final DustParticleOptions POWER_DUST=dust(.77f,.29f,1,.68f), ALL_DUST=dust(.36f,1,.92f,.68f), GOLD_DUST=dust(1,.82f,.24f,.68f),
            TIP=dust(1,.95f,1,1.2f);
    private static DustParticleOptions dust(float r,float g,float b,float scale){
        return new DustParticleOptions(new Vector3f(r,g,b),scale);
    }
    static int limit(Minecraft mc){
        var particles=mc.options.particles().get();
        return GemTraceBudget.limit(ImpactEffects.intensity(),ImpactEffects.nexusMotion(),
                particles==ParticleStatus.MINIMAL,particles==ParticleStatus.DECREASED);
    }
    private static long traceCostTick=Long.MIN_VALUE;
    private static int traceCost;
    private static long lastContactSound=Long.MIN_VALUE;
    private static void clearTraces(){
        pulses.clear();budget.reset();traceCostTick=Long.MIN_VALUE;lastContactSound=Long.MIN_VALUE;traceCost=0;materialCost=0;pulseWorld.clear();
    }
    public static void reset(){clearTraces();GloveEnergy.reset();CastFieldView.reset();SnapCastView.reset();}
    static void confirmed(boolean hadView,int oldStage,int newStage,boolean pulse,int gesture){
        int next=GemSignature.confirmed(hadView,oldStage,newStage,pulse,gesture);
        if(next==0)return;
        var mc=Minecraft.getInstance();
        int detail=limit(mc);
        GloveEnergy.confirm(next,mc,detail);
        CastFieldView.confirm(mc,next,detail);
    }
    public static void receive(Trace v){
        if(v.gem()==ALL)return; // Estalo is rendered only from its session and accepted batches.
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null || level.dimension()!=MineManager.MINES || limit(mc)==0)return;
        if(pulseWorld.get()!=level){
            clearTraces();pulseWorld=new java.lang.ref.WeakReference<>(level);
        }
        CastFieldView.trace(mc,v);
        contactSound(mc,v,level.getGameTime());
        if(pulses.size()>=GemTraceBudget.MAX_PULSES)pulses.removeFirst();
        pulses.addLast(new Pulse(v,level.getGameTime()));
    }
    private static void contactSound(Minecraft mc,Trace v,long tick){
        // Separate tactile response at the actual block, after the existing hand sound. No
        // synthetic target, positional broadcast, repeated chatter, snap or change to approved Time.
        // A stale round may arrive around a dimension change. Never let it make a private sound.
        if(mc.player==null || ClientHandlers.mining==null || !ClientHandlers.mining.round().active()
                || !v.round().equals(ClientHandlers.mining.round().id()) || !mc.player.isAlive() || mc.player.isSpectator())return;
        if(!ImpactEffects.sounds() || v.delay()!=0 || !StoneReceipt.audible(v.gem(),tick,lastContactSound))return;
        var p=mc.player;var pos=v.pos();double x=pos.getX()+.5,y=pos.getY()+.5,z=pos.getZ()+.5;
        if(mc.getCameraEntity()!=p || p.distanceToSqr(x,y,z)>12*12)return;
        var note=switch(v.gem()){
            case POWER -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value();
            case SPACE -> net.minecraft.sounds.SoundEvents.END_PORTAL_FRAME_FILL;
            case REALITY -> net.minecraft.sounds.SoundEvents.GLASS_HIT;
            case SOUL -> net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE;
            case MIND -> net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value();
            default -> null;
        };
        if(note==null)return;
        float pitch=switch(v.gem()){case POWER->.53f;case SPACE->1.27f;case REALITY->.77f;case SOUL->1.11f;default->1.58f;};
        lastContactSound=tick;
        mc.level.playLocalSound(x,y,z,note,net.minecraft.sounds.SoundSource.PLAYERS,.18f,pitch,false);
    }
    static Vec3 wrist(Camera cam){
        var p=Minecraft.getInstance().player;
        double side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        if(cam.isDetached())return p.getEyePosition().add(0,-.38,0)
                .add(Vec3.directionFromRotation(0,GauntletWrist.offhandYaw(p.getYRot(),side>0)).scale(.34));
        return cam.getPosition().add(new Vec3(cam.getLookVector()).scale(.8))
                .add(new Vec3(cam.getLeftVector()).scale(side*.36)).add(new Vec3(cam.getUpVector()).scale(-.21));
    }
    private static void spark(Vec3 pos,DustParticleOptions dust){
        Minecraft.getInstance().level.addParticle(dust,pos.x,pos.y,pos.z,0,0,0);
    }
    private static boolean material(Trace v){return v.delay()==0 && StoneReceipt.duration(v.gem())>0;}
    private static int lifespan(Trace v){
        return v.delay()>0?v.delay():material(v)?StoneReceipt.duration(v.gem()):v.gem()==0?9:4;
    }
    private static int demand(Trace v){
        return v.delay()>0?12:material(v)?StoneReceipt.demand(v.gem()):v.gem()==0?1:5;
    }
    private static void draw(Trace v,Vec3 hand,int age,int quota){
        Vec3 center=Vec3.atCenterOf(v.pos());
        var dust=switch(v.gem()){
            case POWER -> POWER_DUST;
            case ALL -> ALL_DUST;
            default -> GOLD_DUST;
        };
        if(v.delay()>0){
            Vec3 normal=Vec3.atLowerCornerOf(v.face().getNormal());
            Vec3 face=center.add(normal.scale(.54));
            Vec3 x=normal.cross(abs(normal.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0));
            Vec3 y=normal.cross(x);
            double t=(age+1.0)/v.delay();
            double u=clamp((t-.42)/.58,0,1);
            double prev=clamp((t-1.0/v.delay()-.42)/.58,0,1);
            // Com uma única vaga ainda se vê o foco da carga/o avanço real da ponta.
            if(u>0)spark(hand.lerp(face,u),TIP);
            int rest=u>0?quota-1:quota;
            int ring=u>0?rest/2:(rest+1)/2, trail=rest-ring;
            for(int i=0;i<ring;i++){
                double a=i*2*PI/ring+t*PI;
                Vec3 offset=x.scale(cos(a)).add(y.scale(sin(a)));
                spark(face.add(offset.scale(.46-.33*t)),dust);
            }
            for(int i=0;i<trail;i++){
                if(u>0) spark(hand.lerp(face,prev+(u-prev)*(i+.5)/trail),dust);
                else{
                    double a=i*2*PI/trail+t*PI;
                    spark(hand.add(x.scale(cos(a)*.09*(1-t))).add(y.scale(sin(a)*.09*(1-t))),dust);
                }
            }
            return;
        }
        double t=(age+1)/9.0;
        if(v.gem()==0){
            spark(center.lerp(hand,t*t).add(0,.33*sin(PI*t),0),dust);
            return;
        }
        for(int i=0;i<quota;i++){
            double a=i*2*PI/quota+v.pos().getX();
            Vec3 d=new Vec3(cos(a),sin(a),cos(3*a));
            spark(center.add(d.scale(.12+.2*age)).add(0,.18*age-.055*age*age,0),dust);
        }
    }
    private static void materialFrame(RenderLevelStageEvent e,Minecraft mc,long now){
        if(materialCost==0 || now!=traceCostTick || pulseWorld.get()!=mc.level || limit(mc)==0 || mc.player==null
                || !mc.player.isAlive() || mc.player.isSpectator() || mc.getCameraEntity()!=mc.player
                || mc.level.dimension()!=MineManager.MINES || ClientHandlers.mining==null
                || !ClientHandlers.mining.round().active())return;
        String id=ClientHandlers.mining.round().id();
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 hand=wrist(e.getCamera());
        PowerFieldRenderer.receipts(e,out->{
            for(var p:pulses){
                if(p.materialQuota==0 || !id.equals(p.trace.round()))continue;
                var target=Vec3.atCenterOf(p.trace.pos());
                if(p.trace.gem()==MIND && !p.checkedEcho){
                    p.checkedEcho=true;
                    p.echo=MindProjection.contactSource(e,p.trace,p.start,p.mindPlan);
                }
                var anchor=p.trace.gem()==SOUL?hand:p.echo==null?target:p.echo;
                StoneReceipt.draw(p.trace.gem(),now-p.start+partial,p.materialQuota,
                        target.x,target.y,target.z,anchor.x,anchor.y,anchor.z,p.seed,p.echo!=null,out);
            }
        });
    }
    static void render(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES){
            var mc=Minecraft.getInstance();
            if(mc.level!=null){
                long now=mc.level.getGameTime();
                materialFrame(e,mc,now);
                int residual=Math.max(0,CastFieldView.frameLimit(mc)-(now==traceCostTick?traceCost:0));
                int legacyReserve=SnapCastView.visible(mc)?residual/2:residual;
                int legacySpent=CastFieldView.render(e,legacyReserve);
                SnapCastView.render(e,residual-legacySpent);
            }
            return;
        }
        if(pulses.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        int limit=limit(mc);
        var m=ClientHandlers.mining;
        if(mc.level==null || mc.player==null || !mc.player.isAlive() || mc.player.isSpectator()
                || pulseWorld.get()!=mc.level || mc.level.dimension()!=MineManager.MINES
                || m==null || !m.round().active() || limit==0){clearTraces();return;}
        long now=mc.level.getGameTime();
        if(!budget.begin(now))return;
        String round=m.round().id();
        pulses.removeIf(p->!round.equals(p.trace.round()) || now<p.start || now-p.start>=lifespan(p.trace));
        int count=0;
        boolean field=CastFieldView.visible(mc)||SnapCastView.visible(mc);
        for(var p:pulses)needs[count++]=field&&CastFieldView.replaces(p.trace,mc)?0:demand(p.trace);
        // One shared envelope per frame. Give the actual mined blocks a fair, bounded share even while casting.
        traceCostTick=now;traceCost=budget.distribute(needs,quotas,count,field?Math.max(1,limit/2):limit);
        materialCost=0;
        if(traceCost==0)return;
        var hand=wrist(e.getCamera());
        int index=0;
        for(var pulse:pulses){
            int quota=quotas[index++];
            pulse.materialQuota=material(pulse.trace)?quota:0;
            materialCost+=pulse.materialQuota;
            if(quota!=0 && pulse.materialQuota==0)draw(pulse.trace,hand,(int)(now-pulse.start),quota);
        }
    }
    private GemTrace(){}
}

