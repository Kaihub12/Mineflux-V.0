package br.com.mineflux.sanctuary;

import br.com.mineflux.core.SanctuaryTrial.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/** Separate, versioned subcompound. Preserve existing profile, Infinity and unknown fields. */
public final class SanctuarySave {
    public static final String KEY="mineflux_sanctuary_v1";
    public static final String ROOT=Player.PERSISTED_NBT_TAG;
    private static final int VERSION=1;
    private static CompoundTag tag(CompoundTag root){return root.getCompound(ROOT).getCompound(KEY);}
    public static boolean supported(CompoundTag root){
        if(!root.contains(ROOT))return true;
        if(!root.contains(ROOT,Tag.TAG_COMPOUND))return false;
        var keep=root.getCompound(ROOT);
        if(!keep.contains(KEY))return true;
        if(!keep.contains(KEY,Tag.TAG_COMPOUND))return false;
        var n=keep.getCompound(KEY);
        if(!n.contains("version",Tag.TAG_INT)||n.getInt("version")!=VERSION
                ||!n.contains("witnessed",Tag.TAG_INT)||!n.contains("recorded",Tag.TAG_INT)
                ||!n.contains("equipped",Tag.TAG_COMPOUND))return false;
        int a=n.getInt("witnessed"),b=n.getInt("recorded");
        if(a<0||a>63||b<0||b>63||(b&a)!=b)return false;
        var styles=n.getCompound("equipped");
        for(var g:Gem.values())if(styles.contains(g.name())){
            if(!styles.contains(g.name(),Tag.TAG_STRING))return false;
            var known=Style.parse(styles.getString(g.name()));
            if(known!=null&&(known.gem!=g||(b&g.bit())==0))return false;
        }
        return true;
    }
    public static Progress read(CompoundTag root){
        if(!supported(root))return Progress.EMPTY;
        var n=tag(root);var styles=new EnumMap<Gem,Style>(Gem.class);
        var m=n.getCompound("equipped");
        for(var g:Gem.values()){var style=Style.parse(m.getString(g.name()));if(style!=null)styles.put(g,style);}
        return new Progress(n.getInt("witnessed"),n.getInt("recorded"),styles);
    }
    public static boolean write(CompoundTag root,Progress progress){
        if(!supported(root)||progress==null||read(root).equals(progress))return false;
        var keep=root.getCompound(ROOT);var tag=keep.getCompound(KEY);
        tag.putInt("version",VERSION);tag.putInt("witnessed",progress.witnessed());tag.putInt("recorded",progress.recorded());
        var m=tag.getCompound("equipped");
        for(var g:Gem.values()){
            var style=progress.equipped().get(g);
            // Preserve opaque future style names rather than making them active or silently removing them.
            if(style!=null)m.putString(g.name(),style.id());else if(m.contains(g.name())&&Style.parse(m.getString(g.name()))!=null)m.remove(g.name());
        }
        tag.put("equipped",m);keep.put(KEY,tag);root.put(ROOT,keep);return true;
    }
    private SanctuarySave(){}
}
