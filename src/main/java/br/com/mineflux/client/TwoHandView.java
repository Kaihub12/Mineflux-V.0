package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.registry.ModContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** One first-person draw of the real model and both skin arms. Client-only. */
final class TwoHandView {
    private static float drive,rotorTime,lastTick=-100;
    private static void motor(float tick,boolean working){
        float dt=tick-lastTick;
        if(dt<0 || dt>3){drive=0;dt=0;}
        lastTick=tick;
        drive=Math.clamp(drive+(working?.28f:-.19f)*dt,0f,1f);
        rotorTime=(rotorTime+dt*drive)%120;
    }
    static boolean advanced(ItemStack s){
        return s.is(ModContent.gearItem(Gear.PLASMA))||s.is(ModContent.gearItem(Gear.ABYSSAL))||s.is(ModContent.gearItem(Gear.QUANTUM));
    }
    static void render(RenderHandEvent event){
        Minecraft mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||mc.level==null||p.isInvisible()||p.isUsingItem()||!advanced(p.getMainHandItem()))return;
        boolean machine=Articulated.machine(p.getMainHandItem());
        boolean both=ImpactEffects.twoHandView()&&p.getOffhandItem().isEmpty();
        if(!machine&&!both&&!ImpactEffects.nexusMotion())return;
        if(event.getHand()!=InteractionHand.MAIN_HAND||!advanced(event.getItemStack())
                ||!event.getItemStack().is(p.getMainHandItem().getItem()))return;
        if(!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer))return;
        boolean right=p.getMainArm()==HumanoidArm.RIGHT;
        float side=right?1:-1,tick=p.tickCount+event.getPartialTick();
        boolean working=mc.options.keyAttack.isDown()&&mc.screen==null;
        if(machine)motor(tick,working);
        float vibration=working&&!machine?(float)Math.sin(tick*2.5F)*.012F:0;
        PoseStack pose=event.getPoseStack();
        event.setCanceled(true);pose.pushPose();
        try {
            pose.translate(side*(both?.18F:.32F)+(float)Math.sin(tick*.085F)*.012F,-.40F-event.getEquipProgress()*.65F+vibration,-.86F);
            pose.mulPose(Axis.YP.rotationDegrees(side*8F));
            pose.mulPose(Axis.XP.rotationDegrees(working&&!machine?-3F:1F));
            if(!machine && ImpactEffects.nexusMotion()){
                float recoil=(float)Math.sin(Math.PI*event.getSwingProgress());
                pose.translate(0,.035f*recoil,.14f*recoil);
                pose.mulPose(Axis.XP.rotationDegrees(10*recoil));
            }
            pose.pushPose();
            try{
                pose.mulPose(Axis.YP.rotationDegrees(90));pose.scale(.87F,.87F,.87F);
                if(machine)new Articulated(pose,event.getMultiBufferSource(),event.getPackedLight())
                        .machine(event.getItemStack(),event.getItemStack().is(ModContent.gearItem(Gear.PLASMA))?rotorTime:tick,drive);
                else mc.getItemRenderer().renderStatic(p,event.getItemStack(),ItemDisplayContext.NONE,false,pose,
                    event.getMultiBufferSource(),mc.level,event.getPackedLight(),OverlayTexture.NO_OVERLAY,p.getId());
            }finally{pose.popPose();}
            arm(renderer,event,right,side*.09F,-.13F,.33F);
            if(both&&!InfinityScreen.showHand())arm(renderer,event,!right,-side*.20F,-.15F,-.04F);
        }finally{pose.popPose();}
    }
    private static void arm(PlayerRenderer renderer,RenderHandEvent event,boolean right,float x,float y,float z){
        var p=Minecraft.getInstance().player;PoseStack pose=event.getPoseStack();
        float side=right?1:-1;
        pose.pushPose();
        try {
            pose.translate(x+side*.28F,y,z+.19F);
            pose.mulPose(Axis.YP.rotationDegrees(-side*22F));
            pose.mulPose(Axis.XP.rotationDegrees(-72F));
            pose.mulPose(Axis.ZP.rotationDegrees(side*12F));
            pose.scale(.73F,.73F,.73F);
            if(right)renderer.renderRightHand(pose,event.getMultiBufferSource(),event.getPackedLight(),p);
            else renderer.renderLeftHand(pose,event.getMultiBufferSource(),event.getPackedLight(),p);
        }finally{pose.popPose();}
    }
    private TwoHandView(){}
}
