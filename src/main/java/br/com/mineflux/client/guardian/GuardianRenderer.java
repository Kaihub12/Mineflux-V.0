package br.com.mineflux.client.guardian;

import br.com.mineflux.MineFlux;
import br.com.mineflux.guardian.GuardianEntity;
import java.util.function.BooleanSupplier;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Actual entity renderer. World cues are separate so entity frustum culling cannot hide them. */
public final class GuardianRenderer extends MobRenderer<GuardianEntity,GuardianModel> {
    private static final ResourceLocation[] TEXTURES=new ResourceLocation[6];
    static {
        for(int i=0;i<TEXTURES.length;i++)TEXTURES[i]=MineFlux.id(
                "textures/entity/guardian/"+GuardianGeometry.NAMES[i]+".png");
    }
    public GuardianRenderer(EntityRendererProvider.Context context,BooleanSupplier motion){
        super(context,new GuardianModel(context,motion),.39F);
    }
    @Override public ResourceLocation getTextureLocation(GuardianEntity entity){
        return TEXTURES[GuardianModel.index(entity.gemOrdinal())];
    }
}
