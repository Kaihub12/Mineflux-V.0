package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.ActivePower;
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
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    private static final String CATEGORY = "key.categories.mineflux";
    private static final KeyMapping DUO=new KeyMapping("key.mineflux.duo",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_K,CATEGORY);
    static net.minecraft.network.chat.Component duoKey(){return DUO.getTranslatedKeyMessage();}
    private static final KeyMapping INFINITY_MENU=new KeyMapping("key.mineflux.infinity",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_J,CATEGORY);
    private static final KeyMapping INFINITY_CAST=new KeyMapping("key.mineflux.cast",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_X,CATEGORY);
    private static final KeyMapping INFINITY_TECH=new KeyMapping("key.mineflux.infinity_tech",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_Z,CATEGORY);
    static net.minecraft.network.chat.Component infinityTechKey(){return INFINITY_TECH.getTranslatedKeyMessage();}
    static boolean infinityTechBound(){return !INFINITY_TECH.isUnbound();}
    static boolean infinityCastBound(){return !INFINITY_CAST.isUnbound();}
    static net.minecraft.network.chat.Component infinityKey(){return INFINITY_CAST.getTranslatedKeyMessage();}
    private static final KeyMapping HUB_KEY =
            new KeyMapping("key.mineflux.hub", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    private static final KeyMapping MENU_KEY =
            new KeyMapping("key.mineflux.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);

    private static final KeyMapping ROUND_KEY =
            new KeyMapping("key.mineflux.round", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    static final KeyMapping TOOL_POWER_KEY =
            new KeyMapping("key.mineflux.survey", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    static final KeyMapping CARD_POWER_KEY =
            new KeyMapping("key.mineflux.card_power", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping CARD_INVENTORY_KEY =
            new KeyMapping("key.mineflux.card_inventory",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_C,CATEGORY);
    static final KeyMapping FRENZY_KEY =
            new KeyMapping("key.mineflux.frenzy",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_G,CATEGORY);

    static net.minecraft.network.chat.Component hubKey() { return HUB_KEY.getTranslatedKeyMessage(); }
    static net.minecraft.network.chat.Component menuKey() { return MENU_KEY.getTranslatedKeyMessage(); }
    static net.minecraft.network.chat.Component roundKey() { return ROUND_KEY.getTranslatedKeyMessage(); }
    static net.minecraft.network.chat.Component cardPowerKey() { return CARD_POWER_KEY.getTranslatedKeyMessage(); }

    // O HUD não deve exibir uma tecla desligada como se fosse um atalho utilizável.
    static java.util.List<KeyMapping> guideNavigationKeys() {
        return java.util.List.of(MENU_KEY,HUB_KEY,ROUND_KEY,CARD_INVENTORY_KEY,CARD_POWER_KEY,TOOL_POWER_KEY,DUO);
    }
    static boolean extractionKeyBound() { return !HUB_KEY.isUnbound(); }
    static boolean menuKeyBound() { return !MENU_KEY.isUnbound(); }
    static boolean receiptKeyBound() { return !ROUND_KEY.isUnbound(); }

    public static void init(IEventBus modBus) {
        SanctuaryPresentation.init(modBus);
        br.com.mineflux.client.hologram.GauntletProjectionRenderer.init(ImpactEffects::nexusMotion, ImpactEffects::intensity);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                ItemProperties.register(ModContent.gearItem(Gear.QUANTUM), MineFlux.id("animation"),
                        (stack, level, entity, seed) -> QuantumAnimation.value(stack, entity))));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            for (Gear gear : new Gear[]{Gear.INDUSTRIAL, Gear.CRYSTAL, Gear.VOLCANIC, Gear.PLASMA, Gear.ABYSSAL})
                ItemProperties.register(ModContent.gearItem(gear), MineFlux.id("animation"),
                        (stack, level, entity, seed) -> GearAnimation.value(stack, entity));
        }));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() ->
                ItemProperties.register(ModContent.CARD_PROJECTION.get(), MineFlux.id("face"),
                        (stack, level, entity, seed) -> stack.getOrDefault(
                                net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                                new net.minecraft.world.item.component.CustomModelData(0)).value())));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            ItemProperties.register(ModContent.PORTAL_PROJECTION.get(), MineFlux.id("portal"),
                    (stack, level, entity, seed) -> stack.getOrDefault(
                            net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                            new net.minecraft.world.item.component.CustomModelData(0)).value());
            ItemProperties.register(ModContent.FRAGMENT_PROJECTION.get(), MineFlux.id("fragment"),
                    (stack, level, entity, seed) -> stack.getOrDefault(
                            net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                            new net.minecraft.world.item.component.CustomModelData(0)).value());
        }));
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,
                (net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
                    if (!e.getLevel().isClientSide() || e.getLevel().dimension() != br.com.mineflux.hub.HubManager.HUB
                            || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
                    var pos = e.getPos();
                    int slot = HubLayout.cardStandSlot(pos.getX(), pos.getY(), pos.getZ());
                    if (slot >= 0) CardWall.click(slot);
                });
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new IClientItemExtensions(){
            @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,net.minecraft.world.InteractionHand hand,ItemStack stack){
                if(hand==net.minecraft.world.InteractionHand.MAIN_HAND&&entity.getOffhandItem().isEmpty())
                    return net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
                return null;
            }
        },ModContent.gearItem(Gear.PLASMA),ModContent.gearItem(Gear.ABYSSAL),ModContent.gearItem(Gear.QUANTUM)));
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(INFINITY_MENU);
            e.register(INFINITY_CAST);
            e.register(INFINITY_TECH);
            e.register(HUB_KEY);
            e.register(DUO);
            e.register(MENU_KEY);
            e.register(ROUND_KEY);
            e.register(TOOL_POWER_KEY);
            e.register(CARD_POWER_KEY);
            e.register(CARD_INVENTORY_KEY);
            e.register(FRENZY_KEY);
        });
        modBus.addListener((EntityRenderersEvent.AddLayers e)->GauntletLayer.register(e));
        NeoForge.EVENT_BUS.addListener(GauntletLayer::leave);
        NeoForge.EVENT_BUS.addListener(GauntletLayer::unload);
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(HubNpcModel.LAYER, HubNpcModel::createBodyLayer));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(ModContent.HUB_NPC.get(), HubNpcRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e)->{
            for(int i=0;i<6;i++){
                final int gem=i;
                e.registerLayerDefinition(br.com.mineflux.client.guardian.GuardianModel.layer(gem),
                        ()->br.com.mineflux.client.guardian.GuardianModel.createLayer(gem));
            }
        });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e)->
                e.registerEntityRenderer(ModContent.GUARDIAN.get(),context->
                        new br.com.mineflux.client.guardian.GuardianRenderer(
                                context,ImpactEffects::nexusMotion)));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerBelow(VanillaGuiLayers.SCOREBOARD_SIDEBAR,MineFlux.id("hud"),Hud::render));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof net.minecraft.client.gui.screens.TitleScreen screen)
                e.addListener(new FluxButton(6,6,116,20,
                    net.minecraft.network.chat.Component.translatable("performance.mineflux.title"),
                    b -> Minecraft.getInstance().setScreen(new PerformanceScreen(screen))));
        });
        NeoForge.EVENT_BUS.addListener(ImpactEffects::camera);
        NeoForge.EVENT_BUS.addListener(CoreRenderer::render);
        NeoForge.EVENT_BUS.addListener(FoundryRenderer::render);
        NeoForge.EVENT_BUS.addListener(FoundryRenderer::hand);
        NeoForge.EVENT_BUS.addListener(MindProjection::render);
        NeoForge.EVENT_BUS.addListener(GemTrace::render);
        NeoForge.EVENT_BUS.addListener(ResonanceView::render);
        NeoForge.EVENT_BUS.addListener(br.com.mineflux.client.guardian.GuardianCueView::render);
        NeoForge.EVENT_BUS.addListener(br.com.mineflux.client.trial.TrialWorldCues::render);
        NeoForge.EVENT_BUS.addListener(br.com.mineflux.client.ascension.AscensionClient::render);
        NeoForge.EVENT_BUS.addListener(InfinityScreen::hand);
        NeoForge.EVENT_BUS.addListener(TwoHandView::render);
        NeoForge.EVENT_BUS.addListener(ClientSetup::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(ClientSetup::onTick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> QaPhotoTour.tick());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.Key e) -> {if(e.getAction()==GLFW.GLFW_PRESS)QaPhotoTour.userInput();});
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseButton.Pre e) -> {if(e.getAction()==GLFW.GLFW_PRESS)QaPhotoTour.userInput();});
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent e) -> QaPhotoTour.userInput());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> QaPhotoTour.frame());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> QaPhotoTour.interrupt());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> { GauntletLayer.reset();DuoScreen.reset();FoundryRenderer.reset();ResonanceView.reset();GemTrace.reset();MindProjection.reset();InfinityScreen.reset();ClientHandlers.disconnect();br.com.mineflux.client.guardian.GuardianCueView.reset();br.com.mineflux.client.trial.TrialWorldCues.reset();br.com.mineflux.client.ascension.AscensionClient.reset(); });
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        MineFluxUpdater.tick(mc);
        br.com.mineflux.client.guardian.GuardianCueView.tick(mc,ImpactEffects::sounds);
        br.com.mineflux.client.trial.TrialWorldCues.tick(mc,ImpactEffects.nexusMotion(),ImpactEffects.sounds());
        br.com.mineflux.client.ascension.AscensionClient.tick(mc);
        // Process every simulation tick, not just drawn frames (e.g. a 12-FPS machine).
        if(GloveEnergy.active())GloveEnergy.maintain(mc,GemTrace.limit(mc));
        CastFieldView.tick(mc);
        SnapCastView.tick(mc);
        ImpactEffects.tick();
        ImpactEffects.dockPulse(mc);
        CardWall.tick(mc);
        NexusLiving.tick(mc);
        CoreRenderer.tick(mc);
        FluxAtmosphere.tick(mc);
        Hud.tickTutorial(mc);
        if (mc.player == null) return;
        // Reuse the user's already-remappable technique and exit keys only in this mode.
        if(br.com.mineflux.client.ascension.AscensionClient.view(mc)!=null){
            while(INFINITY_TECH.consumeClick())if(mc.screen==null)br.com.mineflux.client.ascension.AscensionClient.cycle();
            while(HUB_KEY.consumeClick())if(mc.screen==null)br.com.mineflux.client.ascension.AscensionClient.cancel();
            for(var key:java.util.List.of(DUO,INFINITY_MENU,INFINITY_CAST,TOOL_POWER_KEY,CARD_POWER_KEY,CARD_INVENTORY_KEY,FRENZY_KEY,ROUND_KEY,MENU_KEY))
                while(key.consumeClick()){};
            return;
        }
        // Trial admission/credit are server-owned. Do not surface unrelated mine actions here.
        if(mc.level!=null&&mc.level.dimension().equals(br.com.mineflux.trial.world.TrialWorld.DIMENSION)){
            while(HUB_KEY.consumeClick())if(mc.screen==null)PacketDistributor.sendToServer(new br.com.mineflux.net.TrialNet.Exit());
            while(MENU_KEY.consumeClick())if(mc.screen==null)mc.setScreen(new MenuScreen(HubLayout.Role.GUIDE));
            for(var key:java.util.List.of(DUO,INFINITY_MENU,INFINITY_TECH,INFINITY_CAST,TOOL_POWER_KEY,CARD_POWER_KEY,CARD_INVENTORY_KEY,FRENZY_KEY,ROUND_KEY))
                while(key.consumeClick()){};
            return;
        }
        ClientHandlers.openRoundWhenReady(mc);
        while(DUO.consumeClick())if(mc.screen==null && mc.level!=null && mc.level.dimension()==br.com.mineflux.hub.HubManager.HUB)mc.setScreen(new DuoScreen());
        while(INFINITY_MENU.consumeClick())if(mc.screen==null)InfinityScreen.request(0);
        while(INFINITY_TECH.consumeClick())if(mc.screen==null)InfinityScreen.request(11);
        while(INFINITY_CAST.consumeClick())if(mc.screen==null)InfinityScreen.request(mc.player.isShiftKeyDown()?8:7);
        while (TOOL_POWER_KEY.consumeClick()) tryPower(mc, ServerActions.TOOL_POWER);
        while (CARD_POWER_KEY.consumeClick()) tryPower(mc, ServerActions.CARD_POWER);
        while(CARD_INVENTORY_KEY.consumeClick()){
            if(mc.screen==null)PacketDistributor.sendToServer(new br.com.mineflux.net.Curator.Open());
        }
        while(FRENZY_KEY.consumeClick()){
            var state=ClientHandlers.mining;var frenzy=ClientHandlers.frenzy;
            if(mc.screen==null&&state!=null&&state.round().active()&&frenzy!=null&&frenzy.round().equals(state.round().id()))
                PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.FRENZY,state.round().id(),state.tier()));
        }
        tickFrenzyVisual(mc);
        while (HUB_KEY.consumeClick()) {
            if (mc.screen instanceof IronPulseScreen) continue;
            if (ExtractionScreen.inMines(mc)) {
                if (mc.screen == null || mc.screen instanceof MenuScreen || mc.screen instanceof RoundScreen)
                    ExtractionScreen.open(mc);
            } else {
                PacketDistributor.sendToServer(new Network.Action(HubLayout.Sector.PLAZA.ordinal()));
            }
        }
        while (ROUND_KEY.consumeClick()) {
            if (!(mc.screen instanceof ExtractionScreen) && !(mc.screen instanceof IronPulseScreen))
                PacketDistributor.sendToServer(new Network.Action(ServerActions.SHOW_ROUND));
        }
        while (MENU_KEY.consumeClick()) {
            if (!(mc.screen instanceof ExtractionScreen) && !(mc.screen instanceof IronPulseScreen))
                mc.setScreen(new MenuScreen(HubLayout.Role.GUIDE));
        }
    }

    private static void onBreakSpeed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed event){
        var player=event.getEntity();var state=ClientHandlers.frenzy;var round=ClientHandlers.mining;
        if(player==Minecraft.getInstance().player&&player.level().dimension()==br.com.mineflux.mine.MineManager.MINES
                &&state!=null&&round!=null&&round.round().active()&&state.round().equals(round.round().id())
                &&state.activeUntil()>player.level().getGameTime())event.setNewSpeed(event.getNewSpeed()*br.com.mineflux.core.Balance.FRENZY_SPEED);
        if(player==Minecraft.getInstance().player&&player.level().dimension()==br.com.mineflux.mine.MineManager.MINES)
            event.setNewSpeed(event.getNewSpeed()*br.com.mineflux.core.Balance.BREAK_SPEED_SCALE);
        if(player==Minecraft.getInstance().player&&player.level().dimension()==br.com.mineflux.mine.MineManager.MINES
                &&round!=null&&round.round().active()&&round.dynamicPhase()==br.com.mineflux.core.MineDynamics.Phase.ACTIVE.ordinal()){
            var pos=event.getPosition().orElse(null);
            if(pos!=null){
                int origin=Math.floorDiv(pos.getX()+br.com.mineflux.core.MineLayout.SPACING/2,br.com.mineflux.core.MineLayout.SPACING)*br.com.mineflux.core.MineLayout.SPACING;
                if(pos.getY()<=br.com.mineflux.core.MineLayout.FLOOR&&pos.getY()>br.com.mineflux.core.MineLayout.FLOOR-br.com.mineflux.core.MineLayout.DEPTH
                        &&br.com.mineflux.core.MineDynamics.zoneAt(pos.getX()-origin,pos.getZ())==round.dynamicZone())
                    event.setNewSpeed(event.getNewSpeed()*(float)br.com.mineflux.core.MineTheme.of(br.com.mineflux.core.MineLayout.Mine.byId(round.round().mine())).multiplier);
            }
        }
    }

    private static void tickFrenzyVisual(Minecraft mc){
        if(mc.player==null||mc.level==null||mc.player.tickCount%2!=0||ImpactEffects.intensity()==0
                ||mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL)return;
        var state=ClientHandlers.frenzy;var round=ClientHandlers.mining;
        if(state==null||round==null||!round.round().active()||!state.round().equals(round.round().id())
                ||state.activeUntil()<=mc.level.getGameTime())return;
        var player=mc.player;var hand=player.getEyePosition().add(player.getLookAngle().scale(.48));
        double spread=.12;
        mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                hand.x+(player.getRandom().nextDouble()-.5)*spread,hand.y+(player.getRandom().nextDouble()-.5)*spread,
                hand.z+(player.getRandom().nextDouble()-.5)*spread,0,.015,0);
        if(player.tickCount%8==0)mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                hand.x,hand.y,hand.z,0,.025,0);
    }

    private static void tryPower(Minecraft mc, int action) {
        var state = ClientHandlers.mining;
        var powers = ClientHandlers.powers;
        if (mc.screen != null || !ExtractionScreen.inMines(mc) || mc.player == null || !mc.player.isAlive()
                || mc.player.isCreative() || mc.player.isSpectator()
                || state == null || powers == null || !state.round().active()
                || !state.round().id().equals(powers.round())) return;
        ActivePower power = action == ServerActions.TOOL_POWER ? powers.tool() : powers.card();
        if (power != ActivePower.NONE) {
            PacketDistributor.sendToServer(new Network.RoundAction(action, powers.round(), state.tier()));
        }
    }

    private ClientSetup() {}
}
