package br.com.mineflux.client;

import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.GauntletAppearance;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.InfinityNet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Projeção de terceira pessoa presa à mão oposta à dominante; não ocupa slot nem cria entidade. */
public final class GauntletLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private static final Map<UUID,GauntletAppearance> VIEWS=new HashMap<>();
    private static ClientLevel world;

    private GauntletLayer(PlayerRenderer renderer){super(renderer);}
    static void register(EntityRenderersEvent.AddLayers event){
        for(var skin:event.getSkins()){
            if(event.getSkin(skin) instanceof PlayerRenderer renderer)renderer.addLayer(new GauntletLayer(renderer));
        }
    }
    static void reset(){VIEWS.clear();world=null;}
    static void unload(LevelEvent.Unload event){
        if(event.getLevel() instanceof ClientLevel unloaded && unloaded==world)reset();
    }
    static void leave(EntityLeaveLevelEvent event){
        // O evento também ocorre no servidor integrado. Nunca tocar no mapa do render a partir dele.
        if(event.getLevel().isClientSide() && event.getLevel()==world && event.getEntity() instanceof AbstractClientPlayer actor)
            VIEWS.remove(actor.getUUID());
    }
    public static void receive(InfinityNet.Appearance msg){
        var level=Minecraft.getInstance().level;
        if(level==null || !level.dimension().location().equals(msg.dimension()))return;
        if(level!=world){VIEWS.clear();world=level;}
        if(msg.stage()<0 || msg.stage()>6 || msg.age()<0 || msg.age()>=ArsenalMotion.LENGTH)return;
        VIEWS.put(msg.player(),new GauntletAppearance(msg.stage(),msg.armed(),msg.gesture(),level.getGameTime()-msg.age()));
    }

    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer actor,
            float limbSwing,float limbSwingAmount,float partial,float age,float headYaw,float headPitch){
        var mc=Minecraft.getInstance();
        if(world==null || actor.level()!=world || actor.isInvisible() || actor.isSpectator() || !actor.isAlive()
                || !actor.getOffhandItem().isEmpty() || actor.isUsingItem() || mc.getCameraEntity()==null)return;
        double distance=mc.getCameraEntity().distanceToSqr(actor);
        if(distance>32*32)return;
        var view=VIEWS.get(actor.getUUID());
        if(view==null)return;
        long now=world.getGameTime();
        boolean twoHands=ImpactEffects.twoHandView() && TwoHandView.advanced(actor.getMainHandItem());
        // Only the owner confirms a newly seated stone. No unlock inventory goes to observers.
        boolean local=actor==mc.player;
        boolean seating=local && ImpactEffects.nexusMotion() && GloveEnergy.seating();
        if(!seating && !view.visible(now,world.dimension().equals(MineManager.MINES),twoHands))return;
        int active=view.activeGesture(now);
        var arm=actor.getMainArm().getOpposite();
        int side=arm==HumanoidArm.LEFT?1:-1;
        pose.pushPose();
        try{
            // Rotação real do braço (caminhar, mirar, agachar); não prender ao espaço da câmera.
            getParentModel().translateToHand(arm,pose);
            pose.translate(side/16f,7.3f/16f,0);
            pose.mulPose(Axis.YP.rotationDegrees(side*72));
            pose.scale(side*.44f,.35f,.75f);
            // O lado espelhado inverte o winding, por isso somente sua malha usa material sem cull.
            // The owner keeps the full lattice in F5. A nearby observer gets only the
            // two moving facets at the casting socket; no echo of private loadout, sound or unlock.
            ArsenalMotion.Draw rig;
            if(local && distance<=16*16)rig=GloveEnergy.layerRig(pose,buffers,light,side<0,partial);
            else if(!local && active!=0 && distance<=8*8)
                rig=GloveEnergy.witness(pose,buffers,light,side<0,active,view.elapsed(now)+partial,GemTrace.limit(mc));
            else rig=new Articulated(pose,buffers,light,side<0);
            if((active==0 && !seating) || distance>16*16){
                // Um único modelo baked, no lugar de 14 peças a cada jogador ocioso no Nexus.
                rig.part(view.stage());
            }else{
                ArsenalMotion.glove(rig,view.stage(),0,active,view.elapsed(now)+partial,now+partial,false,ImpactEffects.nexusMotion());
            }
        }finally{pose.popPose();}
    }
}
