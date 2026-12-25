package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.mine.AdminService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Typed panel requests. Never execute a string supplied by the client as a command. */
public final class AdminNet {
    public record Request(String operation,String target,int value,int gear,boolean confirmed,String token,String requestId) implements CustomPacketPayload {
        /** Legacy source overload for internal fixtures; wire codec always requires a request ID. */
        public Request(String operation,String target,int value,int gear,boolean confirmed,String token){
            this(operation,target,value,gear,confirmed,token,br.com.mineflux.core.qa.AdminRequestIdentity.create());
        }
        public static final Type<Request> TYPE=new Type<>(MineFlux.id("admin_panel_request"));
        public Type<Request> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{
            b.writeUtf(p.operation,16);b.writeUtf(p.target,16);b.writeVarInt(p.value);b.writeByte(p.gear);
            b.writeBoolean(p.confirmed);b.writeUtf(p.token,36);b.writeUtf(p.requestId,36);
        },b->new Request(b.readUtf(16),b.readUtf(16),b.readVarInt(),b.readByte(),b.readBoolean(),b.readUtf(36),b.readUtf(36)));
    }
    public record View(boolean allowed,String feedback,String operation,String target,long coins,int level,long xp,
                       int skillPoints,int tier,String token,String requestId) implements CustomPacketPayload {
        public View(boolean allowed,String feedback,String operation,String target,long coins,int level,long xp,int skillPoints,int tier,String token){
            this(allowed,feedback,operation,target,coins,level,xp,skillPoints,tier,token,"");
        }
        public View correlate(String requestId){
            return new View(allowed,feedback,operation,target,coins,level,xp,skillPoints,tier,token,requestId);
        }
        public static final Type<View> TYPE=new Type<>(MineFlux.id("admin_panel_view"));
        public Type<View> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,v)->{
            b.writeBoolean(v.allowed);b.writeUtf(v.feedback,24);b.writeUtf(v.operation,16);b.writeUtf(v.target,16);
            b.writeVarLong(v.coins);b.writeVarInt(v.level);b.writeVarLong(v.xp);b.writeVarInt(v.skillPoints);b.writeVarInt(v.tier);
            b.writeUtf(v.token,36);b.writeUtf(v.requestId,36);
        },b->new View(b.readBoolean(),b.readUtf(24),b.readUtf(16),b.readUtf(16),b.readVarLong(),b.readVarInt(),b.readVarLong(),b.readVarInt(),b.readVarInt(),b.readUtf(36),b.readUtf(36)));
    }
    public static void register(PayloadRegistrar r){
        r.playToServer(Request.TYPE,Request.CODEC,(req,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.server.isSameThread())AdminService.request(p,req);
        });
        r.playToClient(View.TYPE,View.CODEC,(view,ctx)->{
            // playToClient uses the registrar's MAIN thread; never read ctx.player() on a network thread.
            if((Object)ctx.listener()==net.minecraft.client.Minecraft.getInstance().getConnection())
                br.com.mineflux.client.AdminScreen.receive(view);
        });
    }
    private AdminNet(){}
}
