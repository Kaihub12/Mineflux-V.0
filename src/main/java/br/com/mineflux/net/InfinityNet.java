package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.MindFlight;
import net.minecraft.core.BlockPos;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import br.com.mineflux.mine.InfinityService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class InfinityNet {
    public record Request(int action,String round) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(MineFlux.id("infinity_action"));
        public Type<Request> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of(
            (b,p)->{b.writeVarInt(p.action);b.writeUtf(p.round,36);},
            b->new Request(b.readVarInt(),b.readUtf(36)));
    }
    public record View(int[] counts,int mask,int waitSeconds,int prestige,int path,boolean open,boolean pulse,int gesture) implements CustomPacketPayload {
        public static final Type<View> TYPE=new Type<>(MineFlux.id("infinity_view"));
        public Type<View> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,p)->{
            for(int i=0;i<6;i++)b.writeVarInt(p.counts[i]);
            b.writeVarInt(p.mask);b.writeVarInt(p.waitSeconds);b.writeVarInt(p.prestige);b.writeVarInt(p.path);
            b.writeBoolean(p.open);b.writeBoolean(p.pulse);b.writeByte(p.gesture);
        },b->{
            int[] counts=new int[6];
            for(int i=0;i<6;i++)counts[i]=b.readVarInt();
            return new View(counts,b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readUnsignedByte());
        });
    }
    /** Pacote exclusivamente visual e exclusivamente servidor → cliente: sem inventário nem progresso privado. */
    public record Appearance(ResourceLocation dimension,UUID player,int stage,boolean armed,int gesture,int age) implements CustomPacketPayload {
        public static final Type<Appearance> TYPE=new Type<>(MineFlux.id("gauntlet_appearance"));
        public Type<Appearance> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Appearance> CODEC=StreamCodec.of((b,p)->{
            b.writeResourceLocation(p.dimension);b.writeUUID(p.player);b.writeByte(p.stage);
            b.writeBoolean(p.armed);b.writeByte(p.gesture);b.writeByte(p.age);
        },b->new Appearance(b.readResourceLocation(),b.readUUID(),b.readUnsignedByte(),
                b.readBoolean(),b.readUnsignedByte(),b.readUnsignedByte()));
    }
    public record Flight(String round,List<String> tools,List<BlockPos> targets) implements CustomPacketPayload {
        public static final Type<Flight> TYPE=new Type<>(MineFlux.id("mind_flight"));
        public Type<Flight> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Flight> CODEC=StreamCodec.of((b,p)->{
            b.writeUtf(p.round,36);
            b.writeByte(p.tools.size());
            for(String tool:p.tools)b.writeUtf(tool,32);
            b.writeByte(p.targets.size());
            for(BlockPos pos:p.targets)b.writeBlockPos(pos);
        },b->{
            String id=b.readUtf(36);
            int count=b.readUnsignedByte();
            if(count>MindFlight.LIMIT)throw new IllegalArgumentException("tools");
            var tools=new ArrayList<String>();
            for(int i=0;i<count;i++)tools.add(b.readUtf(32));
            int hits=b.readUnsignedByte();
            if(hits>count)throw new IllegalArgumentException("targets");
            var targets=new ArrayList<BlockPos>();
            for(int i=0;i<hits;i++)targets.add(b.readBlockPos());
            return new Flight(id,List.copyOf(tools),List.copyOf(targets));
        });
    }
    public record Trace(String round, BlockPos pos, net.minecraft.core.Direction face, int gem, int delay) implements CustomPacketPayload {
        public static final Type<Trace> TYPE=new Type<>(MineFlux.id("gem_trace"));
        public Type<Trace> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Trace> CODEC=StreamCodec.of((b,p)->{
            b.writeUtf(p.round,36);b.writeBlockPos(p.pos);b.writeEnum(p.face);b.writeByte(p.gem);b.writeByte(p.delay);
        },b->new Trace(b.readUtf(36),b.readBlockPos(),b.readEnum(net.minecraft.core.Direction.class),b.readUnsignedByte(),b.readUnsignedByte()));
    }
    public record Mark(String round,BlockPos pos,net.minecraft.core.Direction face,br.com.mineflux.core.Resonance kind,int phase) implements CustomPacketPayload {
        public static final Type<Mark> TYPE=new Type<>(MineFlux.id("resonance"));
        public Type<Mark> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Mark> CODEC=StreamCodec.of((b,v)->{
            b.writeUtf(v.round,36);b.writeBlockPos(v.pos);b.writeEnum(v.face);b.writeEnum(v.kind);b.writeByte(v.phase);
        },b->new Mark(b.readUtf(36),b.readBlockPos(),b.readEnum(net.minecraft.core.Direction.class),
                b.readEnum(br.com.mineflux.core.Resonance.class),b.readUnsignedByte()));
    }
    static void register(PayloadRegistrar registrar){
        registrar.playToClient(Appearance.TYPE,Appearance.CODEC,(v,ctx)->br.com.mineflux.client.GauntletLayer.receive(v));
        registrar.playToClient(Mark.TYPE,Mark.CODEC,(v,ctx)->br.com.mineflux.client.ResonanceView.receive(v));
        registrar.playToServer(Request.TYPE,Request.CODEC,(p,ctx)->{
            if(ctx.player() instanceof ServerPlayer player&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(player)&&!br.com.mineflux.trial.TrialService.inTrial(player))InfinityService.handle(player,p);
        });
        registrar.playToClient(Trace.TYPE,Trace.CODEC,(v,ctx)->br.com.mineflux.client.GemTrace.receive(v));
        registrar.playToClient(Flight.TYPE,Flight.CODEC,(v,ctx)->br.com.mineflux.client.MindProjection.receive(v));
        registrar.playToClient(View.TYPE,View.CODEC,(v,ctx)->br.com.mineflux.client.InfinityScreen.receive(v));
    }
}
