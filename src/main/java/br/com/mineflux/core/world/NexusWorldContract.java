package br.com.mineflux.core.world;

import java.util.Objects;
import java.util.UUID;

/**
 * Pure server policy: one fresh Nexus layout; recognize old dimension IDs without old geometry.
 * A role identifies storage, not permission or proof that the world is ready.
 * All evidence flags must come from server-side inspections, never from client packets.
 */
public final class NexusWorldContract {
    public static final int LAYOUT_ID=42;
    public static final String NEXUS="mineflux:nexus_v2", MINES="mineflux:mines_v2";
    public static final String ARCHIVE_NEXUS="mineflux:hub", ARCHIVE_MINES="mineflux:mines";
    public static final String SANCTUARY="mineflux:sanctuary", TRIAL="mineflux:infinity_trial";
    public enum Role { NEW_NEXUS,NEW_MINES,LEGACY_NEXUS,LEGACY_MINES,SANCTUARY,TRIAL,EXTERNAL,UNKNOWN_MANAGED }
    public enum Readiness { ABSENT,STAGING,READY,HELD }
    public enum LegacyEvidence { VERIFIED_ABSENT,PRESENT,UNKNOWN }
    public enum StorageEvidence { VERIFIED_EMPTY,RESERVED_BY_OUR_JOURNAL,UNKNOWN_OR_OCCUPIED }
    public enum Choice { UNASKED,DECLINED,ACCEPTED }
    public enum Reservation {
        FRESH,APPROVED_EXISTING,RESUME_EXISTING,WAIT_CONSENT,KEPT_LEGACY,WAIT_BACKUP,WAIT_IDLE,HOLD_UNKNOWN
    }
    public enum ArchiveAccess { READ_ONLY_SAFE_VISIT,OFFER_RECOVERY_OR_LEGACY_VERSION,EVACUATE_UNSAFE,RECOVER_PRIVATE_ROUND }
    public record Evidence(UUID worldId,LegacyEvidence legacy,StorageEvidence staging,
                           boolean legacyProgressFound,boolean backupVerified,String backupDigest,
                           Choice choice,boolean operator,boolean activitiesIdle){
        public Evidence{
            Objects.requireNonNull(worldId);Objects.requireNonNull(legacy);
            Objects.requireNonNull(staging);Objects.requireNonNull(choice);
            if(backupVerified&&!digest(backupDigest))throw new IllegalArgumentException("backup fingerprint");
        }
    }
    public static boolean digest(String s){
        if(s==null||s.length()!=64)return false;
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(!(c>='0'&&c<='9'||c>='a'&&c<='f'))return false;}
        return true;
    }
    public static Role classify(String id){
        if(id==null)return Role.UNKNOWN_MANAGED;
        return switch(id){
            case NEXUS -> Role.NEW_NEXUS;
            case MINES -> Role.NEW_MINES;
            case ARCHIVE_NEXUS -> Role.LEGACY_NEXUS;
            case ARCHIVE_MINES -> Role.LEGACY_MINES;
            case SANCTUARY -> Role.SANCTUARY;
            case TRIAL -> Role.TRIAL;
            default -> id.startsWith("mineflux:")||!externalShape(id)?Role.UNKNOWN_MANAGED:Role.EXTERNAL;
        };
    }
    private static boolean externalShape(String id){
        if(!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))return false;
        for(String part:id.substring(id.indexOf(':')+1).split("/",-1))
            if(part.isEmpty()||part.equals(".")||part.equals(".."))return false;
        return true;
    }
    public static boolean legacy(Role r){return r==Role.LEGACY_NEXUS||r==Role.LEGACY_MINES;}
    /** No MineFlux-owned dimension (including future unknown ones) is an external return. */
    public static boolean externalReturn(String id){return classify(id)==Role.EXTERNAL;}
    public static Reservation reservation(Evidence e){
        if(e==null||e.legacy==LegacyEvidence.UNKNOWN||e.staging==StorageEvidence.UNKNOWN_OR_OCCUPIED)
            return Reservation.HOLD_UNKNOWN;
        // Missing the physical legacy while historical progress exists is not virgin.
        if(e.legacy==LegacyEvidence.VERIFIED_ABSENT&&e.legacyProgressFound)return Reservation.HOLD_UNKNOWN;
        // Explicitly declining an existing-world conversion also pauses a staged build.
        if(e.legacy==LegacyEvidence.PRESENT&&e.choice==Choice.DECLINED)return Reservation.KEPT_LEGACY;
        // A reserved dimension can only resume with its own valid journal, verified separately.
        if(e.staging==StorageEvidence.RESERVED_BY_OUR_JOURNAL)
            return e.activitiesIdle?Reservation.RESUME_EXISTING:Reservation.WAIT_IDLE;
        if(e.legacy==LegacyEvidence.VERIFIED_ABSENT){
            return e.activitiesIdle?Reservation.FRESH:Reservation.WAIT_IDLE;
        }
        if(e.choice!=Choice.ACCEPTED||!e.operator)return Reservation.WAIT_CONSENT;
        if(!e.backupVerified)return Reservation.WAIT_BACKUP;
        return e.activitiesIdle?Reservation.APPROVED_EXISTING:Reservation.WAIT_IDLE;
    }
    /** A consent decline NEVER selects a new writable plan. Safe viewing is read-only. */
    public static ArchiveAccess archiveAccess(Role r,boolean explicitVisit,boolean establishedOccupancy,
                                               boolean verifiedSafeFeet,boolean readOnlyGuardInstalled){
        if(!legacy(r))throw new IllegalArgumentException("not archived");
        if(r==Role.LEGACY_MINES)return ArchiveAccess.RECOVER_PRIVATE_ROUND;
        if(!verifiedSafeFeet)return ArchiveAccess.EVACUATE_UNSAFE;
        return readOnlyGuardInstalled&&(explicitVisit||establishedOccupancy)
                ?ArchiveAccess.READ_ONLY_SAFE_VISIT:ArchiveAccess.OFFER_RECOVERY_OR_LEGACY_VERSION;
    }
    /** No terrain writes on RESERVED, VERIFYING, READY, HOLD, mismatched identity,
     * another dimension, uncommitted out-of-order sector or foreign content. */
    public static boolean nexusBuilderWrite(String id,NexusMigrationJournal.Snapshot journal,Evidence currentEvidence,
             NexusMigrationJournal.Plan currentPlan,UUID ownerMarker,String verifiedLedgerDigest,int sector,NexusMigrationJournal.Observed actual){
        return classify(id)==Role.NEW_NEXUS
                &&NexusMigrationJournal.resumeWriteAuthorized(journal,currentEvidence,currentPlan,ownerMarker,verifiedLedgerDigest)
                &&journal.phase()==NexusMigrationJournal.Phase.BUILDING
                &&NexusMigrationJournal.inspect(journal,sector,actual)==NexusMigrationJournal.CellAction.PLACE_EXPECTED;
    }
    /** Game services don't become active merely because their dimension key exists. */
    public static boolean nexusService(String id,Readiness readiness){return classify(id)==Role.NEW_NEXUS&&readiness==Readiness.READY;}
    public static boolean minesService(String id,Readiness readiness,boolean ownLiveChamber){
        return classify(id)==Role.NEW_MINES&&readiness==Readiness.READY&&ownLiveChamber;
    }
    public static boolean qaCamera(String id,Readiness readiness,boolean actorAllowed,boolean actorIdle,boolean arenaIdle){
        Role r=classify(id);
        return actorAllowed&&actorIdle&&arenaIdle&&readiness==Readiness.READY&&(r==Role.NEW_NEXUS||r==Role.SANCTUARY);
    }
    /** Recovery may never point to an archive, private chamber, a trial, or an unready map.
     * safeFeet is supplied by real loaded-chunk/world-border/collision checks. */
    public static boolean recoveryLanding(String id,Readiness readiness,boolean safeFeet){
        if(!safeFeet)return false;
        Role r=classify(id);return r==Role.EXTERNAL||r==Role.NEW_NEXUS&&readiness==Readiness.READY;
    }
    private NexusWorldContract(){}
}
