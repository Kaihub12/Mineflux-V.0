package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.entity.HubNpc;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Modelo próprio dos NPCs do HUB com visor, ombreiras e unidade dorsal Flux. */
public class HubNpcModel extends HumanoidModel<HubNpc> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(MineFlux.id("hub_npc"), "main");

    private final ModelPart fluxCell;

    public HubNpcModel(ModelPart root) {
        super(root);
        this.fluxCell = this.body.getChild("flux_cell");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("visor_frame",
                CubeListBuilder.create().texOffs(8, 10).addBox(-4.35F, -5.3F, -4.45F, 8.7F, 1.8F, 0.7F),
                PartPose.ZERO);
        head.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(16, 20).addBox(3.8F, -5.5F, -1.5F, 0.8F, 2.5F, 3.0F),
                PartPose.ZERO);
        head.addOrReplaceChild("ear_right",
                CubeListBuilder.create().texOffs(16, 20).addBox(-4.6F, -5.5F, -1.5F, 0.8F, 2.5F, 3.0F),
                PartPose.ZERO);
        head.addOrReplaceChild("antenna",
                CubeListBuilder.create().texOffs(22, 20).addBox(3.9F, -9.8F, -0.4F, 0.7F, 4.6F, 0.7F),
                PartPose.ZERO);

        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("shoulder_right",
                CubeListBuilder.create().texOffs(16, 20).addBox(-5.6F, -0.4F, -2.5F, 2.4F, 2.2F, 5.0F),
                PartPose.ZERO);
        body.addOrReplaceChild("shoulder_left",
                CubeListBuilder.create().texOffs(16, 20).addBox(3.2F, -0.4F, -2.5F, 2.4F, 2.2F, 5.0F),
                PartPose.ZERO);
        body.addOrReplaceChild("chest_badge",
                CubeListBuilder.create().texOffs(22, 22).addBox(-2.0F, 2.1F, -2.4F, 4.0F, 2.2F, 0.5F),
                PartPose.ZERO);
        body.addOrReplaceChild("flux_pack",
                CubeListBuilder.create().texOffs(16, 20).addBox(-3.0F, 1.2F, 2.0F, 6.0F, 8.0F, 2.4F),
                PartPose.ZERO);
        body.addOrReplaceChild("flux_cell",
                CubeListBuilder.create().texOffs(22, 22).addBox(-1.3F, 2.4F, 4.1F, 2.6F, 5.0F, 0.8F),
                PartPose.ZERO);

        head.addOrReplaceChild("guide_crest",CubeListBuilder.create().texOffs(22,20).addBox(-1.5F,-11F,-1F,3F,3F,2F),PartPose.ZERO);
        head.addOrReplaceChild("curator_crown",CubeListBuilder.create().texOffs(16,20).addBox(-4.7F,-9F,-4.7F,9.4F,1.5F,9.4F).texOffs(22,20).addBox(-.8F,-12F,-.8F,1.6F,3F,1.6F),PartPose.ZERO);
        head.addOrReplaceChild("operator_helmet",CubeListBuilder.create().texOffs(16,20).addBox(-4.6F,-9F,-4.6F,9.2F,2F,9.2F),PartPose.ZERO);
        body.addOrReplaceChild("engineer_tank",CubeListBuilder.create().texOffs(16,20).addBox(-4.2F,1F,2.5F,2F,9F,3F).addBox(2.2F,1F,2.5F,2F,9F,3F),PartPose.ZERO);
        body.addOrReplaceChild("merchant_satchel",CubeListBuilder.create().texOffs(16,20).addBox(3F,5F,-3F,3F,5F,5F),PartPose.ZERO);
        body.addOrReplaceChild("evolution_mantle",CubeListBuilder.create().texOffs(16,20).addBox(-5F,0F,2.5F,10F,11F,1F),PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(HubNpc entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        var role=entity.role();
        head.getChild("guide_crest").visible=role==HubLayout.Role.GUIDE;
        head.getChild("curator_crown").visible=role==HubLayout.Role.CURATOR;
        head.getChild("operator_helmet").visible=role==HubLayout.Role.OPERATOR;
        body.getChild("engineer_tank").visible=role==HubLayout.Role.ENGINEER;
        body.getChild("merchant_satchel").visible=role==HubLayout.Role.MERCHANT;
        body.getChild("evolution_mantle").visible=role==HubLayout.Role.PROGRESSION;
        float phase = ageInTicks * 0.08F + entity.role().ordinal() * 1.1F;
        float breath = (float) Math.sin(phase) * 0.04F;
        this.rightArm.xRot += breath;
        this.leftArm.xRot -= breath;
        this.fluxCell.y = (float) Math.sin(phase * 1.5F) * 0.35F;
        // A animação de swing já é sincronizada pelo NPC ao atender.
        float greeting=(float)Math.sin(Math.PI*Math.clamp(attackTime,0f,1f));
        switch(role){
            case GUIDE,MERCHANT,OPERATOR -> rightArm.xRot-=greeting*.45F;
            case ENGINEER -> {rightArm.xRot-=greeting*.3F;leftArm.xRot-=greeting*.22F;}
            case CURATOR,PROGRESSION -> {head.xRot+=greeting*.14F;leftArm.xRot-=greeting*.25F;}
        }
        if (entity.role() == HubLayout.Role.GUIDE) {
            this.rightArm.xRot -= 0.12F;
        } else if (entity.role() == HubLayout.Role.ENGINEER) {
            this.rightArm.xRot -= 0.22F;
            this.leftArm.xRot -= 0.15F;
        }
    }
}
