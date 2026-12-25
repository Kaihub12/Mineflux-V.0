// Dedicated private Estalo visual protocol. No client-to-server requests.
package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.SnapWire;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class SnapNet {
    private SnapNet(){}
    public record Packet(SnapWire.Message message) implements CustomPacketPayload {
        static final Type<Packet> TYPE=new Type<>(MineFlux.id("snap_visual"));
        public Type<Packet> type(){return TYPE;}
        static final StreamCodec<FriendlyByteBuf,Packet> CODEC=StreamCodec.of(
            (buf,p)->buf.writeBytes(SnapWire.encode(p.message)),
            buf->{
                int n=buf.readableBytes();
                if(n<44||n>SnapWire.MAX_BYTES)throw new IllegalArgumentException("snap bounds");
                byte[] b=new byte[n];buf.readBytes(b);
                return new Packet(SnapWire.decode(b));
            });
    }
    static void register(PayloadRegistrar registrar){
        // Only this registration uses network-thread capture; don't change other handlers.
        // The same packet listener identity is mc.getConnection() on the client.
        registrar.executesOn(HandlerThread.NETWORK).playToClient(Packet.TYPE,Packet.CODEC,(p,ctx)->{
            // Retain the packet listener, never read live gameplay state from Netty.
            br.com.mineflux.client.SnapCastView.enqueue(p.message(),ctx.listener(),task->ctx.enqueueWork(task));
        });
    }
    /** Only server-selected owner. No broadcast, request type or acknowledgement. */
    public static void send(ServerPlayer owner,SnapWire.Message m){
        if(m!=null&&owner!=null&&owner.getUUID().equals(m.key().owner()))
            PacketDistributor.sendToPlayer(owner,new Packet(m));
    }
}
