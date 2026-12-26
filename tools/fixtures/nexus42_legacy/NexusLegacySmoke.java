package br.com.mineflux.hub;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.*;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.item.ServicePickaxe;
import br.com.mineflux.mine.*;
import br.com.mineflux.player.Profile;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** QA-only overlay compiled from pinned historical and candidate sources in two
 * disposable projects. Actual NeoForge worlds, NBT, events and profile files;
 * FakePlayers are not human clients, overlay is not the distributed exact JAR.
 * No opt-in staging API is faked by this gate. */
public final class NexusLegacySmoke {
    private static final ResourceKey<Level> LEGACY_HUB=ResourceKey.create(Registries.DIMENSION,MineFlux.id("hub"));
    private static final ResourceKey<Level> LEGACY_MINES=ResourceKey.create(Registries.DIMENSION,MineFlux.id("mines"));
    private static final BlockPos BLOCK=new BlockPos(0,64,0), CHEST=BLOCK.east(), CUSTOM=new BlockPos(36,63,-9),
            OUTSIDE=new BlockPos(190,100,190), MINE_CHEST=new BlockPos(1038,65,0), MINE_OUTSIDE=new BlockPos(-500,100,-500);
    private static final UUID FOREIGN=UUID.fromString("98414200-4b71-4a99-a259-000000000042");
    private static final String NBT_KEY="qa_legacy42_opaque";
    private static final NexusMaintenance.Anchor GUIDE=NexusMaintenance.ANCHORS.stream()
            .filter(a->a.kind()==NexusMaintenance.Kind.NPC&&a.index()==HubLayout.Role.GUIDE.ordinal()).findFirst().orElseThrow();
    private static final TicketType<ChunkPos> RESIDENT=TicketType.create("mineflux_qa_legacy42",Comparator.comparingLong(ChunkPos::toLong));
    private record Pin(ServerLevel level,ChunkPos pos){}
    private static final Set<Pin> PINS=new LinkedHashSet<>();
    private static MinecraftServer server;
    private static ServerLevel hub,mines,nether;
    private static String phase,base,nonceText;
    private static int layout,checks,ticks;
    private static UUID nonce;
    private static io.netty.channel.embedded.EmbeddedChannel fixtureChannel;
    private static Probe owner,active;
    private static boolean finished,legacyServices;
    private static final BlockPos SAFE_EXTERNAL=new BlockPos(73,74,-91);
    private static final long BUDGET=2L*1024*1024;

    private static final class Probe extends FakePlayer {
        Probe(ServerLevel l,int n){
            super(l,new GameProfile(UUID.fromString(String.format("a7c04200-276a-41da-9fc2-0000000000%02d",n)),"FluxLegacyQA"+n));
            var dummy=connection.getConnection();
            if(dummy.channel()==null){
                if(fixtureChannel!=null)throw new IllegalStateException("fixture dummy changed");
                fixtureChannel=new io.netty.channel.embedded.EmbeddedChannel(dummy);
            }
            if(dummy.channel()!=fixtureChannel||!fixtureChannel.isActive())throw new IllegalStateException("fixture channel not active");
        }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component msg,boolean bar){}
        @Override public void teleportTo(ServerLevel dst,double x,double y,double z,float yaw,float pitch){
            super.teleportTo(dst,x,y,z,yaw,pitch);
            check(serverLevel()==dst,"real dimension transition");
            moveTo(x,y,z,yaw,pitch);setOnGround(true);setDeltaMovement(Vec3.ZERO);
        }
    }
    private static void check(boolean b,String label){
        if(!b)throw new IllegalStateException("Nexus42 legacy fixture: "+label);
        System.out.println("NEXUS42_LEGACY_CHECK_OK "+(++checks)+" "+label);
    }
    private static Path marker(String ph){return Path.of("PASSED-"+ph);}
    private static String line(String ph){return "NEXUS42_LEGACY_OK layout="+layout+" phase="+ph+" old="+base+" nonce="+nonceText;}
    private static boolean diagnosticFallback(){return "1".equals(System.getenv("MINEFLUX_NEXUS42_DIAGNOSTIC_FALLBACK"));}
    private static boolean outside(Probe p){
        String id=p.serverLevel().dimension().location().toString();
        return !id.startsWith("mineflux:");
    }
    private static boolean safeReturn(Probe p){
        var l=p.serverLevel();var feet=p.blockPosition();
        return l.hasChunkAt(feet)&&l.isInWorldBounds(feet)&&l.getWorldBorder().isWithinBounds(feet)
                &&l.getBlockState(feet.below()).isFaceSturdy(l,feet.below(),net.minecraft.core.Direction.UP)
                &&l.getBlockState(feet).getFluidState().isEmpty()&&l.getBlockState(feet.above()).getFluidState().isEmpty()
                &&l.noCollision(p,p.getBoundingBox());
    }
    private static Profile withValidModeRecovery(Probe p,Profile old){
        var actual=Profile.of(p);
        if(outside(p)&&actual.previousMode()==-1&&old.previousMode()>=0){
            check(p.gameMode.getGameModeForPlayer()==GameType.byId(old.previousMode()),"external recovery restored original game mode");
            return old.withPreviousMode(-1);
        }
        return old;
    }
    private static void pin(ServerLevel l,BlockPos p){
        var cp=new ChunkPos(p);var at=new Pin(l,cp);
        if(PINS.add(at))l.getChunkSource().addRegionTicket(RESIDENT,cp,2,cp);
    }
    private static boolean ready(){
        for(var p:PINS){
            var cp=p.pos;var l=p.level;var at=new BlockPos(cp.x*16+8,65,cp.z*16+8);
            if(l.getChunkSource().getChunkNow(cp.x,cp.z)==null
                    ||!l.areEntitiesLoaded(cp.toLong())||!l.isPositionEntityTicking(at))return false;
        }return !PINS.isEmpty();
    }
    private static void unpin(){for(var p:PINS)p.level.getChunkSource().removeRegionTicket(RESIDENT,p.pos,2,p.pos);PINS.clear();}
    private static void closeChannel(){
        if(fixtureChannel!=null&&fixtureChannel.isOpen()){
            boolean pending=fixtureChannel.finishAndReleaseAll();
            check(!pending&&!fixtureChannel.isOpen(),"synthetic transport closed empty");
        }
    }
    private static CompoundTag read(Path p)throws Exception{
        check(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)>0&&Files.size(p)<=BUDGET,"guarded NBT "+p.getFileName());
        return NbtIo.readCompressed(p,NbtAccounter.create(BUDGET));
    }
    private static void write(Path p,CompoundTag t)throws Exception{
        check(!Files.exists(p,LinkOption.NOFOLLOW_LINKS),"do not replace witness "+p);
        NbtIo.writeCompressed(t,p);
    }
    private static CompoundTag persisted(Probe p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    private static Path profileFile(Probe p){return p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(p.getUUID()+".dat");}
    private static Profile decode(CompoundTag t){return Profile.CODEC.parse(NbtOps.INSTANCE,t).getOrThrow();}
    private static Path actorFile(String key,String moment){return Path.of("actor-"+key+"-"+moment+".nbt");}
    private static Path dataFile(String key,String moment){return Path.of("invariant-"+key+"-"+moment+".nbt");}
    private static void saveActor(Probe p,String key,String moment)throws Exception{
        var tag=p.saveWithoutId(new CompoundTag());
        check(tag.getString("Dimension").equals(p.serverLevel().dimension().location().toString()),"actual actor dimension stored "+key);
        write(actorFile(key,moment),tag);
        var s=new CompoundTag();s.put("profile",read(profileFile(p)));
        s.put("opaque",persisted(p).copy());s.put("inventory",p.getInventory().save(new ListTag()));
        var loans=new ListTag();
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            if(ServicePickaxe.belongsTo(p.getInventory().getItem(i),Profile.of(p).round().id())){
                check(i<36,"fixture loan expected normal inventory slot");
                loans.add(ByteTag.valueOf((byte)i));
            }
        }
        s.put("loanSlots",loans);
        s.putInt("xp",p.totalExperience);s.putInt("xpLevel",p.experienceLevel);
        s.putString("dimension",tag.getString("Dimension"));s.put("pos",tag.get("Pos").copy());
        s.putUUID("uuid",p.getUUID());
        if(Profile.of(p).round().active()){
            var r=Profile.of(p).round();
            s.putLong("expectedPayout",r.finish(r.endsAt(),MiningConfig.prices()).payout());
        }
        write(dataFile(key,moment),s);
    }
    private static ServerLevel savedLevel(CompoundTag t){
        var id=ResourceLocation.tryParse(t.getString("Dimension"));
        check(id!=null,"saved dimension parse");
        var l=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        check(l!=null,"actual saved dimension present");return l;
    }
    private static Probe restore(String who,String when,int n)throws Exception{
        var raw=read(actorFile(who,when));var w=read(dataFile(who,when));
        check(raw.getString("Dimension").equals(w.getString("dimension"))&&raw.get("Pos").equals(w.get("pos")),"actual full NBT agrees with old checkpoint");
        var l=savedLevel(raw);var p=new Probe(l,n);p.load(raw.copy());l.addNewPlayer(p);
        check(p.getUUID().equals(w.getUUID("uuid"))&&Profile.of(p).equals(decode(w.getCompound("profile"))),"legacy player profile exact before login");
        check(read(profileFile(p)).equals(w.getCompound("profile")),"unchanged persisted MineFlux file before login "+who);
        assertPersonal(p,w,false);
        return p;
    }
    private static void assertPersonal(Probe p,CompoundTag w,boolean removeLoan){
        check(persisted(p).equals(w.getCompound("opaque"))&&nonce.equals(persisted(p).getUUID(NBT_KEY)),"unknown/Infinity/Guardian/player persistent NBT intact");
        check(p.totalExperience==w.getInt("xp")&&p.experienceLevel==w.getInt("xpLevel"),"vanilla XP intact");
        var inventory=w.getList("inventory",Tag.TAG_COMPOUND);
        var actual=p.getInventory().save(new ListTag());
        if(removeLoan){
            // By using vanilla Inventory loading semantics? Compare all non-loan
            // slots exactly; the only permitted deletion is the actual ServicePickaxe.
            var expected=new ListTag();var loanSlots=new HashSet<Byte>();
            for(Tag t:w.getList("loanSlots",Tag.TAG_BYTE))loanSlots.add(((ByteTag)t).getAsByte());
            check(!loanSlots.isEmpty(),"old real bound loan was captured");
            for(Tag t:inventory){
                var c=(CompoundTag)t;var slot=c.getByte("Slot");
                // seed stores loan slots explicitly (bound loan component is not guessed).
                if(loanSlots.contains(slot))continue;
                expected.add(c.copy());
            }
            check(actual.equals(expected),"only transitory bound loan removed");
        }else check(actual.equals(inventory),"complete Inventory NBT intact");
        check(p.getInventory().getItem(7).is(Items.DIAMOND)&&p.getInventory().getItem(7).getCount()==7,"personal diamonds retained");
    }
    private static void pose(Probe p,double x,double y,double z){
        p.moveTo(x,y,z,180,0);p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);
    }
    private static void spawnPose(Probe p){
        var s=HubLayout.SPAWN;pose(p,s.x()+.5,s.y(),s.z()+.5);
    }
    private static void login(Probe p){NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));}
    private static Probe spawn(int n){
        var p=new Probe(hub,n);p.setGameMode(GameType.ADVENTURE);spawnPose(p);hub.addNewPlayer(p);
        var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,2).select(Gear.INDUSTRIAL);
        Profile.save(p,Profile.EMPTY.withCoins(31_000+n).withVisited().withPreviousMode(GameType.SURVIVAL.getId())
                .withReturn("minecraft:the_nether",73.5,74,-90.5).withUnlocked(1).withGear(gear,0));
        var d=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        d.putUUID(NBT_KEY,nonce);var foreign=new CompoundTag();foreign.putString("unknown","leave exact");foreign.putIntArray("payload",new int[]{27,42,55,1001});
        d.put("other_mod",foreign);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,d);
        p.getInventory().setItem(7,new ItemStack(Items.DIAMOND,7));p.totalExperience=93+n;p.experienceLevel=11;
        login(p);check(p.serverLevel()==hub,"legacy login");
        return p;
    }
    private static void gameTick(Probe p,int n){p.tickCount=n;NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));}
    private static void discovery(Probe p,boolean credited){
        int[] a=HubLayout.secretSites()[0];long old=Profile.of(p).coins();
        pose(p,a[0]+.5,a[1],a[2]+.5);p.setShiftKeyDown(true);
        gameTick(p,10);p.setShiftKeyDown(false);
        check(Profile.of(p).coins()==old+(credited?2500:0),credited?"actual legacy discovery credited once":"previously claimed discovery gives no duplicate credit");
        spawnPose(p);
    }
    private static void mine(Probe p,boolean close){
        MineManager.enter(p,MineLayout.Mine.IRON);
        check(p.serverLevel()==mines&&Profile.of(p).round().active(),"actual old Iron admission + active round");
        gameTick(p,5);
        check(MineManager.validLoan(p,p.getMainHandItem()),"actual old bound loan in hand");
        var ore=new BlockPos(p.getBlockX()+1,MineLayout.FLOOR,7);
        mines.setBlock(ore,Blocks.COAL_ORE.defaultBlockState(),3);
        for(int i=0;i<5&&!mines.isEmptyBlock(ore);i++)p.gameMode.destroyBlock(ore);
        check(mines.isEmptyBlock(ore)&&Profile.of(p).round().used()>0,"real GameMode destroy and accepted mining event");
        if(close){
            MineManager.finishRequested(p);
            check(p.serverLevel()==hub&&Profile.of(p).round().pending()&&Profile.of(p).round().payout()>0,"actual old pending receipt");
        }
    }
    private static void chest(ServerLevel l,BlockPos p,boolean seed,int count){
        if(seed){
            l.setBlock(p,Blocks.CHEST.defaultBlockState(),3);
            check(l.getBlockEntity(p) instanceof ChestBlockEntity,"actual chest placement");
            var c=(ChestBlockEntity)l.getBlockEntity(p);
            c.getPersistentData().putUUID(NBT_KEY,nonce);c.setItem(0,new ItemStack(Items.DIAMOND,count));c.setChanged();
        }
        check(l.getBlockEntity(p) instanceof ChestBlockEntity,"actual preserved chest "+p);
        var c=(ChestBlockEntity)l.getBlockEntity(p);
        check(c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==count&&nonce.equals(c.getPersistentData().getUUID(NBT_KEY)),
                "preserved chest contents + opaque NBT "+p);
    }
    private static void worldWitness(boolean seed){
        if(seed){
            // A real safe recorded external return, independent of any new Nexus.
            nether.setBlock(SAFE_EXTERNAL.below(),Blocks.OBSIDIAN.defaultBlockState(),3);
            nether.setBlock(SAFE_EXTERNAL,Blocks.AIR.defaultBlockState(),3);
            nether.setBlock(SAFE_EXTERNAL.above(),Blocks.AIR.defaultBlockState(),3);
            hub.setBlock(BLOCK,Blocks.EMERALD_BLOCK.defaultBlockState(),3);
            hub.setBlock(CUSTOM,Blocks.LAPIS_BLOCK.defaultBlockState(),3);
            mines.setBlock(MINE_OUTSIDE,Blocks.GOLD_BLOCK.defaultBlockState(),3);
        }
        check(nether.getBlockState(SAFE_EXTERNAL.below()).is(Blocks.OBSIDIAN)&&nether.isEmptyBlock(SAFE_EXTERNAL)&&nether.isEmptyBlock(SAFE_EXTERNAL.above()),"external return floor/air retained");
        check(hub.getBlockState(BLOCK).is(Blocks.EMERALD_BLOCK)&&hub.getBlockState(CUSTOM).is(Blocks.LAPIS_BLOCK)
                &&mines.getBlockState(MINE_OUTSIDE).is(Blocks.GOLD_BLOCK),"legacy custom block witnesses");
        chest(hub,CHEST,seed,7);chest(hub,OUTSIDE,seed,11);chest(mines,MINE_CHEST,seed,13);
    }
    private static void entities(Probe p,boolean seed){
        if(seed){
            spawnPose(p);HubManager.reconcile(p);HubManager.reconcile(p);
        }else if(legacyServices&&p.serverLevel()==hub){
            // Use actual runtime tick hooks; do not force old reconciliation.
            spawnPose(p);gameTick(p,40);gameTick(p,80);
        }
        Entity e=hub.getEntity(GUIDE.uuid(1));
        check(e instanceof HubNpc npc&&npc.role()==HubLayout.Role.GUIDE&&npc.belongsToGeneration(1),"same legacy managed guide UUID");
        if(seed){
            // If runtime discards/recreates *any* existing legacy managed anchor,
            // the independent on-disk nonce count and anchor tag table will differ.
            for(var q:hub.getAllEntities())if(HubManager.managed(q))q.getPersistentData().putUUID(NBT_KEY,nonce);
            var foreign=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,hub);
            foreign.setUUID(FOREIGN);foreign.setPos(OUTSIDE.getX()+.5,OUTSIDE.getY()+2,OUTSIDE.getZ()+.5);
            foreign.addTag("qa_foreign_display");foreign.getPersistentData().putUUID(NBT_KEY,nonce);
            check(hub.addFreshEntity(foreign),"foreign entity seeded");
        }
        check(nonce.equals(e.getPersistentData().getUUID(NBT_KEY)),"guide not discarded/rebuilt");
        var f=hub.getEntity(FOREIGN);
        check(f instanceof Display.ItemDisplay&&f.getTags().contains("qa_foreign_display")&&nonce.equals(f.getPersistentData().getUUID(NBT_KEY)),"unmanaged entity survives");
        int copies=0;for(var q:hub.getAllEntities())if(q.getTags().contains(GUIDE.tag()))copies++;
        check(copies==1,"no duplicate guide tag after reconciliation");
    }
    private static CompoundTag stableWorld()throws Exception{
        var state=HubData.get(hub);
        check(state.version()==layout&&state.generation()==1,"legacy layout/generation unchanged");
        var d=new CompoundTag();d.putInt("version",state.version());d.putInt("generation",state.generation());
        d.put("claims",HiddenNexusData.get(hub).save(new CompoundTag(),hub.registryAccess()));
        try(InputStream in=NexusSnapshots.class.getResourceAsStream("/mineflux/maps/nexus-v"+layout+".b64")){
            d.putString("historicalMaskSHA256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Objects.requireNonNull(in).readAllBytes())));
        }
        // Block IDs over original nonvolatile mask cells. Deliberately exclude
        // liquids/air/plants subject to normal simulation; custom witnesses above
        // are checked exactly with block entity NBT and no broad world writes.
        var sha=MessageDigest.getInstance("SHA-256");int[] count={0};
        NexusSnapshots.baseline(layout,(x,y,z,text)->{
            if(text.equals("minecraft:air")||text.contains("water")||text.contains("lava")||text.contains("leaves")
                    ||text.contains("grass")||text.contains("flower")||text.contains("snow")||text.contains("fire"))return;
            var pos=new BlockPos(x,y,z);String id=BuiltInRegistries.BLOCK.getKey(hub.getBlockState(pos).getBlock()).toString();
            sha.update((x+","+y+","+z+":"+id+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));count[0]++;
        });
        check(count[0]>100000,"substantial geometry witness");
        d.putInt("stableCells",count[0]);d.putString("liveStableBlockSHA256",HexFormat.of().formatHex(sha.digest()));
        return d;
    }
    private static void noUnrequestedStaging()throws Exception{
        for(String id:List.of("nexus_v2","mines_v2")){
            var key=ResourceKey.create(Registries.DIMENSION,MineFlux.id(id));var l=server.getLevel(key);
            var dir=DimensionType.getStorageFolder(key,server.getWorldPath(LevelResource.ROOT));
            // Read-only: never ask for a chunk in staging. A registered empty
            // dimension is acceptable, non-virgin region files are not.
            check(HubStorageProtection.virginStorage(dir),"no unrequested staging generation "+id);
            if(l!=null)check(!l.getAllEntities().iterator().hasNext(),"no spawned staging entities "+id);
        }
        Path root=server.getWorldPath(LevelResource.ROOT);
        try(var files=Files.walk(root)){
            check(files.noneMatch(f->f.getFileName().toString().equals("mineflux_nexus_v2_migration.journal")),"no opt-in journal on legacy open");
        }
    }
    private static void sale(Probe p,long expected,boolean first){
        var before=Profile.of(p);String id=before.round().id();
        br.com.mineflux.net.ServerActions.roundAction(p,new br.com.mineflux.net.Network.RoundAction(br.com.mineflux.net.ServerActions.SELL,id,before.tier()));
        var after=Profile.of(p);
        if(first)check(before.round().pending()&&after.coins()==Economy.saturatedAdd(before.coins(),expected)
                &&after.round().sold()&&after.round().id().equals(id),"legitimate receipt sale exactly once");
        else check(after.equals(before),"sold receipt cannot pay again");
        br.com.mineflux.net.ServerActions.roundAction(p,new br.com.mineflux.net.Network.RoundAction(br.com.mineflux.net.ServerActions.SELL,id,before.tier()));
        br.com.mineflux.net.ServerActions.roundAction(p,new br.com.mineflux.net.Network.RoundAction(br.com.mineflux.net.ServerActions.SELL,"invalid-replay-id",before.tier()));
        check(Profile.of(p).equals(after),"idempotent same/wrong receipt replay");
    }
    private static void deniedLegacyService(Probe p){
        check(!HubManager.inHub(p),"fallback has no active legacy service");
        var before=Profile.of(p);
        var b=br.com.mineflux.net.ServerActions.SELL;var id=before.round().id();
        for(int action:new int[]{b,b,br.com.mineflux.net.ServerActions.REPLAY,br.com.mineflux.net.ServerActions.UPGRADE})
            br.com.mineflux.net.ServerActions.roundAction(p,new br.com.mineflux.net.Network.RoundAction(action,id,before.tier()));
        check(Profile.of(p).equals(before),"archive/external packets cannot mutate undistributed receipt");
        if(p.serverLevel()==hub){
            discovery(p,false);
            int[] a=HubLayout.secretSites()[1];long coins=Profile.of(p).coins();
            pose(p,a[0]+.5,a[1],a[2]+.5);p.setShiftKeyDown(true);gameTick(p,20);p.setShiftKeyDown(false);
            check(Profile.of(p).coins()==coins,"archive unclaimed discovery grants no reward");
        }
    }
    private static void compareWorld()throws Exception{
        check(stableWorld().equals(read(Path.of("legacy-world-invariant.nbt"))),"legacy stable geometry, claims, mask, layout and generation exact");
        worldWitness(false);noUnrequestedStaging();
    }
    private static void seed()throws Exception{
        owner=spawn(1);active=spawn(2);
        discovery(owner,true);discovery(owner,false);
        mine(owner,true);
        check(owner.getInventory().getItem(7).is(Items.DIAMOND)&&owner.getInventory().getItem(7).getCount()==7,
                "historical mining retained personal diamonds");
        mine(active,false);
        // Build the witnesses only after old round generation; no fake NBT payout.
        worldWitness(true);entities(owner,true);
        saveActor(owner,"owner","old");saveActor(active,"active","old");
        var a=read(dataFile("active","old"));
        check(a.getLong("expectedPayout")>0,"old payout oracle");
        write(Path.of("legacy-world-invariant.nbt"),stableWorld());
        noUnrequestedStaging();
    }
    private static int verifyStep;
    private static Profile oldOwner,oldActive;
    private static CompoundTag ownerWitness,activeWitness;
    /** May wait on actual candidate's bounded return-job implementation. */
    private static boolean verify()throws Exception{
        if(verifyStep==0){
            compareWorld();
            owner=restore("owner","old",1);active=restore("active","old",2);
            ownerWitness=read(dataFile("owner","old"));activeWitness=read(dataFile("active","old"));
            oldOwner=Profile.of(owner);oldActive=Profile.of(active);
            check(oldOwner.round().pending()&&oldActive.round().active()&&active.serverLevel()==mines,"old receipt + in-progress round restored before candidate login");
            login(owner);login(active);verifyStep=1;
        }
        // The bridge may use an actual server-tick return job, not immediate teleport.
        if(active.serverLevel()==mines||Profile.of(active).round().active()){
            gameTick(active,active.tickCount+1);return false;
        }
        if(legacyServices){
            check(owner.serverLevel()==hub&&active.serverLevel()==hub,"valid legacy service safely receives interrupted round");
        }else{
            check(outside(active)&&safeReturn(active),"archive mine evacuates to real safe external floor");
            check(owner.serverLevel()==hub||outside(owner)&&safeReturn(owner),"fallback keeps safe archive viewer or safe external return");
            System.out.println("NEXUS42_LEGACY_FALLBACK_DIAGNOSTIC layout="+layout+"; NOT full service parity");
        }
        check(Profile.of(owner).equals(withValidModeRecovery(owner,oldOwner)),"pending receipt exact on opening candidate");
        var recovered=Profile.of(active);var r=recovered.round();var old=oldActive.round();
        check(recovered.equals(withValidModeRecovery(active,oldActive).withRound(r))&&r.pending()&&!r.sold()&&r.id().equals(old.id())
                &&r.resources().equals(old.resources())&&r.capacity()==old.capacity()&&r.payout()==activeWitness.getLong("expectedPayout")
                &&r.exitBonus()==0,"interrupted old round settles existing resources once, preserves profile/returnDim and XP");
        assertPersonal(owner,ownerWitness,false);assertPersonal(active,activeWitness,true);
        entities(owner,false);
        if(legacyServices){
            discovery(owner,false);sale(owner,oldOwner.round().payout(),true);
        }else{deniedLegacyService(owner);deniedLegacyService(active);}
        check(Profile.of(active).equals(recovered),"other actor untouched by receipt sale");
        saveActor(owner,"owner","candidate");saveActor(active,"active","candidate");
        Files.writeString(Path.of("legacy-service-mode"),legacyServices?"ACTIVE":"FALLBACK",StandardOpenOption.CREATE_NEW);
        compareWorld();return true;
    }
    private static boolean reopen()throws Exception{
        compareWorld();
        check(Files.readString(Path.of("legacy-service-mode")).equals(legacyServices?"ACTIVE":"FALLBACK"),"same pre-opt-in mode after restart");
        owner=restore("owner","candidate",1);active=restore("active","candidate",2);
        var ow=read(dataFile("owner","candidate"));var aw=read(dataFile("active","candidate"));
        var oldOwner=Profile.of(owner);var oldActive=Profile.of(active);
        login(owner);login(active);
        check(Profile.of(owner).equals(oldOwner)&&Profile.of(active).equals(oldActive),"no re-settlement on second candidate JVM");
        assertPersonal(owner,ow,false);assertPersonal(active,aw,false);
        entities(owner,false);
        if(legacyServices){
            discovery(owner,false);sale(owner,oldOwner.round().payout(),false);sale(active,oldActive.round().payout(),true);
        }else{deniedLegacyService(owner);deniedLegacyService(active);}
        compareWorld();return true;
    }
    public static void run(ServerStartedEvent e){
        try{
            server=e.getServer();phase=System.getenv("MINEFLUX_NEXUS42_PHASE");base=System.getenv("MINEFLUX_NEXUS42_BASE");
            nonceText=System.getenv("MINEFLUX_NEXUS42_NONCE");nonce=UUID.fromString(nonceText);
            layout=Integer.parseInt(System.getenv("MINEFLUX_NEXUS42_LAYOUT"));
            var cwd=Path.of(".").toRealPath();
            check(server.isDedicatedServer()&&cwd.getFileName().toString().equals("nexus-42-legacy-world")
                    &&Set.of(40,41).contains(layout)&&base.matches("[0-9a-f]{40}")&&Set.of("seed","verify","reopen").contains(phase)
                    &&Files.readString(Path.of("disposable.guard")).equals(base+"\n"+layout+"\n"+nonceText+"\n")
                    &&!Files.exists(marker(phase),LinkOption.NOFOLLOW_LINKS),"isolated historical source/phase/nonce guard");
            if(!phase.equals("seed"))check(Files.readString(marker("seed")).equals(line("seed")+"\n"),"historical phase proven");
            if(phase.equals("reopen"))check(Files.readString(marker("verify")).equals(line("verify")+"\n"),"candidate durable checkpoint proven");
            hub=server.getLevel(LEGACY_HUB);mines=server.getLevel(LEGACY_MINES);nether=server.getLevel(Level.NETHER);
            check(hub!=null&&mines!=null&&nether!=null,"legacy and saved external dimensions exist");
            var data=HubData.get(hub);
            if(phase.equals("seed")){
                check(data.version()==0&&data.generation()==0,"blank fixture only");
                if(layout==40){HubManager.place(hub,HubLayout::build);data.markBuilt(40);}
                else check(HubManager.ensureBuilt(server)==hub,"historical actual fresh gallery build");
            }else check(data.version()==layout&&data.generation()==1,"old metadata exact before ensureBuilt");
            check(data.version()==layout&&data.generation()==1,"legacy identity 40/41 exact");
            legacyServices=HubManager.ensureBuilt(server)==hub&&HubManager.isCurrentHub(hub);
            if(!legacyServices)check(!phase.equals("seed")&&diagnosticFallback(),"valid legacy service regressed; fallback only in explicit diagnostic, never full parity");
            else check(legacyServices,"existing valid legacy service remains usable before opt-in");
            for(BlockPos b:List.of(BLOCK,CHEST,CUSTOM,OUTSIDE,new BlockPos(GUIDE.x(),GUIDE.y(),GUIDE.z())))pin(hub,b);
            for(BlockPos b:List.of(MINE_CHEST,MINE_OUTSIDE,new BlockPos(1024,65,10)))pin(mines,b);
            pin(nether,SAFE_EXTERNAL);
            // Entry / return and discovery source must be resident; no staging request.
            var r=br.com.mineflux.core.NexusNavigation.MINE_RETURN;pin(hub,new BlockPos(r.x(),r.y(),r.z()));
            var a=HubLayout.secretSites()[0];pin(hub,new BlockPos(a[0],a[1],a[2]));
            noUnrequestedStaging();
        }catch(Exception ex){fail(ex);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||server!=e.getServer()||finished)return;
        try{
            if(++ticks>1000)throw new IllegalStateException("legacy fixture chunk/entity residency timeout");
            if(!ready())return;
            switch(phase){case "seed"->seed();case "verify"->{if(!verify())return;}case "reopen"->{if(!reopen())return;}default->throw new IllegalStateException("phase");}
            unpin();
            check(server.saveEverything(false,true,true),"actual world durable save");
            noUnrequestedStaging();
            Files.writeString(marker(phase),line(phase)+"\n",StandardOpenOption.CREATE_NEW);
            System.out.println(line(phase));System.out.flush();finished=true;
            closeChannel();
            if(phase.equals("verify"))Runtime.getRuntime().halt(0); // abrupt JVM stop AFTER forced durable checkpoint.
            server.halt(false);
        }catch(Exception ex){fail(ex);}
    }
    private static void fail(Exception ex){System.err.println("NEXUS42_LEGACY_FAILED "+ex);ex.printStackTrace(System.err);throw new IllegalStateException("Nexus42 dedicated legacy QA",ex);}
    private NexusLegacySmoke(){}
}
