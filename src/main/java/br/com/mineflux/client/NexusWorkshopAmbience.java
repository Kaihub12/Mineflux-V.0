package br.com.mineflux.client;

import br.com.mineflux.core.ArcanaPavilion;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusMotion;
import br.com.mineflux.core.NexusStations;
import br.com.mineflux.core.NexusWorkbeat;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.registry.ServiceBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Ambiente local. Lê a borda das poses já confirmadas pelo servidor; nunca deduz compras
 * da tela aberta e nunca muda o estado do equipamento. Sem entidades, ticks de bloco ou rede. */
final class NexusWorkshopAmbience {
    private record Source(BlockPos pos, ParticleOptions accent) {}
    private static final List<Source> SOURCES=sources();
    private static NexusWorkbeat.DeviceEdges edges=new NexusWorkbeat.DeviceEdges();
    private static NexusWorkbeat.Approach approach=new NexusWorkbeat.Approach();

    private static List<Source> sources() {
        var result=new ArrayList<Source>();
        for(var station:NexusStations.ALL){
            ParticleOptions accent=switch(station.kind()){
                case WORKSHOP -> station.index()==0?ParticleTypes.SMALL_FLAME:ParticleTypes.ELECTRIC_SPARK;
                case TALENTS -> ParticleTypes.HAPPY_VILLAGER;
                default -> null;
            };
            if(accent!=null) result.add(new Source(new BlockPos(station.x(),station.y(),station.z()),accent));
        }
        for(var stand:ArcanaPavilion.drawStands())
            result.add(new Source(new BlockPos(stand.x(),stand.y()+1,stand.z()),ParticleTypes.END_ROD));
        return List.copyOf(result);
    }

    static void reset(){
        edges=new NexusWorkbeat.DeviceEdges();
        approach=new NexusWorkbeat.Approach();
    }

    static void tick(Minecraft mc,int intensity){
        var level=mc.level; var viewer=mc.player;
        if(level==null || viewer==null || level.getGameTime()%4!=0) return;
        if(intensity==0 || !ImpactEffects.nexusMotion()) return;
        var seed=NexusMotion.AMBER_SEED;
        double dist=viewer.distanceToSqr(seed.x(),HubLayout.FLOOR+2,seed.z());
        if(approach.update(level.getGameTime(),dist) && ImpactEffects.sounds() && MiningConfig.hubAmbientSound())
            level.playLocalSound(seed.x(),HubLayout.FLOOR+2,seed.z(),SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.AMBIENT,.18F,.86F,false);
        // Duas saídas de ventilação, alternadas. Sem busca de blocos fora dos pontos conhecidos.
        long tick=level.getGameTime();
        for(int x=-96;x<=-80;x+=16){
            if(viewer.distanceToSqr(x+.5,71,-4.5)>16*16 || !level.hasChunk(x>>4,-1)) continue;
            long phase=Math.floorMod(tick+(x+96)*11L,452L);
            if(phase==0 && ImpactEffects.sounds() && MiningConfig.hubAmbientSound())
                level.playLocalSound(x+.5,71,-4.5,SoundEvents.ANVIL_USE,SoundSource.AMBIENT,.09F,.62F,false);
            if(phase<12 && MiningConfig.hubParticleIntensity()>0 &&
                    mc.options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL &&
                    level.isEmptyBlock(new BlockPos(x,72,-3)))
                level.addParticle(ParticleTypes.CLOUD,x+.5,72.1,-2.6,0,.024,.012);
        }
        if(MiningConfig.hubParticleIntensity()==0) return;
        long mask=0;
        for(int i=0;i<SOURCES.size();i++){
            var p=SOURCES.get(i).pos();
            if(viewer.distanceToSqr(p.getX()+.5,p.getY()+.5,p.getZ()+.5)>12*12
                    || !level.hasChunk(p.getX()>>4,p.getZ()>>4)) continue;
            if(ServiceBlock.isEngaged(level.getBlockState(p))) mask|=1L<<i;
        }
        int i=edges.update(mask);
        if(i<0) return;
        var source=SOURCES.get(i);
        var p=source.pos();
        if(!level.isEmptyBlock(p.above())) return;
        int count=Math.min(3,intensity);
        for(int n=0;n<count;n++){
            double dx=(level.random.nextDouble()-.5)*.28;
            double dz=(level.random.nextDouble()-.5)*.28;
            level.addParticle(source.accent(),p.getX()+.5+dx,p.getY()+1.06,p.getZ()+.5+dz,dx*.08,.016,dz*.08);
        }
    }
    private NexusWorkshopAmbience() {}
}
