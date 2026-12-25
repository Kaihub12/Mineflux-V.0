package br.com.mineflux.net;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.ToolModule;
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
    public static final int BUY_MODULE = 0;
    public static final int INSTALL_MODULE = 1;
    public static final int REMOVE_MODULE = 2;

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
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (!player.isAlive() || player.isSpectator() || !ServerActions.near(player, HubLayout.Role.ENGINEER)) return;
        Profile profile = Profile.of(player);
        if (profile.round().active()) return;
        var loadout = profile.gear();
        if (request.action() == SERVICE) {
            if (loadout.active() != null) Profile.save(player, profile.withGear(loadout.deselect(), 0));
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

    static void handleModule(ServerPlayer player, Network.ModuleAction request) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (!player.isAlive() || player.isSpectator() || !ServerActions.near(player, HubLayout.Role.ENGINEER)) return;
        Profile profile = Profile.of(player);
        GearLoadout loadout = profile.gear();
        Gear gear = Gear.byId(request.gearId());
        if (profile.round().active() || gear == null || loadout.level(gear) == 0
                || request.expectedLevel() != loadout.level(gear)) {
            show(player, false);
            return;
        }

        ToolModule module = ToolModule.byId(request.moduleId());
        if (module == ToolModule.WIDE_HEAD && request.action() != REMOVE_MODULE
                && !GearMastery.wideHeadReady(gear, profile.masteryBlocks())) {
            player.displayClientMessage(wideHeadProgress(profile, gear), true);
            show(player, false);
            return;
        }
        var arsenal = loadout.arsenal();
        var next = arsenal;
        long cost = 0;
        String message = null;
        if (request.action() == BUY_MODULE && module != null && !arsenal.owns(module)) {
            cost = module.price;
            next = arsenal.unlock(module);
            message = "workshop.mineflux.module.purchased";
        } else if (request.action() == INSTALL_MODULE && module != null && arsenal.owns(module)) {
            next = arsenal.install(gear, module);
            message = "workshop.mineflux.module.installed";
        } else if (request.action() == REMOVE_MODULE && module != null
                && arsenal.module(gear, module.slot) == module) {
            next = arsenal.remove(gear, module.slot);
            message = "workshop.mineflux.module.removed";
        }

        if (profile.coins() < cost) {
            player.displayClientMessage(Component.translatable("msg.mineflux.not_enough",
                    br.com.mineflux.core.Economy.abbreviated(cost)), true);
        } else if (next != arsenal) {
            Profile.save(player, profile.withGear(loadout.withArsenal(next), cost));
            player.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
            if (message != null) player.displayClientMessage(Component.translatable(message), true);
        }
        show(player, false);
    }

    static Component wideHeadProgress(Profile profile, Gear gear) {
        return Component.translatable("workshop.mineflux.module.wide_progress",
                profile.masteryBlocks().getOrDefault(gear.id, 0L), GearMastery.blocksFor(2));
    }

    static boolean meetsRequirements(Profile profile, Gear gear) {
        return profile.tier() >= gear.requiredBagTier && MiningConfig.unlocked(gear.requiredMine, profile.unlocked())
                && profile.progression().level()>=ProgressionCatalog.requiredLevelGear(gear.id)
                && profile.progression().level()>=ProgressionCatalog.requiredLevelMine(gear.requiredMine.ordinal());
    }

    private Workshop() {}
}
