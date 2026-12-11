package br.com.mineflux.client;
import br.com.mineflux.core.NexusMotion;
import br.com.mineflux.hub.HubManager;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;

/** Displays locais não persistentes, sem tráfego de entidade adicional ou colisão. */
final class NexusLiving {
    private static ClientLevel level;
    private static final Map<String,List<Display.BlockDisplay>> active=new HashMap<>();
    static void clear(){for(var list:active.values())for(var d:list)d.discard();active.clear();level=null;}
    static void tick(Minecraft mc){
        if(mc.level!=level){clear();level=mc.level;}
        if(level==null||mc.player==null||level.dimension()!=HubManager.HUB||!ImpactEffects.nexusMotion()){clear();return;}
        double tick=level.getGameTime();
        for(var t:NexusMotion.TRACKS){
            boolean nearby=br.com.mineflux.core.NexusMaintenance.visibleTrack(mc.player.distanceToSqr(t.x(),t.y(),t.z()),active.containsKey(t.name()));
            if(!nearby){var old=active.remove(t.name());if(old!=null)for(var d:old)d.discard();continue;}
            var list=active.get(t.name());
            if(list!=null&&list.stream().anyMatch(d->d.isRemoved())){for(var d:list)d.discard();active.remove(t.name());list=null;}
            if(list==null){list=new ArrayList<>();for(int i=0;i<t.count();i++){
                var d=new Display.BlockDisplay(EntityType.BLOCK_DISPLAY,level);
                CompoundTag tag=new CompoundTag(),state=new CompoundTag(),brightness=new CompoundTag();
                state.putString("Name","minecraft:"+t.material());tag.put("block_state",state);
                brightness.putInt("sky",15);brightness.putInt("block",15);tag.put("brightness",brightness);tag.putFloat("view_range",1.0F);
                float s=(float)t.size();
                var tr=new com.mojang.math.Transformation(new org.joml.Vector3f(-s/2,-s/2,-s/2),null,new org.joml.Vector3f(s,s,s),null);
                tag.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,tr).getOrThrow());
                d.load(tag);d.setId(-d.getId());var p=NexusMotion.pose(t,i,tick);d.setPos(p.x(),p.y(),p.z());level.addEntity(d);list.add(d);
            }active.put(t.name(),list);}
            for(int i=0;i<list.size();i++){var p=NexusMotion.pose(t,i,tick);list.get(i).setPos(p.x(),p.y(),p.z());}
        }
    }
    private NexusLiving(){}
}
