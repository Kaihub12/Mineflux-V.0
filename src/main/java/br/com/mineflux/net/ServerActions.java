package br.com.mineflux.net;

import br.com.mineflux.core.ActivePowers.Slot;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.player.Profile;
import net.minecraft.server.level.ServerPlayer;

/** Ações de interface validadas no servidor. */
public final class ServerActions {
    public static final int LEAVE = 100;
    public static final int SHOW_ROUND = 101;
    public static final int FINISH = 102;
    public static final int SELL = 103;
    public static final int UPGRADE = 104;
    public static final int REPLAY = 105;
    public static final int TOOL_POWER = 106;
    public static final int CARD_POWER = 107;
    public static final int FRENZY = 108;
    public static final int ENTER_IRON_SAMPLE = 109;
    public static final int RETURN_TO_RIM = 110;
    public static final int ENTER_MINE = 200;
    public static final int UNLOCK_MINE = 300;

    public static void handle(ServerPlayer player, int action) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (!player.isAlive() || player.isSpectator() || br.com.mineflux.trial.TrialService.protectedActivity(player)) return;
        HubLayout.Sector[] sectors = HubLayout.Sector.values();
        if (action == SHOW_ROUND) {
            MineManager.show(player, true);
        } else if (MineManager.inMines(player)) {
            // Acesso/atalho não encerra uma rodada. Só a confirmação vinculada ao ID atual o faz.
            return;
        } else if (action >= 0 && action < sectors.length) {
            HubManager.travel(player, HubManager.inHub(player) ? sectors[action] : HubLayout.Sector.PLAZA);
        } else if (action == LEAVE) {
            HubManager.leave(player);
        } else if (action >= ENTER_MINE && action < ENTER_MINE + Mine.values().length) {
            if (near(player, HubLayout.Role.OPERATOR)) MineManager.enter(player, Mine.byId(action - ENTER_MINE));
        } else if (action >= UNLOCK_MINE && action < UNLOCK_MINE + Mine.values().length) {
            if (near(player, HubLayout.Role.OPERATOR)) MineManager.unlock(player, Mine.byId(action - UNLOCK_MINE));
        }
    }

    public static void roundAction(ServerPlayer player, Network.RoundAction request) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (!player.isAlive() || player.isSpectator() || br.com.mineflux.trial.TrialService.inTrial(player)) return;
        if(request.action()==RETURN_TO_RIM){MineManager.returnToRim(player,request.roundId());return;}
        if (request.action() == FINISH) {
            var activeRound = Profile.of(player).round();
            if (MineManager.inMines(player) && activeRound.active() && activeRound.id().equals(request.roundId())) {
                MineManager.finishRequested(player);
            }
            return;
        }
        if(request.action()==FRENZY){MineManager.activateFrenzy(player,request.roundId());return;}
        if (request.action() == TOOL_POWER || request.action() == CARD_POWER) {
            var slot = request.action() == TOOL_POWER ? Slot.TOOL : Slot.CARD;
            MineManager.activatePower(player, request.roundId(), slot);
            return;
        }
        if (!HubManager.inHub(player)) return;
        var round = Profile.of(player).round();
        if (round.active()) return;
        switch (request.action()) {
            case ENTER_IRON_SAMPLE -> {
                if (near(player, HubLayout.Role.OPERATOR)
                        && br.com.mineflux.core.StrataSample.permitsOptIn(round, request.roundId())) {
                    MineManager.enter(player, Mine.IRON, true);
                }
            }
            case SELL -> MineManager.sell(player, request.roundId());
            case UPGRADE -> MineManager.upgrade(player, request.tier());
            case REPLAY -> {
                if (round.exists() && !round.pending() && round.id().equals(request.roundId())) {
                    MineManager.enter(player, Mine.byId(round.mine()));
                }
            }
            default -> { }
        }
    }

    static boolean near(ServerPlayer player, HubLayout.Role role) {
        return HubManager.inHub(player)
                && (player.distanceToSqr(role.pos.x() + 0.5, role.pos.y(), role.pos.z() + 0.5) <= 64
                || role==HubLayout.Role.ENGINEER && br.com.mineflux.core.NexusStations.nearWorkshop(player.getX(),player.getY(),player.getZ()));
    }

    private ServerActions() {}
}
