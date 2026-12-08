package br.com.mineflux.mine;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.item.ServicePickaxe;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BucketItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Portais, proteção das câmaras, coleta virtual e resgate. */
public final class MineEvents {
    public static void register(IEventBus bus) {
        bus.addListener(MineEvents::onPlayerTick);
        bus.addListener(MineEvents::onBreak);
        bus.addListener(MineEvents::onDrops);
        bus.addListener(MineEvents::onUseBlock);
        bus.addListener(MineEvents::onUseItem);
        bus.addListener(MineEvents::onToss);
        bus.addListener(MineEvents::onDeath);
        bus.addListener(MineEvents::onLogout);
        bus.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                    && level.dimension().equals(MineManager.MINES)) e.setCanceled(true);
        });
        bus.addListener((ExplosionEvent.Detonate e) -> {
            if (e.getLevel().dimension().equals(MineManager.MINES)) {
                e.getAffectedBlocks().clear();
                e.getAffectedEntities().clear();
            }
        });
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MineManager.tick(player);
        if (player.isSpectator() || player.tickCount % 5 != 0) return;
        BlockPos pos = player.blockPosition();
        if (HubManager.inHub(player)) {
            MineLayout.Mine portal = MineLayout.hubPortal(pos.getX(), pos.getY(), pos.getZ());
            Profile profile = Profile.of(player);
            if (portal != null && (player.tickCount % 40 == 0
                    || (!profile.round().pending() && MiningConfig.unlocked(portal, profile.unlocked())))) {
                MineManager.enter(player, portal);
            }
            if (player.tickCount % 10 == 0 && HubManager.inHub(player)) portalParticles(player);
        } else if (MineManager.inMines(player)) {
            MineManager.Chamber chamber = MineManager.chamber(player);
            if (chamber != null && MineLayout.onExit(chamber.mine(), pos.getX() - chamber.offset(), pos.getY(), pos.getZ())) {
                MineManager.finish(player, true);
            } else if (player.tickCount % 100 == 0) {
                player.getFoodData().setFoodLevel(20);
            }
        }
    }

    private static void portalParticles(ServerPlayer player) {
        for (MineLayout.Mine mine : MineLayout.Mine.values()) {
            var type = switch (mine) {
                case IRON -> ParticleTypes.END_ROD;
                case CRYSTAL -> ParticleTypes.WITCH;
                case MAGMA -> ParticleTypes.FLAME;
            };
            player.serverLevel().sendParticles(player, type, false,
                    (mine.ordinal() - 1) * 12 + 0.5, HubLayout.FLOOR + 3.5, -23.7, 8, 1.4, 1.8, 0.1, 0.01);
        }
    }

    static boolean allowed(ServerPlayer player, BlockPos pos) {
        MineManager.Chamber chamber = MineManager.chamber(player);
        var round = Profile.of(player).round();
        return !player.isCreative() && !player.isSpectator() && chamber != null && chamber.contains(player)
                && chamber.mineable(pos) && round.active() && System.currentTimeMillis() < round.endsAt();
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !MineManager.inMines(player)) return;
        if (!allowed(player, event.getPos())) {
            event.setCanceled(true);
        } else if (Profile.of(player).round().used() >= Profile.of(player).round().capacity()) {
            event.setCanceled(true);
            MineManager.hint(player, "bag_full");
        }
    }

    private static void onDrops(BlockDropsEvent event) {
        if (!event.getLevel().dimension().equals(MineManager.MINES)) return;
        if (!(event.getBreaker() instanceof ServerPlayer player) || !allowed(player, event.getPos())) {
            event.setCanceled(true);
            return;
        }
        var chamber = MineManager.chamber(player);
        Gear gear = MineManager.validLoan(player, event.getTool()) ? chamber.gear() : null;
        Map<String, Integer> drops = new LinkedHashMap<>();
        for (ItemEntity drop : event.getDrops()) {
            drops.merge(BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).toString(),
                    drop.getItem().getCount(), Integer::sum);
        }
        event.getDrops().clear();
        if (gear == Gear.CRYSTAL || gear == Gear.QUANTUM) {
            drops.replaceAll((id, count) -> Economy.PRICES.containsKey(id)
                    ? gear.bonusCount(count, chamber.gearLevel(), player.getRandom().nextDouble()) : count);
        }
        int beforeTotal = drops.values().stream().mapToInt(Integer::intValue).sum();
        int diamondsBefore = drops.getOrDefault("minecraft:diamond", 0);
        chamber.deck().applyDrops(drops,player.getRandom()::nextDouble);
        int afterTotal = drops.values().stream().mapToInt(Integer::intValue).sum();
        if (drops.getOrDefault("minecraft:diamond", 0) > diamondsBefore) {
            player.serverLevel().sendParticles(player, ParticleTypes.END_ROD, false,
                    event.getPos().getX() + 0.5, event.getPos().getY() + 0.5, event.getPos().getZ() + 0.5,
                    10, 0.3, 0.3, 0.3, 0.04);
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.35F, 1.4F);
        } else if (afterTotal > beforeTotal) {
            player.serverLevel().sendParticles(player, ParticleTypes.ELECTRIC_SPARK, false,
                    event.getPos().getX() + 0.5, event.getPos().getY() + 0.5, event.getPos().getZ() + 0.5,
                    8, 0.25, 0.25, 0.25, 0.03);
        }
        MineManager.collect(player, drops);
        if (MineManager.validLoan(player,event.getTool())) {
            GearMining.expand(player, chamber, event.getPos(), event.getState());
        }
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().dimension().equals(MineManager.MINES)) event.setCanceled(true);
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().dimension().equals(MineManager.MINES) && event.getItemStack().getItem() instanceof BucketItem) {
            event.setCanceled(true);
        }
    }

    private static void onToss(ItemTossEvent event) {
        if (event.getEntity().getItem().getItem() instanceof ServicePickaxe) event.setCanceled(true);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && MineManager.inMines(player)) {
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth());
            player.clearFire();
            MineManager.finish(player, true);
            MineManager.hint(player, "knockout");
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Profile.of(player).round().active()) {
            MineManager.finish(player, false);
        }
    }

    private MineEvents() {}
}
