package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MindFlight;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.registry.ModContent;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Projeções locais sem entidades. O cliente não determina impactos. */
public final class MindProjection {
    private static InfinityNet.Flight flight;
    private static ItemStack[] echoes;
    private static long beat,started,lastSpark=-1;
    private static final net.minecraft.core.particles.DustParticleOptions GOLD=
            new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f,.76f,.12f),.68f);

    public static void reset(){flight=null;echoes=null;}
    public static void receive(InfinityNet.Flight msg){
        var level=Minecraft.getInstance().level;
        if(level==null||msg.tools().isEmpty()){reset();return;}
        long now=level.getGameTime();
        if(flight==null || !flight.round().equals(msg.round()) || !flight.tools().equals(msg.tools())
                || now-beat>MindFlight.PERIOD+5){
            started=now;
            echoes=new ItemStack[msg.tools().size()];
            for(int i=0;i<echoes.length;i++){
                var gear=Gear.byId(msg.tools().get(i));
                echoes[i]=new ItemStack(gear==null?ModContent.SERVICE_PICKAXE.get():ModContent.gearItem(gear));
            }
        }
        flight=msg;
        beat=now;
    }
    static boolean active(){
        var mc=Minecraft.getInstance();
        return flight!=null && mc.player!=null && mc.level!=null && mc.level.dimension()==MineManager.MINES
                && mc.level.getGameTime()-beat<MindFlight.PERIOD+5 && mc.player.isAlive()
                && ClientHandlers.mining!=null && ClientHandlers.mining.round().active()
                && flight.round().equals(ClientHandlers.mining.round().id());
    }
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || !active())return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        var eye=event.getCamera().getPosition();
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double tick=mc.level.getGameTime()+partial;
        boolean motion=ImpactEffects.nexusMotion();
        double t=motion?tick-started:0;
        var center=p.getPosition(partial);
        var forward=Vec3.directionFromRotation(0,p.getYRot());
        var side=forward.cross(new Vec3(0,1,0));
        var wrist=GemTrace.wrist(event.getCamera());
        boolean sparkle=motion && mc.level.getGameTime()!=lastSpark && mc.level.getGameTime()%5==0
                && mc.options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL;
        if(sparkle)lastSpark=mc.level.getGameTime();
        var spots=new Vec3[echoes.length];
        for(int i=0;i<echoes.length;i++){
            double a=(i-(echoes.length-1)*.5)*.64+.18*Math.sin(t*.07);
            Vec3 spot=center.add(0,1.55+.17*Math.sin(t*.14+i),0)
                    .add(forward.scale(1.72*Math.cos(a))).add(side.scale(1.72*Math.sin(a)));
            double dive=0;
            if(i<flight.targets().size()){
                var end=Vec3.atCenterOf(flight.targets().get(i)).add(0,.83,0);
                dive=motion?MindFlight.dive(tick-beat):.75;
                spot=spot.lerp(end,dive);
            }
            if(motion)spot=wrist.lerp(spot,Math.clamp(t/5,0,1));
            spots[i]=spot;
            if(sparkle)mc.level.addParticle(GOLD,spot.x+.18*Math.cos(t+i),spot.y,spot.z+.18*Math.sin(t+i),0,.02,0);
            pose.pushPose();
            try{
                pose.translate(spot.x-eye.x,spot.y-eye.y,spot.z-eye.z);
                pose.mulPose(Axis.YP.rotationDegrees(-p.getYRot()+25));
                boolean special=Articulated.machine(echoes[i]);
                pose.mulPose(Axis.ZP.rotationDegrees((float)(special?-53-17*dive:-32-92*dive)));
                pose.scale(.31f,.31f,.31f);
                if(special)new Articulated(pose,buffers,LightTexture.FULL_BRIGHT).machine(echoes[i],tick,dive);
                else mc.getItemRenderer().renderStatic(echoes[i],ItemDisplayContext.NONE,LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,i);
            }finally{pose.popPose();}
        }
        if(!motion)return;
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var matrix=pose.last().pose();
        for(var spot:spots){
            var offset=spot.subtract(wrist).cross(eye.subtract(wrist)).normalize().scale(.009);
            for(int j=0;j<8;j++){
                double u=j/8.0,v=(j+1)/8.0;
                var a=wrist.lerp(spot,u).add(0,.22*Math.sin(u*Math.PI),0).subtract(eye);
                var b=wrist.lerp(spot,v).add(0,.22*Math.sin(v*Math.PI),0).subtract(eye);
                int color=(j+(int)t/2)%4==0?0xfffffac1:0xffffc439;
                for(var point:new Vec3[]{a.add(offset),b.add(offset),b.subtract(offset),a.subtract(offset)})
                    out.addVertex(matrix,(float)point.x,(float)point.y,(float)point.z).setColor(color);
            }
        }
        buffers.endBatch(type);
    }
    private MindProjection(){}
}
