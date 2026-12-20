package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.RoundViewRequest;
import br.com.mineflux.core.ProgressionPace;
import br.com.mineflux.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;

/** Pontos de entrada dos pacotes. Só é executado no cliente. */
public final class ClientHandlers {
    static final ProgressionPace pace = new ProgressionPace();
    static long coins;
    static int unlocked;
    static int level=1;
    static long experience;
    static long nextExperience=100;
    static int skillPoints;
    static Network.MineState mining;
    static br.com.mineflux.net.ComboState combo;
    static br.com.mineflux.net.FrenzyState frenzy;
    static br.com.mineflux.net.PowerState powers;
    public static void powers(br.com.mineflux.net.PowerState state) {
        QuantumAnimation.powerState(powers, state);
        powers = state;
    }
    public static void combo(br.com.mineflux.net.ComboState state) { combo = state; }
    public static void frenzy(br.com.mineflux.net.FrenzyState state) { frenzy=state; }
    static Network.ProgressionView progression;
    private static RoundViewRequest queuedRound;

    public static void profile(long value, int mask, int playerLevel, long xp, long nextXp, int points) {
        coins = value;
        unlocked = mask;
        level = Math.max(1,playerLevel);
        experience = Math.max(0,xp);
        nextExperience = Math.max(1,nextXp);
        skillPoints = Math.max(0,points);
        if (Minecraft.getInstance().screen instanceof MenuScreen menu) menu.refresh();
        if (Minecraft.getInstance().screen instanceof MarketServiceScreen service) service.refresh();
        if (Minecraft.getInstance().screen instanceof RoundScreen receipt) receipt.refresh();
    }

    public static void mineState(Network.MineState next) {
        boolean started = next.round().active()
                && (mining == null || !next.round().id().equals(mining.round().id()));
        var previous = mining;
        pace.observe(next.round(), level, experience);
        mining = next;
        ImpactEffects.firstIron(previous == null ? null : previous.round(), next.round());
        GuideScreen.preparationFor(next.round());
        Minecraft mc = Minecraft.getInstance();
        if (queuedRound != null && !queuedRound.matches(next.round())) queuedRound = null;
        if (next.open()) {
            // Uma resposta de mochila não substitui a confirmação de saída.
            if (next.round().active() && mc.screen instanceof ExtractionScreen) {
                queuedRound = null;
                return;
            }
            if (mc.player == null || mc.screen instanceof ReceivingLevelScreen || mc.screen instanceof GuideScreen)
                queuedRound = RoundViewRequest.from(next.round());
            else {
                queuedRound = null;
                showRound(mc);
            }
        }
        else if(mc.screen instanceof MarketServiceScreen service){if(started)mc.setScreen(null);else service.refresh();}
        else if (mc.screen instanceof RoundScreen screen) {
            if (started) mc.setScreen(null);
            else screen.refresh();
        }
    }

    static void openRoundWhenReady(Minecraft mc) {
        if (queuedRound == null) return;
        if (mining == null || !queuedRound.matches(mining.round())) {
            queuedRound = null;
            return;
        }
        if (mc.player == null || mc.screen instanceof ReceivingLevelScreen || mc.screen instanceof GuideScreen) return;
        queuedRound = null;
        // A abertura automática em espera não toma o foco de outra tarefa.
        if (mc.screen == null || mc.screen instanceof RoundScreen) showRound(mc);
    }

    private static void showRound(Minecraft mc) {
        if (mc.screen instanceof RoundScreen receipt) receipt.refresh();
        else mc.setScreen(new RoundScreen());
    }

    static void disconnect() {
        QuantumAnimation.reset();
        ImpactEffects.resetIronPulse();
        Hud.resetTutorial();
        GuideScreen.resetPreparation();
        combo = null;
        frenzy = null;
        powers = null;
        CardWall.clear();
        NexusLiving.clear();
        queuedRound = null;
        pace.clear();
        mining = null;
        progression = null;
        coins = 0;
        unlocked = 0;
        level = 1;
        experience = 0;
        nextExperience = 100;
        skillPoints = 0;
    }

    public static void workshop(Network.WorkshopState state) {
        Minecraft client = Minecraft.getInstance();
        if (state.open()) client.setScreen(new WorkshopScreen(state));
        else if (client.screen instanceof WorkshopScreen screen) screen.update(state);
    }

    public static void progression(Network.ProgressionView state) {
        progression = state;
        Minecraft client = Minecraft.getInstance();
        if (state.open()) client.setScreen(new ProgressionScreen(state));
        else if (client.screen instanceof ProgressionScreen screen) screen.update(state);
    }

    public static void stationFocus(int index){
        var station=br.com.mineflux.core.NexusStations.byIndex(index);
        var mc=Minecraft.getInstance();
        if(station==null||mc.player==null||mc.level==null||mc.level.dimension()!=br.com.mineflux.hub.HubManager.HUB)return;
        switch(station.kind()){
            case SELL,BAG,RECEIPT,BALANCE -> {if(mining!=null&&!mining.round().active()){queuedRound=null;mc.setScreen(new MarketServiceScreen(station.kind()));}}
            case GEAR,WORKSHOP -> {if(mc.screen instanceof WorkshopScreen screen)screen.focus(station);}
            case ARCANA -> {if(mc.screen instanceof CardScreen screen)screen.focus(br.com.mineflux.core.FluxCard.values()[station.index()]);}
            case TRAINING -> {}
            default -> {}
        }
    }

    public static void openMenu(int role) {
        var target=HubLayout.Role.byId(role);
        Minecraft.getInstance().setScreen(target==HubLayout.Role.OPERATOR
                ?new MinePlannerScreen():new MenuScreen(target));
    }

    private ClientHandlers() {}
}
