import br.com.mineflux.trial.InfinityTrialSave;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

public final class InfinityTrialNbtTest {
    private static int checks;
    private static void check(boolean ok, String why) {
        checks++;
        if (!ok) throw new AssertionError(why);
    }

    private static byte[] encode(CompoundTag root) throws Exception {
        var out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, out);
        return out.toByteArray();
    }
    private static CompoundTag reload(CompoundTag root) throws Exception {
        return NbtIo.readCompressed(new ByteArrayInputStream(encode(root)),
                NbtAccounter.create(1024L * 1024));
    }
    private static CompoundTag legacy() {
        var root = new CompoundTag();
        root.putBoolean("external-root", true);
        var keep = new CompoundTag();
        var infinity = new CompoundTag();
        infinity.putIntArray("manual", new int[]{120,250,500,45,40,40});
        infinity.putInt("prestige", 18);
        infinity.putInt("path", 2);
        infinity.putInt("trial", 29);
        infinity.putLong("deadline", 123456789L);
        infinity.putString("activeRound", "old-flux-round");
        keep.put("mineflux_infinity_v1", infinity);
        var sanctuary = new CompoundTag();
        sanctuary.putInt("version", 1);
        sanctuary.putInt("recorded", 63);
        sanctuary.putInt("witnessed", 63);
        sanctuary.put("equipped", new CompoundTag());
        keep.put("mineflux_sanctuary_v1", sanctuary);
        var guardian = new CompoundTag();
        guardian.putInt("version", 1); guardian.putInt("seals", 37);
        keep.put("mineflux_guardian_v1", guardian);
        keep.putString("other_mod", "untouched");
        root.put(InfinityTrialSave.ROOT, keep);
        return root;
    }
    private static CompoundTag existing(int mask) {
        var root = legacy();
        var tag = new CompoundTag();
        tag.putInt("version", 1); tag.putInt("routes", mask);
        tag.putByteArray("opaque", new byte[]{1,2,3});
        root.getCompound(InfinityTrialSave.ROOT).put(InfinityTrialSave.KEY, tag);
        return root;
    }
    public static void main(String[] args) throws Exception {
        var virgin = new CompoundTag();
        check(InfinityTrialSave.supported(virgin) && InfinityTrialSave.routes(virgin) == 0
                && virgin.isEmpty(), "query virgin without mutation");
        check(InfinityTrialSave.award(virgin,1) && InfinityTrialSave.routes(virgin) == 1,
                "first proof in virgin");
        var old = legacy(); var snapshot = old.copy();
        check(InfinityTrialSave.supported(old) && InfinityTrialSave.routes(old) == 0
                && old.equals(snapshot), "legacy read-only");
        var keepBefore = old.getCompound(InfinityTrialSave.ROOT);
        var keysBefore = keepBefore.copy();
        check(InfinityTrialSave.award(old,2) && InfinityTrialSave.routes(old) == 2,
                "first proof in legacy");
        check(keepBefore.equals(keysBefore), "single COW write, previous detached root unchanged");
        var pruned = old.copy();
        pruned.getCompound(InfinityTrialSave.ROOT).remove(InfinityTrialSave.KEY);
        check(pruned.equals(snapshot), "legacy trial/prestige, guardian, sanctuary and external data unchanged");
        check(reload(old).equals(old), "real compressed NBT reload");
        for (int mask=0; mask<=3; mask++) for (int bit=1; bit<=2; bit++) {
            var data = existing(mask); var prior = data.copy();
            check(InfinityTrialSave.supported(data) && InfinityTrialSave.routes(data) == mask
                    && prior.equals(data), "read "+mask);
            boolean first = (mask & bit) == 0;
            var previousRoot = data.getCompound(InfinityTrialSave.ROOT);
            check(InfinityTrialSave.award(data,bit) == first,"one award "+mask+"/"+bit);
            check(previousRoot.equals(prior.getCompound(InfinityTrialSave.ROOT)),
                    "previous root unmodified");
            check(InfinityTrialSave.routes(data) == (mask|bit),"monotonic "+mask+"/"+bit);
            var expected = prior.copy();
            expected.getCompound(InfinityTrialSave.ROOT).getCompound(InfinityTrialSave.KEY)
                    .putInt("routes",mask|bit);
            check(data.equals(expected), "only route mask changed");
            var reloaded = reload(data);
            check(reloaded.equals(data) && InfinityTrialSave.routes(reloaded) == (mask|bit),
                    "compressed reload");
            var frozen = reloaded.copy();
            check(!InfinityTrialSave.award(reloaded,bit) && reloaded.equals(frozen),
                    "repeat after reload");
        }
        for (int bit : new int[]{Integer.MIN_VALUE,-1,0,3,4,5,6,7,63,64,128,Integer.MAX_VALUE}) {
            var data=existing(1); var prior=data.copy();
            check(!InfinityTrialSave.award(data,bit) && data.equals(prior),
                    "invalid proof id "+bit);
        }
        for (int variant=0; variant<11; variant++) {
            var root=existing(3); var keep=root.getCompound(InfinityTrialSave.ROOT);
            var tag=keep.getCompound(InfinityTrialSave.KEY);
            switch (variant) {
                case 0 -> tag.putInt("version",2);
                case 1 -> tag.remove("version");
                case 2 -> tag.putLong("version",1L);
                case 3 -> tag.putString("routes","3");
                case 4 -> tag.remove("routes");
                case 5 -> tag.putInt("routes",-1);
                case 6 -> tag.putInt("routes",4);
                case 7 -> keep.putString(InfinityTrialSave.KEY,"unknown");
                case 8 -> root.putInt(InfinityTrialSave.ROOT,10);
                case 9 -> tag.putLong("routes",3);
                case 10 -> tag.putInt("version",0);
                default -> throw new AssertionError();
            }
            var original=root.copy();
            check(!InfinityTrialSave.supported(root) && InfinityTrialSave.routes(root)==0,
                    "fail closed "+variant);
            for (int bit=1; bit<=2; bit++)
                check(!InfinityTrialSave.award(root,bit) && original.equals(root),
                        "opaque preserved "+variant+"/"+bit);
            check(reload(root).equals(original),"malformed/future schema survives NBT reload");
        }
        check(!InfinityTrialSave.supported(null) && InfinityTrialSave.routes(null)==0
                && !InfinityTrialSave.award(null,1),"null fail closed");
        System.out.println("InfinityTrialNbt: "+checks+" real CompoundTag/gzip checks");
    }
}
