package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MindFlight;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.registry.ModContent;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import java.lang.ref.WeakReference;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Projeções locais sem entidades. O cliente não determina impactos. */
public final class MindProjection {
    private static InfinityNet.Flight flight;
    private static ItemStack[] echoes;
    private static long beat,started;
    private static WeakReference<ClientLevel> world=new WeakReference<>(null);

    public static void reset(){flight=null;echoes=null;world.clear();}
    public static void receive(InfinityNet.Flight msg){
        var level=Minecraft.getInstance().level;
        if(level==null||msg.tools().isEmpty()){reset();return;}
        long now=level.getGameTime();
        if(world.get()!=level || now<beat || flight==null || !flight.round().equals(msg.round()) || !flight.tools().equals(msg.tools())
                || now-beat>MindFlight.PERIOD+5){
            started=now;world=new WeakReference<>(level);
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
                && mc.level==world.get() && mc.level.getGameTime()>=beat && mc.level.getGameTime()-beat<MindFlight.PERIOD+5
                && mc.player.isAlive() && !mc.player.isSpectator()
                && ClientHandlers.mining!=null && ClientHandlers.mining.round().active()
                && flight.round().equals(ClientHandlers.mining.round().id());
    }
    private record EchoFrame(Vec3 center,Vec3 forward,Vec3 side,Vec3 wrist,double age,double fromBeat,boolean motion){
        Vec3 position(int i,double dive){
            double a=(i-(echoes.length-1)*.5)*.64+.18*Math.sin(age*.07);
            Vec3 spot=center.add(0,1.55+.17*Math.sin(age*.14+i),0)
                    .add(forward.scale(1.72*Math.cos(a))).add(side.scale(1.72*Math.sin(a)));
            if(i<flight.targets().size())spot=spot.lerp(Vec3.atCenterOf(flight.targets().get(i)).add(0,.83,0),dive);
            return motion?wrist.lerp(spot,Math.clamp(age/5,0,1)):spot;
        }
        double dive(int i){return i>=flight.targets().size()?0:motion?MindFlight.dive(fromBeat):.75;}
    }
    private static EchoFrame frame(RenderLevelStageEvent e,double tick,float partial){
        var p=Minecraft.getInstance().player;
        var forward=Vec3.directionFromRotation(0,p.getYRot());
        boolean motion=ImpactEffects.nexusMotion();
        return new EchoFrame(p.getPosition(partial),forward,forward.cross(new Vec3(0,1,0)),GemTrace.wrist(e.getCamera()),
                motion?tick-started:0,tick-beat,motion);
    }
    /**
     * Somente depois de um recibo real. A mera previsão de alvo do Flight não comprova
     * uma quebra. Se houve replanejamento desde a confirmação, não invente um vínculo.
     */
    static InfinityNet.Flight planFor(InfinityNet.Trace hit){
        return hit.delay()==0 && hit.gem()==br.com.mineflux.core.Infinity.MIND && active()
                && flight.round().equals(hit.round()) && flight.targets().contains(hit.pos())?flight:null;
    }
    static Vec3 contactSource(RenderLevelStageEvent e,InfinityNet.Trace hit,long confirmedAt,InfinityNet.Flight original){
        // A identidade (não igualdade estrutural) impede ligar o impacto a um novo
        // plano, mesmo quando ambos chegam no mesmo tick com as mesmas coordenadas.
        if(original==null || original!=flight || !active() || beat>confirmedAt ||
                Minecraft.getInstance().level.getGameTime()-confirmedAt>1)return null;
        int i=flight.targets().indexOf(hit.pos());
        if(i<0 || i>=echoes.length)return null;
        // Registra a posição do eco neste plano, e não a posição de outro
        // personagem ou de um alvo avaliado por raycast no cliente.
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var f=frame(e,confirmedAt+partial,partial);
        return f.position(i,f.dive(i));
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
        var f=frame(event,tick,partial);
        for(int i=0;i<echoes.length;i++){
            double dive=f.dive(i);
            Vec3 spot=f.position(i,dive);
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
        // As linhas e a poeira contínuas foram substituídas pelo foco dourado de
        // StoneReceipt: só aparece no bloco realmente extraído, sob a cota de GemTrace.
    }
    private MindProjection(){}
}
