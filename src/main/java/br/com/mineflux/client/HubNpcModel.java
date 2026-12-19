package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.entity.HubNpc;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** UV Steve de 64 unidades lógicas, com PNG 128×128 e camadas externas reais. */
public class HubNpcModel extends HumanoidModel<HubNpc> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(MineFlux.id("hub_npc"), "main");

    public HubNpcModel(net.minecraft.client.model.geom.ModelPart root) { super(root); }

    private static void overlay(PartDefinition parent, String name, int u, int v,
                                float x,float y,float z,float w,float h,float d){
        CubeListBuilder cube=CubeListBuilder.create().texOffs(u,v);
        if(name.startsWith("left_")) cube.mirror();
        parent.addOrReplaceChild(name,cube.addBox(x,y,z,w,h,d,new CubeDeformation(.25F)),PartPose.ZERO);
    }

    public static LayerDefinition createBodyLayer(){
        MeshDefinition mesh=HumanoidModel.createMesh(CubeDeformation.NONE,0F);
        PartDefinition root=mesh.getRoot();
        // HumanoidModel padrão espelha membros; skins modernas têm UV independente.
        root.addOrReplaceChild("left_arm",CubeListBuilder.create().texOffs(32,48).mirror()
                .addBox(-1F,-2F,-2F,4F,12F,4F),PartPose.offset(5F,2F,0F));
        root.addOrReplaceChild("left_leg",CubeListBuilder.create().texOffs(16,48).mirror()
                .addBox(-2F,0F,-2F,4F,12F,4F),PartPose.offset(1.9F,12F,0F));
        // O hat já está na malha humanoide, com UV (32,0) e expansão .5.
        overlay(root.getChild("body"),"jacket",16,32,-4F,0F,-2F,8F,12F,4F);
        overlay(root.getChild("right_arm"),"right_sleeve",40,32,-3F,-2F,-2F,4F,12F,4F);
        overlay(root.getChild("left_arm"),"left_sleeve",48,48,-1F,-2F,-2F,4F,12F,4F);
        overlay(root.getChild("right_leg"),"right_trouser",0,32,-2F,0F,-2F,4F,12F,4F);
        overlay(root.getChild("left_leg"),"left_trouser",0,48,-2F,0F,-2F,4F,12F,4F);
        // As coordenadas UV continuam em 64 unidades; a resolução física é 2x.
        return LayerDefinition.create(mesh,64,64);
    }

    @Override
    public void setupAnim(HubNpc entity,float limbSwing,float limbSwingAmount,float ageInTicks,
                          float netHeadYaw,float headPitch){
        head.zRot=0F; body.zRot=0F; body.xRot=0F; body.yRot=0F; rightArm.zRot=0F; leftArm.zRot=0F;
        super.setupAnim(entity,limbSwing,limbSwingAmount,ageInTicks,netHeadYaw,headPitch);
        var role=entity.role();
        boolean moving=ImpactEffects.nexusMotion();
        float phase=moving?ageInTicks*.08F+role.ordinal()*1.1F:0;
        float breath=(float)Math.sin(phase)*.025F;
        body.xRot=breath*.25F;
        head.yRot=Math.clamp(head.yRot,-.70F,.70F);
        rightArm.xRot+=breath;leftArm.xRot-=breath;
        float greeting=(float)Math.sin(Math.PI*Math.clamp(attackTime,0F,1F));
        switch(role){
            case GUIDE,MERCHANT,OPERATOR -> rightArm.xRot-=greeting*.45F;
            case ENGINEER -> {rightArm.xRot-=greeting*.3F;leftArm.xRot-=greeting*.22F;}
            case CURATOR,PROGRESSION -> {head.xRot+=greeting*.14F;leftArm.xRot-=greeting*.25F;}
        }
        if(role==HubLayout.Role.GUIDE)rightArm.xRot-=.12F;
        else if(role==HubLayout.Role.ENGINEER){rightArm.xRot-=.22F;leftArm.xRot-=.15F;}
        // Role-specific idle motion follows head tracking and greetings.
        float idle=(float)Math.sin(phase*.55F);
        switch(role){
            case GUIDE -> head.zRot=idle*.035F;
            case MERCHANT -> rightArm.zRot+=idle*.035F;
            case ENGINEER -> leftArm.xRot+=idle*.065F;
            case CURATOR -> head.xRot+=idle*.035F;
            case OPERATOR -> rightArm.xRot+=idle*.045F;
            case PROGRESSION -> head.zRot=idle*.045F;
        }
        if(role==HubLayout.Role.MERCHANT)head.zRot+=idle*.022F;
        if(role==HubLayout.Role.OPERATOR)leftArm.zRot-=idle*.025F;
        // Perto do visitante vale a leitura do rosto. A uma curta distância aparecem
        // os gestos de ofício; sem pathfinding, pacotes ou mudanças na hitbox do NPC.
        var viewer=net.minecraft.client.Minecraft.getInstance().player;
        if(moving && viewer!=null && greeting<.01F){
            double dist=viewer.distanceToSqr(entity);
            if(dist>16 && dist<24*24){
                float work=br.com.mineflux.core.NexusWorkbeat.gesture(ageInTicks,role)
                        *(float)Math.clamp((dist-16)/20,0,1);
                switch(role){
                    case MERCHANT -> { rightArm.xRot-=.36F*work; rightArm.zRot+=.17F*work; }
                    case ENGINEER -> { rightArm.xRot-=.58F*work; leftArm.xRot-=.14F*work; }
                    case CURATOR -> { head.xRot+=.16F*work; leftArm.xRot-=.38F*work; rightArm.zRot-=.16F*work; }
                    case GUIDE -> { rightArm.zRot+=.15F*work; rightArm.xRot-=.24F*work; }
                    case OPERATOR -> { leftArm.xRot-=.33F*work; head.xRot+=.11F*work; }
                    case PROGRESSION -> { leftArm.zRot-=.2F*work; rightArm.xRot-=.32F*work; }
                }
            }
        }
        head.zRot=Math.clamp(head.zRot,-.045F,.045F);
        head.xRot=Math.clamp(head.xRot,-.45F,.45F);
        hat.copyFrom(head);
    }
}
