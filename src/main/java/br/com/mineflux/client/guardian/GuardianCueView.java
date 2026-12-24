package br.com.mineflux.client.guardian;

import br.com.mineflux.guardian.GuardianEntity;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Ground cue is drawn independently of entity frustum culling. The only lookup
 * is the small arena volume once per client tick, while nearby in this dimension.
 * No global entity scan, tick packets, world edits, added entities, or particles.
 */
public final class GuardianCueView {
    private GuardianCueView(){}
    private static final double CENTER_X=.5,CENTER_Z=-53.5,FLOOR_Y=65.04;
    private static final AABB ARENA=new AABB(CENTER_X-7,64,CENTER_Z-7,CENTER_X+7,70,CENTER_Z+7);
    private static GuardianEntity active;
    private static int phase,stage,tell;

    public static void reset(){active=null;phase=stage=tell=-1;}

    public static void tick(Minecraft mc,BooleanSupplier allowSounds){
        if(mc.level==null||mc.player==null||!mc.player.isAlive()||mc.player.isSpectator()
                ||!SanctuaryWorld.LEVEL.equals(mc.level.dimension())
                ||mc.player.distanceToSqr(CENTER_X,FLOOR_Y,CENTER_Z)>24*24){reset();return;}
        var list=mc.level.getEntitiesOfClass(GuardianEntity.class,ARENA,
                candidate->candidate.isAlive()&&!candidate.isInvisible());
        // Fail closed if a malformed world offers more than one guardian.
        if(list.size()!=1){reset();return;}
        var entity=list.getFirst();int p=entity.phase(),s=entity.stage(),t=entity.tell();
        boolean transition=active==entity&&phase!=p;
        if(transition&&allowSounds.getAsBoolean()&&entity.phaseAge()<=8
                &&mc.player.distanceToSqr(entity)<=14*14&&(p==1||p==4||p==5)){
            SoundEvent sound=switch(GuardianModel.index(entity.gemOrdinal())){
                case 0 -> SoundEvents.STONE_BREAK;
                case 1 -> SoundEvents.ENDER_EYE_LAUNCH;
                case 2 -> SoundEvents.GLASS_PLACE;
                case 3 -> SoundEvents.SOUL_SAND_BREAK;
                case 4 -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
                default -> SoundEvents.AMETHYST_BLOCK_CHIME;
            };
            mc.level.playLocalSound(entity.getX(),entity.getY()+1,entity.getZ(),sound,SoundSource.BLOCKS,
                    .21f,p==5?.8f:p==4?1.16f:1f,false);
        }
        active=entity;phase=p;stage=s;tell=t;
    }

    private static void vertex(VertexConsumer v,Matrix4f mat,double x,double y,double z,int rgb){
        v.addVertex(mat,(float)x,(float)y,(float)z).setColor(0xff000000|rgb);
    }
    private static void rect(VertexConsumer v,Matrix4f m,double x0,double y,double z0,double x1,double z1,int c){
        vertex(v,m,x0,y,z0,c);vertex(v,m,x0,y,z1,c);vertex(v,m,x1,y,z1,c);vertex(v,m,x1,y,z0,c);
        vertex(v,m,x1,y,z0,c);vertex(v,m,x1,y,z1,c);vertex(v,m,x0,y,z1,c);vertex(v,m,x0,y,z0,c);
    }
    private static void corners(VertexConsumer v,Matrix4f m,double x,double y,double z,double radius,double width,int color){
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            double cx=x+sx*radius,cz=z+sz*radius;
            double ix=cx-sx*.26,iz=cz-sz*.26;
            rect(v,m,Math.min(cx,ix)-width,y,cz-width,Math.max(cx,ix)+width,cz+width,color);
            rect(v,m,cx-width,y,Math.min(cz,iz)-width,cx+width,Math.max(cz,iz)+width,color);
        }
    }

    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES||active==null)return;
        var mc=Minecraft.getInstance();
        // Read the entity state again at render, so a stale cache never extends the response.
        if(mc.level==null||mc.player==null||!mc.player.isAlive()||!SanctuaryWorld.LEVEL.equals(mc.level.dimension())
                ||active.level()!=mc.level||!active.isAlive()||active.isInvisible()
                ||!GuardianPose.validCue(active.phase(),active.cueX(),active.cueZ()))return;
        var eye=event.getCamera().getPosition();
        double x=CENTER_X+active.cueX()-eye.x,y=FLOOR_Y-eye.y,z=CENTER_Z+active.cueZ()-eye.z;
        var type=RenderType.debugQuads();
        var buffers=mc.renderBuffers().bufferSource();
        var v=buffers.getBuffer(type);
        Matrix4f m=event.getPoseStack().last().pose();
        // Neutral cream objective on a charcoal border; not a danger zone.
        corners(v,m,x,y,z,.44,.047,0x24313a);
        corners(v,m,x,y+.006,z,.44,.023,0xffedba);
        buffers.endBatch(type);
    }
}
