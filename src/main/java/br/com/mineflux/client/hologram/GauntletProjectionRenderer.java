package br.com.mineflux.client.hologram;

import br.com.mineflux.core.GauntletProjectionSite;
import br.com.mineflux.client.hologram.GauntletProjectionAssets.*;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * A decorative, non-interactive 3D exhibit of the completed Infinity Gauntlet.
 * Client-only. No entities, packets, inventory, progression, terrain, block placement,
 * collisions, advancement, persistent values, sound or particle emitters.
 * The fully fitted prop belongs to this sculpture and not to the visiting player.
 */
public final class GauntletProjectionRenderer {
    private static final ResourceLocation DIMENSION=ResourceLocation.fromNamespaceAndPath("mineflux","sanctuary");
    private static final BlockPos SUPPORT=new BlockPos(0,67,0);
    private static final AABB BOUNDS=new AABB(GauntletProjectionSite.MIN_X,GauntletProjectionSite.MIN_Y,GauntletProjectionSite.MIN_Z,
            GauntletProjectionSite.MAX_X,GauntletProjectionSite.MAX_Y,GauntletProjectionSite.MAX_Z);
    // The largest validated pass is under 4.2k quads, ~260 KiB POSITION_COLOR.
    // One owned staging buffer, flushed only for our render type.
    private static MultiBufferSource.BufferSource buffers;
    private static GauntletProjectionAssets.Data data;
    private static List<Quad> reducedStream=List.of();
    private static List<Quad> videoStream=List.of();
    private static BooleanSupplier allowMotion=()->false;
    private static IntSupplier intensity=()->0;
    private static boolean registered, attemptedLoad;
    private static ClientLevel lastLevel;
    private static long clearanceTick=Long.MIN_VALUE;
    private static boolean clear;
    private GauntletProjectionRenderer(){}

    /** ClientSetup calls once with ImpactEffects::nexusMotion and ImpactEffects::intensity.
     * Do not register or reference this renderer in server-common setup. */
    public static void init(BooleanSupplier motion,IntSupplier detail){
        if(registered)return;
        allowMotion=java.util.Objects.requireNonNull(motion);
        intensity=java.util.Objects.requireNonNull(detail);
        registered=true;
        NeoForge.EVENT_BUS.addListener(GauntletProjectionRenderer::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e)->reset());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e)->GauntletVideoRenderer.tick());
    }
    private static void reset(){lastLevel=null;clearanceTick=Long.MIN_VALUE;clear=false;GauntletVideoRenderer.suspend();}
    private static boolean loaded(ClientLevel level){
        for(int x=GauntletProjectionSite.CHUNK_MIN_X;x<=GauntletProjectionSite.CHUNK_MAX_X;x++)
            for(int z=GauntletProjectionSite.CHUNK_MIN_Z;z<=GauntletProjectionSite.CHUNK_MAX_Z;z++)
                if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static boolean mounted(ClientLevel level){
        if(lastLevel!=level){reset();lastLevel=level;}
        if(!loaded(level)){clearanceTick=Long.MIN_VALUE;clear=false;return false;}
        if(!level.getBlockState(SUPPORT).is(Blocks.OCHRE_FROGLIGHT)
                ||!level.getBlockState(SUPPORT.below()).is(Blocks.POLISHED_TUFF)
                ||!level.getBlockState(SUPPORT.below(2)).is(Blocks.POLISHED_DEEPSLATE)){
            clearanceTick=Long.MIN_VALUE;clear=false;return false;
        }
        // Read only loaded cells, at most once per client-world tick, and no requests
        // for chunks. Refuse to draw over a missing altar or modified occupied air.
        long tick=level.getGameTime();
        if(clearanceTick==tick)return clear;
        clearanceTick=tick;clear=false;
        BlockPos.MutableBlockPos cursor=new BlockPos.MutableBlockPos();
        for(int x=(int)Math.floor(BOUNDS.minX);x<Math.ceil(BOUNDS.maxX);x++)
            for(int y=(int)Math.floor(BOUNDS.minY);y<Math.ceil(BOUNDS.maxY);y++)
                for(int z=(int)Math.floor(BOUNDS.minZ);z<Math.ceil(BOUNDS.maxZ);z++){
                    cursor.set(x,y,z);
                    if(!level.getBlockState(cursor).isAir())return false;
                }
        clear=true;return true;
    }
    private static boolean assets(){
        if(!attemptedLoad){
            attemptedLoad=true;
            try{
                data=GauntletProjectionAssets.load();
                var cached=new java.util.ArrayList<Quad>(24);
                for(int i=0;i<4;i++)cached.addAll(GauntletProjectionAssets.rod(
                        curve(data.reality(),data.minimal().wristFace(),i/4.0),
                        curve(data.reality(),data.minimal().wristFace(),(i+.68)/4.0),.014,0xed646b));
                reducedStream=List.copyOf(cached);
                var videoCached=new java.util.ArrayList<Quad>(24);
                for(int i=0;i<4;i++)videoCached.addAll(GauntletProjectionAssets.rod(
                        curve(data.reality(),GauntletVideoRenderer.LOWER_CENTER,i/4.0),
                        curve(data.reality(),GauntletVideoRenderer.LOWER_CENTER,(i+.68)/4.0),.014,0xed646b));
                videoStream=List.copyOf(videoCached);
                buffers=MultiBufferSource.immediate(new ByteBufferBuilder(384*1024));
            }catch(IOException|RuntimeException error){
                // Fail closed (no half-loaded sculpture). No repeated log spam per frame.
                data=null;
                LogUtils.getLogger().error("MineFlux: altar exhibit disabled: invalid packaged geometry",error);
            }
        }
        return data!=null;
    }
    private static boolean eligible(Minecraft mc){
        return mc.level!=null&&mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator()
                &&DIMENSION.equals(mc.level.dimension().location());
    }
    public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        Minecraft mc=Minecraft.getInstance();
        if(!eligible(mc)){reset();return;}
        Vec3 eye=e.getCamera().getPosition();
        if(!GauntletProjectionSite.inRange(eye.x,eye.y,eye.z,false)||!e.getFrustum().isVisible(BOUNDS)||!mounted(mc.level)||!assets()){
            GauntletVideoRenderer.suspend();return;
        }
        int quality=intensity.getAsInt();
        boolean lowParticles=mc.options.particles().get()==ParticleStatus.MINIMAL;
        boolean reduced=!allowMotion.getAsBoolean()||lowParticles||quality<=0;
        // Optional local video replaces only the oversized wireframe, not the
        // character/physical six-stone glove, altar or any game system.
        boolean video=GauntletVideoRenderer.draw(e,mc,eye,lowParticles||quality<=0,reduced);
        boolean low=reduced||quality==1||!GauntletProjectionSite.inRange(eye.x,eye.y,eye.z,true);
        long tick=mc.level.getGameTime();
        // The complete relic is an exhibit. No local input enables a stone and no unlock
        // is granted: selection/demo intentionally disabled in this static-scene integration.
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var motion=GauntletHologramMotion.sample(tick,partial,reduced,0,0,-1);
        var projection=low?data.minimal():data.normal();
        double r=video?0:-Math.toRadians(GauntletProjectionAssets.MAX_FOREARM_SWING)*(1-motion.lift());
        double c=Math.cos(r),s=Math.sin(r);
        Point pivot=data.forearmPivot();
        var type=RenderType.debugQuads();
        VertexConsumer out=buffers.getBuffer(type);
        Matrix4f matrix=e.getPoseStack().last().pose();
        try{
            for(Box b:data.stage())draw(out,matrix,eye,b.mesh(),1,null,c,s);
            for(Box b:data.character()){
                // Keep the full physical six-stone mannequin in every LOD. Manual face
                // shading gives the metal plates depth; emissive stone facets stand out.
                double light=b.emitter()?1+.22*(video?.75:motion.sourceLight()):1;
                draw(out,matrix,eye,b.mesh(),light,b.forearm()&&r!=0?pivot:null,c,s);
            }
            if(video){
                draw(out,matrix,eye,videoStream,.78,null,1,0);
                return; // finally closes our batch; video replaces only projected wireframe
            }
            if(motion.reduced()){
                // Full, steady connector so the effect's origin remains readable
                // with reduced motion; no per-frame rod allocation.
                draw(out,matrix,eye,reducedStream,.7,null,1,0);
            }else if(motion.stream()>0.001f){
                Point from=GauntletProjectionAssets.tilt(data.reality(),pivot,c,s);
                drawStream(out,matrix,eye,from,projection.wristFace(),motion,low);
            }
            for(Dash d:projection.dashes()){
                float fraction=switch(d.group()){
                    case CUFF->motion.cuff();
                    case PALM->motion.palm();
                    case FINGERS->motion.fingers();
                };
                float ink=motion.inkAt(fraction,d.phase());
                if(ink<=.01f)continue;
                // The geometry itself is open dashed contours, not a TV plane or a
                // solid copy of the giant glove. Depth-tested, no see-through walls.
                double light=(.45+.55*ink)*(d.bit()==0?.9+.1*motion.together():.62+.38*motion.gemLight(d.bit()));
                draw(out,matrix,eye,d.mesh(),light,null,c,s);
            }
            for(Stone stone:projection.stones()){
                double light=motion.gemLight(stone.bit());
                if(light<=.02)continue;
                draw(out,matrix,eye,stone.mesh(),.48+.52*light,null,c,s);
            }
        }finally{buffers.endBatch(type);}
    }
    private static void drawStream(VertexConsumer out,Matrix4f m,Vec3 eye,Point from,Point to,GauntletHologramMotion.Frame frame,boolean low){
        // Seven bounded 3D dashes, starting exactly at the visible physical Reality
        // stone and converging on the projected wrist face. No detached particles.
        int n=low?4:7;
        for(int i=0;i<n;i++){
            double t0=(double)i/n,t1=(i+.68)/n;
            float ink=frame.inkAt(frame.stream(),(float)t0);
            if(ink<=.01f)continue;
            Point a=curve(from,to,t0),b=curve(from,to,t1);
            var mesh=GauntletProjectionAssets.rod(a,b,low?.014:.01,0xed646b);
            draw(out,m,eye,mesh,(.38+.62*ink)*(.65+.35*frame.sourceLight()),null,1,0);
        }
    }
    private static Point curve(Point a,Point b,double t){
        return a.lerp(b,t).plus(new Point(.52*4*t*(1-t),.40*4*t*(1-t),-.42*4*t*(1-t)));
    }
    private static void draw(VertexConsumer out,Matrix4f matrix,Vec3 eye,List<Quad> quads,double light,Point pivot,double c,double s){
        for(Quad q:quads){
            int rgb=0xff000000|GauntletProjectionAssets.shade(q.rgb(),light);
            vertex(out,matrix,eye,q.a(),rgb,pivot,c,s);
            vertex(out,matrix,eye,q.b(),rgb,pivot,c,s);
            vertex(out,matrix,eye,q.c(),rgb,pivot,c,s);
            vertex(out,matrix,eye,q.d(),rgb,pivot,c,s);
        }
    }
    private static void vertex(VertexConsumer out,Matrix4f matrix,Vec3 eye,Point p,int rgb,Point pivot,double c,double s){
        double y=p.y(),z=p.z();
        if(pivot!=null){
            double dy=y-pivot.y(),dz=z-pivot.z();
            y=pivot.y()+dy*c-dz*s;
            z=pivot.z()+dy*s+dz*c;
        }
        // Proper 180 degree Y rotation, not a mirror. +Z now faces the actual arrival.
        out.addVertex(matrix,(float)(GauntletProjectionSite.X-p.x()-eye.x),
                (float)(GauntletProjectionSite.Y+y-eye.y),
                (float)(GauntletProjectionSite.Z-z-eye.z)).setColor(rgb);
    }
}
