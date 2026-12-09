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
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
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
    private static boolean startupNotesShown;
    private static final String CATEGORY = "key.categories.mineflux";
    private static final KeyMapping HUB_KEY =
            new KeyMapping("key.mineflux.hub", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    private static final KeyMapping MENU_KEY =
            new KeyMapping("key.mineflux.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);

    private static final KeyMapping ROUND_KEY =
            new KeyMapping("key.mineflux.round", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    static net.minecraft.network.chat.Component hubKey() { return HUB_KEY.getTranslatedKeyMessage(); }
    static net.minecraft.network.chat.Component menuKey() { return MENU_KEY.getTranslatedKeyMessage(); }
    static net.minecraft.network.chat.Component roundKey() { return ROUND_KEY.getTranslatedKeyMessage(); }

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                ItemProperties.register(ModContent.gearItem(Gear.PLASMA), MineFlux.id("rotor"),
                        (stack, level, entity, seed) -> level == null ? 0F : ((level.getGameTime() / 2) % 4) / 4F)));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() ->
                ItemProperties.register(ModContent.CARD_PROJECTION.get(), MineFlux.id("face"),
                        (stack, level, entity, seed) -> stack.getOrDefault(
                                net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                                new net.minecraft.world.item.component.CustomModelData(0)).value())));
        modBus.addListener(ClientSetup::registerToolAnimation);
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

    private static void registerToolAnimation(RegisterClientExtensionsEvent event) {
        var animation = new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partialTick, float equipProgress, float swingProgress) {
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                float swing = Math.clamp(swingProgress, 0, 1);
                float down = Math.min(swing / 0.44F, 1);
                float recovery = Math.max((swing - 0.44F) / 0.56F, 0);
                float strike = (float) (Mth.smoothstep(down) * (1 - Mth.smoothstep(recovery)));
                pose.translate(side * (0.45F - 0.10F * strike),
                        -0.49F - 0.6F * equipProgress - 0.08F * strike, -0.88F - 0.15F * strike);
                pose.mulPose(Axis.YP.rotationDegrees(side * 30F));
                pose.mulPose(Axis.XP.rotationDegrees(27F * strike));
                pose.mulPose(Axis.ZP.rotationDegrees(side * -8F * strike));
                pose.scale(0.75F, 0.75F, 0.75F);
                return true;
            }
        };
        for (Gear gear : Gear.values()) event.registerItem(animation, ModContent.gearItem(gear));
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!startupNotesShown && (mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen
                || (mc.player != null && mc.screen == null))) {
            startupNotesShown = true;
            mc.setScreen(new GuideScreen(mc.screen, false));
            return;
        }
        CardWall.tick(mc);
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
