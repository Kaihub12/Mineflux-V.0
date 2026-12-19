package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.LivingCore;
import br.com.mineflux.core.RiftPulse;
import br.com.mineflux.hub.HubManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class CoreRenderer {
    private static final AABB BOUNDS=new AABB(-15,HubLayout.FLOOR+5,-15,16,HubLayout.FLOOR+28,16);

    private static final RiftPulse.Arrival ARRIVAL=new RiftPulse.Arrival();
    private static ClientLevel trackedLevel;

    private static int intensity(Minecraft mc) {
        return mc.options.particles().get()==ParticleStatus.MINIMAL ? 0 : ImpactEffects.intensity();
    }

    private static double radialSquared(double x,double z) {
        return (x-.5)*(x-.5)+(z-.5)*(z-.5);
    }

    static void tick(Minecraft mc) {
        var level=mc.level;
        var player=mc.player;
        if(level==null || player==null || level.dimension()!=HubManager.HUB){
            if(trackedLevel!=null) NexusWorkshopAmbience.reset();
            trackedLevel=null;
            ARRIVAL.reset();
            return;
        }
        if(level!=trackedLevel){
            NexusWorkshopAmbience.reset();
            trackedLevel=level;
            ARRIVAL.reset();
        }
        ARRIVAL.update(level.getGameTime(),radialSquared(player.getX(),player.getZ()),
                player.getY()-HubLayout.FLOOR,intensity(mc),ImpactEffects.nexusMotion());
        if(!mc.isPaused()){
            int intensity=intensity(mc);
            if(ImpactEffects.nexusMotion()) NexusGarden.tick(level,player,intensity,ARRIVAL.phase(level.getGameTime(),0));
            NexusWorkshopAmbience.tick(mc,intensity);
        }
    }

    static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null || level.dimension()!=HubManager.HUB || !event.getFrustum().isVisible(BOUNDS))return;
        var eye=event.getCamera().getPosition();
        if(eye.distanceToSqr(.5,HubLayout.FLOOR+15.5,.5)>192*192 || !level.hasChunk(0,0))return;
        int intensity=intensity(mc);
        boolean animate=ImpactEffects.nexusMotion() && intensity>0;
        long now=level.getGameTime();
        double partial=animate ? event.getPartialTick().getGameTimeDeltaPartialTick(false) : 0;
        double tick=animate ? now%LivingCore.PERIOD+partial : 30;
        var player=mc.player;
        double strength=player!=null && level==trackedLevel
                ? RiftPulse.influence(radialSquared(player.getX(),player.getZ()),
                    player.getY()-HubLayout.FLOOR,intensity,animate) : 0;
        double pulseTick=level==trackedLevel ? ARRIVAL.phase(now,partial) : 0;
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var vertices=buffers.getBuffer(type);
        var pose=event.getPoseStack().last().pose();
        LivingCore.draw(tick,pulseTick,strength,(x,y,z,rgb)->vertices.addVertex(pose,(float)(x-eye.x),(float)(y-eye.y),(float)(z-eye.z))
                .setColor(0xff000000|rgb));
        buffers.endBatch(type);
    }
    private CoreRenderer(){}
}
