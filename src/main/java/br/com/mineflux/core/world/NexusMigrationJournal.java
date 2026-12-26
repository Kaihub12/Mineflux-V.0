package br.com.mineflux.core.world;

import java.util.Objects;
import java.util.UUID;

/** Durable logical state machine for the new Nexus only; old layouts never enter this machine. */
public final class NexusMigrationJournal {
    public static final int FORMAT=1, MAX_SECTORS=4096;
    public enum Phase { RESERVED,BUILDING,VERIFYING,READY,HOLD }
    public enum Origin { FRESH,EXISTING_AUTHORIZED }
    public enum Verification { INITIAL,REOPEN }
    public enum Observed { UNLOADED,AIR_UNOCCUPIED,EXPECTED,SAFE_DECORATION,FOREIGN,UNVERIFIABLE }
    public enum CellAction { WAIT,PLACE_EXPECTED,KEEP,VERIFY_OK,HOLD }
    public enum HoldReason { NONE,IDENTITY,FOREIGN_CONTENT,INCOMPLETE_STORAGE,UNVERIFIED_LEDGER,INVALID_GEOMETRY,IO,OPERATOR }
    public record Plan(String dimension,int layout,String digest,int sectors){
        public Plan{
            if(!NexusWorldContract.NEXUS.equals(dimension)||layout!=NexusWorldContract.LAYOUT_ID
                    ||!NexusWorldContract.digest(digest)||sectors<1||sectors>MAX_SECTORS)
                throw new IllegalArgumentException("new plan identity");
        }
    }
    public record Snapshot(UUID world,UUID nonce,Plan plan,Origin origin,String backupDigest,String ledgerDigest,
                           Phase phase,Verification verification,int committed,int verified,HoldReason reason){
        public Snapshot{
            Objects.requireNonNull(world);Objects.requireNonNull(nonce);Objects.requireNonNull(plan);
            Objects.requireNonNull(origin);Objects.requireNonNull(backupDigest);Objects.requireNonNull(ledgerDigest);Objects.requireNonNull(phase);
            Objects.requireNonNull(verification);Objects.requireNonNull(reason);
            if(origin==Origin.EXISTING_AUTHORIZED?!NexusWorldContract.digest(backupDigest):!backupDigest.isEmpty())
                throw new IllegalArgumentException("backup identity");
            if(committed<0||committed>plan.sectors||verified<0||verified>committed
                    ||(phase==Phase.HOLD)!=(reason!=HoldReason.NONE))throw new IllegalArgumentException("journal invariant");
            if(phase==Phase.RESERVED&&(committed!=0||verified!=0)||phase==Phase.BUILDING&&verified!=0)
                throw new IllegalArgumentException("invalid construction cursor");
            if((phase==Phase.VERIFYING||phase==Phase.READY)&&committed!=plan.sectors)
                throw new IllegalArgumentException("verification before construction");
            if(phase==Phase.READY&&verified!=plan.sectors)throw new IllegalArgumentException("READY incomplete");
            // Pin before the first cell is written so restart cannot substitute a new import.
            if(!NexusWorldContract.digest(ledgerDigest))throw new IllegalArgumentException("ledger identity");
            if(verification==Verification.REOPEN&&(committed!=plan.sectors||phase==Phase.RESERVED||phase==Phase.BUILDING))
                throw new IllegalArgumentException("reopen cannot write");
        }
    }
    public record SectorEvidence(boolean allExpected,boolean exactFootprint,boolean foreignAbsent,boolean worldDurable){
        boolean verified(){return allExpected&&exactFootprint&&foreignAbsent;}
        boolean committed(){return verified()&&worldDurable;}
    }
    public static Snapshot reserve(NexusWorldContract.Evidence evidence,Plan plan,UUID nonce,DiscoveryMigrationLedger.Source ledger){
        var verdict=NexusWorldContract.reservation(evidence);
        if(verdict!=NexusWorldContract.Reservation.FRESH&&verdict!=NexusWorldContract.Reservation.APPROVED_EXISTING
                ||ledger==null||!ledger.ready())throw new IllegalStateException("reservation not authorized");
        Origin origin=verdict==NexusWorldContract.Reservation.FRESH?Origin.FRESH:Origin.EXISTING_AUTHORIZED;
        if(origin==Origin.FRESH?ledger.kind()!=DiscoveryMigrationLedger.SourceKind.VERIFIED_FRESH:
                ledger.kind()!=DiscoveryMigrationLedger.SourceKind.VERIFIED_LEGACY)
            throw new IllegalStateException("ledger source incompatible with world origin");
        return new Snapshot(evidence.worldId(),nonce,plan,origin,origin==Origin.FRESH?"":evidence.backupDigest(),
                ledger.digest(),Phase.RESERVED,Verification.INITIAL,0,0,HoldReason.NONE);
    }
    public static boolean matches(Snapshot s,UUID world,Plan plan,UUID ownerMarker){
        return s!=null&&s.world.equals(world)&&s.plan.equals(plan)&&s.nonce.equals(ownerMarker);
    }
    /** RESUME_EXISTING is not permission to write by itself. Recheck the original world/marker,
     * immutable plan and import, the original backup on unfinished existing-world conversion,
     * explicit decline, and no live protected gameplay. Persisted READY uses read-only reopen. */
    public static boolean resumeWriteAuthorized(Snapshot s,NexusWorldContract.Evidence evidence,Plan plan,
                                                UUID ownerMarker,String verifiedLedgerDigest){
        if(evidence==null||!matches(s,evidence.worldId(),plan,ownerMarker)||!s.ledgerDigest.equals(verifiedLedgerDigest)
                ||NexusWorldContract.reservation(evidence)!=NexusWorldContract.Reservation.RESUME_EXISTING
                ||s.phase!=Phase.RESERVED&&s.phase!=Phase.BUILDING)return false;
        return s.origin==Origin.FRESH?evidence.legacy()==NexusWorldContract.LegacyEvidence.VERIFIED_ABSENT
                :evidence.legacy()==NexusWorldContract.LegacyEvidence.PRESENT&&evidence.backupVerified()
                    &&s.backupDigest.equals(evidence.backupDigest());
    }
    private static Snapshot next(Snapshot s,Phase phase,Verification mode,int committed,int verified,HoldReason reason){
        return new Snapshot(s.world,s.nonce,s.plan,s.origin,s.backupDigest,s.ledgerDigest,phase,mode,committed,verified,reason);
    }
    public static Snapshot begin(Snapshot s){
        if(s.phase!=Phase.RESERVED)throw new IllegalStateException("not reserved");
        return next(s,Phase.BUILDING,Verification.INITIAL,0,0,HoldReason.NONE);
    }
    /** Called only for the current sector. A replay accepts already expected content, not arbitrary non-air.
     * SAFE_DECORATION is only an independent read-only check after a prior READY, never a build permission. */
    public static CellAction inspect(Snapshot s,int sector,Observed actual){
        if(s==null||actual==null)return CellAction.HOLD;
        if(s.phase!=Phase.BUILDING&&s.phase!=Phase.VERIFYING)return CellAction.HOLD;
        int wanted=s.phase==Phase.BUILDING?s.committed:s.verified;
        if(sector!=wanted||sector<0||sector>=s.plan.sectors)return CellAction.HOLD;
        if(actual==Observed.UNLOADED)return CellAction.WAIT;
        if(s.phase==Phase.BUILDING)return switch(actual){
            case AIR_UNOCCUPIED -> CellAction.PLACE_EXPECTED;
            case EXPECTED -> CellAction.KEEP;
            default -> CellAction.HOLD;
        };
        if(actual==Observed.EXPECTED||actual==Observed.SAFE_DECORATION&&s.verification==Verification.REOPEN)
            return CellAction.VERIFY_OK;
        return CellAction.HOLD;
    }
    /** Integration MUST persist/flush the actual sector before recording progress. */
    public static Snapshot commitSector(Snapshot s,int sector,SectorEvidence proof){
        if(s.phase!=Phase.BUILDING||sector!=s.committed||sector>=s.plan.sectors||proof==null||!proof.committed())
            throw new IllegalStateException("sector not durably exact");
        return next(s,Phase.BUILDING,s.verification,s.committed+1,0,HoldReason.NONE);
    }
    public static Snapshot beginVerify(Snapshot s){
        if(s.phase!=Phase.BUILDING||s.committed!=s.plan.sectors)throw new IllegalStateException("build unfinished");
        return next(s,Phase.VERIFYING,s.verification,s.committed,0,HoldReason.NONE);
    }
    public static Snapshot verifySector(Snapshot s,int sector,SectorEvidence proof){
        if(s.phase!=Phase.VERIFYING||sector!=s.verified||sector>=s.plan.sectors||proof==null||!proof.verified())
            throw new IllegalStateException("sector not verified");
        return next(s,Phase.VERIFYING,s.verification,s.committed,s.verified+1,HoldReason.NONE);
    }
    public static Snapshot ready(Snapshot s,String verifiedLedgerDigest,boolean physicalManifestVerified,boolean worldDurable){
        if(s.phase!=Phase.VERIFYING||s.verified!=s.plan.sectors||!NexusWorldContract.digest(verifiedLedgerDigest)
                ||!s.ledgerDigest.equals(verifiedLedgerDigest)
                ||!physicalManifestVerified||!worldDurable)throw new IllegalStateException("activation prerequisites");
        return new Snapshot(s.world,s.nonce,s.plan,s.origin,s.backupDigest,verifiedLedgerDigest,Phase.READY,s.verification,
                s.committed,s.verified,HoldReason.NONE);
    }
    /** A persisted READY is not on its own admission proof. The server must reverify in this JVM,
     * validate the immutable ledger digest, and consult the committed active-generation pointer. */
    public static boolean runtimeReady(Snapshot s,UUID world,Plan plan,UUID ownerMarker,String ledger,
                                       boolean verifiedThisProcess,boolean activePointerCommitted){
        return matches(s,world,plan,ownerMarker)&&s.phase==Phase.READY&&s.ledgerDigest.equals(ledger)
                &&verifiedThisProcess&&activePointerCommitted;
    }
    /** Every restart revalidates READY read-only before admitting services; no writes on reopen. */
    public static Snapshot reopen(Snapshot s){
        if(s.phase!=Phase.READY)throw new IllegalStateException("not prior ready");
        return next(s,Phase.VERIFYING,Verification.REOPEN,s.committed,0,HoldReason.NONE);
    }
    public static Snapshot hold(Snapshot s,HoldReason reason){
        if(reason==null||reason==HoldReason.NONE)throw new IllegalArgumentException("hold reason");
        if(s.phase==Phase.HOLD)return s;
        return next(s,Phase.HOLD,s.verification,s.committed,s.verified,reason);
    }
    /** File storage uses this check in addition to CAS; arbitrary skips and regressions rejected. */
    public static boolean legalTransition(Snapshot before,Snapshot after){
        if(before==null||after==null||!before.world.equals(after.world)||!before.nonce.equals(after.nonce)
                ||!before.plan.equals(after.plan)||before.origin!=after.origin||!before.backupDigest.equals(after.backupDigest))return false;
        if(before.equals(after))return true;
        if(before.phase==Phase.HOLD)return false;
        if(!before.ledgerDigest.equals(after.ledgerDigest))return false;
        if(after.phase==Phase.HOLD)return after.committed==before.committed&&after.verified==before.verified&&after.verification==before.verification;
        return switch(before.phase){
            case RESERVED -> after.equals(begin(before));
            case BUILDING -> after.verification==before.verification&&(
                after.phase==Phase.BUILDING&&after.committed==before.committed+1&&after.verified==0||
                after.phase==Phase.VERIFYING&&before.committed==before.plan.sectors&&after.committed==before.committed&&after.verified==0);
            case VERIFYING -> after.verification==before.verification&&after.committed==before.committed&&(
                after.phase==Phase.VERIFYING&&after.verified==before.verified+1||
                after.phase==Phase.READY&&before.verified==before.plan.sectors&&after.verified==before.verified);
            case READY -> after.equals(reopen(before));
            case HOLD -> false;
        };
    }
    private NexusMigrationJournal(){}
}
