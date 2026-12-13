package br.com.mineflux.client;
import br.com.mineflux.core.*;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Local effects only: no new network traffic, entities, flashes or gameplay changes. */
final class FluxAtmosphere {
    private static DustParticleOptions dust(int rgb,float size){
        return new DustParticleOptions(new Vector3f(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f),size);
    }
    static void tick(Minecraft mc){
        if(mc.level==null||mc.player==null||mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL
                ||ImpactEffects.intensity()==0)return;
        long tick=mc.level.getGameTime();
        if(mc.level.dimension()==HubManager.HUB){
            if(!ImpactEffects.nexusMotion()||tick%5!=0)return;
            for(var role:HubLayout.Role.values()){
                var p=role.pos;
                if(mc.player.distanceToSqr(p.x()+.5,p.y(),p.z()+.5)>20*20)continue;
                int rgb=switch(role){case GUIDE->0x55E9DF;case MERCHANT->0xF1C76A;case ENGINEER->0xF48E56;
                    case CURATOR->0xC39AFF;case OPERATOR->0x75BFFF;case PROGRESSION->0xE4A1FF;};
                double a=tick*.08+role.ordinal();
                mc.level.addParticle(dust(rgb,.8f),p.x()+.5+Math.cos(a)*.85,p.y()+.2,p.z()+.5+Math.sin(a)*.85,0,.015,0);
            }
            if(mc.player.distanceToSqr(.5,85,.5)<38*38){
                double a=tick*.045;
                for(int i=0;i<4;i++){
                    double t=a+i*Math.PI/2;
                    mc.level.addParticle(ParticleTypes.END_ROD,.5+Math.cos(t)*17,85+Math.sin(t*2)*2,.5+Math.sin(t)*17,0,.015,0);
                }
            }
            return;
        }
        if(mc.level.dimension()!=MineManager.MINES)return;
        var state=ClientHandlers.mining;
        if(state==null||!state.round().active())return;
        var mine=MineLayout.Mine.byId(state.round().mine());var theme=MineTheme.of(mine);
        int ox=Math.floorDiv(mc.player.getBlockX()+MineLayout.SPACING/2,MineLayout.SPACING)*MineLayout.SPACING;
        var color=dust(theme.color, .75f);
        if(tick%5==0){
            double a=tick*.04;
            for(int i=0;i<4;i++){
                double t=a+i*Math.PI/2;
                mc.level.addParticle(color,ox+.5+Math.cos(t)*10,MineLayout.FLOOR+7.7,.5+Math.sin(t)*10,0,-.015,0);
            }
            if(state.dynamicZone()>=0&&state.dynamicPhase()!=MineDynamics.Phase.WAITING.ordinal()){
                double x=ox+MineDynamics.zoneCenterX(state.dynamicZone())+.5,z=MineDynamics.zoneCenterZ(state.dynamicZone())+.5;
                for(int i=0;i<8;i++){
                    double t=a+i*Math.PI/4;
                    mc.level.addParticle(color,x+Math.cos(t)*3.2,MineLayout.FLOOR+1.15,z+Math.sin(t)*3.2,0,.018,0);
                }
            }
        }
        if(mc.screen!=null||!mc.options.keyAttack.isDown()||tick%3!=0||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK)return;
        Gear gear=Gear.byId(state.round().toolId());
        if(gear==null||!mc.player.getMainHandItem().is(br.com.mineflux.registry.ModContent.gearItem(gear)))return;
        var end=hit.getLocation();
        if(mc.player.getEyePosition().distanceTo(end)>6)return;
        var spark=dust(gear.rarity.color,.85f);
        if(gear==Gear.PLASMA||gear==Gear.QUANTUM||gear==Gear.ABYSSAL){
            Vec3 start=mc.player.getEyePosition().add(mc.player.getLookAngle().scale(.7)).add(0,-.26,0);
            int segments=ImpactEffects.intensity()>=2?12:6;
            for(int i=1;i<=segments;i++){Vec3 p=start.lerp(end,i/(double)segments);
                mc.level.addParticle(spark,p.x,p.y,p.z,0,0,0);
                if(i%3==0&&ImpactEffects.intensity()>=2){
                    double a=tick*.32+i*.72;
                    mc.level.addParticle(dust(gear==Gear.ABYSSAL?0xFFDF90FF:0xFFB8FFFF,.55f),
                        p.x+Math.cos(a)*.08,p.y+Math.sin(a)*.08,p.z,0,0,0);
                }
            }
        }else{
            for(int i=0;i<3;i++){
                double a=tick*.4+i*Math.PI*2/3;
                mc.level.addParticle(spark,end.x+Math.cos(a)*.16,end.y+.08,end.z+Math.sin(a)*.16,0,.025,0);
            }
        }
    }
    private FluxAtmosphere(){}
}
