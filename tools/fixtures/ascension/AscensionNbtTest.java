package br.com.mineflux.ascension;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import static br.com.mineflux.core.ascension.AscensionEncounter.*;
public final class AscensionNbtTest {
 static int n;static void ok(boolean cond){n++;if(!cond)throw new AssertionError("NBT check "+n);}
 public static void main(String[] args){
   CompoundTag root=new CompoundTag();root.putString("opaque","preserve");
   var saved=root.copy();ok(AscensionSave.supported(root));ok(AscensionSave.proofs(root)==0);ok(root.equals(saved));
   var prior=new CompoundTag();prior.putLong("legacy",1200);root.put(Player.PERSISTED_NBT_TAG,prior);
   ok(AscensionSave.award(root,Route.BREACH));ok(AscensionSave.proofs(root)==1);
   saved=root.copy();ok(!AscensionSave.award(root,Route.BREACH));ok(root.equals(saved));
   ok(AscensionSave.award(root,Route.ANCHOR));ok(AscensionSave.award(root,Route.RELAY));ok(AscensionSave.proofs(root)==7);
   ok(root.getCompound(Player.PERSISTED_NBT_TAG).getLong("legacy")==1200L);ok(root.getString("opaque").equals("preserve"));
   for(Route x:Route.values()){saved=root.copy();ok(!AscensionSave.award(root,x));ok(root.equals(saved));}
   var node=root.getCompound(Player.PERSISTED_NBT_TAG).getCompound(AscensionSave.KEY);
   node.putInt("version",2);saved=root.copy();ok(!AscensionSave.supported(root));ok(!AscensionSave.award(root,Route.BREACH));ok(root.equals(saved));
   node.putInt("version",1);node.putInt("routes",8);saved=root.copy();ok(AscensionSave.proofs(root)==0);ok(!AscensionSave.award(root,Route.ANCHOR));ok(root.equals(saved));
   System.out.println("PASS "+n+" real NBT assertions");
 }
}
