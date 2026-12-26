package br.com.mineflux.player;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** MineFlux game callbacks only. Abort the current operation; never turn a failed write into success.
 * Nested callbacks must unwind to the outermost MineFlux dispatch so the caller cannot continue to reward. */
public final class ProfileBoundary {
    static final class Held extends UncheckedIOException {
        Held(IOException err){super(err);}
    }
    public static boolean isHeld(ServerPlayer p){return ProfileStore.held(p);}
    private static final ThreadLocal<Boolean> ACTIVE=new ThreadLocal<>();
    public static <T extends Event> void listen(IEventBus bus,Class<T> type,Consumer<T> action){
        bus.addListener(type,e->{
            if(e instanceof PlayerEvent pe && !(e instanceof PlayerEvent.PlayerLoggedOutEvent)
                && pe.getEntity() instanceof ServerPlayer p && ProfileStore.held(p)){
                cancel(e);if(ACTIVE.get()!=null)throw ProfileStore.fault(p);return;
            }
            if(ACTIVE.get()!=null){
                // disconnect() may run vanilla removal synchronously. Teardown must complete even when nested.
                if(e instanceof PlayerEvent.PlayerLoggedOutEvent){
                    try{action.accept(e);}catch(Held paused){/* profile stays sealed; continue remaining teardown */}
                }else action.accept(e);
                return;
            }
            ACTIVE.set(true);
            try{action.accept(e);}
            catch(Held paused){cancel(e);} // already logged and disconnected by the store; never retry
            finally{ACTIVE.remove();}
        });
    }
    /** Outermost, synchronous boundary for own play-to-server handlers; does not catch unrelated exceptions. */
    public static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
            net.neoforged.neoforge.network.handling.IPayloadHandler<T> packet(net.neoforged.neoforge.network.handling.IPayloadHandler<T> handler){
        return (request,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p))return;
            if(ProfileStore.held(p)){if(ACTIVE.get()!=null)throw ProfileStore.fault(p);return;}
            if(ACTIVE.get()!=null){handler.handle(request,ctx);return;}
            ACTIVE.set(true);
            try{handler.handle(request,ctx);}catch(Held refused){/* this actor is already sealed */}
            finally{ACTIVE.remove();}
        };
    }
    /** A single independent actor job inside a shared tick, never resume the failed transaction. */
    public static void independent(ServerPlayer p,Runnable job){
        if(ProfileStore.held(p))return;
        var prior=ACTIVE.get(); ACTIVE.set(true);
        try{job.run();}catch(Held paused){/* another actor's job may now run */}
        finally{if(prior==null)ACTIVE.remove();else ACTIVE.set(prior);}
    }
    private static void cancel(Event e){if(e instanceof ICancellableEvent c)c.setCanceled(true);}
    private ProfileBoundary(){}
}
