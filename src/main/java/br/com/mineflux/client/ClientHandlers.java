package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;

/** Pontos de entrada dos pacotes. Só é executado no cliente. */
public final class ClientHandlers {
    static long coins;

    static int unlocked;
    static Network.MineState mining;
    private static boolean openRound;

    public static void profile(long value, int mask) {
        coins = value;
        unlocked = mask;
        if (Minecraft.getInstance().screen instanceof MenuScreen menu) menu.refresh();
    }

    public static void mineState(Network.MineState next) {
        boolean started = next.round().active()
                && (mining == null || !next.round().id().equals(mining.round().id()));
        mining = next;
        Minecraft mc = Minecraft.getInstance();
        if (next.open()) {
            openRound = true;
            openRoundWhenReady(mc);
        }
        else if (mc.screen instanceof RoundScreen screen) {
            if (started) mc.setScreen(null);
            else screen.refresh();
        }
    }

    static void openRoundWhenReady(Minecraft mc) {
        if (openRound && mc.player != null && !(mc.screen instanceof ReceivingLevelScreen)) {
            openRound = false;
            mc.setScreen(new RoundScreen());
        }
    }

    static void disconnect() {
        openRound = false;
        mining = null;
        coins = 0;
        unlocked = 0;
    }

    public static void workshop(Network.WorkshopState state) {
        Minecraft client = Minecraft.getInstance();
        if (state.open()) client.setScreen(new WorkshopScreen(state));
        else if (client.screen instanceof WorkshopScreen screen) screen.update(state);
    }

    public static void openMenu(int role) {
        Minecraft.getInstance().setScreen(new MenuScreen(HubLayout.Role.byId(role)));
    }

    private ClientHandlers() {}
}
