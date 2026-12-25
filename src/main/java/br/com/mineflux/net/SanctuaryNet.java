package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.sanctuary.SanctuaryService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class SanctuaryNet {
    public record Request(String action,String arg,String token,long revision) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(MineFlux.id("sanctuary_request"));
        public Type<Request> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{
            b.writeUtf(p.action,24);b.writeUtf(p.arg,24);b.writeUtf(p.token,36);b.writeLong(p.revision);
        },b->new Request(b.readUtf(24),b.readUtf(24),b.readUtf(36),b.readLong()));
    }
    public record View(String token,long revision,String kind,boolean open,int unlocks,int mastered,int witnessed,int recorded,
                       String equipped,String training,String pending,String scenario,int phase,int metric,String feedback,int guardianSeals,boolean guardianActive,int trialRoutes,boolean trialActive,String trialWorldStatus) implements CustomPacketPayload{
        public static final Type<View> TYPE=new Type<>(MineFlux.id("sanctuary_view"));
        public Type<View> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,p)->{
            b.writeUtf(p.token,36);b.writeLong(p.revision);b.writeUtf(p.kind,12);b.writeBoolean(p.open);
            b.writeByte(p.unlocks);b.writeByte(p.mastered);b.writeByte(p.witnessed);b.writeByte(p.recorded);
            b.writeUtf(p.equipped,80);b.writeUtf(p.training,80);b.writeUtf(p.pending,32);b.writeUtf(p.scenario,24);
            b.writeByte(p.phase);b.writeByte(p.metric);b.writeUtf(p.feedback,36);b.writeByte(p.guardianSeals);b.writeBoolean(p.guardianActive);b.writeByte(p.trialRoutes);b.writeBoolean(p.trialActive);b.writeUtf(p.trialWorldStatus,24);
        },b->new View(b.readUtf(36),b.readLong(),b.readUtf(12),b.readBoolean(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUtf(80),b.readUtf(80),b.readUtf(32),b.readUtf(24),b.readByte(),b.readUnsignedByte(),b.readUtf(36),b.readUnsignedByte(),b.readBoolean(),b.readUnsignedByte(),b.readBoolean(),b.readUtf(24)));
    }
    public static void register(PayloadRegistrar r){
        r.playToServer(Request.TYPE,Request.CODEC,(req,ctx)->{if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))SanctuaryService.request(p,req);});
        r.playToClient(View.TYPE,View.CODEC,(v,ctx)->br.com.mineflux.client.SanctuaryScreen.receive(v));
    }
    private SanctuaryNet(){}
}
