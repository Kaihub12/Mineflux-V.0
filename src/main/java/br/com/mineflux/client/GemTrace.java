package br.com.mineflux.client;

import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.InfinityNet.Trace;
import java.util.ArrayDeque;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;
import static br.com.mineflux.core.Infinity.*;
import static java.lang.Math.*;

/** Efeitos locais da manopla. Somente o servidor escolhe o alvo e confirma a quebra. */
public final class GemTrace {
    private record Pulse(Trace trace,long start){}
    private static final ArrayDeque<Pulse> pulses=new ArrayDeque<>();
    private static long last=-1;
    public static void reset(){pulses.clear();last=-1;}
    public static void receive(Trace v){
        var level=Minecraft.getInstance().level;
        if(level==null || level.dimension()!=MineManager.MINES || !ImpactEffects.nexusMotion())return;
        if(pulses.size()>=80)pulses.removeFirst();
        pulses.addLast(new Pulse(v,level.getGameTime()));
    }
    static Vec3 wrist(Camera cam){
        var p=Minecraft.getInstance().player;
        double side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        if(cam.isDetached())return p.getEyePosition().add(0,-.38,0).add(Vec3.directionFromRotation(0,p.getYRot()+90).scale(side*.34));
        return cam.getPosition().add(new Vec3(cam.getLookVector()).scale(.8))
                .add(new Vec3(cam.getLeftVector()).scale(side*.36)).add(new Vec3(cam.getUpVector()).scale(-.21));
    }
    private static void spark(Vec3 pos,DustParticleOptions dust){
        Minecraft.getInstance().level.addParticle(dust,pos.x,pos.y,pos.z,0,0,0);
    }
    private static void draw(Trace v,Vec3 hand,int age){
        Vec3 center=Vec3.atCenterOf(v.pos());
        Vector3f color=switch(v.gem()){
            case POWER -> new Vector3f(.77f,.29f,1);
            case REALITY -> new Vector3f(1,.12f,.32f);
            case SOUL -> new Vector3f(1,.47f,.07f);
            case ALL -> new Vector3f(.36f,1,.92f);
            default -> new Vector3f(1,.82f,.24f);
        };
        var dust=new DustParticleOptions(color,.68f);
        if(v.delay()>0){
            Vec3 normal=Vec3.atLowerCornerOf(v.face().getNormal());
            Vec3 face=center.add(normal.scale(.54));
            Vec3 x=normal.cross(abs(normal.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0));
            Vec3 y=normal.cross(x);
            double t=(age+1.0)/v.delay();
            double u=clamp((t-.42)/.58,0,1);
            double prev=clamp((t-1.0/v.delay()-.42)/.58,0,1);
            for(int i=0;i<6;i++){
                double a=i*PI/3+t*PI;
                Vec3 offset=x.scale(cos(a)).add(y.scale(sin(a)));
                spark(face.add(offset.scale(.46-.33*t)),dust);
                if(u==0)spark(hand.add(offset.scale(.09*(1-t))),dust);
            }
            if(u>0){
                int steps=(int)ceil(hand.distanceTo(face)*(u-prev)*14);
                for(int i=1;i<=steps;i++)spark(hand.lerp(face,prev+(u-prev)*i/steps),dust);
                spark(hand.lerp(face,u),new DustParticleOptions(new Vector3f(1,.95f,1),1.2f));
            }
            return;
        }
        double t=(age+1)/9.0;
        if(v.gem()==0 || v.gem()==SOUL || v.gem()==REALITY){
            spark(center.lerp(hand,t*t).add(0,.33*sin(PI*t),0),dust);
            return;
        }
        if(age>=4)return;
        for(int i=0;i<5;i++){
            double a=i*2*PI/5+v.pos().getX();
            Vec3 d=new Vec3(cos(a),sin(a),cos(3*a));
            spark(center.add(d.scale(.12+.2*age)).add(0,.18*age-.055*age*age,0),dust);
        }
    }
    static void render(RenderLevelStageEvent e){
        if(pulses.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        var m=ClientHandlers.mining;
        if(mc.level==null || mc.player==null || !mc.player.isAlive() || mc.level.dimension()!=MineManager.MINES
                || m==null || !m.round().active() || !ImpactEffects.nexusMotion()){reset();return;}
        long now=mc.level.getGameTime();
        if(last==now)return;
        last=now;
        pulses.removeIf(p->!m.round().id().equals(p.trace.round()) || now<p.start ||
                now-p.start>=(p.trace.delay()>0?p.trace.delay():9));
        var hand=wrist(e.getCamera());
        for(var pulse:pulses)draw(pulse.trace,hand,(int)(now-pulse.start));
    }
    private GemTrace(){}
}
