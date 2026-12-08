package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.Gear;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import br.com.mineflux.registry.ModContent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    private static final String CATEGORY = "key.categories.mineflux";
    private static final KeyMapping HUB_KEY =
            new KeyMapping("key.mineflux.hub", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    private static final KeyMapping MENU_KEY =
            new KeyMapping("key.mineflux.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);

    private static final KeyMapping ROUND_KEY =
            new KeyMapping("key.mineflux.round", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                ItemProperties.register(ModContent.gearItem(Gear.PLASMA), MineFlux.id("rotor"),
                        (stack, level, entity, seed) -> level == null ? 0F : ((level.getGameTime() / 2) % 4) / 4F)));
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(HUB_KEY);
            e.register(MENU_KEY);
            e.register(ROUND_KEY);
        });
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(HubNpcModel.LAYER, HubNpcModel::createBodyLayer));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(ModContent.HUB_NPC.get(), HubNpcRenderer::new));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(MineFlux.id("hud"), Hud::render));
        NeoForge.EVENT_BUS.addListener(ClientSetup::onTick);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientHandlers.disconnect());
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ClientHandlers.openRoundWhenReady(mc);
        while (HUB_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Network.Action(HubLayout.Sector.PLAZA.ordinal()));
        }
        while (ROUND_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Network.Action(ServerActions.SHOW_ROUND));
        }
        while (MENU_KEY.consumeClick()) {
            mc.setScreen(new MenuScreen(HubLayout.Role.GUIDE));
        }
    }

    private ClientSetup() {}
}
