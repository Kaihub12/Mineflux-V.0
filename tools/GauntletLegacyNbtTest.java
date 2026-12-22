import br.com.mineflux.core.GauntletReadout;
import br.com.mineflux.core.Infinity;
import br.com.mineflux.mine.InfinityService;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.lang.reflect.Method;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.world.entity.player.Player;

/**
 * Optional NeoForge-runtime regression. Writes a synthetic 0.47 player tag using the real gzip NBT
 * entrypoints and runs the current mod's count reader. Does not load an actual user's player or fake
 * a live login. The fast pure suite has no runtime deps; enable with MINEFLUX_RUNTIME_TEST_CLASSPATH.
 */
public final class GauntletLegacyNbtTest {
    private static final String LEGACY_KEY="mineflux_infinity_v1";
    private static final String ROUND="79ff59b4-5241-4d25-936d-04213d52a527";
    private static CompoundTag cycle(CompoundTag root) throws Exception {
        var out=new ByteArrayOutputStream();
        NbtIo.writeCompressed(root,out);
        return NbtIo.readCompressed(new ByteArrayInputStream(out.toByteArray()),NbtAccounter.create(1024*1024));
    }
    private static CompoundTag fixture(int[] manual) {
        var root=new CompoundTag();
        var nf=new CompoundTag();
        var persisted=new CompoundTag();
        var glove=new CompoundTag();
        if(manual!=null)glove.putIntArray("manual",manual.clone());
        glove.putInt("mask",7);
        glove.putInt("used",2);glove.putInt("trial",13);glove.putInt("path",2);
        glove.putInt("prestige",4);glove.putInt("reality",9);glove.putInt("soul",3);
        glove.putLong("until",1830209754123L);glove.putLong("deadline",1830209891980L);
        glove.putString("activeRound",ROUND);glove.putString("third_party_marker","untouched");
        persisted.put(LEGACY_KEY,glove);
        persisted.putString("other_mod","leave");
        nf.put("PlayerPersisted",persisted);
        root.put("NeoForgeData",nf);
        return root;
    }
    private static void need(boolean c,String why){if(!c)throw new AssertionError(why);}
    private static void run(Method counts,int[] manual,int expectedStage)throws Exception{
        var original=fixture(manual);var decoded=cycle(original);
        var data=decoded.getCompound("NeoForgeData").getCompound(Player.PERSISTED_NBT_TAG).getCompound(LEGACY_KEY);
        int[] copied=(int[])counts.invoke(null,data);
        int[] expected=manual==null?new int[6]:Arrays.copyOf(manual,6);
        need(Arrays.equals(copied,expected),"manual antigo alterado");
        need(Infinity.stage(copied)==expectedStage,"estágio antigo alterado");
        // Presenting the old state may mask a locked stone; it must not rewrite the stored loadout.
        for(int gem=0;gem<6;gem++)GauntletReadout.socket(gem,Infinity.stage(copied),data.getInt("mask"));
        copied[0]=12345;
        need(decoded.equals(original)&&cycle(decoded).equals(original),"visualização alterou NBT privado/externo");
    }
    public static void main(String[] args)throws Exception{
        var key=InfinityService.class.getDeclaredField("KEY");key.setAccessible(true);
        need(LEGACY_KEY.equals(key.get(null)),"chave persistente incompatível");
        var reader=InfinityService.class.getDeclaredMethod("counts",CompoundTag.class);reader.setAccessible(true);
        run(reader,null,0);run(reader,new int[]{39},0);run(reader,new int[]{40,119},2);
        run(reader,new int[]{800,479,259,119,40,40,41},6);
        for(int stage=0;stage<=6;stage++){
            int[] c=new int[6];Arrays.fill(c,0,stage,40);
            if(stage<6)c[stage]=39;
            run(reader,c,stage);
        }
        System.out.println("NBT NeoForge: 11 perfis sintéticos 0.47, reabertura gzip mantém Joias, rodada, recarga e dados externos.");
    }
}
