package br.com.mineflux.mine;
import br.com.mineflux.core.Economy;
import br.com.mineflux.guardian.GuardianSave;
import br.com.mineflux.trial.InfinityTrialSave;
import br.com.mineflux.player.Profile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;

/** The old receipt and cooldown come from actual action-8 mining in the historical server,
 * not a fabricated reward. Read the real ProfileStore file independently of player NBT. */
final class SnapUpgradeWitness {
    private static final long BUDGET=1024L*1024;
    private static final UUID OWNER=UUID.fromString("42986faa-be20-45a5-b3f5-e77fb4f05401");
    private static final UUID PEER=UUID.fromString("42986faa-be20-45a5-b3f5-e77fb4f05402");
    static UUID uuid(String who){return switch(who){case "owner"->OWNER;case "peer"->PEER;default->throw new IllegalArgumentException(who);};}
    static Path profile(ServerPlayer p){return p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(p.getUUID()+".dat");}
    static Path file(String who,String kind,boolean sold){
        uuid(who);return Path.of("snap-direct-"+who+"-"+kind+(sold?"-055":"-054")+".nbt");
    }
    static CompoundTag persisted(ServerPlayer p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    static CompoundTag infinity(ServerPlayer p){return persisted(p).getCompound("mineflux_infinity_v1");}
    static final Path HISTORIC_PENDING=Path.of("snap-direct-receipt-pending-054-semantics.nbt");
    static final Path HISTORIC_SOLD=Path.of("snap-direct-receipt-sold-054-expected.nbt");
    static final Path HISTORIC_PEER=Path.of("snap-direct-peer-profile-054-semantics.nbt");
    /** Freeze explicit historic runtime meaning in addition to full old canonical codec.
     * Bytes alone cannot detect a candidate decoder silently changing values. */
    private static CompoundTag semantics(Profile p){
        var r=p.round();var t=new CompoundTag();
        t.put("canonical",Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow().copy());
        t.putString("roundId",r.id());t.putLong("coins",p.coins());t.putLong("payout",r.payout());
        t.putInt("used",r.used());t.putInt("capacity",r.capacity());t.putInt("mine",r.mine());
        t.putLong("startedAt",r.startedAt());t.putLong("endsAt",r.endsAt());
        t.putInt("duration",r.duration());t.putLong("exitBonus",r.exitBonus());
        t.putBoolean("pending",r.pending());t.putBoolean("active",r.active());t.putBoolean("sold",r.sold());
        t.putDouble("mineMultiplier",r.mineMultiplier());t.putDouble("equipmentMultiplier",r.equipmentMultiplier());
        t.putDouble("cardMultiplier",r.cardMultiplier());t.putDouble("progressionMultiplier",r.progressionMultiplier());
        t.putDouble("synergyMultiplier",r.synergyMultiplier());t.putString("activeSynergy",r.activeSynergy());
        t.putString("toolId",r.toolId());t.putInt("toolLevel",r.toolLevel());
        var resources=new CompoundTag();r.resources().forEach(resources::putInt);t.put("resources",resources);
        t.putInt("tier",p.tier());t.putInt("unlocked",p.unlocked());t.putBoolean("visited",p.visited());
        var progression=p.progression();t.putInt("level",progression.level());
        t.putLong("experience",progression.experience());t.putInt("skillPoints",progression.skillPoints());
        var gear=p.gear().active();t.putString("activeGear",gear==null?"":gear.name());
        t.putInt("activeGearLevel",gear==null?0:p.gear().level(gear));
        return t;
    }
    static void semanticMatch(Profile actual,CompoundTag frozen,String label){
        var now=semantics(actual);
        if(!now.equals(frozen)){
            var fields=new ArrayList<String>();
            for(var key:frozen.getAllKeys())if(!Objects.equals(frozen.get(key),now.get(key)))fields.add(key);
            throw new IllegalStateException("historical decoded semantics changed: "+label+", fields="+fields);
        }
        check(true,"historical decoded semantics "+label);
    }
    private static void freezeHistoricSemantics(Profile old,Profile peer)throws Exception{
        check(SnapUpgradeWorlds.seed()&&old.round().pending()&&old.round().payout()>0&&!old.round().id().isEmpty(),"independent old receipt oracle");
        long soldCoins=Math.addExact(old.coins(),old.round().payout());
        // Compute the expected sold profile entirely inside the old JVM through
        // its pure immutable round transition; leave the actual old receipt pending.
        var sold=old.withRound(old.round().sell(old.round().id())).withCoins(soldCoins);
        check(sold.round().sold()&&!sold.round().pending()&&sold.coins()==soldCoins,"old sale projection without paying it");
        SnapUpgradeWorlds.save(HISTORIC_PENDING,semantics(old));SnapUpgradeWorlds.save(HISTORIC_SOLD,semantics(sold));
        SnapUpgradeWorlds.save(HISTORIC_PEER,semantics(peer));
    }
    static CompoundTag actorSnapshot(ServerPlayer p){
        var out=new CompoundTag();out.putUUID("uuid",p.getUUID());out.put("persistent",p.getPersistentData().copy());
        out.put("inventory",p.getInventory().save(new ListTag()));out.putInt("xp",p.totalExperience);
        out.putString("Dimension",p.serverLevel().dimension().location().toString());var pos=new ListTag();
        for(double v:new double[]{p.getX(),p.getY(),p.getZ()}){check(Double.isFinite(v),"finite actor coordinates");pos.add(DoubleTag.valueOf(v));}
        out.put("Pos",pos);return out;
    }
    static void check(boolean b,String m){SnapUpgradeWorlds.check(b,m);}
    private static void copyProfile(ServerPlayer p,Path dst)throws Exception{
        var src=profile(p);check(Files.isRegularFile(src,LinkOption.NOFOLLOW_LINKS)&&Files.size(src)>0&&Files.size(src)<=BUDGET,"actual ProfileStore file "+p.getUUID());
        SnapUpgradeWorlds.read(src,BUDGET);Files.copy(src,dst);
    }
    static void profileMatches(String who,ServerPlayer p,boolean sold)throws Exception{
        check(Files.mismatch(profile(p),file(who,"profile",sold))==-1,"ProfileStore compressed bytes "+who);
    }
    static void snapshot(String who,ServerPlayer p,boolean sold)throws Exception{
        check(p.getUUID().equals(uuid(who)),"actor identity "+who);
        SnapUpgradeWorlds.save(file(who,"actor",sold),p.saveWithoutId(new CompoundTag()));
        SnapUpgradeWorlds.save(file(who,"snapshot",sold),actorSnapshot(p));copyProfile(p,file(who,"profile",sold));
    }
    static void sameActor(String who,ServerPlayer p,boolean sold)throws Exception{
        check(p.getUUID().equals(uuid(who))&&actorSnapshot(p).equals(SnapUpgradeWorlds.read(file(who,"snapshot",sold),BUDGET)),"actual player NBT/inventory/XP/location "+who);
    }
    static ServerPlayer restore(String who,boolean sold)throws Exception{
        var raw=SnapUpgradeWorlds.read(file(who,"actor",sold),BUDGET);
        var expected=SnapUpgradeWorlds.read(file(who,"snapshot",sold),BUDGET);
        check(raw.contains("Dimension",Tag.TAG_STRING)&&raw.contains("Pos",Tag.TAG_LIST)&&raw.getString("Dimension").equals(expected.getString("Dimension"))&&raw.get("Pos").equals(expected.get("Pos")),"saved location matches genuine checkpoint "+who);
        var id=ResourceLocation.tryParse(raw.getString("Dimension"));
        check(id!=null,"saved dimension id");
        var level=SnapUpgradeWorlds.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        check(level!=null&&level.dimension().equals(MineManager.MINES),"historic mining dimension");
        // Synthetic actor only; no fake playerlist login/teleport or client handshake.
        var actor=new FakePlayer(level,new GameProfile(uuid(who),who.equals("owner")?"FluxSnapQA":"FluxSnapPeerQA"));
        actor.load(raw.copy());sameActor(who,actor,sold);profileMatches(who,actor,sold);return actor;
    }
    static void captureOld(ServerPlayer p,ServerPlayer peer,BlockPos center,Set<BlockPos> positions)throws Exception{
        var pre=Profile.of(p);var prePeer=Profile.of(peer);
        check(pre.round().active()&&pre.round().used()==pre.round().capacity()&&pre.round().resources().size()>0&&infinity(p).getLong("until")>0,"historical actual full bag and cooldown");
        var oldInfinity=infinity(p).copy();
        // Produce an ordinary pending receipt using the previous RELEASE's actual
        // finish; no teleport or synthetic sale/award. Peer has no earned payout.
        MineManager.finish(p,false);MineManager.finish(peer,false);
        var post=Profile.of(p);var afterPeer=Profile.of(peer);
        long payout=Economy.payout(pre.round().baseValue(MiningConfig.prices()),pre.round().totalMultiplier());
        check(post.round().pending()&&post.round().payout()==payout&&post.round().exitBonus()==0&&post.coins()==pre.coins()&&post.round().resources().equals(pre.round().resources())&&infinity(p).equals(oldInfinity),"old legitimate receipt from Snap; no direct currency");
        check(afterPeer.coins()==prePeer.coins()&&afterPeer.round().resources().equals(prePeer.round().resources())&&afterPeer.round().payout()==0,"peer did not receive receipt value");
        // Additional explicitly synthetic compatibility sentinels via old codecs,
        // not a claim of earning Guardian/Trial medals in this fixture.
        for(var a:List.of(p,peer)){
            persisted(a).putUUID("qa_snap_legacy_opaque",SnapUpgradeWorlds.nonce);
            a.getInventory().setItem(7,new ItemStack(Items.DIAMOND,7));a.totalExperience=91;
        }
        check(GuardianSave.award(p.getPersistentData(),1)&&InfinityTrialSave.award(p.getPersistentData(),1),"write legacy sentinel codecs on historical release");
        freezeHistoricSemantics(post,afterPeer);
        snapshot("owner",p,false);snapshot("peer",peer,false);
        var state=new CompoundTag();var cells=new ListTag();
        check(p.serverLevel().getBlockState(center).isAir(),"old Snap center was removed");
        for(var at:positions.stream().sorted(Comparator.comparingLong(BlockPos::asLong)).toList()){
            var tag=new CompoundTag();tag.putLong("pos",at.asLong());tag.putString("state",p.serverLevel().getBlockState(at).toString());cells.add(tag);
        }
        check(cells.size()>=8,"old actual retained ore states");
        state.put("cells",cells);SnapUpgradeWorlds.save(Path.of("snap-direct-mine.nbt"),state);
    }
    static void checkMinedWorld(ServerLevel level)throws Exception{
        var raw=SnapUpgradeWorlds.read(Path.of("snap-direct-mine.nbt"),65536);
        var cells=raw.getList("cells",Tag.TAG_COMPOUND);check(cells.size()>=8,"historic mine witness");
        for(int i=0;i<cells.size();i++){
            var c=cells.getCompound(i);var p=BlockPos.of(c.getLong("pos"));level.getChunk(p.getX()>>4,p.getZ()>>4);
            check(level.getBlockState(p).toString().equals(c.getString("state")),"mined/retained material "+p);
        }
    }
}
