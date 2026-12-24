import br.com.mineflux.core.world.*;
import static br.com.mineflux.core.world.NexusMigrationJournal.*;
import static br.com.mineflux.core.world.NexusWorldContract.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.io.*;
import java.util.*;
public final class NexusMigrationJournalTest {
    interface Action{void run()throws Exception;}
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("journal "+n);n++;}
    static void reject(Action a){try{a.run();throw new AssertionError("accepted invalid "+n);}catch(IllegalArgumentException|IllegalStateException|IOException expected){n++;}catch(Exception unexpected){throw new AssertionError(unexpected);}}
    static final String MAP="a".repeat(64), BACKUP="b".repeat(64);
    static final DiscoveryMigrationLedger.Source SOURCE=DiscoveryMigrationLedger.legacy("c".repeat(64),Map.of());
    static final String LEDGER=SOURCE.digest();
    static final UUID WORLD=UUID.randomUUID(), NONCE=UUID.randomUUID();
    static final Plan PLAN=new Plan(NEXUS,LAYOUT_ID,MAP,3);
    static final SectorEvidence DURABLE=new SectorEvidence(true,true,true,true);
    static Evidence evidence(LegacyEvidence old,Choice choice,boolean backup,boolean idle){
        return new Evidence(WORLD,old,StorageEvidence.VERIFIED_EMPTY,old==LegacyEvidence.PRESENT,backup,backup?BACKUP:"",choice,true,idle);
    }
    static void put(NexusJournalStore store,Snapshot before,Snapshot after)throws Exception{
        ok(legalTransition(before,after));ok(store.compareAndSet(before,after));ok(store.read().orElseThrow().equals(after));
    }
    public static void main(String[] args)throws Exception{
        Path root=Path.of(args[0]).toRealPath();ok(root.getFileName().toString().startsWith("nexus42-journal-test-"));
        reject(()->new Plan(ARCHIVE_NEXUS,LAYOUT_ID,MAP,3));
        reject(()->new Plan(NEXUS,41,MAP,3));reject(()->new Plan(NEXUS,42,"?",3));
        reject(()->new Plan(NEXUS,42,MAP,4097));
        reject(()->reserve(evidence(LegacyEvidence.PRESENT,Choice.UNASKED,true,true),PLAN,NONCE,SOURCE));
        reject(()->reserve(evidence(LegacyEvidence.PRESENT,Choice.DECLINED,true,true),PLAN,NONCE,SOURCE));
        reject(()->reserve(evidence(LegacyEvidence.PRESENT,Choice.ACCEPTED,false,true),PLAN,NONCE,SOURCE));
        reject(()->reserve(evidence(LegacyEvidence.PRESENT,Choice.ACCEPTED,true,false),PLAN,NONCE,SOURCE));
        var approved=evidence(LegacyEvidence.PRESENT,Choice.ACCEPTED,true,true);
        var start=reserve(approved,PLAN,NONCE,SOURCE);
        ok(start.origin()==Origin.EXISTING_AUTHORIZED&&start.backupDigest().equals(BACKUP)&&start.phase()==Phase.RESERVED);
        reject(()->reserve(approved,PLAN,NONCE,DiscoveryMigrationLedger.hold()));
        reject(()->reserve(approved,PLAN,NONCE,DiscoveryMigrationLedger.fresh()));
        reject(()->reserve(evidence(LegacyEvidence.VERIFIED_ABSENT,Choice.UNASKED,false,true),PLAN,NONCE,SOURCE));
        var resumed=new Evidence(WORLD,LegacyEvidence.PRESENT,StorageEvidence.RESERVED_BY_OUR_JOURNAL,true,true,BACKUP,Choice.UNASKED,false,true);
        ok(resumeWriteAuthorized(start,resumed,PLAN,NONCE,LEDGER));
        ok(!resumeWriteAuthorized(start,resumed,PLAN,NONCE,"d".repeat(64)));
        ok(!resumeWriteAuthorized(start,resumed,PLAN,UUID.randomUUID(),LEDGER));
        var declined=new Evidence(WORLD,LegacyEvidence.PRESENT,StorageEvidence.RESERVED_BY_OUR_JOURNAL,true,true,BACKUP,Choice.DECLINED,true,true);
        ok(!resumeWriteAuthorized(start,declined,PLAN,NONCE,LEDGER));
        var unverifiedBackup=new Evidence(WORLD,LegacyEvidence.PRESENT,StorageEvidence.RESERVED_BY_OUR_JOURNAL,true,false,"",Choice.UNASKED,true,true);
        ok(!resumeWriteAuthorized(start,unverifiedBackup,PLAN,NONCE,LEDGER));
        var wrongBackup=new Evidence(WORLD,LegacyEvidence.PRESENT,StorageEvidence.RESERVED_BY_OUR_JOURNAL,true,true,"d".repeat(64),Choice.UNASKED,true,true);
        ok(!resumeWriteAuthorized(start,wrongBackup,PLAN,NONCE,LEDGER));
        var store=new NexusJournalStore(root);ok(store.read().isEmpty());ok(store.reserve(approved,PLAN,NONCE,SOURCE).equals(start));ok(store.read().orElseThrow().equals(start));
        final var firstStore=store;reject(()->firstStore.reserve(approved,PLAN,NONCE,SOURCE));
        ok(inspect(start,0,Observed.AIR_UNOCCUPIED)==CellAction.HOLD);
        ok(!nexusBuilderWrite(NEXUS,start,resumed,PLAN,NONCE,LEDGER,0,Observed.AIR_UNOCCUPIED));
        Snapshot build=begin(start);put(store,start,build);
        ok(!nexusBuilderWrite(NEXUS,build,declined,PLAN,NONCE,LEDGER,0,Observed.AIR_UNOCCUPIED));
        ok(!nexusBuilderWrite(NEXUS,build,unverifiedBackup,PLAN,NONCE,LEDGER,0,Observed.AIR_UNOCCUPIED));
        // Exhaustively check no historical/unknown dimension/nonce/sector can write even with AIR.
        for(String d:List.of(NEXUS,MINES,ARCHIVE_NEXUS,ARCHIVE_MINES,SANCTUARY,TRIAL,"minecraft:overworld","mineflux:unknown"))
        for(UUID world:List.of(WORLD,UUID.randomUUID()))for(UUID marker:List.of(NONCE,UUID.randomUUID()))
        for(int sector=-1;sector<=3;sector++)for(Observed actual:Observed.values())
            ok(nexusBuilderWrite(d,build,new Evidence(world,LegacyEvidence.PRESENT,StorageEvidence.RESERVED_BY_OUR_JOURNAL,true,true,BACKUP,Choice.UNASKED,true,true),PLAN,marker,LEDGER,sector,actual)==(d.equals(NEXUS)&&world.equals(WORLD)
                &&marker.equals(NONCE)&&sector==0&&actual==Observed.AIR_UNOCCUPIED));
        ok(inspect(build,0,Observed.UNLOADED)==CellAction.WAIT);
        ok(inspect(build,0,Observed.FOREIGN)==CellAction.HOLD);
        ok(inspect(build,0,Observed.SAFE_DECORATION)==CellAction.HOLD);
        // Simulate crash AFTER actual cell place but BEFORE durable-sector cursor.
        store=new NexusJournalStore(root);
        ok(store.read().orElseThrow().equals(build));
        ok(inspect(build,0,Observed.EXPECTED)==CellAction.KEEP);
        reject(()->commitSector(build,1,DURABLE));
        reject(()->commitSector(build,0,new SectorEvidence(true,true,true,false)));
        reject(()->commitSector(build,0,new SectorEvidence(true,false,true,true)));
        reject(()->beginVerify(build));
        Snapshot c1=commitSector(build,0,DURABLE);put(store,build,c1);
        ok(!store.compareAndSet(build,c1)); // stale writer must never reset the cursor or overwrite the journal
        Snapshot c2=commitSector(c1,1,DURABLE),c3=commitSector(c2,2,DURABLE);
        ok(!legalTransition(c1,c3));final var activeStore=store;reject(()->activeStore.compareAndSet(c1,c3));
        put(store,c1,c2);put(store,c2,c3);
        Snapshot verify=beginVerify(c3);put(store,c3,verify);
        ok(inspect(verify,0,Observed.AIR_UNOCCUPIED)==CellAction.HOLD);
        ok(inspect(verify,0,Observed.SAFE_DECORATION)==CellAction.HOLD);
        ok(!nexusBuilderWrite(NEXUS,verify,resumed,PLAN,NONCE,LEDGER,0,Observed.AIR_UNOCCUPIED));
        reject(()->ready(verify,LEDGER,true,true));
        var v1=verifySector(verify,0,DURABLE);var v2=verifySector(v1,1,DURABLE);var v3=verifySector(v2,2,DURABLE);
        put(store,verify,v1);put(store,v1,v2);put(store,v2,v3);
        reject(()->ready(v3,"d".repeat(64),true,true));
        reject(()->ready(v3,"",true,true));reject(()->ready(v3,LEDGER,false,true));reject(()->ready(v3,LEDGER,true,false));
        var complete=ready(v3,LEDGER,true,true);put(store,v3,complete);
        ok(runtimeReady(complete,WORLD,PLAN,NONCE,LEDGER,true,true));
        var heldInitial=hold(complete,HoldReason.IDENTITY);
        ok(heldInitial.ledgerDigest().equals(LEDGER)&&legalTransition(complete,heldInitial));
        ok(!runtimeReady(complete,WORLD,PLAN,NONCE,LEDGER,false,true));
        ok(!runtimeReady(complete,WORLD,PLAN,NONCE,LEDGER,true,false));
        ok(!runtimeReady(complete,WORLD,PLAN,UUID.randomUUID(),LEDGER,true,true));
        ok(!runtimeReady(complete,WORLD,PLAN,NONCE,"d".repeat(64),true,true));
        // New JVM: READY pointer does not grant service until read-only revalidation.
        store=new NexusJournalStore(root);ok(store.read().orElseThrow().equals(complete));
        var reopened=reopen(complete);put(store,complete,reopened);
        ok(!runtimeReady(reopened,WORLD,PLAN,NONCE,LEDGER,true,true));
        ok(inspect(reopened,0,Observed.SAFE_DECORATION)==CellAction.VERIFY_OK);
        ok(!nexusBuilderWrite(NEXUS,reopened,resumed,PLAN,NONCE,LEDGER,0,Observed.AIR_UNOCCUPIED));
        var r1=verifySector(reopened,0,DURABLE);var r2=verifySector(r1,1,DURABLE);var r3=verifySector(r2,2,DURABLE);
        reject(()->ready(r3,"d".repeat(64),true,true)); // cannot lose/mix previously imported claims
        put(store,reopened,r1);put(store,r1,r2);put(store,r2,r3);
        var ready2=ready(r3,LEDGER,true,true);put(store,r3,ready2);
        var held=hold(ready2,HoldReason.FOREIGN_CONTENT);put(store,ready2,held);
        ok(hold(held,HoldReason.IO).equals(held));ok(!legalTransition(held,ready2));
        // Corruption is never absence or overwrite.
        Path file=root.resolve("mineflux_nexus_v2_migration.journal");
        byte[] valid=Files.readAllBytes(file),bad=valid.clone();bad[10]^=42;
        Files.write(file,bad,StandardOpenOption.TRUNCATE_EXISTING);final var corruptStore=store;
        reject(()->corruptStore.read());reject(()->corruptStore.reserve(approved,PLAN,NONCE,SOURCE));
        ok(Arrays.equals(Files.readAllBytes(file),bad));
        Files.write(file,valid,StandardOpenOption.TRUNCATE_EXISTING);ok(store.read().orElseThrow().equals(held));
        // Symlink rejection. Only disposable temporary paths are touched.
        Path foreign=Files.createTempDirectory(root,"test-foreign-"),alias=root.resolve("test-alias");
        Files.createSymbolicLink(alias,foreign);reject(()->new NexusJournalStore(alias));
        Path sl=Files.createTempDirectory(root,"test-symlink-journal-");
        Files.createSymbolicLink(sl.resolve(file.getFileName()),file);
        var linkStore=new NexusJournalStore(sl);reject(()->linkStore.read());reject(()->linkStore.reserve(approved,PLAN,NONCE,SOURCE));
        ok(Arrays.equals(Files.readAllBytes(file),valid));
        System.out.println("NEXUS_MIGRATION_JOURNAL_PASS "+n+" persisted/CAS/replay/reopen/foreign checks");
    }
}
