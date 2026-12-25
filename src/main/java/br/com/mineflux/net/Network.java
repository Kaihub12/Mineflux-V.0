package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.ClientHandlers;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.ToolModule;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    /** Servidor -> cliente: saldo, experiência e pontos para o HUD. */
    public record ProfileSync(long coins, int unlocked, int level, long experience, long nextExperience,
                              int skillPoints) implements CustomPacketPayload {
        public static final Type<ProfileSync> TYPE = new Type<>(MineFlux.id("profile_sync"));
        public static final StreamCodec<ByteBuf, ProfileSync> CODEC = StreamCodec.of((buf, p) -> {
            ByteBufCodecs.VAR_LONG.encode(buf,p.coins());
            ByteBufCodecs.VAR_INT.encode(buf,p.unlocked());
            ByteBufCodecs.VAR_INT.encode(buf,p.level());
            ByteBufCodecs.VAR_LONG.encode(buf,p.experience());
            ByteBufCodecs.VAR_LONG.encode(buf,p.nextExperience());
            ByteBufCodecs.VAR_INT.encode(buf,p.skillPoints());
        }, buf -> new ProfileSync(ByteBufCodecs.VAR_LONG.decode(buf),ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),ByteBufCodecs.VAR_LONG.decode(buf),
                ByteBufCodecs.VAR_LONG.decode(buf),ByteBufCodecs.VAR_INT.decode(buf)));

        @Override
        public Type<ProfileSync> type() { return TYPE; }
    }

    /** Servidor -> cliente: abrir o menu de um NPC. */
    public record OpenMenu(int role) implements CustomPacketPayload {
        public static final Type<OpenMenu> TYPE = new Type<>(MineFlux.id("open_menu"));
        public static final StreamCodec<ByteBuf, OpenMenu> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenMenu::role, OpenMenu::new);

        @Override
        public Type<OpenMenu> type() { return TYPE; }
    }

    /** Servidor -> cliente: seleção contextual, nunca autoriza compras. */
    public record StationFocus(int station) implements CustomPacketPayload {
        public static final Type<StationFocus> TYPE=new Type<>(MineFlux.id("station_focus"));
        public static final StreamCodec<ByteBuf,StationFocus> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,StationFocus::station,StationFocus::new);
        public Type<StationFocus> type(){return TYPE;}
    }

    /** Cliente -> servidor: botão ou atalho. Valores em ServerActions. */
    public record Action(int action) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(MineFlux.id("action"));
        public static final StreamCodec<ByteBuf, Action> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::action, Action::new);

        @Override
        public Type<Action> type() { return TYPE; }
    }

    public record RoundAction(int action, String roundId, int tier) implements CustomPacketPayload {
        public static final Type<RoundAction> TYPE = new Type<>(MineFlux.id("round_action"));
        public static final StreamCodec<FriendlyByteBuf, RoundAction> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.roundId, 36);
                    buf.writeVarInt(p.tier);
                },
                buf -> new RoundAction(buf.readVarInt(), buf.readUtf(36), buf.readVarInt()));

        @Override
        public Type<RoundAction> type() { return TYPE; }
    }

    /** Mochila, recibo e configuração econômica do servidor. */
    public record MineState(MiningRound round, int secondsLeft, int resetLeft, int tier, int capacity,
                            long upgradeCost, Map<String, Long> prices, List<Long> unlockCosts, String deckBonus,
                            int dynamicPhase, int dynamicZone, int dynamicSeconds, boolean open,
                            int strataSample, int veinStatus, int chamberX, int veinZone, int nextBag, int upgradedBag) implements CustomPacketPayload {
        public static final Type<MineState> TYPE = new Type<>(MineFlux.id("mine_state"));
        public static final StreamCodec<FriendlyByteBuf, MineState> CODEC =
                StreamCodec.of((buf, state) -> state.write(buf), MineState::read);

        public MineState {
            if (!br.com.mineflux.core.StrataSample.active(strataSample)) strataSample = 0;
            if (!round.active() || veinStatus < 0
                    || veinStatus > br.com.mineflux.core.FerroUnstableVein.HUD_STABILIZED) veinStatus = 0;
            if (!round.active()) chamberX = Integer.MIN_VALUE;
            if (veinStatus < br.com.mineflux.core.FerroUnstableVein.HUD_IN_PROGRESS || veinZone < 0 || veinZone > 3) veinZone = -1;
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeUtf(round.id(), 36);
            buf.writeVarInt(round.mine());
            buf.writeVarInt(round.capacity());
            buf.writeDouble(round.mineMultiplier());
            buf.writeDouble(round.equipmentMultiplier());
            buf.writeVarInt(round.duration());
            buf.writeVarLong(round.payout());
            buf.writeVarLong(round.exitBonus());
            buf.writeBoolean(round.sold());
            buf.writeUtf(round.toolId(), 32);
            buf.writeVarInt(round.toolLevel());
            buf.writeDouble(round.cardMultiplier());
            buf.writeDouble(round.progressionMultiplier());
            buf.writeDouble(round.synergyMultiplier());
            buf.writeUtf(round.activeSynergy(),32);
            for (String item : Economy.PRICES.keySet()) {
                buf.writeVarInt(round.resources().getOrDefault(item, 0));
                buf.writeVarLong(prices.get(item));
            }
            for (long cost : unlockCosts) buf.writeVarLong(cost);
            buf.writeVarInt(secondsLeft);
            buf.writeVarInt(resetLeft);
            buf.writeVarInt(tier);
            buf.writeVarInt(capacity);
            buf.writeVarLong(upgradeCost);
            buf.writeUtf(deckBonus,64);
            buf.writeVarInt(dynamicPhase);
            buf.writeVarInt(dynamicZone);
            buf.writeVarInt(dynamicSeconds);
            buf.writeBoolean(open);
            buf.writeVarInt(strataSample);
            buf.writeVarInt(veinStatus);
            buf.writeVarInt(chamberX);
            buf.writeVarInt(veinZone);
            buf.writeVarInt(nextBag);
            buf.writeVarInt(upgradedBag);
        }

        private static MineState read(FriendlyByteBuf buf) {
            String id = buf.readUtf(36);
            int mine = buf.readVarInt();
            int roundCapacity = buf.readVarInt();
            double mineMultiplier = buf.readDouble(), equipmentMultiplier = buf.readDouble();
            int duration = buf.readVarInt();
            long payout = buf.readVarLong();
            long exitBonus = buf.readVarLong();
            boolean sold = buf.readBoolean();
            String toolId = buf.readUtf(32);
            int toolLevel = buf.readVarInt();
            double cards=buf.readDouble(), progression=buf.readDouble(), synergy=buf.readDouble();
            String activeSynergy=buf.readUtf(32);
            Map<String, Integer> resources = new LinkedHashMap<>();
            Map<String, Long> prices = new LinkedHashMap<>();
            for (String item : Economy.PRICES.keySet()) {
                int count = buf.readVarInt();
                if (count > 0) resources.put(item, count);
                prices.put(item, buf.readVarLong());
            }
            List<Long> costs = new ArrayList<>();
            for (Mine ignored : Mine.values()) costs.add(buf.readVarLong());
            MiningRound round = new MiningRound(id, mine, 0, 0, roundCapacity, mineMultiplier,
                    equipmentMultiplier, resources, duration, payout, sold, toolId, toolLevel, cards,
                    progression,synergy,activeSynergy,exitBonus);
            return new MineState(round, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarLong(), prices, costs, buf.readUtf(64),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public Type<MineState> type() { return TYPE; }
    }

    public record WorkshopAction(int action, String item, int level) implements CustomPacketPayload {
        public static final Type<WorkshopAction> TYPE = new Type<>(MineFlux.id("workshop_action"));
        public static final StreamCodec<FriendlyByteBuf, WorkshopAction> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.item, 32);
                    buf.writeVarInt(p.level);
                },
                buf -> new WorkshopAction(buf.readVarInt(), buf.readUtf(32), buf.readVarInt()));

        @Override
        public Type<WorkshopAction> type() { return TYPE; }
    }

    public record ModuleAction(int action, String gearId, String moduleId, int expectedLevel)
            implements CustomPacketPayload {
        public static final Type<ModuleAction> TYPE = new Type<>(MineFlux.id("module_action"));
        public static final StreamCodec<FriendlyByteBuf, ModuleAction> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeUtf(p.gearId, 32);
                    buf.writeUtf(p.moduleId, 32);
                    buf.writeVarInt(p.expectedLevel);
                },
                buf -> new ModuleAction(buf.readVarInt(), buf.readUtf(32), buf.readUtf(32), buf.readVarInt()));

        @Override
        public Type<ModuleAction> type() { return TYPE; }
    }

    public record WorkshopState(long coins, int bagTier, int eligible, GearLoadout loadout,
                                Map<String, Long> masteryBlocks, Map<String, Long> masteryOres,
                                Map<String, Long> masteryFlux, boolean open)
            implements CustomPacketPayload {
        public static final Type<WorkshopState> TYPE = new Type<>(MineFlux.id("workshop_state"));
        public static final StreamCodec<FriendlyByteBuf, WorkshopState> CODEC =
                StreamCodec.of((buf, state) -> state.write(buf), WorkshopState::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeVarLong(coins);
            buf.writeVarInt(bagTier);
            buf.writeVarInt(eligible);
            buf.writeUtf(loadout.selected(), 32);
            for (Gear gear : Gear.values()) buf.writeVarInt(loadout.level(gear));
            for (ToolModule module : ToolModule.values()) buf.writeBoolean(loadout.arsenal().owns(module));
            for (Gear gear : Gear.values()) {
                for (ToolModule.Slot slot : ToolModule.Slot.values()) {
                    ToolModule module = loadout.arsenal().module(gear, slot);
                    buf.writeUtf(module == null ? "" : module.id, 32);
                }
            }
            for (Gear gear : Gear.values()) buf.writeVarLong(masteryBlocks.getOrDefault(gear.id, 0L));
            for (Gear gear : Gear.values()) buf.writeVarLong(masteryOres.getOrDefault(gear.id, 0L));
            for (Gear gear : Gear.values()) buf.writeVarLong(masteryFlux.getOrDefault(gear.id, 0L));
            buf.writeBoolean(open);
        }

        private static WorkshopState read(FriendlyByteBuf buf) {
            long coins = buf.readVarLong();
            int tier = buf.readVarInt(), eligible = buf.readVarInt();
            String selected = buf.readUtf(32);
            Map<String, Integer> levels = new LinkedHashMap<>();
            for (Gear gear : Gear.values()) {
                int level = buf.readVarInt();
                if (level > 0) levels.put(gear.id, level);
            }
            java.util.Set<String> blueprints = new java.util.HashSet<>();
            for (ToolModule module : ToolModule.values()) if (buf.readBoolean()) blueprints.add(module.id);
            Map<String, Arsenal.ModuleSet> installed = new LinkedHashMap<>();
            for (Gear gear : Gear.values()) {
                String[] ids = new String[ToolModule.Slot.values().length];
                for (int i = 0; i < ids.length; i++) ids[i] = buf.readUtf(32);
                Arsenal.ModuleSet set = new Arsenal.ModuleSet(ids[0], ids[1], ids[2]);
                if (!set.empty()) installed.put(gear.id, set);
            }
            Arsenal arsenal = new Arsenal(blueprints, installed);
            Map<String, Long> blocks = new LinkedHashMap<>(), ores = new LinkedHashMap<>(), flux = new LinkedHashMap<>();
            for (Gear gear : Gear.values()) blocks.put(gear.id, buf.readVarLong());
            for (Gear gear : Gear.values()) ores.put(gear.id, buf.readVarLong());
            for (Gear gear : Gear.values()) flux.put(gear.id, buf.readVarLong());
            return new WorkshopState(coins, tier, eligible, new GearLoadout(selected, levels, arsenal),
                    blocks, ores, flux, buf.readBoolean());
        }

        @Override
        public Type<WorkshopState> type() { return TYPE; }
    }

    public record ProgressionAction(int action, String id, int expectedLevel) implements CustomPacketPayload {
        public static final Type<ProgressionAction> TYPE=new Type<>(MineFlux.id("progression_action"));
        public static final StreamCodec<FriendlyByteBuf,ProgressionAction> CODEC=StreamCodec.of(
                (buf,p)->{buf.writeVarInt(p.action());buf.writeUtf(p.id(),40);buf.writeVarInt(p.expectedLevel());},
                buf->new ProgressionAction(buf.readVarInt(),buf.readUtf(40),buf.readVarInt()));
        @Override public Type<ProgressionAction> type(){return TYPE;}
    }

    public record ProgressionView(long coins,int level,long experience,long nextExperience,int skillPoints,
                                  Map<String,Integer> skills,Map<String,Integer> upgrades,String gearId,
                                  List<String> deck,String activeSynergy,boolean open) implements CustomPacketPayload {
        public static final Type<ProgressionView> TYPE=new Type<>(MineFlux.id("progression_view"));
        public static final StreamCodec<FriendlyByteBuf,ProgressionView> CODEC=StreamCodec.of(
                (buf,p)->p.write(buf),ProgressionView::read);
        public ProgressionView { skills=Map.copyOf(skills);upgrades=Map.copyOf(upgrades);deck=List.copyOf(deck); }
        private void write(FriendlyByteBuf buf){
            buf.writeVarLong(coins);buf.writeVarInt(level);buf.writeVarLong(experience);buf.writeVarLong(nextExperience);buf.writeVarInt(skillPoints);
            buf.writeVarInt(skills.size());skills.forEach((id,value)->{buf.writeUtf(id,40);buf.writeVarInt(value);});
            buf.writeVarInt(upgrades.size());upgrades.forEach((id,value)->{buf.writeUtf(id,40);buf.writeVarInt(value);});
            buf.writeUtf(gearId,32);buf.writeVarInt(deck.size());for(String id:deck)buf.writeUtf(id,32);
            buf.writeUtf(activeSynergy,40);buf.writeBoolean(open);
        }
        private static ProgressionView read(FriendlyByteBuf buf){
            long coins=buf.readVarLong();int level=buf.readVarInt();long xp=buf.readVarLong(),next=buf.readVarLong();int points=buf.readVarInt();
            int skillCount=buf.readVarInt();if(skillCount<0||skillCount>64)throw new IllegalArgumentException("skill count");
            Map<String,Integer> skills=new LinkedHashMap<>();for(int i=0;i<skillCount;i++)skills.put(buf.readUtf(40),buf.readVarInt());
            int upgradeCount=buf.readVarInt();if(upgradeCount<0||upgradeCount>32)throw new IllegalArgumentException("upgrade count");
            Map<String,Integer> upgrades=new LinkedHashMap<>();for(int i=0;i<upgradeCount;i++)upgrades.put(buf.readUtf(40),buf.readVarInt());
            String gear=buf.readUtf(32);int deckCount=buf.readVarInt();if(deckCount<0||deckCount>16)throw new IllegalArgumentException("deck count");
            List<String> deck=new ArrayList<>();for(int i=0;i<deckCount;i++)deck.add(buf.readUtf(32));
            return new ProgressionView(coins,level,xp,next,points,skills,upgrades,gear,deck,buf.readUtf(40),buf.readBoolean());
        }
        @Override public Type<ProgressionView> type(){return TYPE;}
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Action 11 can now open named multi-stone sessions; keep both sides on this semantics.
        PayloadRegistrar registrar = event.registrar("42");
        TestNet.register(registrar);
        AdminNet.register(registrar);
        InfinityNet.register(registrar);
        SnapNet.register(registrar);
        SanctuaryNet.register(registrar);
        AscensionNet.register(registrar);
        registrar.executesOn(net.neoforged.neoforge.network.registration.HandlerThread.NETWORK)
                .playToClient(AscensionNet.View.TYPE,AscensionNet.View.CODEC,(v,ctx)->
                    br.com.mineflux.client.ascension.AscensionClient.enqueue(v,ctx.listener(),task->ctx.enqueueWork(task)));
        TrialNet.register(registrar);
        registrar.playToClient(TrialNet.View.TYPE,TrialNet.View.CODEC,(v,ctx)->br.com.mineflux.client.trial.TrialWorldCues.accept(v));
        DuoNet.register(registrar);
        ComboState.register(registrar);
        PowerState.register(registrar);
        MiningFeedback.register(registrar);
        Curator.register(registrar);
        FrenzyState.register(registrar);
        registrar.playToClient(WorkshopState.TYPE, WorkshopState.CODEC, (p, ctx) -> ClientHandlers.workshop(p));
        registrar.playToServer(WorkshopAction.TYPE, WorkshopAction.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(player)) Workshop.handle(player, p);
        });
        registrar.playToServer(ModuleAction.TYPE, ModuleAction.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(player)) Workshop.handleModule(player, p);
        });
        registrar.playToClient(ProgressionView.TYPE,ProgressionView.CODEC,(p,ctx)->ClientHandlers.progression(p));
        registrar.playToServer(ProgressionAction.TYPE,ProgressionAction.CODEC,(p,ctx)->{
            if(ctx.player() instanceof ServerPlayer player&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(player)) ProgressionService.handle(player,p);
        });
        registrar.playToClient(ProfileSync.TYPE, ProfileSync.CODEC,
                (p, ctx) -> ClientHandlers.profile(p.coins(), p.unlocked(),p.level(),p.experience(),p.nextExperience(),p.skillPoints()));
        registrar.playToClient(MineState.TYPE, MineState.CODEC, (p, ctx) -> ClientHandlers.mineState(p));
        registrar.playToClient(StationFocus.TYPE,StationFocus.CODEC,(p,ctx)->ClientHandlers.stationFocus(p.station()));
        registrar.playToClient(OpenMenu.TYPE, OpenMenu.CODEC, (p, ctx) -> ClientHandlers.openMenu(p.role()));
        registrar.playToServer(RoundAction.TYPE, RoundAction.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(player)) ServerActions.roundAction(player, p);
        });
        registrar.playToServer(Action.TYPE, Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(player)) ServerActions.handle(player, p.action());
        });
    }

    private Network() {}
}
