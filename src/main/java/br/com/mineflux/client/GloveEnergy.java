package br.com.mineflux.client;

import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.GemSignature;
import br.com.mineflux.core.Infinity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Local, socket-bound surfaces. No dynamic lights, entities, recursive bloom or network messages. */
final class GloveEnergy {
    private static final int[] STONE={0xA554FF,0x258AFC,0xF3395E,0xFF8419,0x17C586,0xFFD523};
    private static WeakReference<ClientLevel> world=new WeakReference<>(null);
    private static long started;
    private static int event,sounded;
    static void reset(){world.clear();event=0;sounded=0;}
    static boolean active(){return event!=0;}
    static boolean seating(){return event<0 && drawable(Minecraft.getInstance());}
    private static boolean drawable(Minecraft mc){
        var p=mc.player;var level=mc.level;
        return level!=null && p!=null && mc.getCameraEntity()==p && p.isAlive() && !p.isInvisible()
                && !p.isSpectator() && !p.isUsingItem() && p.getOffhandItem().isEmpty()
                && level==world.get() && level.getGameTime()>=started && level.getGameTime()-started<GemSignature.LENGTH
                && GemTrace.limit(mc)>0;
    }
    static void confirm(int next,Minecraft mc,int limit){
        if(next==0 || limit==0 || mc.level==null || mc.player==null)return;
        long now=mc.level.getGameTime();
        if(next==event && world.get()==mc.level && now==started)return;
        world=new WeakReference<>(mc.level);started=now;event=next;sounded=0;
    }
    static void maintain(Minecraft mc,int limit){
        if(event==0)return;
        var p=mc.player;var level=mc.level;
        if(level==null || level!=world.get() || p==null || !p.isAlive() || p.isSpectator() || limit==0
                || level.getGameTime()<started || level.getGameTime()-started>=GemSignature.LENGTH){reset();return;}
        if(!drawable(mc))return;
        // The server's initial chime already announced success. One quiet, material-specific
        // transient lands ON each release, never per rendered frame or from a remote spectator.
        int mask=Math.abs(event),elapsed=(int)(level.getGameTime()-started);
        int bit=event<0?mask:ArsenalMotion.gesture(mask,elapsed);
        int parts=event<0 || mask==Infinity.ALL?1:Integer.bitCount(mask);
        int phase=elapsed*parts%ArsenalMotion.LENGTH,beat=event<0||mask==Infinity.ALL?18:12;
        if(bit==0 || (sounded&bit)!=0 || phase<beat || phase>=beat+parts)return;
        sounded|=bit;
        if(!ImpactEffects.sounds())return;
        SoundEvent note=event<0?SoundEvents.END_PORTAL_FRAME_FILL:switch(bit){
            case Infinity.POWER -> SoundEvents.NOTE_BLOCK_BASS.value();
            case Infinity.SPACE -> SoundEvents.END_PORTAL_FRAME_FILL;
            case Infinity.REALITY -> SoundEvents.GLASS_HIT;
            case Infinity.SOUL -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case Infinity.TIME -> SoundEvents.LODESTONE_COMPASS_LOCK;
            case Infinity.MIND -> SoundEvents.BEACON_POWER_SELECT;
            default -> SoundEvents.AMETHYST_BLOCK_HIT;
        };
        float pitch=event<0?1.4f:switch(bit){
            case Infinity.POWER -> .76f; case Infinity.SPACE -> .92f; case Infinity.REALITY -> 1.38f;
            case Infinity.SOUL -> .84f; case Infinity.TIME -> 1.27f; case Infinity.MIND -> 1.46f; default -> .67f;
        };
        level.playLocalSound(p.getX(),p.getY(),p.getZ(),note,SoundSource.PLAYERS,
                mask==Infinity.ALL?.32f:parts>1?.16f:.24f,pitch,false);
    }
    static ArsenalMotion.Draw handRig(PoseStack poses,MultiBufferSource buffers,int light,boolean mirrored,float partial){
        return ownerRig(poses,buffers,light,mirrored,partial);
    }
    static ArsenalMotion.Draw layerRig(PoseStack poses,MultiBufferSource buffers,int light,boolean mirrored,float partial){
        return ownerRig(poses,buffers,light,mirrored,partial);
    }
    private static ArsenalMotion.Draw ownerRig(PoseStack poses,MultiBufferSource buffers,int light,boolean mirrored,float partial){
        var model=new Articulated(poses,buffers,light,mirrored);
        var mc=Minecraft.getInstance();
        if(event==0 || !drawable(mc))return model;
        return rig(model,poses,buffers,mirrored,Math.abs(event),event<0,
                mc.level.getGameTime()-started+partial,GemTrace.limit(mc),true);
    }
    /** Observer: only the short surface reflection, not a private selection, audio or a second lattice. */
    static ArsenalMotion.Draw witness(PoseStack poses,MultiBufferSource buffers,int light,boolean mirrored,int mask,double age,int detail){
        var model=new Articulated(poses,buffers,light,mirrored);
        return detail>0?rig(model,poses,buffers,mirrored,mask,false,age,detail,false):model;
    }
    private static ArsenalMotion.Draw rig(Articulated model,PoseStack poses,MultiBufferSource buffers,boolean mirrored,
            int mask,boolean unlock,double age,int detail,boolean owner){
        int bit=unlock?mask:ArsenalMotion.gesture(mask,age);
        if(bit==0)return model;
        int socket=bit==Infinity.ALL?5:Integer.numberOfTrailingZeros(bit);
        return new Rig(model,poses,buffers,socket,mask,unlock,age,detail,mirrored,owner);
    }
    private record Rig(Articulated model,PoseStack poses,MultiBufferSource buffers,int energySocket,int mask,
            boolean unlocking,double age,int detail,boolean mirrored,boolean owner) implements ArsenalMotion.Draw{
        public void push(){model.push();} public void pop(){model.pop();}
        public void move(double x,double y,double z){model.move(x,y,z);}
        public void turn(int axis,double degrees){model.turn(axis,degrees);}
        public void part(int id){model.part(id);}
        @Override public void energyAtSocket(){
            Matrix4f m=poses.last().pose();
            VertexConsumer out=buffers.getBuffer(RenderType.debugQuads());
            double phase=unlocking||mask==Infinity.ALL?age:age*Integer.bitCount(mask)%ArsenalMotion.LENGTH;
            int beat=unlocking||mask==Infinity.ALL?18:12;
            glint(m,out,energySocket,mirrored,phase,beat,unlocking,mask==Infinity.ALL);
            // Casts now travel in world space. Only seating keeps the small socket-bound lattice.
            if(!owner || !unlocking)return;
            // Original 0.47 crystals face local +Z: the beam must leave the metal, not dive through it.
            // The R3 rig already anchors at stone Z + 1.02 pixels, just above its +.99 highlight.
            Vec3 origin=new Vec3(m.m30(),m.m31(),m.m32());
            // Parent arm matrices in F5 scale by (.44,.35,.75) and rotate children. Remove
            // this shear/scale before expressing the signature's lengths in actual blocks.
            Vec3 side=new Vec3(m.m00(),m.m01(),m.m02()).normalize();
            Vec3 rawY=new Vec3(m.m10(),m.m11(),m.m12()),rawZ=new Vec3(m.m20(),m.m21(),m.m22());
            Vec3 axial=rawY.subtract(side.scale(rawY.dot(side))).normalize();
            Vec3 normal=side.cross(axial);
            if(normal.dot(rawZ)<0)normal=normal.scale(-1); // mirrored hand still points out of the dorsal facet
            Vec3 up=axial.scale(.96).subtract(normal.scale(.28)),fwd=axial.scale(.28).add(normal.scale(.96));
            GemSignature.draw(mask,age,unlocking,detail,new Ribbon(origin,side,up,fwd,out,detail>=16,
                    front(unlocking?mask:ArsenalMotion.gesture(mask,age),phase,unlocking)));
        }
    }
    // Two triangles (one degenerate-quad per triangle) form a polished facet under the hand's
    // actual depth test. No enlarged armour/light shell. The glint sweeps, peaks, then leaves.
    private static void glint(Matrix4f m,VertexConsumer out,int socket,boolean mirror,double phase,int beat,boolean seating,boolean snap){
        if(socket<0 || socket>=STONE.length)return;
        double charge=Math.clamp((phase-(seating?14:2))/(beat-(seating?14.:2.)),0,1);
        double release=Math.clamp((phase-beat)/8.,0,1);
        double flash=charge*(1-release);
        if(flash<=.025)return;
        float r=(float)((socket==5?1.13:.58)/16.),z=.01f/16;
        float center=(float)((-.65+.76*charge+.48*release)*r),w=(float)(r*(.10+.33*flash));
        float h=(float)(r*(.24+.57*flash));
        // Cut the same two glass facets differently by stone. No extra quads, particles,
        // targets, dynamic light or observer-specific loadout information.
        if(!seating && !snap && socket!=4){
            float peak=(float)(1-release);
            switch(socket){
                case 0 -> { w*=1.09f; h*=.55f+.34f*peak; }                    // broad stressed vein
                case 1 -> { w*=.38f+.38f*(float)release; h*=1.07f; }          // blue slit opens
                case 2 -> { center-=r*.22f*(float)Math.sin(charge*Math.PI); h*=.66f; } // slipping red fold
                case 3 -> { w*=.64f; h*=.61f+.39f*(float)charge; }          // ember tightens
                case 5 -> { w*=.56f+.42f*(float)charge; h*=1-.67f*(float)charge; } // focusing pupil
                default -> { }
            }
        }
        int rim=tint(STONE[socket],.68+.22*flash,0),lit=tint(STONE[socket],.82,.30*flash);
        if(mirror)h=-h;
        out.addVertex(m,center-w,0,z).setColor(rim);out.addVertex(m,center+r*.18f,-h,z).setColor(rim);
        out.addVertex(m,center+w*.64f,h*.13f,z+.002f).setColor(lit);out.addVertex(m,center-w,0,z).setColor(rim);
        out.addVertex(m,center-w,0,z).setColor(rim);out.addVertex(m,center+w*.64f,h*.13f,z+.002f).setColor(lit);
        out.addVertex(m,center+r*.12f,h,z).setColor(rim);out.addVertex(m,center-w,0,z).setColor(rim);
    }
    private static int tint(int rgb,double gain,double white){
        int r=(rgb>>>16)&255,g=(rgb>>>8)&255,b=rgb&255;
        return 0xff000000|((int)(r*gain*(1-white)+255*white)<<16)|((int)(g*gain*(1-white)+255*white)<<8)
                |(int)(b*gain*(1-white)+255*white);
    }
    // A moving highlight belongs to the actual 3D path: a pressure wave leaves the socket;
    // Soul and insertion flow toward it. No ghost hand, extra vertices or subsequent layer.
    static double front(int bit,double phase,boolean seat){
        double beat=seat||bit==Infinity.ALL?18:12;
        if(phase<beat-3 || phase>beat+12)return -1;
        double u=Math.clamp((phase-(beat-3))/15,0,1);
        u=u*u*(3-2*u);
        if(seat||bit==Infinity.SOUL)u=1-u;
        return .46*u;
    }
    /** Chromatic falloff from the edge to a bright ridge: no alpha sorting, extra layers or frame history. */
    private record Ribbon(Vec3 origin,Vec3 side,Vec3 up,Vec3 fwd,VertexConsumer buf,boolean ridged,double front)
            implements GemSignature.Stroke {
        @Override public void line(double x0,double y0,double z0,double x1,double y1,double z1,double half,int rgb){
            double ax=origin.x+side.x*x0+up.x*y0+fwd.x*z0;
            double ay=origin.y+side.y*x0+up.y*y0+fwd.y*z0;
            double az=origin.z+side.z*x0+up.z*y0+fwd.z*z0;
            double bx=origin.x+side.x*x1+up.x*y1+fwd.x*z1;
            double by=origin.y+side.y*x1+up.y*y1+fwd.y*z1;
            double bz=origin.z+side.z*x1+up.z*y1+fwd.z*z1;
            double dx=bx-ax,dy=by-ay,dz=bz-az;
            double sx=ay*dz-az*dy,sy=az*dx-ax*dz,sz=ax*dy-ay*dx;
            double sq=sx*sx+sy*sy+sz*sz;
            if(sq<1e-14)return;
            double scale=half/Math.sqrt(sq);sx*=scale;sy*=scale;sz*=scale;
            double wa=lightBand(x0,y0,z0),wb=lightBand(x1,y1,z1);
            int edgeA=tint(rgb,.40+.19*wa,0),edgeB=tint(rgb,.40+.19*wb,0);
            int coreA=tint(rgb,.90+.08*wa,.035+.24*wa),coreB=tint(rgb,.90+.08*wb,.035+.24*wb);
            if(!ridged){
                vertex(ax+sx,ay+sy,az+sz,edgeA);vertex(bx+sx,by+sy,bz+sz,edgeB);
                vertex(bx-sx,by-sy,bz-sz,coreB);vertex(ax-sx,ay-sy,az-sz,coreA);
                return;
            }
            // Two adjoining quads, NOT two coplanar transparent strips: the ridge cannot z-fight.
            vertex(ax+sx,ay+sy,az+sz,edgeA);vertex(bx+sx,by+sy,bz+sz,edgeB);
            vertex(bx,by,bz,coreB);vertex(ax,ay,az,coreA);
            vertex(ax,ay,az,coreA);vertex(bx,by,bz,coreB);
            vertex(bx-sx,by-sy,bz-sz,edgeB);vertex(ax-sx,ay-sy,az-sz,edgeA);
        }
        private double lightBand(double x,double y,double z){
            if(front<0)return 0;
            double u=1-Math.min(1,Math.abs(Math.sqrt(x*x+y*y+z*z)-front)/.105);
            return u*u*(3-2*u);
        }
        private void vertex(double x,double y,double z,int color){
            buf.addVertex((float)x,(float)y,(float)z).setColor(color);
        }
    }
    private GloveEnergy(){}
}
