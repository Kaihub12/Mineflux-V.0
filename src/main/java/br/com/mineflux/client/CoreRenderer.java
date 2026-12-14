package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.LivingCore;
import br.com.mineflux.hub.HubManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class CoreRenderer {
    private static final AABB BOUNDS=new AABB(-15,HubLayout.FLOOR+5,-15,16,HubLayout.FLOOR+28,16);

    static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null || level.dimension()!=HubManager.HUB || !event.getFrustum().isVisible(BOUNDS))return;
        var eye=event.getCamera().getPosition();
        if(eye.distanceToSqr(.5,HubLayout.FLOOR+15.5,.5)>192*192 || !level.hasChunk(0,0))return;
        double tick=ImpactEffects.nexusMotion() && ImpactEffects.intensity()>0
                ? level.getGameTime()%LivingCore.PERIOD+event.getPartialTick().getGameTimeDeltaPartialTick(false) : 30;
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var vertices=buffers.getBuffer(type);
        var pose=event.getPoseStack().last().pose();
        LivingCore.draw(tick,(x,y,z,rgb)->vertices.addVertex(pose,(float)(x-eye.x),(float)(y-eye.y),(float)(z-eye.z))
                .setColor(0xff000000|rgb));
        buffers.endBatch(type);
    }
    private CoreRenderer(){}
}
