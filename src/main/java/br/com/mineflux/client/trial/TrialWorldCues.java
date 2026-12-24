package br.com.mineflux.client.trial;

import br.com.mineflux.net.TrialNet;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Owner-only world cues. Single private batch, bounded geometry, no entities,
 * particles, camera manipulation, change of terrain or client-side reward logic.
 * No interpolation extrapolates echo or deadline beyond the server's observation.
 */
public final class TrialWorldCues {
    private TrialWorldCues(){}
    private static final ResourceLocation TRIAL=ResourceLocation.fromNamespaceAndPath("mineflux","infinity_trial");
    private static final MultiBufferSource.BufferSource BUFFERS=
            MultiBufferSource.immediate(new ByteBufferBuilder(96*1024));
    private static ClientLevel bound;
    private static TrialNet.View active;
    private static TrialVisualPlan.State geometryState;
    private static List<TrialMesh.Quad> mesh=List.of();
    private static long watermark=-1,clientTicks,receivedOn,lastSoundTick=-1000;
    private static boolean detail=true;

    private static boolean inTrial(Minecraft mc){
        return mc.level!=null&&TRIAL.equals(mc.level.dimension().location())&&mc.player!=null
                &&mc.player.isAlive()&&!mc.player.isSpectator();
    }
    private static void clear(){active=null;geometryState=null;mesh=List.of();}
    /** Call on disconnect. Per-world changes clear geometry but retain the connection watermark. */
    public static void reset(){clear();bound=null;watermark=-1;clientTicks=receivedOn=0;lastSoundTick=-1000;lastNotice="";lastSession="";lastProgress=-1;}
    private static void bind(ClientLevel level){if(bound!=level){clear();bound=level;lastSoundTick=-1000;}}
    private static TrialVisualPlan.State state(TrialNet.View v){
        return new TrialVisualPlan.State(v.phase(),v.route(),v.shelter(),v.style(),v.styleUsed(),v.plates(),v.poweredMask(),
                v.destinations(),v.dissipator(),v.availableShelter(),v.valid(),v.leftPowered(),v.rightPowered(),
                v.echoX(),v.echoZ(),v.checkpointX(),v.checkpointZ(),v.progress(),v.pressureTicks(),v.returning());
    }
    /** Call only from the authenticated server view handler on the client thread. */
    public static void accept(TrialNet.View v){
        Minecraft mc=Minecraft.getInstance();bind(mc.level);
        if(v==null||v.revision()<=watermark)return;
        watermark=v.revision();
        if(!v.active()||!inTrial(mc)||v.session()==null||v.session().length()!=36){clear();return;}
        TrialVisualPlan.State visual=state(v);
        if(!TrialVisualPlan.valid(visual)){clear();return;}
        active=v;receivedOn=clientTicks;
        if(!visual.equals(geometryState))rebuild(visual);
    }
    private static void rebuild(TrialVisualPlan.State visual){
        geometryState=visual;mesh=TrialVisualPlan.build(visual,detail);
    }
    /** Returns null when not in the active owner's current trial dimension or when view is stale. */
    public static TrialNet.View view(){return view(Minecraft.getInstance());}
    public static TrialNet.View view(Minecraft mc){
        return inTrial(mc)&&bound==mc.level&&active!=null&&clientTicks-receivedOn<=40?active:null;
    }
    private static String lastNotice="",lastSession="";
    private static int lastProgress=-1;
    public static void tick(Minecraft mc,boolean motion,boolean sounds){
        clientTicks++;bind(mc.level);
        if(!inTrial(mc)||clientTicks-receivedOn>40){clear();lastNotice="";lastSession="";lastProgress=-1;return;}
        boolean nextDetail=motion&&mc.options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL;
        if(detail!=nextDetail){detail=nextDetail;if(geometryState!=null)rebuild(geometryState);}
        TrialNet.View v=view(mc);
        if(v==null){lastNotice="";lastSession="";lastProgress=-1;return;}
        boolean previousSession=v.session().equals(lastSession);
        boolean changed=!v.notice().equals(lastNotice)||v.progress()!=lastProgress;
        lastNotice=v.notice();lastSession=v.session();lastProgress=v.progress();
        // No sounds on initial sync or retries; short and positional, only significant
        // transitions from the latest server snapshot. No sounds in return/mismatched world.
        if(!previousSession||!changed||!sounds||v.returning()||clientTicks-lastSoundTick<12)return;
        SoundEvent sound=switch(v.notice()){
            case "MARKED","TEAR_READY" -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case "CHOSEN","SHELTERED" -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case "WARNING" -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            case "RESET" -> SoundEvents.STONE_BREAK;
            case "COMPLETE" -> SoundEvents.END_PORTAL_FRAME_FILL;
            default -> null;
        };
        if(sound!=null){
            Vec3 pos=mc.player.position();
            mc.level.playLocalSound(pos.x,pos.y+.2,pos.z,sound,SoundSource.PLAYERS,.22f,
                    v.notice().equals("WARNING")?.65f:v.notice().equals("COMPLETE")?1.18f:.92f,false);
            lastSoundTick=clientTicks;
        }
    }
    private static boolean chunk(ClientLevel level,TrialMesh.Point p){
        return level.hasChunk(((int)Math.floor(p.x()))>>4,((int)Math.floor(p.z()))>>4);
    }
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES||mesh.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        if(view(mc)==null||active.returning())return;
        Vec3 eye=event.getCamera().getPosition();
        if(!Double.isFinite(eye.x)||!Double.isFinite(eye.y)||!Double.isFinite(eye.z)||eye.y<60||eye.y>80
                ||eye.x< -4||eye.x>36||eye.z< -4||eye.z>68)return;
        var type=RenderType.debugQuads();
        var buffer=BUFFERS.getBuffer(type);
        Matrix4f matrix=event.getPoseStack().last().pose();
        try{
            for(var q:mesh){
                if(eye.distanceToSqr(q.x(),q.y(),q.z())>26*26
                        ||!chunk(bound,q.a())||!chunk(bound,q.b())||!chunk(bound,q.c())||!chunk(bound,q.d()))continue;
                int color=0xff000000|q.rgb();
                vertex(buffer,matrix,q.a(),eye,color);vertex(buffer,matrix,q.b(),eye,color);
                vertex(buffer,matrix,q.c(),eye,color);vertex(buffer,matrix,q.d(),eye,color);
                // Retain the back of fine armatures with every RenderType culling policy.
                vertex(buffer,matrix,q.d(),eye,color);vertex(buffer,matrix,q.c(),eye,color);
                vertex(buffer,matrix,q.b(),eye,color);vertex(buffer,matrix,q.a(),eye,color);
            }
        }finally{BUFFERS.endBatch(type);}
    }
    private static void vertex(VertexConsumer out,Matrix4f matrix,TrialMesh.Point p,Vec3 eye,int color){
        out.addVertex(matrix,(float)(p.x()-eye.x),(float)(p.y()-eye.y),(float)(p.z()-eye.z)).setColor(color);
    }
}
