package br.com.mineflux.client;

import br.com.mineflux.core.Foundry;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.registry.ModContent;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

final class FoundryRenderer {
    private record Burst(Vec3 pos,long tick,String round,int size){}
    private static final ArrayDeque<Burst> bursts=new ArrayDeque<>();
    static void reset(){bursts.clear();}
    static void strike(Vec3 pos,int intensity){
        var mc=Minecraft.getInstance();
        var state=ClientHandlers.mining;
        if(intensity==0 || !ImpactEffects.nexusMotion() || mc.level==null || mc.player==null || state==null
                || !mc.player.getMainHandItem().is(ModContent.SERVICE_PICKAXE.get()))return;
        if(bursts.size()>=4)bursts.removeFirst();
        bursts.add(new Burst(pos,mc.level.getGameTime(),state.round().id(),3+intensity*3));
    }
    static void hand(RenderHandEvent e){
        var p=Minecraft.getInstance().player;
        if(p==null || e.getHand()!=InteractionHand.MAIN_HAND || !ImpactEffects.nexusMotion()
                || !e.getItemStack().is(ModContent.SERVICE_PICKAXE.get()) || p.isUsingItem())return;
        float side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        double a=e.getSwingProgress();
        double pull=Math.sin(Math.PI*Math.min(1,a*3.6));
        double hit=Math.pow(Math.sin(Math.PI*a),6);
        var pose=e.getPoseStack();
        pose.translate(.04*side*pull,.065*pull-.034*hit,.05*pull-.075*hit);
        pose.mulPose(Axis.XP.rotationDegrees((float)(10*pull-8*hit)));
        pose.mulPose(Axis.ZP.rotationDegrees((float)(side*(4*pull-3*hit))));
    }
    private static final class Mesh implements Foundry.Boxes{
        private final VertexConsumer out;
        private final Matrix4f matrix;
        private final double ox,oy,oz;
        private final float[] xs=new float[8],ys=new float[8],zs=new float[8];
        Mesh(VertexConsumer v,Matrix4f m,double x,double y,double z){out=v;matrix=m;ox=x;oy=y;oz=z;}
        private void v(int i,int c){out.addVertex(matrix,xs[i],ys[i],zs[i]).setColor(0xff000000|c);}
        private void face(int i,int j,int k,int l,int c){v(i,c);v(j,c);v(k,c);v(l,c);}
        private static int shade(int c,int n){
            return (((c>>16)*n/100)<<16)|((((c>>8)&255)*n/100)<<8)|((c&255)*n/100);
        }
        public void box(double x,double y,double z,double w,double h,double d,double angle,int c){
            double co=Math.cos(angle),si=Math.sin(angle);
            for(int i=0;i<8;i++){
                double u=((i&1)-.5)*w,v=(((i>>1)&1)-.5)*h;
                xs[i]=(float)(ox+x+u*co-v*si);
                ys[i]=(float)(oy+y+u*si+v*co);
                zs[i]=(float)(oz+z+((i>>2)-.5)*d);
            }
            face(4,5,7,6,c);face(0,2,3,1,shade(c,91));
            face(0,4,6,2,shade(c,86));face(1,3,7,5,shade(c,74));
            face(2,6,7,3,c);face(0,1,5,4,shade(c,67));
        }
    }
    static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return;
        var eye=e.getCamera().getPosition();
        var state=ClientHandlers.mining;
        boolean hub=mc.level.dimension()==HubManager.HUB;
        if(!hub && (mc.level.dimension()!=MineManager.MINES || state==null || !state.round().active()
                || !ArcanaHudHint.inChamber(state.chamberX(),eye.x,eye.y,eye.z)))return;
        double x=hub?.5:state.chamberX()+.5,z=hub?19.5:-11.5;
        var bounds=new AABB(x-18,66,z-3,x+18,77,z+3);
        boolean scene=(hub||state.round().mine()==MineLayout.Mine.IRON.ordinal())
                && eye.distanceToSqr(x,71,z)<64*64 && e.getFrustum().isVisible(bounds);
        if(!scene && bursts.isEmpty())return;
        double now=mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean motion=ImpactEffects.nexusMotion();
        double t=motion?now%480:0;
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var mesh=new Mesh(buffers.getBuffer(type),e.getPoseStack().last().pose(),x-eye.x,64-eye.y,.5-eye.z);
        if(scene){
            if(hub)Foundry.hub(mesh,t);
            else Foundry.iron(mesh,t,state.round().used()/(double)Math.max(1,state.round().capacity()));
        }
        if(hub||!motion)reset();
        else if(!bursts.isEmpty()){
            bursts.removeIf(f->!f.round.equals(state.round().id()) || now-f.tick>=13 || now<f.tick);
            for(var f:bursts){
                double u=(now-f.tick)/13;
                for(int i=0;i<f.size;i++){
                    double a=i*2.4+f.pos.x,r=(.55+.15*(i%3))*u;
                    double size=(.11+.04*(i%3))*(1-u*u);
                    mesh.box(f.pos.x-x+r*Math.cos(a),f.pos.y-64+(2.8+.5*(i%3))*u-3.8*u*u,
                            f.pos.z-.5+r*Math.sin(a),size,size*.72,size*.88,a+u*7,
                            i%3==0?Foundry.SUN:i%3==1?Foundry.LIGHT:Foundry.STEEL);
                }
            }
        }
        buffers.endBatch(type);
    }
    private FoundryRenderer(){}
}
