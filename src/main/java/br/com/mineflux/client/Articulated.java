package br.com.mineflux.client;

import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.Gear;
import br.com.mineflux.registry.ModContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/** Renderiza apenas peças rígidas. Todos os pivôs vêm do mesmo roteiro usado na prévia. */
final class Articulated implements ArsenalMotion.Draw {
    private static final ItemStack[] CACHE=new ItemStack[40];
    private final PoseStack poses;
    private final MultiBufferSource buffers;
    private final int light;
    private final Minecraft mc=Minecraft.getInstance();

    Articulated(PoseStack poses,MultiBufferSource buffers,int light){
        this(poses,buffers,light,false);
    }
    Articulated(PoseStack poses,MultiBufferSource buffers,int light,boolean mirrored){
        this.poses=poses;
        // Single-axis reflection reverses triangle winding. Parts are opaque block-atlas assets;
        // use a shared no-cull layer on the mirrored arm, not a global render-state toggle.
        this.buffers=mirrored?ignored->buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)):buffers;
        this.light=light;
    }
    static boolean machine(ItemStack stack){
        return stack.is(ModContent.gearItem(Gear.PLASMA))||stack.is(ModContent.gearItem(Gear.ABYSSAL));
    }
    public void push(){poses.pushPose();}
    public void pop(){poses.popPose();}
    public void move(double x,double y,double z){poses.translate(x/16,y/16,z/16);}
    public void turn(int axis,double degrees){
        poses.mulPose((axis==0?Axis.XP:axis==1?Axis.YP:Axis.ZP).rotationDegrees((float)degrees));
    }
    public void part(int id){
        if(CACHE[id]==null){
            var stack=new ItemStack(ModContent.GAUNTLET.get());
            stack.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(id));
            CACHE[id]=stack;
        }
        mc.getItemRenderer().renderStatic(CACHE[id],ItemDisplayContext.NONE,id>=34?LightTexture.FULL_BRIGHT:light,
                OverlayTexture.NO_OVERLAY,poses,buffers,mc.level,id);
    }
    void machine(ItemStack stack,double tick,double drive){
        boolean enabled=ImpactEffects.nexusMotion();
        ArsenalMotion.machine(this,stack.is(ModContent.gearItem(Gear.PLASMA)),enabled?tick:0,enabled?drive:0);
    }
}
