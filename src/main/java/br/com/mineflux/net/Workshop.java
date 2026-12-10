package br.com.mineflux.net;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.player.Profile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Workshop {
    public static final int BUY = 0;
    public static final int SELECT = 1;
    public static final int EVOLVE = 2;
    public static final int SERVICE = 3;
    public static final int CONFIRM_MASTERY = 4;

    public static void show(ServerPlayer player, boolean open) {
        if (!ServerActions.near(player, HubLayout.Role.ENGINEER)) return;
        Profile profile = Profile.of(player);
        int eligible = 0;
        for (Gear gear : Gear.values()) {
            if (meetsRequirements(profile, gear)) eligible |= 1 << gear.ordinal();
        }
        PacketDistributor.sendToPlayer(player, new Network.WorkshopState(
                profile.coins(), profile.tier(), eligible, profile.gear(), profile.masteryBlocks(),
                profile.masteryOres(), profile.masteryFlux(), open));
    }

    static void handle(ServerPlayer player, Network.WorkshopAction request) {
        if (!player.isAlive() || player.isSpectator() || !ServerActions.near(player, HubLayout.Role.ENGINEER)) return;
        Profile profile = Profile.of(player);
        if (profile.round().active()) return;
        var loadout = profile.gear();
        if (request.action() == SERVICE) {
            if (loadout.active() != null) Profile.save(player, profile.withGear(
                    new GearLoadout("", loadout.levels()), 0));
            show(player, false);
            return;
        }
        if (request.action() == CONFIRM_MASTERY) {
            Gear gear = Gear.byId(request.item());
            if (gear != null && loadout.level(gear) == request.level() && GearMasteryService.ready(profile, gear)) {
                GearMasteryService.confirm(player, gear);
            }
            show(player, false);
            return;
        }
        Gear gear = Gear.byId(request.item());
        if (gear == null) return;
        int level = loadout.level(gear);
        if (level != request.level()) {
            show(player, false);
            return;
        }
        long cost = 0;
        var next = loadout;
        if (request.action() == SELECT) {
            next = loadout.select(gear);
        } else if (request.action() == BUY && level == 0 && meetsRequirements(profile, gear)) {
            cost = gear.price;
            next = loadout.advance(gear, level);
        } else if (request.action() == EVOLVE && level > 0 && level < Gear.MAX_LEVEL) {
            cost = gear.upgradeCost(level);
            next = loadout.advance(gear, level);
        }
        if (profile.coins() < cost) {
            player.displayClientMessage(Component.translatable("msg.mineflux.not_enough", br.com.mineflux.core.Economy.abbreviated(cost)), true);
        } else if (!next.equals(loadout)) {
            Profile.save(player, profile.withGear(next, cost));
            player.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
        }
        show(player, false);
    }

    private static boolean meetsRequirements(Profile profile, Gear gear) {
        return profile.tier() >= gear.requiredBagTier && MiningConfig.unlocked(gear.requiredMine, profile.unlocked())
                && profile.progression().level()>=ProgressionCatalog.requiredLevelGear(gear.id)
                && profile.progression().level()>=ProgressionCatalog.requiredLevelMine(gear.requiredMine.ordinal());
    }

    private Workshop() {}
}
