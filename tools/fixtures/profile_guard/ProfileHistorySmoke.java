package br.com.mineflux.player;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.*;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.*;
import java.util.*;

/** Old JVM writes/fixes the oracle. A separate candidate JVM opens it and sells the same receipt twice. */
public final class ProfileHistorySmoke {
    static final UUID ID=UUID.fromString("9754a11d-1335-4309-853e-10ab24f15111");
    static void ok(boolean c,String why){if(!c)throw new AssertionError(why);}
    static Tag canonical(Profile p){return Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow();}
    static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(1_048_576));}
    public static void start(ServerStartedEvent e){var server=e.getServer();try{
        var cwd=Path.of(".").toRealPath();var marker=Files.readAllLines(Path.of("historic.fixture"));var stage=marker.get(0);var ref=marker.get(1);
        ok(cwd.getFileName().toString().equals("historical-guard-world")&&Set.of("seed","candidate","reopen").contains(stage)&&ref.matches("[a-f0-9]{40}"),"refuse non-test path");
        var p=new FakePlayer(server.overworld(),new GameProfile(ID,"HistoricGuard"));var target=server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(ID+".dat");
        var oracle=Path.of("old-canonical.nbt");var soldOracle=Path.of("old-sold.nbt");
        if(stage.equals("seed")){
            ok(!Files.exists(target)&&!Files.exists(oracle)&&!Files.exists(soldOracle),"fresh historical files required");
            var before=ProfileEndgameFixture.sample();ProfileStore.write(p,before);
            ok(ProfileStore.load(p).equals(before)&&before.round().pending()&&before.round().payout()==7159&&before.cards().deck().size()==12&&before.gear().levels().size()==6,"genuine old writer");
            NbtIo.writeCompressed((CompoundTag)canonical(before),oracle);
            var sold=before.withRound(before.round().sell(before.round().id())).withCoins(Math.addExact(before.coins(),before.round().payout()));
            NbtIo.writeCompressed((CompoundTag)canonical(sold),soldOracle);
            Files.copy(target,Path.of("old-profile.bin"));
        }else{
            var before=ProfileStore.load(p);var original=read(oracle);var sold=read(soldOracle);
            ok(canonical(before).equals(stage.equals("candidate")?original:sold),"every original field preserved");
            ok(before.gear().levels().size()==6 && before.cards().deck().size()==12 && before.cards().shadows().size()==22
                && before.progression().skills().size()>20 && before.masteryBlocks().size()==6 && before.returnX()==-13.25,"endgame semantics");
            if(stage.equals("candidate"))ok(Arrays.equals(Files.readAllBytes(target),Files.readAllBytes(Path.of("old-profile.bin"))),"read does not rewrite original bytes");
            for(int i=0;i<2;i++){
                br.com.mineflux.mine.MineManager.sell(p,before.round().id());
                var after=ProfileStore.load(p);ok(after.round().sold()&&after.coins()==17003101+7159&&canonical(after).equals(sold),"old oracle exact after sale and replay");
            }
            ok(Arrays.equals(Files.readAllBytes(target.resolveSibling(ID+".dat.previous")),Files.readAllBytes(Path.of("old-profile.bin"))),"previous contains the original disk bytes");
        }
        Files.writeString(Path.of("PASS-"+stage),ref+" "+stage+"\n");
        System.out.println("HISTORIC_PROFILE_OK "+ref+" "+stage);
    }catch(Throwable ex){ex.printStackTrace();}finally{server.halt(false);}}
}
