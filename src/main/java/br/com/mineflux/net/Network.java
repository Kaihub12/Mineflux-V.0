package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.ClientHandlers;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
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
    /** Servidor -> cliente: saldo e minas liberadas. */
    public record ProfileSync(long coins, int unlocked) implements CustomPacketPayload {
        public static final Type<ProfileSync> TYPE = new Type<>(MineFlux.id("profile_sync"));
        public static final StreamCodec<ByteBuf, ProfileSync> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_LONG, ProfileSync::coins,
                        ByteBufCodecs.VAR_INT, ProfileSync::unlocked, ProfileSync::new);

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
                            boolean open) implements CustomPacketPayload {
        public static final Type<MineState> TYPE = new Type<>(MineFlux.id("mine_state"));
        public static final StreamCodec<FriendlyByteBuf, MineState> CODEC =
                StreamCodec.of((buf, state) -> state.write(buf), MineState::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeUtf(round.id(), 36);
            buf.writeVarInt(round.mine());
            buf.writeVarInt(round.capacity());
            buf.writeDouble(round.mineMultiplier());
            buf.writeDouble(round.equipmentMultiplier());
            buf.writeVarInt(round.duration());
            buf.writeVarLong(round.payout());
            buf.writeBoolean(round.sold());
            buf.writeUtf(round.toolId(), 32);
            buf.writeVarInt(round.toolLevel());
            buf.writeDouble(round.cardMultiplier());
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
            buf.writeBoolean(open);
        }

        private static MineState read(FriendlyByteBuf buf) {
            String id = buf.readUtf(36);
            int mine = buf.readVarInt();
            int roundCapacity = buf.readVarInt();
            double mineMultiplier = buf.readDouble(), equipmentMultiplier = buf.readDouble();
            int duration = buf.readVarInt();
            long payout = buf.readVarLong();
            boolean sold = buf.readBoolean();
            String toolId = buf.readUtf(32);
            int toolLevel = buf.readVarInt();
            double cards=buf.readDouble();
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
                    equipmentMultiplier, resources, duration, payout, sold, toolId, toolLevel, cards);
            return new MineState(round, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarLong(), prices, costs, buf.readUtf(64), buf.readBoolean());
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

    public record WorkshopState(long coins, int bagTier, int eligible, GearLoadout loadout, boolean open)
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
            return new WorkshopState(coins, tier, eligible, new GearLoadout(selected, levels), buf.readBoolean());
        }

        @Override
        public Type<WorkshopState> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("5");
        Curator.register(registrar);
        registrar.playToClient(WorkshopState.TYPE, WorkshopState.CODEC, (p, ctx) -> ClientHandlers.workshop(p));
        registrar.playToServer(WorkshopAction.TYPE, WorkshopAction.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) Workshop.handle(player, p);
        });
        registrar.playToClient(ProfileSync.TYPE, ProfileSync.CODEC, (p, ctx) -> ClientHandlers.profile(p.coins(), p.unlocked()));
        registrar.playToClient(MineState.TYPE, MineState.CODEC, (p, ctx) -> ClientHandlers.mineState(p));
        registrar.playToClient(OpenMenu.TYPE, OpenMenu.CODEC, (p, ctx) -> ClientHandlers.openMenu(p.role()));
        registrar.playToServer(RoundAction.TYPE, RoundAction.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) ServerActions.roundAction(player, p);
        });
        registrar.playToServer(Action.TYPE, Action.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) ServerActions.handle(player, p.action());
        });
    }

    private Network() {}
}
