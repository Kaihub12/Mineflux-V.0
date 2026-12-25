package br.com.mineflux.migration0551;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.*;
import br.com.mineflux.hub.HubData;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.player.Profile;
import br.com.mineflux.ascension.AscensionSave;
import br.com.mineflux.guardian.GuardianSave;
import br.com.mineflux.trial.InfinityTrialSave;
import br.com.mineflux.sanctuary.SanctuarySave;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.jar.JarFile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Test-only mod, never packaged into MineFlux. Real published JAR seed and
 * exact CI JAR upgrade/reopen. Synthetic actor/receipt/proof witnesses, not
 * real clients, full playthrough, or a claim that a player earned the proofs. */
@Mod("mineflux_directqa")
public final class Direct0551Smoke {
    private static final String OLD="2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29";
    private static final String OLD_JAR="1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010";
    private static final UUID OWNER=UUID.fromString("05510000-05aa-4000-8000-000000000001"),PEER=UUID.fromString("05510000-05aa-4000-8000-000000000002"),ENTITY=UUID.fromString("05510000-05aa-4000-8000-000000000003");
    private static final BlockPos CHEST=new BlockPos(200,100,200),BLOCK=CHEST.below(),POS=CHEST.offset(2,0,0);
    private static final ChunkPos CHUNK=new ChunkPos(CHEST);
    private static final BlockPos MINE_SENTINEL=new BlockPos(-500,100,-500);
    private static final ChunkPos MINE_CHUNK=new ChunkPos(MINE_SENTINEL);
    private static final TicketType<UUID> TICKET=TicketType.create("mineflux_direct0551_fixture",Comparator.<UUID>naturalOrder());
    private static final String KEY="qa_0551_opaque";
    private static final int LIMIT=1_048_576;
    private static final String RECEIPT="05510000-05aa-4000-8000-000000000004";
    private static String phase,head,actual,expected0551,nonceText;private static UUID nonce;
    private static MinecraftServer server;private static ServerLevel hub,mines;private static Path cwd;
    private static boolean finished;private static int ticks,checks;
    public Direct0551Smoke(){NeoForge.EVENT_BUS.addListener(Direct0551Smoke::start);NeoForge.EVENT_BUS.addListener(Direct0551Smoke::tick);}
    private static void require(boolean yes,String label){if(!yes)throw new IllegalStateException("DIRECT0551 " + phase + ": "+label);System.out.println("DIRECT0551_CHECK_OK "+(++checks)+" "+phase+" "+label);}
    private static String sha(Path file)throws Exception{
        var digest=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(file)){byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;)digest.update(b,0,n);}
        return HexFormat.of().formatHex(digest.digest());
    }
    private static String version(String id){return ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString();}
    private static void exactModIdentity()throws Exception{
        boolean seed=phase.equals("seed");String expectedVersion=seed?"0.55.0":"0.55.1";
        require(version("minecraft").equals("1.21.1")&&version("neoforge").equals("21.1.244")&&version("mineflux").equals(expectedVersion),"loaded exact runtime and MineFlux version");
        var info=ModList.get().getModFileById("mineflux");require(info!=null&&info.getMods().size()==1,"separate production mod");
        Path expected=cwd.resolve("mods").resolve("mineflux-"+expectedVersion+".jar");
        Path reported=info.getFile().getFilePath();
        require(Files.isRegularFile(reported,LinkOption.NOFOLLOW_LINKS)&&Files.isSameFile(reported,expected)&&!Files.isSymbolicLink(expected),"FML reports real expected production JAR");
        actual=sha(reported);require(actual.equals(seed?OLD_JAR:expected0551),"runtime JAR exact verified bytes");
        try(var jar=new JarFile(reported.toFile())){
            var a=jar.getManifest().getMainAttributes();
            require(expectedVersion.equals(a.getValue("Implementation-Version"))&&(seed?OLD:head).equals(a.getValue("MineFlux-Commit")),"runtime JAR manifest exact version and commit");
            require(jar.getEntry("br/com/mineflux/migration0551/Direct0551Smoke.class")==null,"fixture not injected into production JAR");
        }
        require(!Files.isSameFile(ModList.get().getModFileById("mineflux_directqa").getFile().getFilePath(),reported),"independent compiled test mod");
    }
    private static Path mark(String p){return cwd.resolve("PASSED-"+p);}
    private static String line(String p){return "DIRECT0551_OK phase="+p+" old="+OLD+" candidate="+head+" oldJar="+OLD_JAR+" candidateJar="+expected0551+" nonce="+nonceText;}
    private static void prior(String p)throws Exception{require(Files.readString(mark(p)).equals(line(p)+"\n"),"original guarded prior marker "+p);}
    private static boolean seed(){return phase.equals("seed");} private static boolean reopen(){return phase.equals("reopen");}
    private static CompoundTag nbt(Path p)throws Exception{require(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)>0&&Files.size(p)<=LIMIT,"bounded persisted NBT "+p.getFileName());return NbtIo.readCompressed(p,NbtAccounter.create(LIMIT));}
    private static void freeze(String name,CompoundTag tag)throws Exception{Path p=cwd.resolve(name);require(!Files.exists(p,LinkOption.NOFOLLOW_LINKS),"immutable original witness "+name);NbtIo.writeCompressed(tag,p);}
    private static void copyOnce(Path from,String name)throws Exception{Path to=cwd.resolve(name);require(!Files.exists(to,LinkOption.NOFOLLOW_LINKS),"fresh raw witness "+name);Files.copy(from,to);}
    private static Path profile(UUID id){return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(id+".dat");}
    private static Path actorFile(UUID id){return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat");}
    private static final class Probe extends FakePlayer{
        Probe(UUID id,String name){super(hub,new GameProfile(id,name));}
        @Override public void displayClientMessage(Component c,boolean actionBar){}
    }
    private static CompoundTag canonical(Profile p){
        return (CompoundTag)Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow();
    }
    private static CompoundTag actor(Probe p){
        var s=new CompoundTag();s.putUUID("id",p.getUUID());s.put("persistent",p.getPersistentData().copy());s.put("inventory",p.getInventory().save(new ListTag()));s.putInt("xp",p.totalExperience);
        s.putString("dimension",p.serverLevel().dimension().location().toString());
        var pos=new ListTag();for(double x:new double[]{p.getX(),p.getY(),p.getZ()})pos.add(DoubleTag.valueOf(x));s.put("position",pos);
        return s;
    }
    private static void freezeActor(Probe p,String role)throws Exception{
        var file=actorFile(p.getUUID());require(!Files.exists(file,LinkOption.NOFOLLOW_LINKS),"fresh vanilla actor disk path");
        // Persist actual Player#saveWithoutId NBT into the disposable save, since
        // FakePlayers are not logged-in clients and do not use vanilla logout.
        Files.createDirectories(file.getParent());NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),file);
        freeze(role+"-actor-meaning.nbt",actor(p));copyOnce(file,role+"-actor-raw.nbt");
    }
    private static Probe restoreActor(UUID id,String name,String role)throws Exception{
        var p=new Probe(id,name);var raw=nbt(actorFile(id));require(raw.getString("Dimension").equals(hub.dimension().location().toString()),"actual playerdata dimension");
        p.load(raw.copy());
        require(actor(p).equals(nbt(cwd.resolve(role+"-actor-meaning.nbt")))&&Files.mismatch(actorFile(id),cwd.resolve(role+"-actor-raw.nbt"))==-1,"actor disk bytes, full persistent NBT, items, XP and pose "+role);
        return p;
    }
    private static void keepProofs(Probe p,boolean owner){
        var persistent=p.getPersistentData();
        require(AscensionSave.supported(persistent)&&GuardianSave.supported(persistent)&&InfinityTrialSave.supported(persistent)&&SanctuarySave.supported(persistent),"versioned ledgers supported");
        require(AscensionSave.proofs(persistent)==(owner?5:0)&&GuardianSave.seals(persistent)==(owner?33:0)
                &&InfinityTrialSave.routes(persistent)==(owner?1:0)&&SanctuarySave.read(persistent).recorded()==(owner?1:0),"owner/peer independent ledger proof values");
        require(persistent.getCompound(Player.PERSISTED_NBT_TAG).getUUID(KEY).equals(nonce),"opaque player tag survives");
        if(owner){var k=persistent.getCompound(Player.PERSISTED_NBT_TAG);require(k.getCompound(AscensionSave.KEY).getUUID(KEY).equals(nonce),"opaque field inside Ascension ledger");}
    }
    private static void seedLedgers(Probe p,boolean owner){
        var d=p.getPersistentData();var keep=d.getCompound(Player.PERSISTED_NBT_TAG);
        keep.putUUID(KEY,nonce);d.put(Player.PERSISTED_NBT_TAG,keep);
        if(owner){
            // Explicit synthetic migration proof sentinels via old save API and old
            // supported Ascension schema; no claim that the encounter was played.
            require(GuardianSave.award(d,1)&&GuardianSave.award(d,32)&&InfinityTrialSave.award(d,1),"old proof write APIs");
            require(SanctuarySave.write(d,new SanctuaryTrial.Progress(1,1,Map.of())),"old sanctuary save API");
            keep=d.getCompound(Player.PERSISTED_NBT_TAG);var asc=new CompoundTag();asc.putInt("version",1);asc.putInt("routes",5);asc.putUUID(KEY,nonce);
            keep.put(AscensionSave.KEY,asc);d.put(Player.PERSISTED_NBT_TAG,keep);
            InfinityService.sync(p,false,false);
            keep=d.getCompound(Player.PERSISTED_NBT_TAG);var inf=keep.getCompound("mineflux_infinity_v1");
            inf.putIntArray("manual",new int[]{40,120,0,0,0,0});inf.putInt("mask",Infinity.POWER);inf.putUUID(KEY,nonce);
            keep.put("mineflux_infinity_v1",inf);d.put(Player.PERSISTED_NBT_TAG,keep);
        }
        keepProofs(p,owner);
    }
    private static void seedProfiles()throws Exception{
        var owner=new Probe(OWNER,"Direct0551Owner");var peer=new Probe(PEER,"Direct0551Peer");
        owner.moveTo(201.5,102,201.5,25,6);peer.moveTo(203.5,102,201.5,-10,2);
        String card=FluxCard.TIME.id();
        var album=new CardAlbum(Map.of(card,2),Map.of(card,2),List.of(card),4,2,7);
        var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,3).select(Gear.INDUSTRIAL);
        var progress=new ProgressionData(12,123,5,Map.of("qa_opaque_skill",1),Map.of("qa_opaque_upgrade",2));
        // Old immutable mining-round implementation generates a genuine domain
        // receipt from synthetic drops; previous cumulative smokes cover native
        // collector/traversal. The candidate will settle this persisted receipt.
        var pending=new MiningRound(RECEIPT,0,1000,61000,128,1,1,Map.of(),-1,0,false,Gear.INDUSTRIAL.id,3)
                .collect(Map.of("minecraft:coal",7,"minecraft:raw_iron",2),2000).finish(5000,MiningConfig.prices());
        require(pending.pending()&&pending.used()>=7&&pending.payout()>0,"old domain computes pending receipt");
        var p=Profile.EMPTY.withCoins(37123).withVisited().withUnlocked(7).upgraded(0).withGear(gear,0).withCards(album,0)
                .withProgression(progress).withMastery(gear,Map.of(Gear.INDUSTRIAL.id,19L),Map.of(Gear.INDUSTRIAL.id,11L),Map.of(Gear.INDUSTRIAL.id,300L)).withRound(pending);
        Profile.save(owner,p);Profile.save(peer,Profile.EMPTY.withCoins(1123).withVisited());
        require(Profile.of(owner).equals(p)&&Profile.of(peer).round().equals(MiningRound.EMPTY),"old production ProfileStore actually persisted profiles");
        // Canonical meaning frozen before any candidate process, including expected sold receipt.
        freeze("owner-pending.nbt",canonical(p));freeze("owner-sold.nbt",canonical(p.withRound(pending.sell(RECEIPT)).withCoins(Math.addExact(p.coins(),pending.payout()))));
        freeze("peer-profile.nbt",canonical(Profile.of(peer)));
        nbt(profile(OWNER));nbt(profile(PEER));copyOnce(profile(OWNER),"owner-pending-raw.nbt");copyOnce(profile(PEER),"peer-profile-raw.nbt");
        seedLedgers(owner,true);seedLedgers(peer,false);owner.getInventory().setItem(7,new ItemStack(Items.DIAMOND,7));owner.totalExperience=73;
        peer.getInventory().setItem(3,new ItemStack(Items.EMERALD,3));peer.totalExperience=9;
        freezeActor(owner,"owner");freezeActor(peer,"peer");
    }
    private static void verifyProfiles()throws Exception{
        var owner=restoreActor(OWNER,"Direct0551Owner","owner");var peer=restoreActor(PEER,"Direct0551Peer","peer");
        keepProofs(owner,true);keepProofs(peer,false);
        var expectedRaw=cwd.resolve(reopen()?"owner-sold-raw.nbt":"owner-pending-raw.nbt");
        var before=nbt(cwd.resolve(reopen()?"owner-sold.nbt":"owner-pending.nbt"));
        var sold=nbt(cwd.resolve("owner-sold.nbt"));var peerMind=nbt(cwd.resolve("peer-profile.nbt"));
        require(canonical(Profile.of(owner)).equals(before)&&Files.mismatch(profile(OWNER),expectedRaw)==-1,"old canonical owner semantics AND raw disk prior to candidate action");
        require(canonical(Profile.of(peer)).equals(peerMind)&&Files.mismatch(profile(PEER),cwd.resolve("peer-profile-raw.nbt"))==-1,"old canonical peer and raw bytes");
        require(Profile.of(owner).round().id().equals(RECEIPT)&&Profile.of(owner).round().pending()!=reopen(),"correct old receipt lifecycle");
        // Old eight textual commands must survive this patch; dedicated /mf tests
        // exercise candidate-specific menu/typed correlation independently.
        var command=server.getCommands().getDispatcher().getRoot().getChild("mf");
        require(command!=null&&command.canUse(owner.createCommandSourceStack().withPermission(2))
            &&command.getChildren().stream().map(n->n.getName()).collect(java.util.stream.Collectors.toSet())
                .containsAll(Set.of("status","minas","nivel","xp","moedas","mochila","gemas","ferramenta")),"eight legacy /mf commands still present");
        var snapshot=Files.readAllBytes(profile(OWNER));
        server.getCommands().performPrefixedCommand(owner.createCommandSourceStack().withPermission(2),"mf status");
        require(Arrays.equals(snapshot,Files.readAllBytes(profile(OWNER))),"status command no persisted mutation");
        MineManager.sell(owner,RECEIPT);
        require(canonical(Profile.of(owner)).equals(sold),"actual sale in candidate equals independent old sold oracle");
        var bytes=Files.readAllBytes(profile(OWNER));MineManager.sell(owner,RECEIPT);
        require(canonical(Profile.of(owner)).equals(sold)&&Arrays.equals(bytes,Files.readAllBytes(profile(OWNER))),"repeat receipt sale cannot pay twice or rewrite");
        require(canonical(Profile.of(peer)).equals(peerMind)&&Files.mismatch(profile(PEER),cwd.resolve("peer-profile-raw.nbt"))==-1,"candidate actions do not mutate peer");
        keepProofs(owner,true);keepProofs(peer,false);
        require(actor(owner).equals(nbt(cwd.resolve("owner-actor-meaning.nbt")))&&actor(peer).equals(nbt(cwd.resolve("peer-actor-meaning.nbt"))),"candidate actions preserve actor data");
        require(Files.mismatch(actorFile(OWNER),cwd.resolve("owner-actor-raw.nbt"))==-1&&Files.mismatch(actorFile(PEER),cwd.resolve("peer-actor-raw.nbt"))==-1,"vanilla actor files untouched by profile transactions");
        if(reopen())require(Files.mismatch(profile(OWNER),expectedRaw)==-1,"sold profile stable on second JVM");
        else copyOnce(profile(OWNER),"owner-sold-raw.nbt");
    }
    private static void witnessMap(boolean create){
        if(create){
            require(hub.isEmptyBlock(CHEST)&&hub.isEmptyBlock(BLOCK)&&hub.getEntity(ENTITY)==null,"blank remote witness positions in disposable hub");
            require(hub.setBlock(BLOCK,Blocks.EMERALD_BLOCK.defaultBlockState(),3)&&hub.setBlock(CHEST,Blocks.CHEST.defaultBlockState(),3),"old actual world block/chest edits");
            var c=(ChestBlockEntity)hub.getBlockEntity(CHEST);c.getPersistentData().putUUID(KEY,nonce);c.setItem(0,new ItemStack(Items.DIAMOND,13));c.setChanged();
            var e=new ArmorStand(hub,POS.getX()+.5,POS.getY(),POS.getZ()+.5);
            e.setUUID(ENTITY);e.setNoGravity(true);e.setInvulnerable(true);e.getPersistentData().putUUID(KEY,nonce);
            require(hub.addFreshEntity(e),"old actual world entity saved");
        }
        require(hub.getBlockState(BLOCK).is(Blocks.EMERALD_BLOCK)&&hub.getBlockEntity(CHEST) instanceof ChestBlockEntity,"persisted edits not erased");
        var c=(ChestBlockEntity)hub.getBlockEntity(CHEST);
        require(c.getPersistentData().getUUID(KEY).equals(nonce)&&c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==13,"opaque chest and 13 original diamonds exact");
        if(create)require(mines.isEmptyBlock(MINE_SENTINEL)&&mines.setBlock(MINE_SENTINEL,Blocks.GOLD_BLOCK.defaultBlockState(),3),"real old mine edit outside chamber");
        require(mines.getBlockState(MINE_SENTINEL).is(Blocks.GOLD_BLOCK),"actual persisted mine block intact");
        var list=hub.getEntitiesOfClass(ArmorStand.class,new AABB(POS).inflate(3),a->a.getUUID().equals(ENTITY));
        require(list.size()==1&&list.getFirst().getPersistentData().getUUID(KEY).equals(nonce),"one original entity UUID and opaque nonce, no duplicate");
    }
    private static void start(ServerStartedEvent event){
        try{
            server=event.getServer();cwd=Path.of(".").toRealPath();phase=System.getenv("MINEFLUX_DIRECT0551_PHASE");
            head=System.getenv("MINEFLUX_DIRECT0551_HEAD");expected0551=System.getenv("MINEFLUX_DIRECT0551_JAR_SHA");nonceText=System.getenv("MINEFLUX_DIRECT0551_NONCE");nonce=UUID.fromString(nonceText);
            require(server.isDedicatedServer()&&Set.of("seed","upgrade","reopen").contains(phase)&&cwd.equals(Path.of(System.getenv("MINEFLUX_DIRECT0551_RUN")).toRealPath())&&cwd.getFileName().toString().equals("direct0551-server")&&cwd.getParent().getFileName().toString().startsWith("direct0551-")&&head.matches("[0-9a-f]{40}")&&expected0551.matches("[0-9a-f]{64}")&&Files.readString(cwd.resolve("disposable.guard")).equals(OLD+"\n"+head+"\n"+OLD_JAR+"\n"+expected0551+"\n"+nonceText+"\n")&&!Files.exists(mark(phase)),"guarded dedicated server, immutable release/CI ids and fresh phase");
            require(server.getPlayerList().getPlayers().isEmpty(),"no real players in migration fixture");
            exactModIdentity();if(!seed())prior("seed");if(reopen())prior("upgrade");
            hub=server.getLevel(HubManager.HUB);require(hub!=null,"real hub dimension");
            var data=HubData.get(hub);require(seed()?data.version()==0&&data.generation()==0:data.version()==41&&data.generation()==1,"layout41 metadata prior to construction/reopen");
            require(HubManager.ensureBuilt(server)==hub&&data.version()==41&&data.generation()==1&&HubManager.isCurrentHub(hub),"same original layout/generation, no rebuild on patch");
            hub.getChunkSource().addRegionTicket(TICKET,CHUNK,2,OWNER);
            mines=server.getLevel(MineManager.MINES);require(mines!=null,"real mines dimension");mines.getChunkSource().addRegionTicket(TICKET,MINE_CHUNK,2,OWNER);
        }catch(Exception|AssertionError ex){throw new IllegalStateException("DIRECT0551_START_FAILED",ex);}
    }
    private static void tick(ServerTickEvent.Post event){
        if(server==null||event.getServer()!=server||finished)return;
        try{
            if(++ticks>2400)throw new IllegalStateException("chunk/entity residence timeout");
            if(hub.getChunkSource().getChunkNow(CHUNK.x,CHUNK.z)==null||!hub.areEntitiesLoaded(CHUNK.toLong())||mines.getChunkSource().getChunkNow(MINE_CHUNK.x,MINE_CHUNK.z)==null||!mines.areEntitiesLoaded(MINE_CHUNK.toLong()))return;
            require(server.getPlayerList().getPlayers().isEmpty(),"still isolated");
            witnessMap(seed());if(seed())seedProfiles();else verifyProfiles();
            require(server.saveEverything(false,true,true),"forced real isolated world persistence");
            Files.writeString(mark(phase),line(phase)+"\n",StandardOpenOption.CREATE_NEW);
            System.out.println(line(phase));System.out.flush();finished=true;hub.getChunkSource().removeRegionTicket(TICKET,CHUNK,2,OWNER);mines.getChunkSource().removeRegionTicket(TICKET,MINE_CHUNK,2,OWNER);server.halt(false);
        }catch(Exception|AssertionError ex){throw new IllegalStateException("DIRECT0551_FAILED",ex);}
    }
}
