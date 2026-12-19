package br.com.mineflux.client;

import br.com.mineflux.core.BloomPulse;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusMotion;
import br.com.mineflux.core.NexusWorkbeat;
import br.com.mineflux.core.TreeArrival;
import net.minecraft.core.BlockPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

/** Efeitos locais sem displays adicionais, pacotes ou gravação por tick. */
final class NexusGarden {
    private static final int[][] SOURCES={
        {-18,80,30},{17,81,22},{-12,83,12},{12,80,12},{-16,76,47},{16,76,51},
        {-17,87,-6},{17,84,5},{-54,89,-56},{-17,95,-64},{18,78,-53},
        {-75,83,45},{86,89,52},{-35,69,69}
    };
    private static final DustParticleOptions LILAC=new DustParticleOptions(new Vector3f(.84f,.45f,1f),.87f);
    private static final DustParticleOptions HONEY=new DustParticleOptions(new Vector3f(1f,.82f,.41f),.72f);

    static void tick(ClientLevel level,Player player,int intensity,double phase) {
        if(intensity<=0) return;
        if(player.distanceToSqr(.5,65,22)<28*28) {
            BloomPulse.draw(phase,intensity,(x,y,z,gold)->{
                if(level.isEmptyBlock(net.minecraft.core.BlockPos.containing(x,y,z)))
                    level.addParticle(gold?HONEY:LILAC,x,y,z,0,.02,0);
            });
        }
        long tick=level.getGameTime();
        int stride=intensity==1?8:intensity==2?4:2;
        // Toma o lugar da próxima emissão do jardim: sem tempestade de partículas.
        int point=TreeArrival.pulseIndex(NexusLiving.treeAge(tick),intensity);
        if(point>=0){
            int[] p=TreeArrival.ROOT_PATH[point];
            var floor=new BlockPos(p[0],64,p[1]);
            var block=level.getBlockState(floor);
            if((block.is(net.minecraft.world.level.block.Blocks.DARK_OAK_WOOD)
                    || block.is(net.minecraft.world.level.block.Blocks.STRIPPED_DARK_OAK_WOOD))
                    && level.isEmptyBlock(floor.above()))
                level.addParticle(HONEY,p[0]+.5,65.06,p[1]+.5,0,.014,0);
            return;
        }
        if(tick%stride!=0) return;
        if(player.distanceToSqr(32.5,66,-15.5)<15*15 && tick%80==0){
            double x=29.5+level.random.nextDouble()*7, z=-12.5+level.random.nextDouble()*4;
            if(level.isEmptyBlock(BlockPos.containing(x,78,z))){
                level.addParticle(ParticleTypes.CHERRY_LEAVES,x,78,z,0,0,0);
                return;
            }
        }
        // Os vaga-lumes do tronco usam o MESMO slot das pétalas, nunca se somam a elas.
        var seed=NexusMotion.AMBER_SEED;
        var glow=NexusWorkbeat.glow(tick,intensity,player.distanceToSqr(seed.x(),HubLayout.FLOOR+2,seed.z()));
        if(glow!=null && level.isEmptyBlock(net.minecraft.core.BlockPos.containing(glow.x(),glow.y(),glow.z()))){
            level.addParticle(HONEY,glow.x(),glow.y(),glow.z(),0,.006,0);
            return;
        }
        var random=level.random;
        int start=random.nextInt(SOURCES.length);
        for(int i=0;i<SOURCES.length;i++) {
            int[] p=SOURCES[(start+i)%SOURCES.length];
            if(player.distanceToSqr(p[0],p[1],p[2])>30*30) continue;
            double x=p[0]+random.nextDouble()*10-5, z=p[2]+random.nextDouble()*10-5;
            boolean leaf=(tick/stride)%2==0;
            double y=p[1]-(leaf?3:8)+random.nextDouble()*2;
            if(!level.isEmptyBlock(net.minecraft.core.BlockPos.containing(x,y,z))) continue;
            if(leaf) level.addParticle(ParticleTypes.CHERRY_LEAVES,x,y,z,0,0,0);
            else level.addParticle(ParticleTypes.END_ROD,x,y,z,.01,.025,0);
            return;
        }
    }

    private NexusGarden(){}
}
