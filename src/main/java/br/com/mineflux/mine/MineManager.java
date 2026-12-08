package br.com.mineflux.mine;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.item.ServicePickaxe;
import net.minecraft.world.item.enchantment.Enchantments;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionCatalog.Effect;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.ProgressionService;
import br.com.mineflux.net.Network;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ModContent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sessões individuais no servidor. Cada entrada prepara um poço exclusivo. */
public final class MineManager {
    public static final ResourceKey<Level> MINES = ResourceKey.create(Registries.DIMENSION, MineFlux.id("mines"));
    private static final Map<MinecraftServer, Map<UUID, Chamber>> CHAMBERS = new WeakHashMap<>();
    private static final int FIRST_PRIVATE_X = 1024;

    record Chamber(Mine mine, int x, long resetAt, int cycle, Gear gear, int gearLevel, CardAlbum deck) {
        int offset() { return x - mine.originX(); }

        boolean contains(ServerPlayer player) {
            return Math.abs(player.getX() - x - 0.5) <= MineLayout.ROOM + 1
                    && Math.abs(player.getZ() - 0.5) <= MineLayout.ROOM + 1
                    && player.getY() >= MineLayout.FLOOR - MineLayout.DEPTH - 7
                    && player.getY() <= MineLayout.CEIL + 2;
        }

        boolean mineable(BlockPos pos) {
            return MineLayout.isMineable(mine, pos.getX() - offset(), pos.getY(), pos.getZ());
        }
    }

    private static Map<UUID, Chamber> chambers(MinecraftServer server) {
        return CHAMBERS.computeIfAbsent(server, key -> new HashMap<>());
    }

    static Chamber chamber(ServerPlayer player) {
        return chambers(player.server).get(player.getUUID());
    }

    public static boolean inMines(ServerPlayer player) {
        return player.level().dimension().equals(MINES);
    }

    public static void enter(ServerPlayer player, Mine mine) {
        if (!HubManager.inHub(player) || player.isCreative() || player.isSpectator()) return;
        Profile profile = Profile.of(player);
        if (profile.round().active()) return;
        if (profile.round().pending()) {
            show(player, true);
            return;
        }
        int requiredLevel=ProgressionCatalog.requiredLevelMine(mine.ordinal());
        if(profile.progression().level()<requiredLevel) {
            hint(player,"locked_level",requiredLevel);
            return;
        }
        if (!MiningConfig.unlocked(mine, profile.unlocked())) {
            hint(player, "locked", Economy.abbreviated(MiningConfig.unlockCost(mine)));
            return;
        }
        clearLoans(player);
        if (player.getInventory().getFreeSlot() < 0) {
            hint(player, "inventory_full");
            return;
        }
        ServerLevel level = player.server.getLevel(MINES);
        if (level == null) throw new IllegalStateException("Dimensão mineflux:mines não carregada");

        Map<UUID, Chamber> active = chambers(player.server);
        int x = FIRST_PRIVATE_X;
        while (occupied(active, x)) x += MineLayout.SPACING;
        Gear gear = profile.gear().active();
        int gearLevel = gear == null ? 0 : profile.gear().level(gear);
        Chamber chamber = new Chamber(mine, x, level.getGameTime() + 20L * MiningConfig.resetSeconds(mine),
                0, gear, gearLevel, profile.cards());
        HubManager.place(level, sink -> MineLayout.buildRoom(mine, translated(chamber, sink)));
        String id = UUID.randomUUID().toString();
        fill(level, chamber, id);
        long now = System.currentTimeMillis();
        var progression=profile.progression();
        var synergy=ProgressionService.activeSynergy(profile);
        int capacity=capacity(profile);
        double durationBonus=progression.skillBonus(Effect.DURATION)+progression.upgradeBonus(Effect.DURATION);
        double durationFactor=synergy!=null&&synergy==ProgressionCatalog.Synergy.HYPERDRIVE?synergy.saleFactor:1;
        long durationSeconds=Math.max(1,(long)Math.ceil((MiningConfig.roundSeconds(mine)+durationBonus)
                *chamber.deck().factor(FluxCard.TIME)*durationFactor));
        double progressionSale=1+progression.skillBonus(Effect.SALE)+progression.upgradeBonus(Effect.SALE);
        MiningRound round = new MiningRound(id, mine.ordinal(), now, Economy.saturatedAdd(now,Math.min(Long.MAX_VALUE/1000,durationSeconds)*1000L),
                capacity, MiningConfig.mineMultiplier(mine),
                Economy.totalMultiplier(MiningConfig.equipmentMultiplier(profile.tier()),
                        gear == null ? 1.0 : gear.stats(gearLevel).payout()), Map.of(), -1, 0, false,
                gear == null ? "" : gear.id, gearLevel, chamber.deck().sale(),
                progressionSale,synergy==null?1:synergy.saleFactor,synergy==null?"":synergy.id);
        Profile.save(player, profile.withRound(round));
        active.put(player.getUUID(), chamber);
        player.stopRiding();
        spawn(player, level, chamber);
        ItemStack tool = gear == null ? new ItemStack(ModContent.SERVICE_PICKAXE.get())
                : EvolvingTool.display(gear, gearLevel);
        var component = net.minecraft.core.component.DataComponents.TOOL;
        var properties = tool.get(component);
        double speedBonus=progression.skillBonus(Effect.SPEED)+progression.upgradeBonus(Effect.SPEED);
        double acceleration=Economy.totalMultiplier(chamber.deck().factor(FluxCard.SPEED),1+speedBonus,durationFactor);
        if(properties!=null && acceleration>1) {
            var rules=properties.rules().stream().map(r -> new net.minecraft.world.item.component.Tool.Rule(
                    r.blocks(),r.speed().map(v -> (float)(v*acceleration)),r.correctForDrops())).toList();
            tool.set(component,new net.minecraft.world.item.component.Tool(rules,properties.defaultMiningSpeed(),properties.damagePerBlock()));
        }
        if (gear == Gear.CRYSTAL) {
            var fortune = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.FORTUNE);
            tool.enchant(fortune, gear.stats(gearLevel).fortune());
        }
        player.getInventory().add(ServicePickaxe.bind(tool, id));
        show(player, false);
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.3F);
        player.playNotifySound(SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.25F, 1.25F);
        HubLayout.Point entryPos = chamber.mine().spawn();
        level.sendParticles(player, net.minecraft.core.particles.ParticleTypes.PORTAL, false,
                entryPos.x() + chamber.offset() + 0.5, entryPos.y() + 1.0, entryPos.z() + 0.5, 24, 0.4, 0.7, 0.4, 0.08);
    }

    private static boolean occupied(Map<UUID, Chamber> active, int x) {
        return active.values().stream().anyMatch(chamber -> chamber.x() == x);
    }

    private static HubLayout.Sink translated(Chamber chamber, HubLayout.Sink sink) {
        return (x, y, z, state) -> sink.set(x + chamber.offset(), y, z, state);
    }

    private static void fill(ServerLevel level, Chamber chamber, String id) {
        UUID seed = UUID.fromString(id);
        HubManager.place(level, sink -> MineLayout.fillPit(chamber.mine(),
                level.getSeed() ^ seed.getMostSignificantBits() ^ (seed.getLeastSignificantBits() + chamber.cycle()),
                translated(chamber, sink)));
    }

    private static void spawn(ServerPlayer player, ServerLevel level, Chamber chamber) {
        HubLayout.Point p = chamber.mine().spawn();
        player.teleportTo(level, p.x() + chamber.offset() + 0.5, p.y(), p.z() + 0.5, p.yaw(), 0);
        player.resetFallDistance();
    }

    static void collect(ServerPlayer player, Map<String, Integer> drops) {
        Profile profile = Profile.of(player);
        int before=profile.round().used();
        MiningRound result = profile.round().collect(drops, System.currentTimeMillis());
        if (result == profile.round()) return;
        int accepted=Math.max(0,result.used()-before);
        Profile awarded=ProgressionService.awardMining(profile,player,accepted,result.mine()).withRound(result);
        Profile.save(player,awarded);
        show(player, false);
        if (result.used() == result.capacity()) {
            hint(player, "bag_full");
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.8F, 0.9F);
        } else {
            player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.22F, 1.4F);
        }
    }

    static void tick(ServerPlayer player) {
        MiningRound round = Profile.of(player).round();
        Chamber chamber = chamber(player);
        long now = System.currentTimeMillis();
        if (!round.active()) {
            if (inMines(player)) finish(player, true);
            return;
        }
        if (chamber == null || !inMines(player) || !chamber.contains(player) || now >= round.endsAt()) {
            finish(player, true);
            return;
        }
        if (player.tickCount % 20 != 0) return;
        ServerLevel level = player.serverLevel();
        if (level.getGameTime() >= chamber.resetAt()) {
            if (MineLayout.inPit(chamber.mine(), player.getBlockX() - chamber.offset(),
                    Math.min(player.getBlockY(), MineLayout.FLOOR), player.getBlockZ())
                    && player.getY() < MineLayout.FLOOR + 1) {
                spawn(player, level, chamber);
            }
            Chamber reset = new Chamber(chamber.mine(), chamber.x(),
                    level.getGameTime() + 20L * MiningConfig.resetSeconds(chamber.mine()), chamber.cycle() + 1, chamber.gear(), chamber.gearLevel(), chamber.deck());
            fill(level, reset, round.id());
            chambers(player.server).put(player.getUUID(), reset);
            hint(player, "regenerated");
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.4F);
        } else if ((chamber.resetAt() - level.getGameTime() + 19) / 20 == 10) {
            hint(player, "reset_soon", 10);
        }
        int seconds = round.secondsLeft(now);
        if (seconds <= 5) player.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
        show(player, false);
    }

    public static void finish(ServerPlayer player, boolean returnToHub) {
        Profile profile = Profile.of(player);
        MiningRound round = profile.round().finish(System.currentTimeMillis(), MiningConfig.prices());
        if (round != profile.round()) Profile.save(player, profile.withRound(round));
        chambers(player.server).remove(player.getUUID());
        clearLoans(player);
        if (returnToHub) {
            HubManager.travel(player, HubLayout.Sector.PORTALS);
            show(player, round.exists());
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 0.8F);
        }
    }

    private static void clearLoans(ServerPlayer player) {
        player.getInventory().clearOrCountMatchingItems(
                stack -> stack.getItem() instanceof ServicePickaxe, -1, player.inventoryMenu.getCraftSlots());
        if (player.containerMenu.getCarried().getItem() instanceof ServicePickaxe) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    public static boolean validLoan(ServerPlayer player, ItemStack stack) {
        if (!inMines(player)) return false;
        Chamber chamber = chamber(player);
        var round = Profile.of(player).round();
        if (chamber == null || !round.active() || !ServicePickaxe.belongsTo(stack, round.id())) return false;
        return chamber.gear() == null ? stack.is(ModContent.SERVICE_PICKAXE.get())
                : stack.is(ModContent.gearItem(chamber.gear())) && EvolvingTool.level(stack) == chamber.gearLevel();
    }

    public static void recover(ServerPlayer player) {
        if (inMines(player) || Profile.of(player).round().active()) finish(player, true);
        else show(player, false);
    }

    public static void sell(ServerPlayer player, String id) {
        Profile profile = Profile.of(player);
        MiningRound sold = profile.round().sell(id);
        if (sold == profile.round()) {
            hint(player, "nothing_to_sell");
        } else {
            Profile.save(player, profile.withRound(sold)
                    .withCoins(Economy.saturatedAdd(profile.coins(), sold.payout())));
            hint(player, "sold", sold.payout());
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
        show(player, false);
    }

    public static void upgrade(ServerPlayer player, int expectedTier) {
        Profile profile = Profile.of(player);
        if (profile.tier() != expectedTier || profile.tier() >= MiningConfig.MAX_TIER) return;
        long cost = MiningConfig.upgradeCost(profile.tier());
        if (profile.coins() < cost) {
            hint(player, "not_enough", Economy.abbreviated(cost));
            return;
        }
        Profile.save(player, profile.upgraded(cost));
        show(player, false);
        player.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    public static void unlock(ServerPlayer player, Mine mine) {
        Profile profile = Profile.of(player);
        if (MiningConfig.unlocked(mine, profile.unlocked())) return;
        int requiredLevel=ProgressionCatalog.requiredLevelMine(mine.ordinal());
        if(profile.progression().level()<requiredLevel){hint(player,"locked_level",requiredLevel);return;}
        long cost = MiningConfig.unlockCost(mine);
        if (profile.coins() < cost) {
            hint(player, "not_enough", Economy.abbreviated(cost));
            return;
        }
        Profile.save(player, profile.withCoins(profile.coins() - cost)
                .withUnlocked(profile.unlocked() | (1 << mine.ordinal())));
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.0F);
        player.serverLevel().sendParticles(player, net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, false,
                player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.5, 0.6, 0.5, 0.12);
    }

    private static int scaledCapacity(int base,double multiplier) {
        double amount=Math.ceil(Math.max(0,base)*Math.max(0,multiplier));
        return !Double.isFinite(amount)||amount>=Integer.MAX_VALUE?Integer.MAX_VALUE:(int)Math.max(1,amount);
    }

    private static int capacity(Profile profile) {
        var progression=profile.progression();
        int base=MiningConfig.capacity(profile.tier())+Math.max(0,(int)Math.ceil(
                progression.skillBonus(Effect.CAPACITY)+progression.upgradeBonus(Effect.CAPACITY)));
        return scaledCapacity(base,profile.cards().factor(FluxCard.EXPANSION));
    }

    public static void show(ServerPlayer player, boolean open) {
        Profile profile = Profile.of(player);
        MiningRound round = profile.round();
        Chamber chamber = chamber(player);
        int reset = chamber == null ? 0 : (int) Math.max(0,
                (chamber.resetAt() - player.serverLevel().getGameTime() + 19) / 20);
        String deckBonus="";
        if(chamber!=null && !chamber.deck().deck().isEmpty()) {
            var deck=chamber.deck();
            int slot=Math.floorMod(player.tickCount / 50,deck.deck().size());
            var card=FluxCard.byId(deck.deck().get(slot));
            if (card != null) {
                deckBonus = card.id() + "|" + Economy.abbreviated(deck.factor(card));
            }
        }
        PacketDistributor.sendToPlayer(player, new Network.MineState(
                round, round.secondsLeft(System.currentTimeMillis()), reset, profile.tier(),
                round.exists()?round.capacity():capacity(profile), MiningConfig.upgradeCost(profile.tier()),
                MiningConfig.prices(), java.util.Arrays.stream(Mine.values()).map(MiningConfig::unlockCost).toList(), deckBonus, open));
    }

    static void hint(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("msg.mineflux." + key, args), true);
    }

    private MineManager() {}
}
