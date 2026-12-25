package br.com.mineflux.mine;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.CosmicSacrifice;
import br.com.mineflux.core.ArcanaAspect;
import br.com.mineflux.core.ArcanaBoon;
import br.com.mineflux.core.ActivePowers.Slot;
import br.com.mineflux.net.ComboState;
import br.com.mineflux.net.PowerState;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MineralResistance;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MiningCombo;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.item.ServicePickaxe;
import net.minecraft.world.item.enchantment.Enchantments;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.RimRescue;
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

/** Rodadas individuais. Uma dupla compartilha o poço, a resistência e o relógio de regeneração. */
public final class MineManager {
    public static final ResourceKey<Level> MINES = ResourceKey.create(Registries.DIMENSION, MineFlux.id("mines"));
    private static final Map<MinecraftServer, Map<UUID, Chamber>> CHAMBERS = new WeakHashMap<>();
    private static final int FIRST_PRIVATE_X = 1024;

    record Chamber(Mine mine, int x, long resetAt, int cycle, MiningAttributes attributes, MineralResistance resistance,
                   MiningCombo combo, ActivePowers powers, MineDynamics dynamics, int lastDynamicSignal, FerroUnstableVein vein) {
        Gear gear() { return attributes.gear(); }
        int gearLevel() { return attributes.gearLevel(); }
        CardAlbum deck() { return attributes.deck(); }
        int offset() { return x - mine.originX(); }
        Chamber withLastDynamicSignal(int signal) {
            return new Chamber(mine, x, resetAt, cycle, attributes, resistance, combo, powers, dynamics, signal, vein);
        }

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

    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return (CHAMBERS.containsKey(server)&&!CHAMBERS.get(server).isEmpty())||InfinityService.maintenanceBusy(server)||MindSwarm.maintenanceBusy(server)||SynergyService.maintenanceBusy(server)||ResonanceService.maintenanceBusy(server)||GemMasteryService.maintenanceBusy(server);}
    private static Map<UUID, Chamber> chambers(MinecraftServer server) {
        return CHAMBERS.computeIfAbsent(server, key -> new HashMap<>());
    }

    static Chamber chamber(ServerPlayer player) {
        return chambers(player.server).get(player.getUUID());
    }

    static boolean supportsPartner(ServerPlayer player,Chamber room,BlockPos pos){
        for(var other:player.serverLevel().players()){
            if(other==player || other.isSpectator() || other.getBlockX()!=pos.getX()
                    || other.getBlockZ()!=pos.getZ() || other.getBlockY()!=pos.getY()+1)continue;
            var mate=chamber(other);
            if(mate!=null && room.x()==mate.x())return true;
        }
        return false;
    }

    /** No new chamber is created for a photographer. */
    public static boolean qaHasChamber(ServerPlayer player){
        var live=CHAMBERS.get(player.server);return live!=null&&live.containsKey(player.getUUID());
    }
    public static boolean inMines(ServerPlayer player) {
        return player.level().dimension().equals(MINES);
    }

    public static void enter(ServerPlayer player, Mine mine) {
        enter(player, mine, false);
    }

    public static void enter(ServerPlayer player, Mine mine, boolean strataSample) {
        enter(player, mine, strataSample, null);
    }

    /** Pisar no portal só tenta entrar; a compra é outra ação, no Operador. */
    static void enterFromPortal(ServerPlayer player, Mine mine, MineAdmission.PortalContact contact) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if(!contact.duo(mine,player.isShiftKeyDown())){
            enter(player,mine,false,contact);
            return;
        }
        if(!player.isShiftKeyDown()){
            if(contact.remind(player.tickCount))hint(player,"duo_cancel");
            return;
        }
        if(!readyForDuo(player,mine,contact))return;
        for(var other:player.serverLevel().players()){
            if(other==player || !other.isShiftKeyDown() || !other.isAlive() || other.isRemoved()
                    || other.isCreative() || other.isSpectator() || !HubManager.inHub(other))continue;
            var pos=other.blockPosition();
            if(MineLayout.hubPortal(pos.getX(),pos.getY(),pos.getZ())!=mine || !readyForDuo(other,mine,null))continue;
            // Ambas as admissões são verificadas no mesmo tick da thread do servidor.
            startPair(player,other,mine);
            return;
        }
        if(contact.remind(player.tickCount))hint(player,"duo_wait");
    }

    static void startPair(ServerPlayer player,ServerPlayer other,Mine mine){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        start(player,mine,false,null);
        start(other,mine,false,chamber(player));
        hint(player,"duo_start",other.getName());
        hint(other,"duo_start",player.getName());
    }

    static boolean readyForDuo(ServerPlayer p,Mine mine,MineAdmission.PortalContact contact){
        if(!p.isAlive() || p.isRemoved() || p.isCreative() || p.isSpectator() || chamber(p)!=null)return false;
        var plan=access(Profile.of(p),mine);
        var reason=MineAdmission.entrance(plan,true);
        if(reason==MineAdmission.Block.READY && p.getInventory().getFreeSlot()<0){
            clearLoans(p);
            reason=MineAdmission.entrance(plan,p.getInventory().getFreeSlot()>=0);
        }
        if(reason!=MineAdmission.Block.READY && contact!=null)entryBlocked(p,plan,reason,contact);
        return reason==MineAdmission.Block.READY;
    }

    private static MineAccessPlan.Entry access(Profile profile, Mine mine) {
        return MineAccessPlan.forMine(mine, profile.progression().level(), profile.unlocked(),
                profile.coins(), profile.round(), MiningConfig.unlockCost(mine));
    }

    private static void entryBlocked(ServerPlayer player, MineAccessPlan.Entry access, MineAdmission.Block block,
                                     MineAdmission.PortalContact contact) {
        if (contact != null && !contact.notice(access.mine(), block)) return;
        switch (block) {
            case RECEIPT_PENDING -> {
                hint(player, "access_pending");
                show(player, true);
            }
            case LEVEL -> hint(player, "access_level", access.requiredLevel(), access.levelsMissing());
            case MISSING_COINS -> hint(player, "access_missing_coins", access.coinsMissing());
            case MINE_CLOSED -> hint(player, "access_closed", access.unlockCost());
            case INVENTORY -> hint(player, "access_inventory");
            case READY, ROUND_ACTIVE -> { }
        }
    }

    private static void enter(ServerPlayer player, Mine mine, boolean strataSample, MineAdmission.PortalContact contact) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (!HubManager.inHub(player) || player.isCreative() || player.isSpectator()) return;
        Profile profile = Profile.of(player);
        var access = access(profile, mine);
        var block = MineAdmission.entrance(access, true);
        if (block != MineAdmission.Block.READY) {
            entryBlocked(player, access, block, contact);
            return;
        }
        // A limpeza já fazia parte da entrada: uma ferramenta emprestada antiga pode liberar o espaço.
        clearLoans(player);
        block = MineAdmission.entrance(access, player.getInventory().getFreeSlot() >= 0);
        if (block != MineAdmission.Block.READY) {
            entryBlocked(player, access, block, contact);
            return;
        }
        if (contact != null) contact.notice(mine, MineAdmission.Block.READY);
        start(player,mine,strataSample,null);
    }

    private static void start(ServerPlayer player,Mine mine,boolean strataSample,Chamber shared) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        DuoService.cancel(player);
        clearLoans(player);
        Profile profile=Profile.of(player);
        ServerLevel level = player.server.getLevel(MINES);
        if (level == null) throw new IllegalStateException("Dimensão mineflux:mines não carregada");

        Map<UUID, Chamber> active = chambers(player.server);
        int x = shared==null?FIRST_PRIVATE_X:shared.x();
        while (shared==null && occupied(active, x)) x += MineLayout.SPACING;
        Gear gear = profile.gear().active();
        int gearLevel = gear == null ? 0 : profile.gear().level(gear);
        FluxCard shadow=profile.cards().nextShadow();
        var effectiveDeck=profile.cards().withoutBonus(shadow);
        var attributes = new MiningAttributes(gear, gearLevel, profile.progression(), effectiveDeck,
                ProgressionService.activeSynergy(profile), profile.gear().arsenal().effectiveFor(gear, profile.masteryBlocks()));
        String id = UUID.randomUUID().toString();
        Chamber chamber = new Chamber(mine, x, shared!=null?shared.resetAt():level.getGameTime() + 20L * MiningConfig.resetSeconds(mine),
                0, attributes, shared!=null?shared.resistance():new MineralResistance(), new MiningCombo(attributes.comboWindow(MiningConfig.comboWindow())),
                new ActivePowers(attributes,shadow), shared!=null?shared.dynamics():new MineDynamics(mine, level.getGameTime(), id.hashCode()), -1,
                mine == Mine.IRON ? new FerroUnstableVein(id) : null);
        if(shared==null){
            HubManager.place(level, sink -> MineLayout.buildRoom(mine, translated(chamber, sink)));
            fill(level, chamber, id);
        }
        long now = System.currentTimeMillis();
        MiningRound round = attributes.start(id, mine.ordinal(), now, MiningConfig.roundSeconds(mine),
                capacity(profile,effectiveDeck), MiningConfig.mineMultiplier(mine), MiningConfig.equipmentMultiplier(profile.tier()));
        chamber.powers().aspect.begin(now);
        Profile.save(player, profile.withRound(round));
        StrataSampleService.start(player, round, strataSample);
        FrenzyService.begin(player,id);
        active.put(player.getUUID(), chamber);
        player.stopRiding();
        spawn(player,level,chamber,shared==null?0:2);
        ItemStack tool = gear == null ? new ItemStack(ModContent.SERVICE_PICKAXE.get())
                : EvolvingTool.display(gear, gearLevel);
        var component = net.minecraft.core.component.DataComponents.TOOL;
        var properties = tool.get(component);
        double acceleration = attributes.acceleration();
        if(properties!=null && acceleration>1) {
            var rules=properties.rules().stream().map(r -> new net.minecraft.world.item.component.Tool.Rule(
                    r.blocks(),r.speed().map(v -> (float)(v*acceleration)),r.correctForDrops())).toList();
            tool.set(component,new net.minecraft.world.item.component.Tool(rules,properties.defaultMiningSpeed(),properties.damagePerBlock()));
        }
        if (gear == Gear.CRYSTAL) {
            var fortune = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.FORTUNE);
            tool.enchant(fortune, attributes.fortuneLevel());
        }
        player.getInventory().add(ServicePickaxe.bind(tool, id));
        show(player, false);
        PowerState.send(player, id, chamber.powers());
        // A assinatura é individual, sem tocar novamente ao regenerar o poço.
        MineArrival.play(player, chamber.mine());
        if (strataSample) StrataSampleService.announceStart(player, round);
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

    private static void spawn(ServerPlayer player,ServerLevel level,Chamber chamber,int side){
        HubLayout.Point p = chamber.mine().spawn();
        player.teleportTo(level, p.x() + chamber.offset() + 0.5 + side, p.y(), p.z() + 0.5, p.yaw(), 0);
        player.resetFallDistance();
    }

    static int collect(ServerPlayer player, Map<String, Integer> drops) {
        return collect(player,drops,null);
    }

    static int collect(ServerPlayer player, Map<String, Integer> drops,BlockPos manualOre) {
        return collect(player,drops,manualOre,null);
    }

    static int collect(ServerPlayer player, Map<String, Integer> drops,BlockPos manualOre,SynergyService.Contact contact) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return 0;
        Profile profile = Profile.of(player);
        long now = System.currentTimeMillis();
        var chamber = chamber(player);
        if (chamber == null || chamber.powers().cosmic.blocked(now)) return 0;
        advanceCosmic(player, chamber, now);
        profile = Profile.of(player);
        double factor = chamber.powers().cosmic.yieldFactor(now);
        if (factor == 1 && chamber.powers().aspect.card != FluxCard.TIME && chamber.deck().equipped(FluxCard.TIME) > 0)
            factor += chamber.deck().boundedBonus(FluxCard.TIME, .40);
        final double yield = chamber.powers().cosmic.phase()==CosmicSacrifice.Phase.LIGHT || chamber.powers().cosmic.phase()==CosmicSacrifice.Phase.SHADOW
                ?factor:Math.min(3,factor*ArcanaAspect.wheelYield(chamber.deck(),now-profile.round().startedAt())*chamber.powers().boon.yield(now));
        if (yield != 1) drops.replaceAll((key, count) -> CosmicSacrifice.scale(count, yield, player.getRandom().nextDouble()));
        chamber.powers().boon.applyDrops(drops,now,player.getRandom()::nextDouble);
        chamber.powers().aspect.applyDrops(drops,now,player.getRandom()::nextDouble);
        // Final post-modifier lot; never stack two conversions or transform previously banked units.
        if(contact!=null){
            final var current=profile;final int[] accepted={0};
            if(SynergyService.refine(player,contact,current.round(),drops,lot->{
                int expected=lot.values().stream().mapToInt(Integer::intValue).sum();
                if(expected<1 || current.round().capacity()-current.round().used()<expected)return false;
                accepted[0]=storeLot(player,chamber,current,now,lot,null);
                return accepted[0]==expected;
            }))return accepted[0];
            if(accepted[0]>0)return accepted[0]; // Even a partial receipt is never stored twice.
        }
        var refined=manualOre==null?null:GemMasteryService.refined(player,chamber,profile.round(),drops,now);
        return storeLot(player,chamber,profile,now,refined==null?drops:refined,refined==null?null:manualOre);
    }

    private static int storeLot(ServerPlayer player,Chamber chamber,Profile profile,long now,Map<String,Integer> lot,BlockPos refinedAt){
        int before=profile.round().used();
        MiningRound result=profile.round().collect(lot,now);
        if (result == profile.round()) return 0;
        int accepted=Math.max(0,result.used()-before);
        Profile awarded=ProgressionService.awardMining(profile,player,accepted,result.mine(),chamber(player).deck(),chamber.powers().aspect.xp(now)*chamber.powers().boon.xp(now)).withRound(result);
        Profile.save(player,awarded);
        if(refinedAt!=null && accepted>0)GemMasteryService.acceptedRefinement(player,result,refinedAt);
        show(player, false);
        if (result.used() == result.capacity()) {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.8F, 0.9F);
        } else {
            player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.22F, 1.4F);
        }
        return accepted;
    }

    static void tick(ServerPlayer player) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        MiningRound round = Profile.of(player).round();
        Chamber chamber = chamber(player);
        long now = System.currentTimeMillis();
        if (!round.active()) {
            if (inMines(player)) finish(player, true);
            return;
        }
        if (chamber == null || !inMines(player) || !chamber.contains(player)) {
            finish(player, true);
            return;
        }
        if (now >= round.endsAt()) {
            finish(player,true,FerroUnstableVein.End.OTHER,true);
            return;
        }
        advanceCosmic(player, chamber, now);
        settleShadow(player,chamber,now);
        round = Profile.of(player).round();
        if (player.tickCount % 20 != 0) return;
        PowerState.send(player,round.id(),chamber.powers());
        ServerLevel level = player.serverLevel();
        if (level.getGameTime() >= chamber.resetAt()) {
            var active=chambers(player.server);
            var resistance=new MineralResistance();
            long deadline=level.getGameTime()+20L*MiningConfig.resetSeconds(chamber.mine());
            int slot=0;
            for(var entry:active.entrySet()){
                var old=entry.getValue();
                if(old.x()!=chamber.x())continue;
                var member=player.server.getPlayerList().getPlayer(entry.getKey());
                if(member!=null && inMines(member)){
                    if(MineLayout.inPit(old.mine(),member.getBlockX()-old.offset(),
                            Math.min(member.getBlockY(),MineLayout.FLOOR),member.getBlockZ())
                            && member.getY()<MineLayout.FLOOR+1)spawn(member,level,old,2*slot);
                    hint(member,"regenerated");
                    member.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.BLOCKS,.6f,1.4f);
                }
                slot++;
                entry.setValue(new Chamber(old.mine(),old.x(),deadline,old.cycle()+1,old.attributes(),resistance,
                        old.combo(),old.powers(),old.dynamics(),old.lastDynamicSignal(),old.vein()));
            }
            chamber=active.get(player.getUUID());
            fill(level,chamber,round.id());
        } else if ((chamber.resetAt() - level.getGameTime() + 19) / 20 == 10) {
            hint(player, "reset_soon", 10);
        }
        chamber = updateDynamics(player, chamber, level.getGameTime());
        chambers(player.server).put(player.getUUID(), chamber);
        int seconds = round.secondsLeft(now);
        if (seconds <= 5) player.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
        show(player, false);
    }

    private static void settleShadow(ServerPlayer player,Chamber chamber,long now) {
        if(chamber==null||!chamber.powers().aspect.settle(now))return;
        Profile profile=Profile.of(player);
        if(profile.cards().nextShadow()==chamber.powers().aspect.card)
            Profile.save(player,profile.withCards(profile.cards().consumeShadow(),0));
    }

    private static void advanceCosmic(ServerPlayer player, Chamber chamber, long now) {
        var cosmic = chamber.powers().cosmic;
        var previous = cosmic.phase();
        long extension = cosmic.advance(now);
        if (extension > 0) {
            var profile = Profile.of(player);
            Profile.save(player, profile.withRound(profile.round().extend(extension)));
        }
        if (previous != cosmic.phase()) {
            if (cosmic.phase() == CosmicSacrifice.Phase.LIGHT) hint(player, "cosmic_light");
            if (cosmic.phase() == CosmicSacrifice.Phase.SHADOW) hint(player, "cosmic_shadow");
            if (cosmic.phase() == CosmicSacrifice.Phase.SPENT) hint(player, "cosmic_spent");
            show(player, false);
        }
    }

    private static Chamber updateDynamics(ServerPlayer player, Chamber chamber, long gameTime) {
        var state = chamber.dynamics().state(gameTime);
        var vein = chamber.vein();
        if (vein != null && vein.expire(gameTime)) hint(player, "vein_lost");
        if (state.signalKey() != chamber.lastDynamicSignal()) {
            chamber = chamber.withLastDynamicSignal(state.signalKey());
            if (state.phase() == MineDynamics.Phase.WARNING || state.phase() == MineDynamics.Phase.ACTIVE) {
                var zone = Component.translatable(MineDynamics.zoneNameKey(state.zone()));
                String mine = br.com.mineflux.core.MineTheme.of(chamber.mine()).key;
                String phase = state.phase() == MineDynamics.Phase.WARNING ? "warning" : "active";
                var round = Profile.of(player).round();
                boolean guidingVein = vein != null && (vein.phase() == FerroUnstableVein.Phase.STABILIZED
                        || (vein.phase() == FerroUnstableVein.Phase.STABILIZING && vein.zone() == state.zone()));
                if (guidingVein) {
                    // A abertura do pulso não deve apagar progresso ou o aviso da saída física.
                    if (vein.announcePulse(state) && round.used() < round.capacity())
                        hint(player, "vein_started", FerroUnstableVein.ORE_BLOCKS, zone);
                } else if (vein != null && vein.offered(round, System.currentTimeMillis(), state)) {
                    hint(player, "vein_offer", zone, Economy.abbreviated(FerroUnstableVein.BONUS));
                } else {
                    hint(player, "dynamic." + mine + "." + phase, zone, state.secondsRemaining());
                }
                player.playNotifySound(state.phase() == MineDynamics.Phase.WARNING
                                ? SoundEvents.NOTE_BLOCK_HAT.value() : SoundEvents.PLAYER_LEVELUP,
                        SoundSource.BLOCKS, 0.55F, chamber.mine() == Mine.MAGMA ? 0.75F : 1.45F);
            }
        }

        if (state.phase() == MineDynamics.Phase.WARNING || state.phase() == MineDynamics.Phase.ACTIVE) {
            var particle = switch(chamber.mine()) {
                case IRON -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
                case CRYSTAL -> net.minecraft.core.particles.ParticleTypes.END_ROD;
                case MAGMA -> net.minecraft.core.particles.ParticleTypes.FLAME;
                case GLACIAL -> net.minecraft.core.particles.ParticleTypes.SNOWFLAKE;
                case RADIOACTIVE -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
                case ABYSSAL -> net.minecraft.core.particles.ParticleTypes.WITCH;
                case COSMIC -> net.minecraft.core.particles.ParticleTypes.END_ROD;
                case FLUX -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
            };
            player.serverLevel().sendParticles(player, particle, false,
                    chamber.x() + MineDynamics.zoneCenterX(state.zone()) + 0.5,
                    MineLayout.FLOOR + 1.2,
                    MineDynamics.zoneCenterZ(state.zone()) + 0.5,
                    state.phase() == MineDynamics.Phase.WARNING ? 5 : 10,
                    1.2, 0.1, 1.2, 0.01);
        }
        return chamber;
    }

    static boolean acceptVein(ServerPlayer player, BlockPos target) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return false;
        Chamber chamber = chamber(player);
        if (!player.isAlive() || player.isCreative() || player.isSpectator()
                || !inMines(player) || chamber == null || chamber.vein() == null || !chamber.contains(player)) return false;
        int ring = Math.max(Math.abs(target.getX() - chamber.x()), Math.abs(target.getZ()));
        if (target.getY() != MineLayout.FLOOR || ring <= MineLayout.PIT || ring >= MineLayout.ROOM
                || player.distanceToSqr(target.getX()+.5,target.getY()+.5,target.getZ()+.5)>36) return false;
        boolean crouching = player.isShiftKeyDown();
        boolean loan = validLoan(player, player.getMainHandItem());
        if (!crouching && !loan) return false;
        long gameTick = player.serverLevel().getGameTime();
        long now = System.currentTimeMillis();
        var state = chamber.dynamics().state(gameTick);
        var round = Profile.of(player).round();
        var vein = chamber.vein();
        var cue = vein.ringCue(round, now, gameTick, state, crouching, loan);
        if (cue != FerroUnstableVein.RingCue.ACCEPT) {
            showVeinRingCue(player, cue, vein);
            return false;
        }
        if (!vein.accept(round, now, gameTick, state)) return false;
        var zone = Component.translatable(MineDynamics.zoneNameKey(chamber.vein().zone()));
        if (state.phase() == MineDynamics.Phase.WARNING) hint(player, "vein_waiting", zone);
        else hint(player, "vein_started", FerroUnstableVein.ORE_BLOCKS, zone);
        show(player, false);
        return true;
    }

    private static void showVeinRingCue(ServerPlayer player, FerroUnstableVein.RingCue cue, FerroUnstableVein vein) {
        switch (cue) {
            case USE_WHILE_CROUCHED -> hint(player, "vein_ring_controls", Component.keybind("key.sneak"),
                    Component.keybind("key.use"));
            case EQUIP_LOAN -> hint(player, "vein_ring_tool");
            case WAIT_FOR_WARNING -> hint(player, "vein_ring_wait");
            case NO_SPACE -> hint(player, "vein_ring_space", FerroUnstableVein.ORE_BLOCKS);
            case WINDOW_CLOSED -> hint(player, "vein_ring_closed");
            case ACCEPTED_WAITING -> hint(player, "vein_waiting",
                    Component.translatable(MineDynamics.zoneNameKey(vein.zone())));
            case ACCEPTED_ACTIVE -> hint(player, "vein_progress", vein.progress(), FerroUnstableVein.ORE_BLOCKS,
                    Component.translatable(MineDynamics.zoneNameKey(vein.zone())));
            case ATTEMPT_FULL -> hint(player, "vein_bag_full");
            case EXTRACT -> hint(player, "vein_stable", Economy.abbreviated(FerroUnstableVein.BONUS));
            case LOST -> hint(player, "vein_lost");
            case NONE, ACCEPT -> { }
        }
    }

    static Component recordVeinOre(ServerPlayer player, String roundId, BlockPos position, boolean manualOre, int accepted) {
        Chamber chamber = chamber(player);
        if (chamber == null || chamber.vein() == null || !manualOre) return null;
        long gameTick = player.serverLevel().getGameTime();
        var vein = chamber.vein();
        var round = Profile.of(player).round();
        if (!vein.ore(round, roundId, System.currentTimeMillis(), gameTick,
                chamber.dynamics().state(gameTick), position.getX() - chamber.x(), position.getZ(),
                position.asLong(), manualOre, accepted)) return null;
        if (vein.phase() == FerroUnstableVein.Phase.STABILIZED || round.used() >= round.capacity())
            return fullBagNotice(vein.phase());
        return Component.translatable("msg.mineflux.vein_progress", vein.progress(), FerroUnstableVein.ORE_BLOCKS,
                Component.translatable(MineDynamics.zoneNameKey(vein.zone())));
    }

    private static Component fullBagNotice(FerroUnstableVein.Phase vein) {
        if (vein == FerroUnstableVein.Phase.STABILIZED)
            return Component.translatable("msg.mineflux.vein_stable", Economy.abbreviated(FerroUnstableVein.BONUS));
        if (vein == FerroUnstableVein.Phase.STABILIZING)
            return Component.translatable("msg.mineflux.vein_bag_full");
        return Component.translatable("msg.mineflux.bag_full");
    }

    static Component fullBagNotice(ServerPlayer player) {
        var chamber = chamber(player);
        if(chamber!=null){
            var r=Profile.of(player).round();
            if(RimRescue.canReturn(r,r.id(),r.secondsLeft(System.currentTimeMillis()),
                    rescueSite(chamber,player,player.blockPosition())))
                return Component.translatable("round.mineflux.rim.hint",Component.keybind("key.mineflux.hub"));
        }
        return fullBagNotice(chamber == null || chamber.vein() == null ? null : chamber.vein().phase());
    }

    private static RimRescue.Site rescueSite(Chamber chamber,ServerPlayer player,BlockPos feet) {
        return new RimRescue.Site(chamber.mine().ordinal(),chamber.contains(player),
                feet.getX()-chamber.x(),feet.getY(),feet.getZ());
    }

    /** Ação explícita, validada a partir do jogador do pacote. Não encerra, coleta, paga ou escava. */
    public static void returnToRim(ServerPlayer player,String requestedRound) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if(!inMines(player) || !player.isAlive() || player.isRemoved() || player.isCreative()
                || player.isSpectator() || player.isPassenger())return;
        var room=chamber(player);
        if(room==null)return;
        var round=Profile.of(player).round();
        var feet=player.blockPosition();
        if(!RimRescue.canReturn(round,requestedRound,round.secondsLeft(System.currentTimeMillis()),
                rescueSite(room,player,feet)))return;
        var level=player.serverLevel();
        int y=MineLayout.FLOOR+1;
        var land=br.com.mineflux.core.RimRescue.landing(feet.getZ(),(dx,z)->{
            var to=new BlockPos(room.x()+dx,y,z);
            if(!level.hasChunkAt(to) || !level.getBlockState(to.below()).isFaceSturdy(level,to.below(),net.minecraft.core.Direction.UP)
                    || !level.getBlockState(to).isAir() || !level.getBlockState(to.above()).isAir())return false;
            var body=player.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(to.getBottomCenter());
            if(!level.noCollision(player,body))return false;
            // Colisão entre jogadores não é garantida pelas regras de empurrão de equipes.
            for(var other:level.players())
                if(other!=player && other.isAlive() && !other.isSpectator() && other.getBoundingBox().intersects(body))return false;
            return true;
        });
        if(land==null){
            player.displayClientMessage(Component.translatable("round.mineflux.rim.unavailable"),true);
            return;
        }
        player.teleportTo(level,room.x()+land.x()+.5,y,land.z()+.5,player.getYRot(),player.getXRot());
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.resetFallDistance();
        player.displayClientMessage(Component.translatable("round.mineflux.rim.arrived"),true);
    }

    /** Nunca chamado pelo menu: o servidor confirma o ponto físico no instante do fechamento. */
    static void finishExit(ServerPlayer player) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        Chamber chamber = chamber(player);
        BlockPos pos = player.blockPosition();
        if (!inMines(player) || chamber == null || !chamber.contains(player)
                || !MineLayout.onExit(chamber.mine(), pos.getX() - chamber.offset(), pos.getY(), pos.getZ())) return;
        boolean valid=player.isAlive() && !player.isCreative() && !player.isSpectator();
        finish(player,true,valid?FerroUnstableVein.End.PHYSICAL_EXIT:FerroUnstableVein.End.OTHER,valid);
    }

    /** Ação explícita do jogador na interface, distinta de resgate, morte e logout. */
    public static void finishRequested(ServerPlayer player) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        finish(player,true,FerroUnstableVein.End.OTHER,true);
    }

    public static void finish(ServerPlayer player, boolean returnToHub) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        finish(player,returnToHub,FerroUnstableVein.End.OTHER,false);
    }

    private static void finish(ServerPlayer player,boolean returnToHub,FerroUnstableVein.End end,boolean normalCompletion) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        finish(player, returnToHub, end, normalCompletion, true);
    }

    private static void finish(ServerPlayer player,boolean returnToHub,FerroUnstableVein.End end,
                               boolean normalCompletion,boolean announceReturn) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        long now = System.currentTimeMillis();
        Chamber chamber = chamber(player);
        settleShadow(player,chamber,now);
        Profile profile = Profile.of(player);
        long bonus = chamber == null || chamber.vein() == null ? 0 : chamber.vein().finish(profile.round(), now, end);
        MiningRound round = profile.round().finish(now, MiningConfig.prices(), bonus);
        if (round != profile.round()) {
            if(normalCompletion && chamber!=null && chamber.mine()==Mine.MAGMA && inMines(player)
                    && chamber.contains(player) && player.isAlive() && !player.isCreative() && !player.isSpectator()){
                long xp=br.com.mineflux.core.Balance.magmaSettlementTransition(profile.round(),round);
                profile=ProgressionService.awardExperience(profile,player,xp);
            }
            // Recibo passa a não-ativo no mesmo save em que o XP entra; venda/reabertura não repetem.
            Profile.save(player,profile.withRound(round));
        }
        chambers(player.server).remove(player.getUUID());
        player.getPersistentData().remove("mineflux_frenzy");
        clearLoans(player);
        if (returnToHub) {
            HubManager.returnFromMine(player);
            show(player, announceReturn && round.exists());
            if (round.exitBonus() > 0 && bonus > 0) hint(player, "vein_reward", Economy.abbreviated(round.exitBonus()));
            if (announceReturn)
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

    public static void activatePower(ServerPlayer player, String roundId, Slot slot) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (!inMines(player) || !player.isAlive() || player.isCreative() || player.isSpectator()) return;
        var round = Profile.of(player).round();
        Chamber chamber = chamber(player);
        if (!round.active() || !round.id().equals(roundId) || System.currentTimeMillis() >= round.endsAt()
                || chamber == null || !chamber.contains(player)) return;

        ActivePowers powers = chamber.powers();
        if(slot==Slot.CARD && player.isShiftKeyDown()) {
            if (powers.cycleCard()) {
                PowerState.send(player, roundId, powers);
                hint(player, "arcana_power_selected", Component.translatable(powers.power(Slot.CARD).nameKey()));
            }
            return;
        }
        if (powers.cosmic.blocked(System.currentTimeMillis()) || powers.aspect.suppressPower(System.currentTimeMillis())) {
            hint(player, "power_temporarily_blocked");
            return;
        }
        ActivePower power = powers.power(slot);
        if (power == ActivePower.NONE) return;
        if (power == ActivePower.COSMIC_SACRIFICE && powers.cosmic.phase() != CosmicSacrifice.Phase.READY) {
            hint(player, "cosmic_spent"); return;
        }
        if (!validLoan(player, player.getMainHandItem())) {
            hint(player, "power_needs_tool");
            return;
        }
        long now = player.serverLevel().getGameTime();
        switch (powers.readiness(slot, now,System.currentTimeMillis())) {
            case UNAVAILABLE -> { return; }
            case COOLDOWN -> {
                hint(player, "power_cooldown", (powers.readyAt(slot) - now + 19) / 20);
                return;
            }
            case ENERGY -> {
                hint(player, "power_energy", powers.cost(power,System.currentTimeMillis()));
                return;
            }
            case READY -> { }
        }

        if (round.used() >= round.capacity()) {
            player.displayClientMessage(fullBagNotice(player), true);
            return;
        }
        if (power == ActivePower.COSMIC_SACRIFICE) {
            long wallNow = System.currentTimeMillis();
            if(powers.boon.active(wallNow)) {hint(player,"boon_active");return;}
            if (round.endsAt() - wallNow <= CosmicSacrifice.SACRIFICE_MS) {
                hint(player, "cosmic_time"); return;
            }
            if (!powers.spend(slot, now,wallNow)) return;
            powers.cosmic.start(wallNow, powers.aspect.card==FluxCard.TIME?0:.5);
            PowerState.send(player, roundId, powers);
            hint(player, "cosmic_sacrifice");
            return;
        }
        if(ArcanaBoon.supports(power)) {
            long wallNow=System.currentTimeMillis();
            if(powers.cosmic.phase()==CosmicSacrifice.Phase.LIGHT||powers.cosmic.phase()==CosmicSacrifice.Phase.SHADOW) {
                hint(player,"boon_active");return;
            }
            if(!powers.boon.canStart(power,wallNow)) {
                player.displayClientMessage(Component.translatable("msg.mineflux.boon_active"),true);return;
            }
            if(!powers.spend(slot,now,wallNow))return;
            powers.boon.start(power,wallNow);
            if(power==ActivePower.AWAKENING) {
                Profile current=Profile.of(player);
                Profile.save(player,current.withRound(current.round().extend(25_000)));
            }
            if(power==ActivePower.HARMONY && powers.aspect.card!=FluxCard.TIME) {powers.aspect.purify();settleShadow(player,chamber,wallNow);}
            player.serverLevel().sendParticles(player,net.minecraft.core.particles.ParticleTypes.END_ROD,false,
                    player.getX(),player.getY()+1,player.getZ(),24,.5,.8,.5,.04);
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8F,1.25F);
            hint(player,"power_activated",Component.translatable(power.nameKey()));
            PowerState.send(player,roundId,powers);show(player,false);return;
        }
        if(powers.aspect.suppressDerived(System.currentTimeMillis())) {hint(player,"power_invalid_target");return;}
        var targets = GearMining.activeTargets(player, chamber, power);
        if (targets.isEmpty()) {
            hint(player, "power_invalid_target");
            return;
        }
        if(!powers.spend(slot, now,System.currentTimeMillis())) return;
        PowerState.send(player, roundId, powers);
        GearMining.breakActive(player, chamber, targets);
        hint(player, "power_activated", Component.translatable(power.nameKey()));
    }

    public static void activateFrenzy(ServerPlayer player,String roundId){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;FrenzyService.activate(player,roundId);}

    public static void recover(ServerPlayer player) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        // Após reconectar, sincroniza o recibo sem tomá-lo como pedido de abrir a tela.
        if (inMines(player) || Profile.of(player).round().active())
            finish(player, true, FerroUnstableVein.End.OTHER, false, false);
        else show(player, false);
    }

    public static void sell(ServerPlayer player, String id) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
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
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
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
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        Profile profile = Profile.of(player);
        var access = access(profile, mine);
        if (access.unlocked()) return;
        if (access.levelsMissing() > 0) {
            hint(player, "access_level", access.requiredLevel(), access.levelsMissing());
            return;
        }
        long cost = access.unlockCost();
        if (access.coinsMissing() > 0) {
            hint(player, "access_purchase_coins", cost, access.coinsMissing());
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

    private static int capacity(Profile profile) { return capacity(profile,profile.cards()); }
    private static int capacity(Profile profile,CardAlbum deck) {
        return capacity(profile, deck, profile.tier());
    }
    private static int capacity(Profile profile, CardAlbum deck, int tier) {
        var progression=profile.progression();
        int base=MiningConfig.capacity(tier)+Math.max(0,(int)Math.ceil(
                progression.skillBonus(Effect.CAPACITY)+progression.upgradeBonus(Effect.CAPACITY)));
        return scaledCapacity(base,deck.capacityFactor());
    }

    public static void show(ServerPlayer player, boolean open) {
        Profile profile = Profile.of(player);
        MiningRound round = profile.round();
        Chamber chamber = chamber(player);
        var dynamic = chamber == null ? MineDynamics.State.NONE
                : chamber.dynamics().state(player.serverLevel().getGameTime());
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
        if(chamber!=null && chamber.powers().boon.active(System.currentTimeMillis())) {
            var boon=chamber.powers().boon; long time=System.currentTimeMillis();
            deckBonus="@"+boon.power(time).name()+"|"+boon.remaining(time);
        }
        if(chamber!=null && chamber.powers().cosmic.phase()!=CosmicSacrifice.Phase.READY && chamber.powers().cosmic.phase()!=CosmicSacrifice.Phase.SPENT) {
            deckBonus="#"+chamber.powers().cosmic.phase().name();
        }
        if(chamber!=null && chamber.powers().aspect.active(System.currentTimeMillis())) {
            var aspect=chamber.powers().aspect;
            deckBonus="!"+aspect.card.id()+"|"+aspect.remaining(System.currentTimeMillis());
        }
        boolean inChamber = round.active() && chamber != null && inMines(player) && chamber.contains(player);
        int veinStatus = !inChamber || chamber.vein() == null ? FerroUnstableVein.HUD_NONE
                : chamber.vein().hudStatus(round, System.currentTimeMillis(), player.serverLevel().getGameTime(), dynamic);
        var nextDeck = profile.cards().withoutBonus(profile.cards().nextShadow());
        int nextBag = capacity(profile, nextDeck);
        int upgradedBag = profile.tier() >= MiningConfig.MAX_TIER ? nextBag
                : capacity(profile, nextDeck, profile.tier() + 1);
        PacketDistributor.sendToPlayer(player, new Network.MineState(
                round, round.secondsLeft(System.currentTimeMillis() + (chamber == null ? 0
                        : chamber.powers().cosmic.freezeRemaining(System.currentTimeMillis()))), reset, profile.tier(),
                round.exists()?round.capacity():capacity(profile), MiningConfig.upgradeCost(profile.tier()),
                MiningConfig.prices(), java.util.Arrays.stream(Mine.values()).map(MiningConfig::unlockCost).toList(),
                deckBonus, dynamic.phase().ordinal(), dynamic.zone(), dynamic.secondsRemaining(), open,
                StrataSampleService.status(player, round), veinStatus, inChamber ? chamber.x() : Integer.MIN_VALUE,
                veinStatus >= FerroUnstableVein.HUD_IN_PROGRESS ? chamber.vein().zone() : -1, nextBag, upgradedBag));
    }

    static void hint(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("msg.mineflux." + key, args), true);
    }

    private MineManager() {}
}
