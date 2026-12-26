package br.com.mineflux.mine;

import br.com.mineflux.player.ProfileBoundary;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.net.ProgressionService;
import br.com.mineflux.net.GearMasteryService;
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
    private static final java.util.Set<java.util.UUID> NOTIFYING = new java.util.HashSet<>();
    private static final Map<ServerPlayer, MineAdmission.PortalContact> PORTAL_CONTACT = new java.util.WeakHashMap<>();

    public static void register(IEventBus bus) {
        ProfileBoundary.listen(bus,PlayerTickEvent.Post.class,MineEvents::onPlayerTick);
        bus.addListener(MineCommands::register);
        br.com.mineflux.qa.TestService.register(bus);
        AdminService.register(bus);
        ProfileBoundary.listen(bus,net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class,(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e)->{
            if(e.getEntity() instanceof ServerPlayer target && MineManager.inMines(target)
                    && e.getSource().getEntity() instanceof ServerPlayer source && source!=target)e.setCanceled(true);
        });
        bus.addListener(br.com.mineflux.net.MiningFeedback::send);
        bus.addListener(MineEvents::onCollectCombo);
        bus.addListener(SnapWaveAdapter::collection);
        bus.addListener(FrenzyService::collect);
        ProfileBoundary.listen(bus,PlayerEvent.BreakSpeed.class,MineEvents::onBreakSpeed);
        ProfileBoundary.listen(bus,BlockEvent.BreakEvent.class,MineEvents::onBreak);
        ProfileBoundary.listen(bus,BlockDropsEvent.class,MineEvents::onDrops);
        ProfileBoundary.listen(bus,PlayerInteractEvent.RightClickBlock.class,MineEvents::onUseBlock);
        ProfileBoundary.listen(bus,PlayerInteractEvent.RightClickItem.class,MineEvents::onUseItem);
        ProfileBoundary.listen(bus,ItemTossEvent.class,MineEvents::onToss);
        ProfileBoundary.listen(bus,LivingDeathEvent.class,MineEvents::onDeath);
        ProfileBoundary.listen(bus,PlayerEvent.PlayerLoggedOutEvent.class,MineEvents::onLogout);
        ProfileBoundary.listen(bus,PlayerEvent.StartTracking.class,(PlayerEvent.StartTracking e)->{
            if(e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer actor)
                InfinityService.startedTracking(viewer,actor);
        });
        ProfileBoundary.listen(bus,PlayerEvent.PlayerRespawnEvent.class,(PlayerEvent.PlayerRespawnEvent e)->{if(e.getEntity() instanceof ServerPlayer p)InfinityService.refreshAppearance(p);});
        ProfileBoundary.listen(bus,PlayerEvent.PlayerChangedDimensionEvent.class,(PlayerEvent.PlayerChangedDimensionEvent e)->{if(e.getEntity() instanceof ServerPlayer p)InfinityService.refreshAppearance(p);});
        ProfileBoundary.listen(bus,PlayerEvent.PlayerLoggedInEvent.class,(PlayerEvent.PlayerLoggedInEvent e)->{if(e.getEntity() instanceof ServerPlayer p) InfinityService.sync(p,false,false);});
        ProfileBoundary.listen(bus,BlockEvent.EntityPlaceEvent.class,(BlockEvent.EntityPlaceEvent e)-> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                    && level.dimension().equals(MineManager.MINES)) e.setCanceled(true);
        });
        ProfileBoundary.listen(bus,ExplosionEvent.Detonate.class,(ExplosionEvent.Detonate e)-> {
            if (e.getLevel().dimension().equals(MineManager.MINES)) {
                e.getAffectedBlocks().clear();
                e.getAffectedEntities().clear();
            }
        });
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MineManager.tick(player);
        DuoService.tick(player);
        FrenzyService.tick(player);
        InfinityService.advance(player);
        ResonanceService.tick(player);
        if (player.isSpectator()) {
            PORTAL_CONTACT.remove(player);
            return;
        }
        if (player.tickCount % 5 != 0) return;
        BlockPos pos = player.blockPosition();
        if (HubManager.inHub(player)) {
            var portal = MineLayout.hubPortal(pos.getX(), pos.getY(), pos.getZ());
            if (portal == null || player.isCreative()) PORTAL_CONTACT.remove(player);
            else MineManager.enterFromPortal(player, portal, PORTAL_CONTACT.computeIfAbsent(
                    player, ignored -> new MineAdmission.PortalContact()));
            if (HubManager.inHub(player)) portalParticles(player);
            return;
        }
        PORTAL_CONTACT.remove(player);
        if (MineManager.inMines(player)) {
            MineManager.Chamber chamber = MineManager.chamber(player);
            if(chamber!=null && player.tickCount%20==0)InfinityService.tick(player);
            if (chamber != null && MineLayout.onExit(chamber.mine(), pos.getX() - chamber.offset(), pos.getY(), pos.getZ())) {
                MineManager.finishExit(player);
            } else if (player.tickCount % 100 == 0) {
                player.getFoodData().setFoodLevel(20);
            }
        }
    }

    private static void portalParticles(ServerPlayer player) {
        int budget=br.com.mineflux.core.NexusMaintenance.portalBudget(MiningConfig.hubParticleIntensity());
        if(budget==0||player.tickCount%5!=0)return;
        int emitted=0;
        for (MineLayout.Mine mine : MineLayout.Mine.values()) {
            int i=mine.ordinal();int[] center=MineLayout.portalCenter(mine);
            double dx=player.getX()-center[0],dz=player.getZ()-center[1];
            if(dx*dx+dz*dz>22*22)continue;
            var type=switch(i){
                case 0,6 -> ParticleTypes.END_ROD;
                case 1,5 -> ParticleTypes.WITCH;
                case 2 -> ParticleTypes.FLAME;
                case 3 -> ParticleTypes.SNOWFLAKE;
                case 4 -> ParticleTypes.HAPPY_VILLAGER;
                default -> ParticleTypes.PORTAL;
            };
            double t=player.serverLevel().getGameTime()*.065+i;
            double z=MineLayout.portalPlaneZ(mine)+.5+(i<4?.7:-.7);
            for(int n=0;n<budget&&emitted<20;n++,emitted++){
                double a=t*(i%2==0?1:-1)+n*Math.PI*2/budget;
                double r=.55+.35*Math.sin(t*.7+n*.8);
                double x=center[0]+.5+3.65*r*Math.cos(a),y=HubLayout.FLOOR+7.1+5.35*r*Math.sin(a);
                double depth=.22*Math.sin(a*2+t);
                player.serverLevel().sendParticles(player,type,false,x,y,z+depth,1,.015,.015,.015,.002);
            }
        }
    }

    static boolean allowed(ServerPlayer player, BlockPos pos) {
        MineManager.Chamber chamber = MineManager.chamber(player);
        var round = Profile.of(player).round();
        return !NOTIFYING.contains(player.getUUID()) && !player.isCreative() && !player.isSpectator() && chamber != null && chamber.contains(player)
                && chamber.mineable(pos) && !MineManager.supportsPartner(player,chamber,pos) && round.active() && System.currentTimeMillis() < round.endsAt()
                && !chamber.powers().cosmic.blocked(System.currentTimeMillis())
                && !(GearMining.derived(player)&&chamber.powers().aspect.suppressDerived(System.currentTimeMillis()));
    }

    private static void onCollectCombo(MiningResultEvent event) {
        var chamber = MineManager.chamber(event.miner);
        if (chamber == null || !Profile.of(event.miner).round().id().equals(event.roundId)) return;
        var combo = chamber.combo();
        if (!chamber.powers().aspect.suppressCombo(System.currentTimeMillis()) && combo.collect(event.miner.serverLevel().getGameTime(), event.origin == MiningResultEvent.Origin.MANUAL,
                event.accepted)) {
            br.com.mineflux.net.ComboState.send(event.miner, event.roundId, combo);
            if (chamber.powers().recharge(System.currentTimeMillis())) {
                br.com.mineflux.net.PowerState.send(event.miner, event.roundId, chamber.powers());
            }
        }
    }

    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if(!(event.getEntity() instanceof ServerPlayer player)||!MineManager.inMines(player))return;
        float speed=event.getNewSpeed()*br.com.mineflux.core.Balance.BREAK_SPEED_SCALE;
        if(FrenzyService.active(player))speed*=br.com.mineflux.core.Balance.FRENZY_SPEED;
        var chamber = MineManager.chamber(player);
        var target = event.getPosition().orElse(null);
        if (chamber != null && target != null && chamber.mineable(target)) {
            speed *= chamber.dynamics().breakSpeedMultiplier(target.getX() - chamber.x(),
                    target.getZ(), player.serverLevel().getGameTime());
        }
        if(chamber!=null) {
            long now=System.currentTimeMillis();
            speed*=chamber.powers().boon.speed(now)*chamber.powers().aspect.speed(now)*br.com.mineflux.core.ArcanaAspect.wheelSpeed(chamber.deck(),now-Profile.of(player).round().startedAt());
        }
        event.setNewSpeed(speed);
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !MineManager.inMines(player)) return;
        if (!allowed(player, event.getPos())) {
            event.setCanceled(true);
        } else if (Profile.of(player).round().used() >= Profile.of(player).round().capacity()) {
            event.setCanceled(true);
            player.displayClientMessage(MineManager.fullBagNotice(player), true);
        } else {
            applyResistance(player, event);
        }
    }

    private static void applyResistance(ServerPlayer player, BlockEvent.BreakEvent event) {
        var chamber = MineManager.chamber(player);
        String block = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString();
        int maximum = br.com.mineflux.core.MineralResistance.integrity(block);
        if (maximum == 0 || !chamber.mine().generates(block)) return;

        boolean loan = MineManager.validLoan(player, player.getMainHandItem());
        boolean manual = !GearMining.derived(player);
        var attributes = chamber.attributes();
        boolean charged = manual && loan && player.isShiftKeyDown() && !chamber.powers().aspect.suppressCritical(System.currentTimeMillis()) && chamber.combo().spend();
        if (charged) br.com.mineflux.net.ComboState.send(player, Profile.of(player).round().id(), chamber.combo());
        var hit = chamber.resistance().strike(event.getPos().asLong(), maximum,
                loan ? chamber.powers().aspect.resistancePower(attributes.power()+ (chamber.deck().equipped(br.com.mineflux.core.FluxCard.EXPANSION)>0?1:0),System.currentTimeMillis()) : 1,
                loan && manual && !chamber.powers().aspect.suppressCritical(System.currentTimeMillis()) ? attributes.criticalChance() : 0,
                charged ? 0 : loan && manual ? player.getRandom().nextDouble() : 1);
        if (hit.remaining() > 0) event.setCanceled(true);
        if (manual) {
            var label = net.minecraft.network.chat.Component.translatable(
                    hit.critical() ? "hud.mineflux.integrity_critical" : "hud.mineflux.integrity",
                    hit.remaining(), maximum);
            player.displayClientMessage(label, true);
        }
    }

    private static void publishContractFeedback(ServerPlayer player, br.com.mineflux.core.MiningRound round,
                                                 int strataProgress, net.minecraft.network.chat.Component veinNotice) {
        boolean strataChanged = br.com.mineflux.core.StrataSample.active(strataProgress);
        boolean fullBag = round.used() >= round.capacity();
        if (veinNotice != null && strataChanged)
            veinNotice = veinNotice.copy().append(" · ").append(StrataSampleService.shortNotice(strataProgress));
        if (veinNotice != null) player.displayClientMessage(veinNotice, true);
        else if (strataChanged) {
            // Mesmo na coleta que enche a mochila, não esconda uma Veia já estabilizada.
            var notice = fullBag ? MineManager.fullBagNotice(player).copy().append(" · ")
                    .append(StrataSampleService.shortNotice(strataProgress))
                    : StrataSampleService.progressNotice(strataProgress);
            player.displayClientMessage(notice, true);
        } else if (fullBag) player.displayClientMessage(MineManager.fullBagNotice(player), true);
        if (veinNotice != null || strataChanged) MineManager.show(player, false);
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
        var attributes = chamber.attributes();
        double fortune=attributes.fortuneBonus();
        if(fortune>0) drops.replaceAll((id,count)->{
            if(!Economy.PRICES.containsKey(id))return count;
            double expected=Math.max(0,count)*fortune;
            long extra=(long)Math.floor(expected)+(player.getRandom().nextDouble()<expected-Math.floor(expected)?1:0);
            return (int)Math.min(Integer.MAX_VALUE,(long)count+extra);
        });
        double rareChance=attributes.luck();
        if(player.getRandom().nextDouble()<rareChance)addRareDrop(drops,chamber.mine().ordinal());
        chamber.deck().applyDrops(drops,player.getRandom()::nextDouble);
        var synergy=attributes.synergy();
        boolean synergyActivated=ProgressionService.tryActivateSynergy(player,synergy,attributes.progression());
        if(synergyActivated) {
            if(synergy.extraDrops>0)addBonusToBestResource(drops,synergy.extraDrops);
            if(synergy.rareChance>0&&player.getRandom().nextDouble()<synergy.rareChance)addRareDrop(drops,chamber.mine().ordinal());
            synergyEffect(player,event.getPos(),synergy);
        }
        var before = Profile.of(player).round();
        boolean transmuted=!GearMining.derived(player) && MineManager.validLoan(player,event.getTool()) && InfinityService.transmute(player,before,drops);
        BlockPos manualOre=!GearMining.derived(player) && MineManager.validLoan(player,event.getTool())?event.getPos():null;
        var syContact=manualOre==null?null:SynergyService.contact(player,manualOre,BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString());
        int accepted = MineManager.collect(player, drops,manualOre,syContact);
        if (accepted > 0) {
            var after = Profile.of(player).round();
            String resource = after.resources().keySet().stream()
                    .filter(id -> after.resources().get(id) > before.resources().getOrDefault(id, 0))
                    .max(java.util.Comparator.comparingLong(id -> Economy.PRICES.getOrDefault(id, 0L))).orElseThrow();
            boolean rare = br.com.mineflux.core.CollectionVisuals.rarity(resource).ordinal()
                    >= br.com.mineflux.core.CollectionVisuals.Rarity.RARE.ordinal();
            var origin = GearMining.derived(player) ? MiningResultEvent.Origin.DERIVED : MiningResultEvent.Origin.MANUAL;
            int strataProgress = StrataSampleService.collect(player, before.id(), event.getPos(), accepted,
                    origin == MiningResultEvent.Origin.MANUAL,
                    BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString());
            NOTIFYING.add(player.getUUID());
            try {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                        new MiningResultEvent(player, before.id(), event.getPos(), accepted, origin, resource, rare));
            } finally {
                NOTIFYING.remove(player.getUUID());
            }
            net.minecraft.network.chat.Component veinNotice = null;
            if (origin == MiningResultEvent.Origin.MANUAL && MineManager.validLoan(player, event.getTool())) {
                String mined = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString();
                InfinityService.collect(player,after,mined,event.getPos(),transmuted);
                SynergyService.accepted(player,syContact,accepted);
                veinNotice = MineManager.recordVeinOre(player, before.id(), event.getPos(), mined.endsWith("_ore"), accepted);
            }
            publishContractFeedback(player, after, strataProgress, veinNotice);
            if (origin == MiningResultEvent.Origin.MANUAL && gear != null) {
                long minedValue = 0;
                for (var entry : after.resources().entrySet()) {
                    int gained = Math.max(0, entry.getValue() - before.resources().getOrDefault(entry.getKey(), 0));
                    minedValue = Economy.saturatedAdd(minedValue, Economy.saturatedMultiply(
                            Economy.PRICES.getOrDefault(entry.getKey(), 0L), gained));
                }
                GearMasteryService.recordAcceptedBlock(player, after.toolId(), after.toolLevel(), accepted,
                        minedValue);
            }
        }
        if (MineManager.validLoan(player,event.getTool()) && !chamber.powers().aspect.suppressExpansion(System.currentTimeMillis())) {
            GearMining.expand(player, chamber, event.getPos(), event.getState(),synergyActivated?synergy:null);
            if (accepted>0 && !GearMining.derived(player))
                ResonanceService.manual(player,chamber,event.getPos(),
                        BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).getPath());
        }
    }

    static void addRareDrop(Map<String,Integer> drops,int mine) {
        String item=switch (mine) {
            case 3 -> "minecraft:lapis_lazuli"; case 4 -> "minecraft:redstone";
            case 5 -> "minecraft:echo_shard"; case 6 -> "minecraft:quartz";
            case 7 -> "minecraft:ancient_debris"; case 1 -> "minecraft:diamond";
            default -> "minecraft:emerald";
        };
        drops.merge(item,1,(a,b)->a==Integer.MAX_VALUE?a:a+b);
    }

    private static void addBonusToBestResource(Map<String,Integer> drops,int amount) {
        String best=drops.keySet().stream().filter(Economy.PRICES::containsKey)
                .max(java.util.Comparator.comparingLong(id->Economy.PRICES.get(id))).orElse(null);
        if(best!=null)drops.merge(best,amount,(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
    }

    private static void synergyEffect(ServerPlayer player,BlockPos pos,ProgressionCatalog.Synergy synergy) {
        var particle=switch(synergy) {
            case CRYSTAL_RESONANCE -> ParticleTypes.END_ROD;
            case ERUPTION -> ParticleTypes.FLAME;
            case HYPERDRIVE -> ParticleTypes.ELECTRIC_SPARK;
            case ABYSSAL_COLLAPSE -> ParticleTypes.REVERSE_PORTAL;
            case DIMENSIONAL_RIFT -> ParticleTypes.PORTAL;
        };
        player.serverLevel().sendParticles(player,particle,false,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,22,.4,.5,.4,.08);
        var sound=switch(synergy) {
            case ERUPTION -> SoundEvents.FIRECHARGE_USE;
            case HYPERDRIVE -> SoundEvents.BEACON_ACTIVATE;
            case ABYSSAL_COLLAPSE, DIMENSIONAL_RIFT -> SoundEvents.PORTAL_TRAVEL;
            case CRYSTAL_RESONANCE -> SoundEvents.AMETHYST_BLOCK_RESONATE;
        };
        player.playNotifySound(sound,SoundSource.PLAYERS,.55F,1.2F);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(synergy.nameKey()),true);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().dimension().equals(MineManager.MINES)) return;
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && event.getEntity() instanceof ServerPlayer player && MineManager.acceptVein(player, event.getPos())) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
        event.setCanceled(true);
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
            InfinityService.cancelSnapVisual(player);
            MineManager.finish(player, true);
            MineManager.hint(player, "knockout");
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PORTAL_CONTACT.remove(player);
            InfinityService.forget(player);
            DuoService.cancel(player);
            if (!ProfileBoundary.isHeld(player) && Profile.of(player).round().active()) MineManager.finish(player, false);
        }
    }

    private MineEvents() {}
}
