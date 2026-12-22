package br.com.mineflux.client;

import br.com.mineflux.core.Resonance;
import br.com.mineflux.core.Gear;
import br.com.mineflux.registry.ModContent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.math.Axis;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.InfinityNet.Mark;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** Malha local presa à face. Cristais só aparecem em posições confirmadas pelo servidor. */
public final class ResonanceView {
    private record Shard(Vec3 at,long tick,Resonance kind){}
    private static final ArrayDeque<Shard> fragments=new ArrayDeque<>();
    private static Mark mark;
    private static long start;
    private static ItemStack echo=ItemStack.EMPTY;
    static void reset(){echo=ItemStack.EMPTY;mark=null;fragments.clear();}
    static int secondsLeft(String round){
        var level=Minecraft.getInstance().level;
        if(level==null || mark==null || mark.phase()!=1 || !mark.round().equals(round))return 0;
        long left=Resonance.WINDOW-(level.getGameTime()-start);
        return left<=0||left>Resonance.WINDOW?0:(int)((left+19)/20);
    }
    public static void receive(Mark v){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.level.dimension()!=MineManager.MINES || ClientHandlers.mining==null
                || !v.round().equals(ClientHandlers.mining.round().id()))return;
        if(v.phase()==3){
            if(ImpactEffects.nexusMotion() && mark!=null && mark.phase()==2 && fragments.size()<24)
                fragments.add(new Shard(Vec3.atCenterOf(v.pos()),mc.level.getGameTime(),v.kind()));
            return;
        }
        reset();
        if(v.phase()!=0){mark=v;start=mc.level.getGameTime();}
        if(v.phase()==2 && mc.player!=null){
            for(var gear:Gear.values())if(mc.player.getMainHandItem().is(ModContent.gearItem(gear))){
                var partner=v.kind().partner(gear);
                if(partner!=null)echo=new ItemStack(ModContent.gearItem(partner));
                break;
            }
        }
    }
    private record Mesh(VertexConsumer vertices,Matrix4f pose){
        void point(Vec3 p,int c){
            vertices.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(0xff000000|c);
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb){
            point(a,rgb);point(b,rgb);point(c,rgb);point(d,rgb);
            point(d,rgb);point(c,rgb);point(b,rgb);point(a,rgb);
        }
        void line(Vec3 a,Vec3 b,double w,int rgb){
            var side=a.cross(b).normalize().scale(w);
            quad(a.add(side),b.add(side),b.subtract(side),a.subtract(side),rgb);
        }
        void crystal(Vec3 c,Vec3 x,Vec3 y,Vec3 z,double r,double t,Resonance kind){
            Vec3 top=c.add(y.scale(r*1.55)),bottom=c.subtract(y.scale(r*1.55));
            Vec3 prev=c.add(x.scale(r*cos(t))).add(z.scale(r*sin(t)));
            for(int i=1;i<=4;i++){
                double a=t+i*PI/2;
                Vec3 next=c.add(x.scale(r*cos(a))).add(z.scale(r*sin(a)));
                quad(top,prev,next,top,i%2==0?kind.light:0xfffee6);
                quad(bottom,next,prev,bottom,i%2==0?kind.dark:kind.light);
                prev=next;
            }
        }
    }
    static void render(RenderLevelStageEvent e){
        if(mark==null || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        var m=ClientHandlers.mining;
        if(mc.level==null || mc.player==null || !mc.player.isAlive() || mc.level.dimension()!=MineManager.MINES
                || m==null || !m.round().active() || !m.round().id().equals(mark.round())){reset();return;}
        double now=mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        double age=now-start;
        boolean armed=mark.phase()==1,motion=ImpactEffects.nexusMotion();
        if(age<0 || age>=(armed?Resonance.WINDOW:28)){reset();return;}
        if(!armed&&!motion)return;
        var eye=e.getCamera().getPosition();
        var k=mark.kind();
        Vec3 n=Vec3.atLowerCornerOf(mark.face().getNormal());
        Vec3 y=mark.face().getAxis().isVertical()?new Vec3(0,0,-1):new Vec3(0,1,0);
        Vec3 x=y.cross(n);
        Vec3 c=Vec3.atCenterOf(mark.pos()).subtract(eye).add(n.scale(.53));
        var buffers=mc.renderBuffers().bufferSource();
        if(!armed && !echo.isEmpty() && age<16 && c.length()>1.4){
            var pose=e.getPoseStack();
            double u=age/16;
            double dive=sin(PI*u);
            var tip=c.add(n.scale(.62-.44*dive)).add(x.scale(.72*cos(PI*u))).add(y.scale(.60-.35*dive));
            float size=(float)(.40*min(1,4*min(u,1-u)));
            pose.pushPose();
            try{
                pose.translate(tip.x,tip.y,tip.z);
                pose.mulPose(e.getCamera().rotation());
                boolean machine=Articulated.machine(echo);
                pose.mulPose(Axis.ZP.rotationDegrees((float)(machine?-65-15*dive:28-95*dive)));
                pose.scale(size,size,size);
                if(machine)new Articulated(pose,buffers,LightTexture.FULL_BRIGHT).machine(echo,age,dive);
                else mc.getItemRenderer().renderStatic(echo,ItemDisplayContext.NONE,LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,7);
            }finally{pose.popPose();}
        }
        var type=RenderType.debugQuads();
        var mesh=new Mesh(buffers.getBuffer(type),e.getPoseStack().last().pose());
        double t=motion?age:0;
        if(armed){
            for(int i=0;i<4;i++){
                Vec3 a=x.scale(i%2==0?1:-1),b=y.scale(i<2?1:-1);
                Vec3 corner=c.add(a.add(b).scale(.46));
                mesh.line(corner,corner.subtract(a.scale(.22)),.018,k.light);
                mesh.line(corner,corner.subtract(b.scale(.22)),.018,k.dark);
            }
            mesh.crystal(c.add(n.scale(.10)),x,y,n,.078+.014*sin(t*.24),t*.12,k);
        }
        double radius=armed?.285+.025*sin(t*.16):.24+age*.116;
        int count=armed?(int)ceil(24*(1-age/Resonance.WINDOW)):24;
        if(armed || age<12)for(int i=0;i<count;i++){
            double a=i*PI/12+t*.045,b=a+.20;
            Vec3 from=c.add(x.scale(radius*cos(a))).add(y.scale(radius*sin(a)));
            Vec3 to=c.add(x.scale(radius*cos(b))).add(y.scale(radius*sin(b)));
            mesh.line(from,to,armed?.013:.033*(1-age/12),i%2==0?k.light:k.dark);
        }
        for(var f:fragments){
            double u=(now-f.tick)/12;
            if(u<0||u>=1)continue;
            var b=f.at.subtract(eye);
            double a=f.at.x*2+f.at.y*5+f.at.z;
            var direction=x.scale(cos(a)).add(y.scale(sin(a)));
            var target=k==Resonance.GRAVITY?b.lerp(c,u*u):b.add(direction.scale(.54*u)).add(n.scale(u*.68));
            var tip=target.add(y.scale(.33*sin(PI*u)));
            mesh.line(c,b,.018*(1-u),k.dark);
            mesh.crystal(tip,x,y,n,.108*(1-u),u*7+a,k);
        }
        buffers.endBatch(type);
    }
    private ResonanceView(){}
}
