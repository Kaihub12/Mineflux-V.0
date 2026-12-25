package br.com.mineflux.ascension;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import br.com.mineflux.core.ascension.AscensionEncounter.Route;

/** Only a verified finished encounter may call award; read methods have no side effect. */
public final class AscensionSave {
  public static final String KEY="mineflux_ascension_v1";
  private static final String ROOT=Player.PERSISTED_NBT_TAG;
  public static boolean supported(CompoundTag root){
    if(root==null)return false;
    if(!root.contains(ROOT))return true;
    if(!root.contains(ROOT,Tag.TAG_COMPOUND))return false;
    var keep=root.getCompound(ROOT);
    if(!keep.contains(KEY))return true;
    if(!keep.contains(KEY,Tag.TAG_COMPOUND))return false;
    var node=keep.getCompound(KEY);
    return node.contains("version",Tag.TAG_INT)&&node.getInt("version")==1
      &&node.contains("routes",Tag.TAG_INT)&&node.getInt("routes")>=0&&(node.getInt("routes")&~7)==0;
  }
  public static int proofs(CompoundTag root){
    return supported(root)?root.getCompound(ROOT).getCompound(KEY).getInt("routes"):0;
  }
  // Single-copy write, strictly one bit. No use of previous economy or prestige.
  static boolean award(CompoundTag root,Route route){
    if(route==null||!supported(root))return false;
    int bit=switch(route){case BREACH->1;case ANCHOR->2;case RELAY->4;};
    int old=proofs(root);if((old&bit)!=0)return false;
    var keep=root.getCompound(ROOT).copy();var node=keep.getCompound(KEY).copy();
    node.putInt("version",1);node.putInt("routes",old|bit);
    keep.put(KEY,node);root.put(ROOT,keep);return true;
  }
  private AscensionSave(){}
}
