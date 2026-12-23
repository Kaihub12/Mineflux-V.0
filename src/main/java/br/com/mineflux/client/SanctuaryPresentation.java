package br.com.mineflux.client;

import br.com.mineflux.core.SanctuaryVisualState;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Table-top baked model of the local player's server-confirmed arena exercise.
 * No server entity, block placement, collision, camera impulse, particle
 * emitter, reload-time texture extraction or game-state mutation.
 */
public final class SanctuaryPresentation {
    private static final ResourceLocation DIMENSION=ResourceLocation.fromNamespaceAndPath("mineflux","sanctuary");
    // Runtime R2 v2 low pedestal, approved by level design. Never writes this block.
    private static final BlockPos SUPPORT=new BlockPos(9,65,-53);
    private static final BlockPos ABOVE=SUPPORT.above();
    private static final Vec3 ANCHOR=new Vec3(9.5,66,-52.5);
    private static final float SCALE=.92f;
    private static final AABB BOUNDS=new AABB(9,66,-53,10,67,-52);
    private static final SanctuaryVisualState STATE=new SanctuaryVisualState();
    private static final ModelResourceLocation[][] MODELS=buildLocations();
    // Private staging buffer, no global endBatch and no persistent Display entities.
    private static final MultiBufferSource.BufferSource BUFFERS=
            MultiBufferSource.immediate(new ByteBufferBuilder(32*1024));
    private static ClientLevel boundLevel;
    private static ItemStack contextStack;
    private static long lastCue=-1;
    private static boolean registered;
    private static ModelResourceLocation[][] buildLocations(){
        var loc=new ModelResourceLocation[SanctuaryVisualState.CASES.size()][SanctuaryVisualState.PHASES];
        for(int k=0;k<loc.length;k++)
            for(int p=0;p<loc[k].length;p++)loc[k][p]=new ModelResourceLocation(
                    ResourceLocation.fromNamespaceAndPath("mineflux","sanctuary/"+SanctuaryVisualState.CASES.get(k)+"_"+p),
                    ModelResourceLocation.STANDALONE_VARIANT);
        return loc;
    }
    public static void init(IEventBus modBus){
        if(registered)return;
        registered=true;
        modBus.addListener((ModelEvent.RegisterAdditional event)->{
            for(var variants:MODELS)for(var id:variants)event.register(id);
        });
        NeoForge.EVENT_BUS.addListener(SanctuaryPresentation::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event)->bind(Minecraft.getInstance().level));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event)->reset());
    }
    private static void bind(ClientLevel level){
        if(boundLevel!=level){
            STATE.reset();lastCue=-1;boundLevel=level;
        }
    }
    public static void reset(){
        STATE.reset();boundLevel=null;lastCue=-1;
    }
    /** For local UI close. Keep watermark to reject delayed/duplicate Views. */
    public static void hide(){STATE.hide();}
    private static boolean sanctuary(ClientLevel level){
        return level!=null && DIMENSION.equals(level.dimension().location());
    }
    private static boolean mounted(ClientLevel level){
        return level.hasChunk(SUPPORT.getX()>>4,SUPPORT.getZ()>>4)
                && level.getBlockState(SUPPORT).is(Blocks.POLISHED_DEEPSLATE)
                && level.getBlockState(ABOVE).isAir();
    }

    /** Call only from client handling of a confirmed SanctuaryNet.View, never an input handler. */
    public static void accept(String scenario,int phase,long revision){
        Minecraft mc=Minecraft.getInstance();
        bind(mc.level);
        if(!sanctuary(mc.level))return;
        var before=STATE.active().orElse(null);
        if(!STATE.accept(scenario,phase,revision))return;
        var after=STATE.active().orElse(null);
        if(SanctuaryVisualState.cue(before,after))sound(mc,after);
    }
    private static void sound(Minecraft mc,SanctuaryVisualState.View after){
        if(mc.player==null || !mc.player.isAlive() || mc.player.isSpectator() || !ImpactEffects.sounds()
                || !mc.player.position().closerThan(ANCHOR,12) || !mounted(mc.level))return;
        long now=mc.level.getGameTime();
        if(lastCue>=0 && now-lastCue<12)return;
        lastCue=now;
        SoundEvent sound=switch(after.stone()){
            case 0 -> SoundEvents.STONE_BREAK;
            case 1 -> SoundEvents.ENDER_EYE_LAUNCH;
            case 2 -> SoundEvents.GLASS_PLACE;
            case 3 -> SoundEvents.SOUL_SAND_BREAK;
            case 4 -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            default -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        // Short, positional cue only, never a requirement for understanding progress.
        mc.level.playLocalSound(ANCHOR.x,ANCHOR.y,ANCHOR.z,sound,SoundSource.BLOCKS,.24f,
                after.phase()==SanctuaryVisualState.COMPLETE?1.08f:.9f,false);
    }
    public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        Minecraft mc=Minecraft.getInstance();
        if(!sanctuary(mc.level) || mc.level!=boundLevel || mc.player==null || mc.player.isSpectator()
                || !mc.player.isAlive() || !e.getFrustum().isVisible(BOUNDS))return;
        var view=STATE.active().orElse(null);
        if(view==null)return;
        Vec3 eye=e.getCamera().getPosition();
        if(eye.distanceToSqr(ANCHOR)>24*24 || !mounted(mc.level))return;
        int index=SanctuaryVisualState.CASES.indexOf(view.scenario());
        var manager=mc.getModelManager();
        var model=manager.getModel(MODELS[index][view.phase()]);
        if(model==manager.getMissingModel())return;
        if(contextStack==null)contextStack=new ItemStack(Items.STONE);
        var pose=e.getPoseStack();
        pose.pushPose();
        try{
            // ItemRenderer centers a baked model by (-.5,-.5,-.5).
            // Counter y centering so the base sits at support's upper face.
            pose.translate(ANCHOR.x-eye.x,ANCHOR.y+SCALE*.5-eye.y,ANCHOR.z-eye.z);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.scale(SCALE,SCALE,SCALE);
            mc.getItemRenderer().render(contextStack,ItemDisplayContext.NONE,false,pose,BUFFERS,
                    LevelRenderer.getLightColor(mc.level,ABOVE),OverlayTexture.NO_OVERLAY,model);
        }finally{
            pose.popPose();
            BUFFERS.endBatch();
        }
    }
    private SanctuaryPresentation(){}
}
