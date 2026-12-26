package br.com.mineflux.core.qa;

import br.com.mineflux.core.NexusRaizes42;
import br.com.mineflux.core.world.NexusMigrationJournal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-only decision about which coordinates belong to a v42 camera request.
 * A pose is never an admission grant. The caller still owns actor/lease, bounds,
 * region ticket, floor, entity collision, revalidation at move and nonce checks.
 * No registry access, world open/generation, mutation, or fallback to the archive.
 */
public final class Nexus42CameraRoutes {
    // Independent namespace: a cache entry, stale GUI or replay of the old HUB's
    // "nexus_tree"/other point must never silently resolve on a different map.
    private static final String PREFIX="v42_";
    private static final List<NexusRaizes42.View> CANONICAL=NexusRaizes42.inspectionPoints();
    public static List<String> ids(){ return CANONICAL.stream().map(p->PREFIX+p.id()).toList(); }

    /**
     * Server-derived evidence only. processReopenVerified and activePointerCommitted
     * are independent facts. Geometry data, a QA property, a READY save or an active
     * generation pointer alone may not manufacture either of them. No setters.
     */
    public record ServingEvidence(String dimension, UUID world, UUID ownerMarker,
            NexusMigrationJournal.Snapshot journal, String verifiedLedger,
            boolean processReopenVerified, boolean activePointerCommitted) {}

    private static final class Plan {
        static final NexusMigrationJournal.Plan VERIFIED=new NexusMigrationJournal.Plan(
            NexusRaizes42.DIMENSION,NexusRaizes42.VERSION,NexusRaizes42.digest(),NexusRaizes42.chunks().size());
    }
    public static Optional<NexusRaizes42.View> resolve(ServingEvidence server, String pointId,
            boolean actorAuthorized, boolean actorIdle, boolean arenaIdle){
        if(server==null||server.journal()==null||pointId==null||pointId.length()>48||!pointId.startsWith(PREFIX)
                ||!NexusRaizes42.DIMENSION.equals(server.dimension())||!actorAuthorized||!actorIdle||!arenaIdle
                ||!server.processReopenVerified()||!server.activePointerCommitted()
                ||server.journal().verification()!=NexusMigrationJournal.Verification.REOPEN)return Optional.empty();
        if(!NexusMigrationJournal.runtimeReady(server.journal(),server.world(),Plan.VERIFIED,
                server.ownerMarker(),server.verifiedLedger(),server.processReopenVerified(),server.activePointerCommitted()))
            return Optional.empty();
        return CANONICAL.stream().filter(p->(PREFIX+p.id()).equals(pointId)).findFirst();
    }
    private Nexus42CameraRoutes(){}
}
