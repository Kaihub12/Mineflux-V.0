import br.com.mineflux.core.world.NexusWorldContract;
import static br.com.mineflux.core.world.NexusWorldContract.*;
import java.util.*;
public final class NexusWorldContractTest {
    static int n;
    static void ok(boolean condition){if(!condition)throw new AssertionError("contract "+n);n++;}
    public static void main(String[] args){
        UUID world=UUID.randomUUID();String backup="b".repeat(64);
        for(LegacyEvidence legacy:LegacyEvidence.values())for(StorageEvidence staging:StorageEvidence.values())
        for(boolean oldProgress:new boolean[]{false,true})for(boolean backed:new boolean[]{false,true})
        for(Choice choice:Choice.values())for(boolean op:new boolean[]{false,true})for(boolean idle:new boolean[]{false,true}){
            var e=new Evidence(world,legacy,staging,oldProgress,backed,backed?backup:"",choice,op,idle);
            var actual=reservation(e);var allowed=actual==Reservation.FRESH||actual==Reservation.APPROVED_EXISTING;
            boolean fresh=legacy==LegacyEvidence.VERIFIED_ABSENT&&!oldProgress&&staging==StorageEvidence.VERIFIED_EMPTY&&idle;
            boolean existing=legacy==LegacyEvidence.PRESENT&&staging==StorageEvidence.VERIFIED_EMPTY&&backed&&choice==Choice.ACCEPTED&&op&&idle;
            ok(allowed==(fresh||existing));
            if(legacy==LegacyEvidence.UNKNOWN||staging==StorageEvidence.UNKNOWN_OR_OCCUPIED||
               legacy==LegacyEvidence.VERIFIED_ABSENT&&oldProgress)ok(actual==Reservation.HOLD_UNKNOWN);
            if(legacy==LegacyEvidence.PRESENT&&choice==Choice.DECLINED&&staging!=StorageEvidence.UNKNOWN_OR_OCCUPIED)
                ok(actual==Reservation.KEPT_LEGACY);
            if(existing)ok(actual==Reservation.APPROVED_EXISTING);
        }
        var dims=Map.of(NEXUS,Role.NEW_NEXUS,MINES,Role.NEW_MINES,ARCHIVE_NEXUS,Role.LEGACY_NEXUS,
                     ARCHIVE_MINES,Role.LEGACY_MINES,SANCTUARY,Role.SANCTUARY,TRIAL,Role.TRIAL,
                     "minecraft:overworld",Role.EXTERNAL,"mineflux:future_unknown",Role.UNKNOWN_MANAGED);
        for(var d:dims.entrySet()){
            ok(classify(d.getKey())==d.getValue());
            ok(externalReturn(d.getKey())==(d.getValue()==Role.EXTERNAL));
            for(Readiness ready:Readiness.values())for(boolean permission:new boolean[]{true,false})
            for(boolean idle:new boolean[]{true,false})for(boolean arena:new boolean[]{true,false}){
                ok(nexusService(d.getKey(),ready)==(d.getValue()==Role.NEW_NEXUS&&ready==Readiness.READY));
                ok(minesService(d.getKey(),ready,permission)==(d.getValue()==Role.NEW_MINES&&ready==Readiness.READY&&permission));
                ok(qaCamera(d.getKey(),ready,permission,idle,arena)==(permission&&idle&&arena&&ready==Readiness.READY
                    &&(d.getValue()==Role.NEW_NEXUS||d.getValue()==Role.SANCTUARY)));
                ok(recoveryLanding(d.getKey(),ready,permission)==(permission&&(d.getValue()==Role.EXTERNAL||
                    d.getValue()==Role.NEW_NEXUS&&ready==Readiness.READY)));
            }
        }
        for(String bad:Arrays.asList(null,"","mineflux:","a b","hub","/tp","test:../a","test:a//b","test:/a","test:a/../b"))ok(!externalReturn(bad));
        for(boolean visit:new boolean[]{true,false})for(boolean occupant:new boolean[]{true,false})
        for(boolean safe:new boolean[]{true,false})for(boolean guard:new boolean[]{true,false}){
            var expected=!safe?ArchiveAccess.EVACUATE_UNSAFE:guard&&(visit||occupant)?ArchiveAccess.READ_ONLY_SAFE_VISIT:ArchiveAccess.OFFER_RECOVERY_OR_LEGACY_VERSION;
            ok(archiveAccess(Role.LEGACY_NEXUS,visit,occupant,safe,guard)==expected);
            ok(archiveAccess(Role.LEGACY_MINES,visit,occupant,safe,guard)==ArchiveAccess.RECOVER_PRIVATE_ROUND);
        }
        System.out.println("NEXUS_WORLD_CONTRACT_PASS "+n+" admission/archive/return/service checks");
    }
}
