package br.com.mineflux.registry;

import br.com.mineflux.core.NexusDevices;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Um pulso só depois de uma ação aceita. Sem entidades de bloco ou ticks ociosos. */
public final class ServiceBlock extends Block {
    private static final BooleanProperty ACTIVE=BooleanProperty.create("active");

    ServiceBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(ACTIVE,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(ACTIVE);
    }

    /** Leitura do estado já sincronizado; não agenda ticks nem ativa a estação. */
    public static boolean isEngaged(BlockState state) {
        return state.getBlock() instanceof ServiceBlock && state.getValue(ACTIVE);
    }

    public static void engage(ServerLevel level,int x,int y,int z) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(level.getServer()))return;
        var pos=new BlockPos(x,y,z);
        var state=level.getBlockState(pos);
        var id=NexusDevices.at(x,y,z);
        if(id==null || !(state.getBlock() instanceof ServiceBlock block)
                || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString().equals("mineflux:"+id)
                || state.getValue(ACTIVE)) return;
        try(var write=br.com.mineflux.hub.LegacyMaintenanceFence.beginWrite(level.getServer())){
            level.setBlock(pos,state.setValue(ACTIVE,true),Block.UPDATE_CLIENTS);
            level.scheduleTick(pos,block,12);
        }
    }

    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(level.getServer()))return;
        if(state.getValue(ACTIVE))try(var write=br.com.mineflux.hub.LegacyMaintenanceFence.beginWrite(level.getServer())){
            level.setBlock(pos,state.setValue(ACTIVE,false),Block.UPDATE_CLIENTS);
        }
    }
}
