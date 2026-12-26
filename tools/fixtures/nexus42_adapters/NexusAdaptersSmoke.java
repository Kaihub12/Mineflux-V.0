package br.com.mineflux.hub;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.world.DiscoveryMigrationLedger;
import br.com.mineflux.core.world.NexusMigrationJournal;
import br.com.mineflux.hub.rebuild.Nexus42GeometryAdapter;
import br.com.mineflux.hub.rebuild.Nexus42GeometryAdapter.*;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Adapter-only dedicated-world QA. Never registers in production. It calls the
 * real ledger/store and geometry adapters, not the unfinished migration bridge.
 * The write permit below is a disposable fixture permit, NOT proof of live opt-in.
 * Historical witnesses are cloned, never modified in-place. */
public final class NexusAdaptersSmoke {
    private static final ResourceKey<Level> LEGACY=ResourceKey.create(Registries.DIMENSION,MineFlux.id("hub"));
    private static final ResourceKey<Level> STAGE=ResourceKey.create(Registries.DIMENSION,MineFlux.id("nexus_v2"));
    private static final UUID OWNER=UUID.fromString("a7c04200-276a-41da-9fc2-000000000001"), PEER=UUID.fromString("a7c04200-276a-41da-9fc2-000000000002"), ENTITY=UUID.fromString("a7c04200-276a-41da-9fc2-000000000042");
    private static final int BUILD=1, BE=0, ENTITY_SECTOR=2; // actual sorted manifest: (-7,-2), (-8,0), (-7,-1)
    private static final String STAMP="mineflux_nexus_discovery_v1", RAW="qa_nexus42_unknown_profile";
    private static final TicketType<ChunkPos> T=TicketType.create("mineflux_qa_adapters42",Comparator.comparingLong(ChunkPos::toLong));
    private static final Set<ChunkPos> pinned=new LinkedHashSet<>();
    private static MinecraftServer server;private static ServerLevel old,stage;private static PlanData plan;
    private static Path historical;private static String phase,nonce;private static int ticks,checks,permits;private static boolean done;
    private static io.netty.channel.embedded.EmbeddedChannel channel;
    private static final class Probe extends FakePlayer {
        Probe(UUID id,int n){super(old,new GameProfile(id,"FluxLegacyQA"+n));var dummy=connection.getConnection();
            if(dummy.channel()==null){if(channel!=null)throw new IllegalStateException("changed fixture connection");channel=new io.netty.channel.embedded.EmbeddedChannel(dummy);}
            require(dummy.channel()==channel&&channel.isActive(),"real dummy transport");
        }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component msg,boolean bar){}
    }
    private static void require(boolean ok,String text){if(!ok)throw new IllegalStateException("Nexus42 adapter fixture: "+text);System.out.println("NEXUS42_ADAPTER_CHECK_OK "+(++checks)+" "+text);}
    private static Path profile(UUID id){return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(id+".dat");}
    private static CompoundTag read(Path x)throws Exception{return NbtIo.readCompressed(x,NbtAccounter.create(2L*1024*1024));}
    private static Profile decode(CompoundTag t){return Profile.CODEC.parse(NbtOps.INSTANCE,t).getOrThrow();}
    private static String hash(Path x)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(x)));}
    private static Path witness(){return Path.of("adapter-witness.nbt");}
    private static boolean noProductionJournal()throws Exception{try(var all=Files.walk(server.getWorldPath(LevelResource.ROOT))){return all.noneMatch(x->x.getFileName().toString().equals("mineflux_nexus_v2_migration.journal"));}}
    private static void stamp(UUID p,DiscoveryMigrationLedger.Source source,int mask,long coins)throws Exception{
        var raw=read(profile(p));var s=raw.getCompound(STAMP);
        require(s.getInt("format")==1&&s.getInt("mask")==mask&&s.getString("source").equals(source.digest())&&decode(raw).coins()==coins,"actual combined balance+stamp on disk");
    }
    private static void ledger()throws Exception{
        var source=HiddenNexusData.readVerifiedLegacy(historical);
        require(source.kind()==DiscoveryMigrationLedger.SourceKind.VERIFIED_LEGACY&&source.masks().getOrDefault(OWNER,0)==1&&source.masks().getOrDefault(PEER,0)==0,"actual historical owner claim and independent peer");
        if(phase.equals("write")){
            var raw=read(profile(OWNER));var before=decode(raw);require(!raw.contains(STAMP),"no stamp before adapter-only exercise");
            raw.putString(RAW,nonce);NbtIo.writeCompressed(raw,profile(OWNER)); // seed foreign field before cache load, this disposable test ONLY
            Probe p=new Probe(OWNER,1);require(Profile.of(p).equals(before),"old profile read with unknown field");
            var migrated=Profile.claimNexusDiscovery(p,source,0);
            require(migrated.outcome()==DiscoveryMigrationLedger.Outcome.MIGRATED_ONLY&&migrated.granted()==0&&Profile.of(p).equals(before),"old payment imports mask without awarding money");
            stamp(OWNER,source,1,before.coins());
            var granted=Profile.claimNexusDiscovery(p,source,1);long expected=before.coins()+DiscoveryMigrationLedger.reward(1);
            require(granted.outcome()==DiscoveryMigrationLedger.Outcome.GRANTED&&granted.granted()==DiscoveryMigrationLedger.reward(1)&&Profile.of(p).equals(before.withCoins(expected)),"new claim changes only expected coins");
            stamp(OWNER,source,3,expected);
            require(Profile.claimNexusDiscovery(p,source,1).outcome()==DiscoveryMigrationLedger.Outcome.ALREADY&&Profile.of(p).coins()==expected,"immediate duplicate denied");
            Profile.save(p,Profile.of(p).withCoins(expected+123)); // normal real store write retains stamp and unknown fields
            stamp(OWNER,source,3,expected+123);
            require(read(profile(OWNER)).getString(RAW).equals(nonce),"unrecognized profile NBT retained across claim and ordinary save");
            CompoundTag w=new CompoundTag();w.putString("legacySHA",hash(historical));w.put("owner",read(profile(OWNER)));w.put("peer",read(profile(PEER)));
            require(!Files.exists(witness()),"new adapter witness");NbtIo.writeCompressed(w,witness());
        }else{
            var w=read(witness());Probe p=new Probe(OWNER,1);long coins=decode(w.getCompound("owner")).coins();
            require(hash(historical).equals(w.getString("legacySHA")),"historical claim file bytes unchanged across adapter JVMs");
            require(read(profile(OWNER)).equals(w.getCompound("owner"))&&read(profile(PEER)).equals(w.getCompound("peer")),"durable combined profile and peer exact after crash/restart");
            for(int id:new int[]{0,1})require(Profile.claimNexusDiscovery(p,source,id).outcome()==DiscoveryMigrationLedger.Outcome.ALREADY,"cross-JVM replay denied "+id);
            require(Profile.claimNexusDiscovery(p,DiscoveryMigrationLedger.fresh(),2).outcome()==DiscoveryMigrationLedger.Outcome.HOLD,"foreign source digest fails closed");
            require(Profile.claimNexusDiscovery(p,DiscoveryMigrationLedger.hold(),2).outcome()==DiscoveryMigrationLedger.Outcome.HOLD,"unverified source fails closed");
            require(Profile.of(p).coins()==coins&&read(profile(OWNER)).equals(w.getCompound("owner"))&&read(profile(PEER)).equals(w.getCompound("peer")),"no coins, stamp or peer changed by replay/invalid source");
        }
    }
    private static Check scan(int sector,boolean buildable){
        ScanCursor cursor=ScanCursor.start();for(int i=0;i<10000;i++){Check c=plan.scan(stage,sector,cursor,128,buildable);
            require(c.operations()>=0&&c.operations()<=128,"bounded actual scan");
            if(c.status()!=Status.CONTINUE)return c;
            require(!c.cursor().equals(cursor),"scan makes bounded progress");cursor=c.cursor();}
        throw new IllegalStateException("scan timeout");
    }
    private static BlockPos air(int sector){var cp=plan.chunkAt(sector);for(int y=250;y>=240;y--)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
        var p=new BlockPos(cp.getMinBlockX()+x,y,cp.getMinBlockZ()+z);if(plan.expectedAt(p).isAir()&&stage.getBlockState(p).isAir())return p;}
        throw new IllegalStateException("no test-only foreign marker slot");}
    private static BlockPos foreignPos(int sector){var cp=plan.chunkAt(sector);return new BlockPos(cp.getMinBlockX(),250,cp.getMinBlockZ());}
    private static boolean fixturePermit(int sector,NexusMigrationJournal.Observed observed){
        // Isolated adapter-only fixture after pre-scan. This is deliberately not
        // an asserted production journal permission or a migration test.
        require(stage.dimension().equals(STAGE)&&stage.players().isEmpty()&&sector==BUILD&&observed==NexusMigrationJournal.Observed.AIR_UNOCCUPIED,"fixture-only scoped permit");permits++;return true;
    }
    private static void geometry()throws Exception{
        require(noProductionJournal(),"adapter fixture must not race a production migration job");
        var marker=plan.sector(BUILD).cells().getFirst().pos();
        var oldPos=new BlockPos(0,64,0);var oldState=old.getBlockState(oldPos);
        require(oldState.is(Blocks.EMERALD_BLOCK),"known old-world block witness retained");
        var denied=plan.apply(old,BUILD,0,128,(s,o)->{throw new IllegalStateException("legacy permit invoked");});
        require(denied.status()==Status.FOREIGN&&denied.writes()==0&&old.getBlockState(oldPos).equals(oldState),"actual old dimension cannot receive a new layout write");
        if(phase.equals("write")){
            require(plan.blankLoaded(stage,BUILD)&&scan(BUILD,true).status()==Status.EXACT,"actual blank stage pre-scan");
            Step no=plan.apply(stage,BUILD,0,128,(s,o)->false);
            require(no.status()==Status.FOREIGN&&no.writes()==0&&plan.blankLoaded(stage,BUILD),"denied authority performs no write");
            int n=plan.sector(BUILD).cells().size();require(n>32,"nontrivial first sector fixture");
            Step part=plan.apply(stage,BUILD,0,32,NexusAdaptersSmoke::fixturePermit);
            require(part.status()==Status.CONTINUE&&part.cursor()>0&&part.writes()>0&&part.writes()<=32&&part.operations()<=32&&permits>0,"actual incomplete bounded placement");
            Check partial=scan(BUILD,true);require(partial.status()==Status.EXACT&&partial.cursor().matched()>0&&partial.cursor().matched()<n,"physical partial sector with no extra cells");
            require(scan(BUILD,false).status()==Status.FOREIGN,"partial sector cannot be declared exact READY");
            require(stage.getBlockState(marker).equals(plan.expectedAt(marker)),"first native BlockState actually placed");
            Files.writeString(Path.of("partial-count"),Integer.toString(partial.cursor().matched()),StandardOpenOption.CREATE_NEW);
        }else if(phase.equals("resume")){
            var partial=scan(BUILD,true);int n=plan.sector(BUILD).cells().size(),prior=Integer.parseInt(Files.readString(Path.of("partial-count")));
            require(partial.status()==Status.EXACT&&partial.cursor().matched()==prior&&prior>0&&prior<n,"actual crash-resume recognizes durable partial cells");
            int cursor=0;for(int attempts=0;;attempts++){
                require(attempts<10000,"bounded replay completion");Step s=plan.apply(stage,BUILD,cursor,128,NexusAdaptersSmoke::fixturePermit);
                require(s.operations()<=128&&s.writes()<=32&&(s.status()==Status.CONTINUE||s.status()==Status.EXACT),"actual capped replay write");
                require(s.cursor()>cursor,"cursor advances");cursor=s.cursor();if(s.status()==Status.EXACT)break;
            }
            require(permits==n-prior,"no previously committed matching cell overwritten on restart");
            require(scan(BUILD,false).status()==Status.EXACT,"real exact footprint and expected state readback");
            var foreign=foreignPos(BE);require(foreign.equals(air(BE)),"foreign witness outside authored layout");stage.setBlock(foreign,Blocks.CHEST.defaultBlockState(),3);
            require(stage.getBlockEntity(foreign) instanceof ChestBlockEntity,"actual foreign block entity");
            var chest=(ChestBlockEntity)stage.getBlockEntity(foreign);chest.setItem(0,new ItemStack(Items.DIAMOND,17));chest.getPersistentData().putString(RAW,nonce);chest.setChanged();
            require(scan(BE,true).status()==Status.FOREIGN,"foreign extra cell/BE fails full preflight");
            var p=foreignPos(ENTITY_SECTOR);var e=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,stage);e.setUUID(ENTITY);e.setPos(p.getX()+.5,p.getY()+.5,p.getZ()+.5);e.getPersistentData().putString(RAW,nonce);
            require(stage.addFreshEntity(e)&&scan(ENTITY_SECTOR,true).status()==Status.FOREIGN,"real foreign entity fails preflight");
        }else{
            require(scan(BUILD,false).status()==Status.EXACT,"exact finished sector persists after second restart");
            var pos=foreignPos(BE);require(scan(BE,true).status()==Status.FOREIGN&&stage.getBlockEntity(pos) instanceof ChestBlockEntity,"foreign BE still excluded after restart");
            var chest=(ChestBlockEntity)stage.getBlockEntity(pos);require(chest.getItem(0).is(Items.DIAMOND)&&chest.getItem(0).getCount()==17&&chest.getPersistentData().getString(RAW).equals(nonce),"foreign inventory/NBT exact across restart");
            var e=stage.getEntity(ENTITY);require(scan(ENTITY_SECTOR,true).status()==Status.FOREIGN&&e instanceof Display.ItemDisplay&&e.getPersistentData().getString(RAW).equals(nonce),"foreign entity persists; no repair/discard");
        }
    }
    private static String marker(String s){return "NEXUS42_ADAPTER_OK phase="+s+" nonce="+nonce;}
    public static void start(ServerStartedEvent e){try{
        server=e.getServer();phase=System.getenv("MINEFLUX_NEXUS42_ADAPTER_PHASE");nonce=System.getenv("MINEFLUX_NEXUS42_ADAPTER_NONCE");UUID.fromString(nonce);
        Path cwd=Path.of(".").toRealPath();require(server.isDedicatedServer()&&cwd.getFileName().toString().equals("nexus42-adapters-world")&&cwd.getParent().getFileName().toString().startsWith("nexus42-adapters-")
                &&Files.readString(Path.of("adapter.guard")).equals(nonce+"\n")&&Set.of("write","resume","reopen").contains(phase)&&!Files.exists(Path.of("ADAPTER-"+phase)),"disposable adapter-only clone guard");
        if(!phase.equals("write"))require(Files.readString(Path.of("ADAPTER-write")).equals(marker("write")+"\n"),"actual prior write JVM proven");
        if(phase.equals("reopen"))require(Files.readString(Path.of("ADAPTER-resume")).equals(marker("resume")+"\n"),"actual prior resume proven");
        old=server.getLevel(LEGACY);stage=server.getLevel(STAGE);require(old!=null&&stage!=null&&Set.of(40,41).contains(HubData.get(old).version())&&stage.players().isEmpty()&&noProductionJournal(),"legacy clone and stage present, not an active migration");
        historical=DimensionType.getStorageFolder(LEGACY,server.getWorldPath(LevelResource.ROOT)).resolve("data/mineflux_hidden_nexus.dat");
        plan=Nexus42GeometryAdapter.prepare();require(plan.blockCount()>200_000&&plan.sectorCount()>100,"real registry/shape authenticated manifest");
        require(plan.chunkAt(BUILD).equals(new ChunkPos(-7,-2))&&plan.chunkAt(BE).equals(new ChunkPos(-8,0))&&plan.chunkAt(ENTITY_SECTOR).equals(new ChunkPos(-7,-1)),"pinned fixture sectors match actual CAD manifest");
        for(int i=0;i<3;i++){var c=plan.chunkAt(i);if(pinned.add(c))stage.getChunkSource().addRegionTicket(T,c,2,c);}
    }catch(Exception x){throw new IllegalStateException("adapter-only start failure",x);}}
    public static void tick(ServerTickEvent.Post e){if(server==null||e.getServer()!=server||done)return;try{
        if(++ticks>1000)throw new IllegalStateException("adapter fixture residency timeout");
        for(var c:pinned)if(stage.getChunkSource().getChunkNow(c.x,c.z)==null||!stage.areEntitiesLoaded(c.toLong()))return;
        ledger();geometry();
        for(var c:pinned)stage.getChunkSource().removeRegionTicket(T,c,2,c);pinned.clear();
        require(server.saveEverything(false,true,true),"real world durable save before crash checkpoint");
        Files.writeString(Path.of("ADAPTER-"+phase),marker(phase)+"\n",StandardOpenOption.CREATE_NEW);System.out.println(marker(phase));System.out.flush();done=true;
        if(channel!=null&&channel.isOpen())require(!channel.finishAndReleaseAll(),"dummy channel drained");
        if(!phase.equals("reopen"))Runtime.getRuntime().halt(0);server.halt(false);
    }catch(Exception x){throw new IllegalStateException("adapter-only gate failed",x);}}
    private NexusAdaptersSmoke(){}
}
