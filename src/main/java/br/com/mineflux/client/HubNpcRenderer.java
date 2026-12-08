package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.entity.HubNpc;
import java.util.Locale;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class HubNpcRenderer extends HumanoidMobRenderer<HubNpc, HubNpcModel> {
    public HubNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new HubNpcModel(context.bakeLayer(HubNpcModel.LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(HubNpc npc) {
        return MineFlux.id("textures/entity/npc_" + npc.role().name().toLowerCase(Locale.ROOT) + ".png");
    }
}
