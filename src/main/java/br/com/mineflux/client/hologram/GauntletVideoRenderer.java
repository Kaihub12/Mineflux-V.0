package br.com.mineflux.client.hologram;

import br.com.mineflux.client.projection.ProjectionPlayback;
import br.com.mineflux.core.GauntletProjectionSite;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Optional, owner-local, silent footage rendered as a genuine depth-tested world
 * surface. Nothing is embedded/downloaded/shared. The display neither accesses nor
 * changes items, powers or progression. The ordinary procedural exhibit remains the
 * fallback when the local package is unavailable, minimized, obstructed or unreadable.
 *
 * Render hook is called ONLY after the existing altar dimension, player, frustum,
 * loaded-chunk, support and clear-envelope checks succeed.
 */
final class GauntletVideoRenderer {
    private static final ProjectionPlayback PLAYBACK=new ProjectionPlayback();
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("mineflux","dynamic/local_projection");
    private static final double W=2.75,H=W*416.0/480;
    // The display is above the real physical mannequin, facing the arrival (+Z).
    static final GauntletProjectionAssets.Point LOWER_CENTER=new GauntletProjectionAssets.Point(1.42647,4.23,-.25386);
    private static MultiBufferSource.BufferSource buffer;
    private static DynamicTexture texture;
    private static ClientLevel bound;
    private static long startTick;
    private static boolean stillMode,blocked;
    private static int idleTicks;
    private GauntletVideoRenderer(){}

    /** Called by the altar renderer after its own full world/site guards. */
    static boolean draw(RenderLevelStageEvent event,Minecraft mc,Vec3 eye,boolean minimum,boolean still){
        if(!RenderSystem.isOnRenderThread())return false;
        if(minimum||!insideSite()||!front(eye)||mc.level==null){
            suspend();return false;
        }
        if(bound!=mc.level){
            suspend();bound=mc.level;startTick=mc.level.getGameTime();stillMode=still;
        }
        idleTicks=0;
        if(blocked)return false;
        if(stillMode!=still){stillMode=still;startTick=mc.level.getGameTime();releaseTexture(mc);}
        try{
            var path=FMLPaths.CONFIGDIR.get().resolve("mineflux").resolve("projection-video.zip");
            long now=mc.level.getGameTime();
            if(now<startTick)startTick=now;
            var frame=PLAYBACK.sample(path,texture==null?0:now-startTick,still);
            if(PLAYBACK.status()==ProjectionPlayback.Status.UNAVAILABLE){
                releaseTexture(mc);return false;
            }
            if(frame!=null){boolean first=texture==null;upload(mc,frame);if(first)startTick=now;}
            if(texture==null)return false; // fallback until first decoded image
            if(mc.getTextureManager().getTexture(ID,null)!=texture)throw new IllegalStateException("projection texture unavailable");
            if(buffer==null)buffer=MultiBufferSource.immediate(new ByteBufferBuilder(1024));
            var type=RenderType.entityTranslucentEmissive(ID,false);
            VertexConsumer out=buffer.getBuffer(type);
            Matrix4f matrix=event.getPoseStack().last().pose();
            double cx=GauntletProjectionSite.X-LOWER_CENTER.x();
            double y=GauntletProjectionSite.Y+LOWER_CENTER.y();
            double z=GauntletProjectionSite.Z-LOWER_CENTER.z();
            try{
                // Exact source aspect and neutral RGBA, no crop, UV warping,
                // overlays, grayscale, flashing, color grading or synthetic blur.
                vertex(out,matrix,eye,cx-W/2,y,z,0,1);
                vertex(out,matrix,eye,cx+W/2,y,z,1,1);
                vertex(out,matrix,eye,cx+W/2,y+H,z,1,0);
                vertex(out,matrix,eye,cx-W/2,y+H,z,0,0);
            }finally{buffer.endBatch(type);}
            return true;
        }catch(RuntimeException issue){
            // Fail closed for this visible visit. Do not hammer a corrupt source/GL error.
            blocked=true;PLAYBACK.suspend();releaseTexture(mc);return false;
        }
    }
    private static boolean insideSite(){
        // One-block margin is unnecessary, but .025 covers panel and edge rasterization.
        // The outer renderer already verifies every loaded block of this envelope.
        double x=GauntletProjectionSite.X-LOWER_CENTER.x(),
                y=GauntletProjectionSite.Y+LOWER_CENTER.y(),z=GauntletProjectionSite.Z-LOWER_CENTER.z(),m=.025;
        return x-W/2-m>=GauntletProjectionSite.MIN_X&&x+W/2+m<=GauntletProjectionSite.MAX_X
                &&y-m>=GauntletProjectionSite.MIN_Y&&y+H+m<=GauntletProjectionSite.MAX_Y
                &&z-m>=GauntletProjectionSite.MIN_Z&&z+m<=GauntletProjectionSite.MAX_Z;
    }
    private static boolean front(Vec3 eye){
        double dz=eye.z-(GauntletProjectionSite.Z-LOWER_CENTER.z());
        if(!Double.isFinite(dz)||dz<1.0)return false;
        // The back has no video; use the ordinary spatial hologram when viewed from there.
        double dx=eye.x-(GauntletProjectionSite.X-LOWER_CENTER.x()),
                dy=eye.y-(GauntletProjectionSite.Y+LOWER_CENTER.y()+H/2);
        return dz*dz>0.05*(dx*dx+dy*dy+dz*dz)
                &&GauntletProjectionSite.inRange(eye.x,eye.y,eye.z,true);
    }
    private static void upload(Minecraft mc,ProjectionPlayback.Frame f){
        if(f.width()!=480||f.height()!=416||f.abgr().length!=480*416)
            throw new IllegalStateException("projection frame contract");
        if(texture==null){
            // All native/GL allocations, registration, upload and deletion belong here,
            // never to the JPEG worker. One texture persists for the visible session.
            DynamicTexture next=new DynamicTexture(f.width(),f.height(),true);
            try{
                texture=next;
                mc.getTextureManager().register(ID,next);
                next.setFilter(true,false);
            }catch(RuntimeException failed){
                releaseTexture(mc);
                throw failed;
            }
        }
        NativeImage image=texture.getPixels();
        if(image==null)throw new IllegalStateException("closed projection buffer");
        int i=0;int[] pixels=f.abgr();
        for(int y=0;y<f.height();y++)for(int x=0;x<f.width();x++)image.setPixelRGBA(x,y,pixels[i++]);
        texture.upload();
        texture.setFilter(true,false);
    }
    private static void vertex(VertexConsumer out,Matrix4f matrix,Vec3 eye,double x,double y,double z,float u,float v){
        out.addVertex(matrix,(float)(x-eye.x),(float)(y-eye.y),(float)(z-eye.z))
                .setColor(255,255,255,255).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1);
    }
    /** Client tick is a second cleanup path if the last render is no longer delivered. */
    static void tick(){
        if(bound!=null&&(Minecraft.getInstance().level!=bound||++idleTicks>12))suspend();
    }
    static void suspend(){
        // LoggingOut and ClientTickEvent may arrive while switching worlds; schedule on
        // the actual render/client thread if necessary. Worker cancellation is immediate.
        PLAYBACK.suspend();
        if(!RenderSystem.isOnRenderThread()){
            Minecraft.getInstance().execute(GauntletVideoRenderer::suspend);
            return;
        }
        bound=null;idleTicks=0;blocked=false;
        releaseTexture(Minecraft.getInstance());
    }
    private static void releaseTexture(Minecraft mc){
        DynamicTexture old=texture;texture=null;
        if(old!=null){
            try{
                if(mc.getTextureManager().getTexture(ID,null)==old)mc.getTextureManager().release(ID);
            }catch(RuntimeException ignored){
                // Native close still attempted below if manager cleanup failed.
            }finally{
                // TextureManager release semantics vary with version; close the
                // native allocation if it was not already closed by the manager.
                try{if(old.getPixels()!=null)old.close();}
                catch(RuntimeException ignored){/* context may already have shut down */}
            }
        }
    }
}
