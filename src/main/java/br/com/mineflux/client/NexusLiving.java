package br.com.mineflux.client;
import br.com.mineflux.core.NexusMotion;
import br.com.mineflux.core.TreeArrival;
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
    private static final TreeArrival arrival=new TreeArrival();
    static int treeAge(long tick){return arrival.age(tick);}
    private static final Map<String,List<Display>> active=new HashMap<>();
    private static final Map<String,Display.ItemDisplay> rotors=new HashMap<>();
    static void clear(){arrival.reset();for(var d:rotors.values())d.discard();rotors.clear();for(var list:active.values())for(var d:list)d.discard();active.clear();level=null;}
    static void tick(Minecraft mc){
        if(mc.level!=level){clear();level=mc.level;}
        if(level==null||mc.player==null||level.dimension()!=HubManager.HUB){clear();return;}
        boolean animate=ImpactEffects.nexusMotion();
        boolean fine=ImpactEffects.intensity()>0 && mc.options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL;
        long tick=level.getGameTime();
        var seed=NexusMotion.AMBER_SEED;
        if(animate && fine && level.hasChunk((int)Math.floor(seed.x()/16),(int)Math.floor(seed.z()/16)))
            arrival.update(tick,mc.player.distanceToSqr(seed.x(),66,seed.z()));
        else arrival.reset();
        for(var r:br.com.mineflux.core.NexusRotors.ALL){
            var d=rotors.get(r.id());
            if(!br.com.mineflux.core.NexusMaintenance.visibleTrack(mc.player.distanceToSqr(r.x(),r.y(),r.z()),d!=null)){
                if(d!=null){d.discard();rotors.remove(r.id());}continue;
            }
            if(d==null||d.isRemoved()){
                d=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,level);
                var stack=new net.minecraft.world.item.ItemStack(br.com.mineflux.registry.ModContent.PORTAL_PROJECTION.get());
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(r.model()));
                CompoundTag tag=new CompoundTag();tag.putString("item_display","fixed");
                tag.put("item",stack.save(level.registryAccess()));tag.putFloat("view_range",2f);
                CompoundTag brightness=new CompoundTag();brightness.putInt("sky",12);brightness.putInt("block",12);tag.put("brightness",brightness);
                tag.putFloat("width",r.size());tag.putFloat("height",r.size());
                var tr=new com.mojang.math.Transformation(null,null,new org.joml.Vector3f(r.size()),null);
                tag.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,tr).getOrThrow());
                d.load(tag);d.setId(-d.getId());d.setPos(r.x(),r.y(),r.z());d.setYRot(r.yaw());level.addEntity(d);rotors.put(r.id(),d);
            }
            d.setXRot(animate?br.com.mineflux.core.NexusRotors.angle(r,tick):0);
        }
        if(!animate){for(var list:active.values())for(var d:list)d.discard();active.clear();return;}
        for(var t:NexusMotion.TRACKS){
            boolean nearby=NexusMotion.visible(t,mc.player.distanceToSqr(t.x(),t.y(),t.z()),active.containsKey(t.name()),fine)
                    && (t!=NexusMotion.AMBER_SEED || level.hasChunk((int)Math.floor(t.x()/16),(int)Math.floor(t.z()/16)));
            if(!nearby){var old=active.remove(t.name());if(old!=null)for(var d:old)d.discard();continue;}
            var list=active.get(t.name());
            if(list!=null&&list.stream().anyMatch(d->d.isRemoved())){for(var d:list)d.discard();active.remove(t.name());list=null;}
            if(list==null){list=new ArrayList<>();for(int i=0;i<t.count();i++){
                boolean amber=t==NexusMotion.AMBER_SEED;
                Display d=amber?new Display.ItemDisplay(EntityType.ITEM_DISPLAY,level)
                        :new Display.BlockDisplay(EntityType.BLOCK_DISPLAY,level);
                CompoundTag tag=new CompoundTag(),state=new CompoundTag(),brightness=new CompoundTag();
                if(amber){
                    var stack=new net.minecraft.world.item.ItemStack(br.com.mineflux.registry.ModContent.PORTAL_PROJECTION.get());
                    stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(13));
                    tag.putString("item_display","fixed");
                    tag.put("item",stack.save(level.registryAccess()));
                }else{
                    state.putString("Name","minecraft:"+t.material());tag.put("block_state",state);
                }
                brightness.putInt("sky",15);brightness.putInt("block",15);tag.put("brightness",brightness);tag.putFloat("view_range",t==NexusMotion.AMBER_SEED?1.2F:1.0F);
                float s=(float)t.size();
                var tr=new com.mojang.math.Transformation(amber?null:new org.joml.Vector3f(-s/2,-s/2,-s/2),null,new org.joml.Vector3f(s,s,s),null);
                tag.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,tr).getOrThrow());
                d.load(tag);d.setId(-d.getId());var p=t==NexusMotion.AMBER_SEED?TreeArrival.seed(tick,arrival.age(tick)):NexusMotion.pose(t,i,tick);d.setPos(p.x(),p.y(),p.z());level.addEntity(d);list.add(d);
            }active.put(t.name(),list);}
            for(int i=0;i<list.size();i++){var p=t==NexusMotion.AMBER_SEED?TreeArrival.seed(tick,arrival.age(tick)):NexusMotion.pose(t,i,tick);list.get(i).setPos(p.x(),p.y(),p.z());
                if(t==NexusMotion.AMBER_SEED)list.get(i).setYRot((tick%480)*.75f);}
        }
    }
    private NexusLiving(){}
}
