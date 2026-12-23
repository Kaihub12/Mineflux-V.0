import br.com.mineflux.core.*;
import br.com.mineflux.player.Profile;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/** Usa o codec do perfil publicado e NbtOps reais; nenhum diretório de mundo é consultado. */
public final class ProgressionLegacyNbtTest {
    private static CompoundTag encode(Profile p) {return (CompoundTag)Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow();}
    private static Profile read(CompoundTag t) {return Profile.CODEC.parse(NbtOps.INSTANCE,t).getOrThrow();}
    public static void main(String[] args){
        var p=new ProgressionData(5,71,2,Map.of("speed_1",1,"future_opaque",1,"future_zero",0),Map.of("bag_capacity",2));
        var original=Profile.EMPTY.withCoins(6543).withProgression(p);
        var tag=encode(original);tag.getCompound("progression").getCompound("skills").putInt("fortune_1",0);
        var copied=tag.copy();var normalized=read(tag);
        RankZeroProgressionTest.check(normalized.progression());
        RankZeroProgressionTest.need(normalized.equals(original) && read(encode(normalized)).equals(original) && copied.equals(tag),"round-trip ou mutação de origem");
        var returned=normalized.withProgression(normalized.progression().resetSkills());
        var reloaded=read(encode(returned));
        RankZeroProgressionTest.need(reloaded.equals(returned) && reloaded.coins()==6543 && reloaded.progression().skillPoints()==3 && reloaded.progression().skills().equals(Map.of("future_opaque",1,"future_zero",0)),"reabertura de perfil com reset");
        System.out.println("Codec de Profile/NbtOps real: perfil legado sintético reaberto, sem pontos fantasmas, saldo, XP e IDs futuros preservados.");
    }
}
