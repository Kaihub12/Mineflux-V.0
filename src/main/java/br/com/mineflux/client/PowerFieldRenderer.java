package br.com.mineflux.client;

import br.com.mineflux.core.PowerField;
import br.com.mineflux.core.Infinity;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** A single atlas, sorted translucent world quads, depth-tested against terrain.
 * No postprocessing, spawned entities, light-source updates, persistent trail or HUD layer.
 * 12 signed visual materials share one draw call. Portal, rune and fracture quads are world-oriented.
 */
final class PowerFieldRenderer {
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath("mineflux","textures/effect/power_field.png");
    // As vanilla entityTranslucentEmissive, but explicitly binds the particles composite
    // target on Fabulous and bilinearly samples the delicate alpha profiles.
    private static final RenderType MATERIAL=RenderType.create("mineflux_power_field",DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,32*1024,false,true,RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(ATLAS,true,false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST).setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL).setOverlayState(RenderStateShard.OVERLAY)
                    .setOutputState(RenderStateShard.PARTICLES_TARGET).createCompositeState(false));
    // One small private staging buffer reused each frame. Do not flush another mod's current batch.
    private static final MultiBufferSource.BufferSource BUFFERS=MultiBufferSource.immediate(new ByteBufferBuilder(32*1024));
    private static final Vec3 UP=new Vec3(0,1,0), EAST=new Vec3(1,0,0), SOUTH=new Vec3(0,0,1);
    private static final int TILE=64, ATLAS_WIDTH=TILE*PowerField.MATERIALS;

    /** World positions in blocks. rangeScale scales only the field's forward axis. */
    static void draw(RenderLevelStageEvent e,Vec3 origin,Vec3 forward,Vec3 upHint,
                     int bit,double phase,int budget,double rangeScale){
        draw(e,origin,forward,upHint,bit,phase,budget,rangeScale,null);
    }
    static void draw(RenderLevelStageEvent e,Vec3 origin,Vec3 forward,Vec3 upHint,
                     int bit,double phase,int budget,double rangeScale,Vec3 impactNormal){
        if(budget<=0 || !Double.isFinite(phase) || phase<=0 || phase>=32 ||
                !Double.isFinite(rangeScale) || rangeScale<=0 || forward.lengthSqr()<1e-8)return;
        var cam=e.getCamera();
        Vec3 eye=cam.getPosition(), offset=origin.subtract(eye);
        Vec3 f=forward.normalize();
        Vec3 side=f.cross(upHint);
        if(side.lengthSqr()<1e-8)side=f.cross(Math.abs(f.y)>.9?EAST:UP);
        side=side.normalize();
        Vec3 up=side.cross(f).normalize();
        Vec3 look=new Vec3(cam.getLookVector()),right=new Vec3(cam.getLeftVector()).scale(-1),camUp=new Vec3(cam.getUpVector());
        // A confirmed face just beyond the cuff compresses the effect. Keep its core readable
        // instead of filling the screen with overlapping full-width sprites at point-blank range.
        double contactSize=Math.clamp(Math.sqrt(rangeScale/.65),.5,1.);
        Vec3 faceSide=null,faceUp=null;
        if(bit==Infinity.POWER && impactNormal!=null && impactNormal.lengthSqr()>1e-8){
            Vec3 normal=impactNormal.normalize();
            Vec3 tangent=side.subtract(normal.scale(normal.dot(side)));
            if(tangent.lengthSqr()<1e-8)tangent=normal.cross(Math.abs(normal.y)>.9?EAST:UP);
            faceSide=tangent.normalize();faceUp=normal.cross(faceSide).normalize();
        }
        var sink=new Sprites(BUFFERS.getBuffer(MATERIAL),e.getPoseStack().last().pose(),offset,
                side,up,f.scale(Math.min(rangeScale,8.0)),right,camUp,look,contactSize,faceSide,faceUp);
        PowerField.draw(bit,phase,Math.min(budget,PowerField.MAX),sink);
        // Only our atlas/layer is flushed; never end another mod's batch.
        BUFFERS.endBatch(MATERIAL);
    }
    /** One batched set of server-confirmed marks. Sink positions are absolute world coordinates.
     * The caller shares the per-cast budget; fixed-plane kinds emitted here face along the world Z axis. */
    static void receipts(RenderLevelStageEvent e,java.util.function.Consumer<PowerField.Sink> draw){
        var cam=e.getCamera();
        Vec3 look=new Vec3(cam.getLookVector()),right=new Vec3(cam.getLeftVector()).scale(-1),camUp=new Vec3(cam.getUpVector());
        var sink=new Sprites(BUFFERS.getBuffer(MATERIAL),e.getPoseStack().last().pose(),cam.getPosition().scale(-1),
                EAST,UP,SOUTH,right,camUp,look,1.,null,null);
        draw.accept(sink);
        BUFFERS.endBatch(MATERIAL);
    }
    private record Sprites(VertexConsumer vertices,Matrix4f matrix,Vec3 origin,Vec3 lateral,Vec3 up,Vec3 forward,
                           Vec3 right,Vec3 cameraUp,Vec3 look,double contactSize,Vec3 faceSide,Vec3 faceUp) implements PowerField.Sink {
        public void sprite(double x,double y,double z,double radius,int rgb,double alpha,int kind,double angle){
            if(radius<=0 || alpha<=0 || kind<0 || kind>=PowerField.MATERIALS)return;
            // Expand directly into primitive coordinates; cast basis is computed once per draw.
            // Only the Power fracture takes the server-selected block face. Both its offsets
            // and its axes lie in the tangent plane. CastFieldView already offsets the hit outside
            // the face; do not offset it twice. Chips, other stones and synthetic endpoints stay free.
            boolean scar=kind==PowerField.FRACTURE && faceSide!=null;
            Vec3 sx=scar?faceSide:lateral, sy=scar?faceUp:up;
            double px=origin.x+sx.x*x+sy.x*y+forward.x*z;
            double py=origin.y+sx.y*x+sy.y*y+forward.y*z;
            double pz=origin.z+sx.z*x+sy.z*y+forward.z*z;
            double depth=px*look.x+py*look.y+pz*look.z;
            if(depth<=.13)return;
            // A player may walk directly through the field. Never blanket their screen in emissive color.
            radius=Math.min(radius*contactSize,.32*depth);
            int a=(int)Math.round(255*Math.min(1,alpha)*PowerField.smooth((depth-.13)/.37));
            if(a<=1)return;
            int color=(a<<24)|(rgb&0xffffff);
            double c=Math.cos(angle)*radius,s=Math.sin(angle)*radius;
            boolean plane=PowerField.plane(kind);
            // Fixed-plane materials are geometry, not view-aligned stamps. Both cast basis axes are
            // unit length, independently of .forward (which already contains longitudinal range).
            Vec3 h=plane?sx:right,v=plane?sy:cameraUp;
            double rx=c*h.x+s*v.x,ry=c*h.y+s*v.y,rz=c*h.z+s*v.z;
            double ux=c*v.x-s*h.x,uy=c*v.y-s*h.y,uz=c*v.z-s*h.z;
            // Sample inside the atlas tile; the border is transparent under the shader cutoff to avoid bleeding.
            float u0=(kind*TILE+.5f)/ATLAS_WIDTH,u1=((kind+1)*TILE-.5f)/ATLAS_WIDTH,v0=.5f/TILE,v1=(TILE-.5f)/TILE;
            vertex(px-rx-ux,py-ry-uy,pz-rz-uz,u0,v1,color);
            vertex(px+rx-ux,py+ry-uy,pz+rz-uz,u1,v1,color);
            vertex(px+rx+ux,py+ry+uy,pz+rz+uz,u1,v0,color);
            vertex(px-rx+ux,py-ry+uy,pz-rz+uz,u0,v0,color);
        }
        /** A single perspective-correct ribbon. Texture U runs from the first world anchor to the second.
         * Only the visible portion of the UV is retained if an endpoint straddles the near plane. */
        @Override public void beam(double ax,double ay,double az,double bx,double by,double bz,
                                   double halfWidth,int rgb,double alpha,int kind){
            if(halfWidth<=0||alpha<=0||kind<0||kind>=PowerField.MATERIALS)return;
            double x=origin.x+lateral.x*ax+up.x*ay+forward.x*az;
            double y=origin.y+lateral.y*ax+up.y*ay+forward.y*az;
            double z=origin.z+lateral.z*ax+up.z*ay+forward.z*az;
            double dx=lateral.x*(bx-ax)+up.x*(by-ay)+forward.x*(bz-az);
            double dy=lateral.y*(bx-ax)+up.y*(by-ay)+forward.y*(bz-az);
            double dz=lateral.z*(bx-ax)+up.z*(by-ay)+forward.z*(bz-az);
            double za=x*look.x+y*look.y+z*look.z,zb=za+dx*look.x+dy*look.y+dz*look.z;
            final double near=.13;
            if(Math.max(za,zb)<=near)return;
            double t0=za<near?(near-za)/(zb-za):0.,t1=zb<near?(near-za)/(zb-za):1.;
            double d0=za+(zb-za)*t0,d1=za+(zb-za)*t1;
            // Perpendicular to both A→B and the local line of sight (perspective, even off-axis).
            double nx=y*dz-z*dy,ny=z*dx-x*dz,nz=x*dy-y*dx;
            double n=Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(!(n>1e-7))return; // end-on segment: its endpoint sprites remain visible.
            double w=Math.min(halfWidth*contactSize,.32*Math.min(d0,d1))/n;
            nx*=w;ny*=w;nz*=w;
            int a0=(int)Math.round(255*Math.min(1,alpha)*PowerField.smooth((d0-near)/.37));
            int a1=(int)Math.round(255*Math.min(1,alpha)*PowerField.smooth((d1-near)/.37));
            if(a0<=1&&a1<=1)return;
            int c0=(a0<<24)|(rgb&0xffffff),c1=(a1<<24)|(rgb&0xffffff);
            float u0=(float)((kind*TILE+.5+t0*(TILE-1))/ATLAS_WIDTH);
            float u1=(float)((kind*TILE+.5+t1*(TILE-1))/ATLAS_WIDTH);
            float v0=.5f/TILE,v1=(TILE-.5f)/TILE;
            double x0=x+t0*dx,y0=y+t0*dy,z0=z+t0*dz,x1=x+t1*dx,y1=y+t1*dy,z1=z+t1*dz;
            vertex(x0-nx,y0-ny,z0-nz,u0,v1,c0);vertex(x1-nx,y1-ny,z1-nz,u1,v1,c1);
            vertex(x1+nx,y1+ny,z1+nz,u1,v0,c1);vertex(x0+nx,y0+ny,z0+nz,u0,v0,c0);
        }
        private void vertex(double x,double y,double z,float u,float v,int color){
            vertices.addVertex(matrix,(float)x,(float)y,(float)z).setColor(color).setUv(u,v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                    .setNormal((float)-look.x,(float)-look.y,(float)-look.z);
        }
    }
    private PowerFieldRenderer(){}
}
