package br.com.mineflux.player;

import java.io.IOException;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;

/** Runs before a real player exists. A corrupt profile rejects this login, without entering world listeners. */
public final class ProfileAdmission {
    private static final ConfigurationTask.Type TYPE=new ConfigurationTask.Type(ResourceLocation.fromNamespaceAndPath("mineflux","profile_integrity"));
    public static void register(RegisterConfigurationTasksEvent e) {
        var listener=e.getListener();
        e.register(new ConfigurationTask(){
            public Type type(){return TYPE;}
            public void start(Consumer<Packet<?>> ignored) {
                if(!(listener instanceof ServerConfigurationPacketListenerImpl session)
                    || !(listener.getMainThreadEventLoop() instanceof MinecraftServer server)) {
                    listener.disconnect(Component.translatable("mineflux.profile.hold")); return;
                }
                var id=session.getOwner().getId();
                try { ProfileStore.preflight(server,id); }
                catch(IOException | RuntimeException ex) {
                    System.getLogger("MineFlux").log(System.Logger.Level.ERROR,"MF_PROFILE_HOLD "+id+" (pré-login)",ex);
                    listener.disconnect(Component.translatable("mineflux.profile.hold")); return;
                }
                listener.finishCurrentTask(TYPE);
            }
        });
    }
    private ProfileAdmission() {}
}
