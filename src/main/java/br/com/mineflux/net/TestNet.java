package br.com.mineflux.net;
import br.com.mineflux.MineFlux;
import br.com.mineflux.core.qa.TestPolicy;
import br.com.mineflux.core.qa.AdminRequestIdentity;
import br.com.mineflux.qa.TestService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Read-only catalog navigation. No coordinates, entity selectors, flags or commands on input. */
public final class TestNet {
    public record Request(String id,String requestId) implements CustomPacketPayload {
        public Request(String id){this(id,AdminRequestIdentity.create());}
        public static final Type<Request> TYPE=new Type<>(MineFlux.id("tests_request"));
        public Type<Request> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.id,40);b.writeUtf(p.requestId,36);},b->new Request(b.readUtf(40),b.readUtf(36)));
    }
    public record View(boolean allowed,String feedback,String point,String requestId) implements CustomPacketPayload {
        public View(boolean allowed,String feedback,String point){this(allowed,feedback,point,"");}
        public View correlate(String id){return new View(allowed,feedback,point,id);}
        public static final Type<View> TYPE=new Type<>(MineFlux.id("tests_view"));
        public Type<View> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,v)->{
            b.writeBoolean(v.allowed);b.writeUtf(v.feedback,24);b.writeUtf(v.point,40);b.writeUtf(v.requestId,36);
        },b->new View(b.readBoolean(),b.readUtf(24),b.readUtf(40),b.readUtf(36)));
    }
    public static void register(PayloadRegistrar r){
        r.playToServer(Request.TYPE,Request.CODEC,(req,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.server.isSameThread()&&TestPolicy.validId(req.id())&&AdminRequestIdentity.canonical(req.requestId()))
                TestService.request(p,req);
        });
        r.playToClient(View.TYPE,View.CODEC,(view,ctx)->{
            // playToClient uses the registrar's MAIN thread; never read ctx.player() on a network thread.
            if((Object)ctx.listener()==net.minecraft.client.Minecraft.getInstance().getConnection())
                br.com.mineflux.client.TestsScreen.receive(view);
        });
    }
    private TestNet(){}
}
