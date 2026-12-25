package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.mine.DuoService;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class DuoNet {
    public static final UUID EMPTY=new UUID(0,0);
    public record Action(int op,String name,int mine,UUID token) implements CustomPacketPayload{
        static final Type<Action> TYPE=new Type<>(MineFlux.id("duo_action"));
        public Type<Action> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Action> CODEC=StreamCodec.of((b,v)->{
            b.writeByte(v.op);b.writeUtf(v.name,16);b.writeByte(v.mine);b.writeUUID(v.token);
        },b->new Action(b.readUnsignedByte(),b.readUtf(16),b.readUnsignedByte(),b.readUUID()));
    }
    public record Notice(int state,String other,int mine,UUID token) implements CustomPacketPayload{
        static final Type<Notice> TYPE=new Type<>(MineFlux.id("duo_notice"));
        public Type<Notice> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Notice> CODEC=StreamCodec.of((b,v)->{
            b.writeByte(v.state);b.writeUtf(v.other,16);b.writeByte(v.mine);b.writeUUID(v.token);
        },b->new Notice(b.readUnsignedByte(),b.readUtf(16),b.readUnsignedByte(),b.readUUID()));
    }
    static void register(PayloadRegistrar r){
        r.playToServer(Action.TYPE,Action.CODEC,(v,c)->{if(c.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))DuoService.handle(p,v);});
        r.playToClient(Notice.TYPE,Notice.CODEC,(v,c)->br.com.mineflux.client.DuoScreen.receive(v));
    }
    private DuoNet(){}
}
