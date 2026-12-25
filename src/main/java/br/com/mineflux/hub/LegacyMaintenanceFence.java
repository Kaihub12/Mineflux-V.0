package br.com.mineflux.hub;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/**
 * Deliberately inert production candidate: no command, packet, system property, SavedData,
 * startup flag, inferred consent, activation or live resume. Only a future trusted local
 * dedicated-process coordinator in this package can request the one-shot capability.
 * This is NOT a backup barrier or a guarantee of whole-save immutability.
 */
public final class LegacyMaintenanceFence {
    private static final MaintenanceLatch<MinecraftServer> LATCH=new MaintenanceLatch<>();
    static final class Lease {
        private final MinecraftServer server; private final UUID request;
        private Lease(MinecraftServer server,UUID request){this.server=server;this.request=request;}
        boolean matches(MinecraftServer owner,UUID nonce){
            return server==owner&&request.equals(nonce)&&!allows(server);
        }
    }
    /** Any attempted vanilla admission permanently makes that dedicated process ineligible. */
    public static boolean admit(MinecraftServer server){
        return !server.isDedicatedServer()||LATCH.admit(server);
    }
    /** Actual player-facing MineFlux entry. An explicit fake/player action also disqualifies arm. */
    public static boolean actor(ServerPlayer player){
        return player==null||admit(player.server);
    }
    public static boolean allows(MinecraftServer server){return server==null||LATCH.allows(server);}
    public static Component deniedLogin(){return Component.literal("MineFlux: manutenção exclusiva / exclusive maintenance.");}
    /** Synchronous irreversible range. Guard against re-entrant callbacks arming mid-commit. */
    public static final class WriteScope implements AutoCloseable {
        private final boolean counted;
        private boolean closed;
        private WriteScope(boolean counted){this.counted=counted;}
        @Override public void close(){
            if(closed)throw new IllegalStateException("maintenance writer closed twice");
            closed=true;if(counted)LATCH.endWrite();
        }
    }
    public static boolean needsWriteScope(MinecraftServer server){return server!=null&&server.isDedicatedServer()&&LATCH.mayEverArm();}
    public static WriteScope beginWrite(MinecraftServer server){
        if(server!=null&&server.isDedicatedServer()){
            if(!LATCH.beginWrite(server))throw new IllegalStateException("MineFlux exclusive maintenance: writer refused");
            return new WriteScope(true);
        }
        return new WriteScope(false);
    }
    public static void requireOpen(MinecraftServer server){
        if(!allows(server))throw new IllegalStateException("MineFlux exclusive maintenance: writer refused");
    }
    /**
     * Package-private and intentionally without a shipped caller. An explicit request UUID is
     * correlation, not authentication/consent. Caller must establish authorization separately.
     * Never drains, cancels, rewards, teleports, deletes or reads/migrates profiles.
     * Refusal is not retry authorization; once admitted, restart in a separately approved
     * isolated maintenance process is mandatory. A successful lease cannot be used to serve.
     */
    static Lease tryArm(MinecraftServer server,UUID request){
        if(request==null||server==null||!server.isDedicatedServer()||!server.isSameThread())return null;
        if(!LATCH.freeze(server,()->idle(server)))return null;
        return new Lease(server,request);
    }
    private static boolean idle(MinecraftServer server){
        return server.getPlayerList().getPlayers().isEmpty()
            &&!br.com.mineflux.mine.MineManager.maintenanceBusy(server)
            &&!br.com.mineflux.mine.DuoService.maintenanceBusy(server)
            &&!br.com.mineflux.mine.AdminService.maintenanceBusy(server)
            &&!br.com.mineflux.qa.TestService.maintenanceBusy(server)
            &&!br.com.mineflux.sanctuary.SanctuaryService.maintenanceBusy(server)
            &&!br.com.mineflux.trial.TrialService.maintenanceBusy(server)
            &&!br.com.mineflux.guardian.GuardianService.maintenanceBusy(server)
            &&!br.com.mineflux.ascension.AscensionService.maintenanceBusy(server)
            &&!br.com.mineflux.sanctuary.SanctuaryWorld.maintenanceBusy(server)
            &&!br.com.mineflux.trial.world.TrialWorld.maintenanceBusy(server)
            &&!ArenaTraining.maintenanceBusy();
    }
    private LegacyMaintenanceFence(){}
}
