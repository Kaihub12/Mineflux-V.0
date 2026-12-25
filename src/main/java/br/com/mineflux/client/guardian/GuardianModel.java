package br.com.mineflux.client.guardian;

import br.com.mineflux.MineFlux;
import br.com.mineflux.guardian.GuardianEntity;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Six separately baked solid model trees; only the confirmed entity type is drawn. */
public final class GuardianModel extends HierarchicalModel<GuardianEntity> {
    private static final int COUNT=6;
    private final ModelPart[] roots=new ModelPart[COUNT];
    private final ModelPart[][] joints=new ModelPart[COUNT][];
    private final BooleanSupplier allowMotion;
    private final WeakHashMap<GuardianEntity,Age> ages=new WeakHashMap<>();
    private int active=0;
    private record Age(int phase,int stage,int tell,int tick,float seen){}

    public static int index(int gem){ return gem>=0&&gem<COUNT?gem:0; }
    public static ModelLayerLocation layer(int gem){
        return new ModelLayerLocation(MineFlux.id("guardian/"+GuardianGeometry.NAMES[index(gem)]),"main");
    }
    public static LayerDefinition createLayer(int gem) {
        MeshDefinition mesh=new MeshDefinition();
        var root=mesh.getRoot();
        for(var part:GuardianGeometry.parts(index(gem))){
            var cuboids=CubeListBuilder.create();
            for(var box:part.boxes()) cuboids.texOffs(box.u(),box.v())
                    .addBox(box.x(),box.y(),box.z(),box.w(),box.h(),box.d());
            root.addOrReplaceChild(part.name(),cuboids,PartPose.offset(part.x(),part.y(),part.z()));
        }
        return LayerDefinition.create(mesh,GuardianGeometry.ATLAS,GuardianGeometry.ATLAS);
    }

    public GuardianModel(EntityRendererProvider.Context context,BooleanSupplier allowMotion){
        this.allowMotion=allowMotion;
        for(int i=0;i<COUNT;i++){
            roots[i]=context.bakeLayer(layer(i));
            var parts=GuardianGeometry.parts(i);
            joints[i]=new ModelPart[parts.length];
            for(int j=0;j<parts.length;j++)joints[i][j]=roots[i].getChild(parts[j].name());
        }
    }

    @Override public ModelPart root(){return roots[active];}

    @Override public void setupAnim(GuardianEntity entity,float limbSwing,float limbSwingAmount,
                                    float ageInTicks,float netHeadYaw,float headPitch){
        active=index(entity.gemOrdinal());
        var parts=GuardianGeometry.parts(active);
        int phase=entity.phase(),stage=entity.stage(),tell=entity.tell(),tick=entity.phaseAge();
        var previous=ages.get(entity);
        if(previous==null||phase!=previous.phase()||stage!=previous.stage()
                ||tell!=previous.tell()||tick!=previous.tick()){
            previous=new Age(phase,stage,tell,tick,ageInTicks);
            ages.put(entity,previous);
        }
        // Smooth within a five-tick authoritative sample only; never cross a new phase.
        float age=Math.min(Math.max(0,entity.phaseDuration()),Math.max(0,tick)
                +Math.clamp(ageInTicks-previous.seen(),0f,4f));
        boolean move=allowMotion.getAsBoolean();
        var state=AscensionSilhouette.state(entity.cueX(),entity.cueZ(),entity.beat(),
                entity.gemOrdinal(),phase,stage,tell);
        float settle=1f;
        if(state!=AscensionSilhouette.State.LEGACY){
            var mc=net.minecraft.client.Minecraft.getInstance();
            var camera=mc.getCameraEntity();
            boolean animate=AscensionSilhouette.moving(move,
                    mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL,
                    camera!=null&&camera.level()==entity.level()?camera.distanceToSqr(entity):Double.POSITIVE_INFINITY);
            settle=AscensionSilhouette.settle(state,phase,age,animate);
        }
        for(int i=0;i<parts.length;i++){
            var joint=joints[active][i];
            joint.resetPose();
            var a=state==AscensionSilhouette.State.LEGACY
                    ?GuardianPose.angles(active,parts[i].name(),phase,tell,stage,age,entity.phaseDuration(),move)
                    :AscensionSilhouette.angles(state,active,parts[i].name(),settle);
            joint.xRot=a.x();joint.yRot=a.y();joint.zRot=a.z();
        }
    }
}
