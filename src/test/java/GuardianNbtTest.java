import br.com.mineflux.guardian.GuardianSave;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

public final class GuardianNbtTest {
    private static int checks;
    private static void check(boolean ok,String why){
        checks++;
        if(!ok)throw new AssertionError(why);
    }

    private static CompoundTag roundTrip(CompoundTag root)throws Exception{
        var out=new ByteArrayOutputStream();
        NbtIo.writeCompressed(root,out);
        return NbtIo.readCompressed(new ByteArrayInputStream(out.toByteArray()),NbtAccounter.create(1024L*1024));
    }
    private static CompoundTag legacy(){
        var root=new CompoundTag();
        root.putBoolean("external-root",true);
        var keep=new CompoundTag();
        var profile=new CompoundTag();
        profile.putLong("coins",54_321);
        profile.putIntArray("manual",new int[]{120,250,500,45,40,40,900});
        keep.put("mineflux_infinity_v1",profile);
        var sanctuary=new CompoundTag();
        sanctuary.putInt("version",1);sanctuary.putInt("recorded",63);sanctuary.putInt("witnessed",63);
        sanctuary.put("equipped",new CompoundTag());
        keep.put("mineflux_sanctuary_v1",sanctuary);
        keep.putString("other_mod","untouched");
        root.put(GuardianSave.ROOT,keep);return root;
    }
    private static CompoundTag existing(int seals){
        var root=legacy();var tag=new CompoundTag();
        tag.putInt("version",1);tag.putInt("seals",seals);tag.putByteArray("opaque",new byte[]{1,2,3});
        root.getCompound(GuardianSave.ROOT).put(GuardianSave.KEY,tag);
        return root;
    }
    public static void main(String[] args)throws Exception{
        var virgin=new CompoundTag();
        check(GuardianSave.supported(virgin)&&GuardianSave.seals(virgin)==0&&virgin.isEmpty(),"query virgin without mutation");
        check(GuardianSave.award(virgin,1)&&GuardianSave.seals(virgin)==1,"first proof in virgin");
        var old=legacy();var snapshot=old.copy();
        check(GuardianSave.supported(old)&&GuardianSave.seals(old)==0&&old.equals(snapshot),"legacy read only");
        check(GuardianSave.award(old,32)&&GuardianSave.seals(old)==32,"first proof in legacy");
        var pruned=old.copy();pruned.getCompound(GuardianSave.ROOT).remove(GuardianSave.KEY);
        check(pruned.equals(snapshot),"first proof preserves all other data");
        check(roundTrip(old).equals(old),"first proof survives real gzip NBT");
        // Every prior seal mask and attempted valid seal. No clearing bits, no duplicates,
        // no accidental loss of opaque fields nor Profile/Infinity/Sanctuary.
        for(int mask=0;mask<=63;mask++)for(int bit=1;bit<=32;bit<<=1){
            var data=existing(mask);var prior=data.copy();
            check(GuardianSave.supported(data)&&GuardianSave.seals(data)==mask&&prior.equals(data),"read "+mask);
            boolean first=(mask&bit)==0;
            check(GuardianSave.award(data,bit)==first,"one award "+mask+"/"+bit);
            check(GuardianSave.seals(data)==(mask|bit),"monotonic "+mask+"/"+bit);
            var expected=prior.copy();expected.getCompound(GuardianSave.ROOT).getCompound(GuardianSave.KEY).putInt("seals",mask|bit);
            check(data.equals(expected),"only seals changed "+mask+"/"+bit);
            var reloaded=roundTrip(data);
            check(reloaded.equals(data)&&GuardianSave.seals(reloaded)==(mask|bit),"compressed reload "+mask+"/"+bit);
            var frozen=reloaded.copy();
            check(!GuardianSave.award(reloaded,bit)&&reloaded.equals(frozen),"repeat after reload "+mask+"/"+bit);
        }
        for(int badBit:new int[]{Integer.MIN_VALUE,-1,0,3,5,7,63,64,128,Integer.MAX_VALUE}){
            var data=existing(17);var prior=data.copy();
            check(!GuardianSave.award(data,badBit)&&prior.equals(data),"invalid bit "+badBit);
        }
        for(int variant=0;variant<11;variant++){
            var root=existing(3);var keep=root.getCompound(GuardianSave.ROOT);var tag=keep.getCompound(GuardianSave.KEY);
            switch(variant){
                case 0 -> tag.putInt("version",2);
                case 1 -> tag.remove("version");
                case 2 -> tag.putLong("version",1L);
                case 3 -> tag.putString("seals","3");
                case 4 -> tag.remove("seals");
                case 5 -> tag.putInt("seals",-1);
                case 6 -> tag.putInt("seals",64);
                case 7 -> keep.putString(GuardianSave.KEY,"unknown");
                case 8 -> root.putInt(GuardianSave.ROOT,10);
                case 9 -> tag.putLong("seals",3);
                case 10 -> tag.putInt("version",0);
                default -> throw new AssertionError();
            }
            var original=root.copy();
            check(!GuardianSave.supported(root)&&GuardianSave.seals(root)==0,"fail closed "+variant);
            for(int bit=1;bit<=32;bit<<=1)
                check(!GuardianSave.award(root,bit)&&original.equals(root),"opaque preserved "+variant+"/"+bit);
        }
        check(!GuardianSave.supported(null)&&GuardianSave.seals(null)==0&&!GuardianSave.award(null,1),"null fail closed");
        System.out.println("GuardianNbt: "+checks+" real CompoundTag/gzip checks");
    }
}
