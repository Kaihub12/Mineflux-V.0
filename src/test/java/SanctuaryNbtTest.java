import br.com.mineflux.sanctuary.SanctuarySave;
import br.com.mineflux.core.SanctuaryTrial.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
public final class SanctuaryNbtTest {
 static int checks;
 static void c(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 public static void main(String[] args){
   var p=Progress.EMPTY.witness(Station.begin(Gem.TIME).use("back").use("back").use("hold"),16).record(Gem.TIME,16);
   var trial=Arena.begin(Case.STRAIN).cast(Style.SUSTAIN).advance(Style.SUSTAIN);
   p=p.equip(Style.SUSTAIN,trial,16);
   var root=new CompoundTag();var keep=new CompoundTag();keep.putString("other_mod","keep");root.put(SanctuarySave.ROOT,keep);
   c(SanctuarySave.read(root).equals(Progress.EMPTY),"legacy");
   c(SanctuarySave.write(root,p),"first save");
   c(root.getCompound(SanctuarySave.ROOT).getString("other_mod").equals("keep"),"preserve neighbor");
   var reload=root.copy();c(SanctuarySave.read(reload).equals(p),"reload");
   c(SanctuarySave.read(reload).active(Gem.TIME,0)==null,"revoked mastery inert");
   c(!SanctuarySave.write(reload,p),"idempotent write");
   var tag=root.getCompound(SanctuarySave.ROOT).getCompound(SanctuarySave.KEY);
   for(int variant=0;variant<6;variant++){
     var bad=root.copy();var inner=bad.getCompound(SanctuarySave.ROOT);var data=inner.getCompound(SanctuarySave.KEY);
     switch(variant){
        case 0 -> data.putInt("version",99);
        case 1 -> data.putString("witnessed","corrupt");
        case 2 -> data.putInt("recorded",-1);
        case 3 -> inner.putString(SanctuarySave.KEY,"opaque");
        case 4 -> bad.putString(SanctuarySave.ROOT,"opaque");
        case 5 -> data.putString("equipped","opaque");
     }
     var frozen=bad.copy();
     c(!SanctuarySave.supported(bad),"fail closed type/version "+variant);
     c(SanctuarySave.read(bad).equals(Progress.EMPTY),"malformed no active");
     c(!SanctuarySave.write(bad,p)&&bad.equals(frozen),"malformed preserved");
   }
   tag.getCompound("equipped").putString("FUTURE","opaque-variant");
   var other=p.equip(Style.REWIND,Arena.begin(Case.RUIN).cast(Style.REWIND).advance(Style.REWIND),16);
   c(SanctuarySave.write(root,other),"swap after new proof");
   c(SanctuarySave.read(root).active(Gem.TIME,16)==Style.REWIND,"exclusive");
   c(tag.getCompound("equipped").getString("FUTURE").equals("opaque-variant"),"unknown preserved");
   System.out.println("SanctuaryNbt: "+checks+" actual CompoundTag checks");
 }
}
