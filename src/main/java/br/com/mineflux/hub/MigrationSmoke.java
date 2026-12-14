package br.com.mineflux.hub;

import br.com.mineflux.core.HubLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Isolated dedicated-server integration check; never activated by normal gameplay. */
public final class MigrationSmoke {
    private static final String PHASE=System.getenv("MINEFLUX_MIGRATION_SMOKE");
    private static final Path GUARD=Path.of("mineflux-migration-test.guard");
    private static final BlockPos SENTINEL=new BlockPos(124,120,124);
    public static void register(IEventBus bus){
        if(Boolean.getBoolean("mineflux.migrationSmoke")&&("seed".equals(PHASE)||"verify".equals(PHASE)||"reopen".equals(PHASE)))
            bus.addListener(MigrationSmoke::started);
    }
    private record Cell(BlockPos pos,String state){}
    private static List<Cell> read(String name)throws Exception{
        var cells=new ArrayList<Cell>();
        for(String line:Files.readAllLines(Path.of(name))){
            var p=line.split("\\t",4);
            cells.add(new Cell(new BlockPos(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2])),p[3]));
        }
        return cells;
    }
    private static String id(String state){int at=state.indexOf('[');return at<0?state:state.substring(0,at);}
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException("MineFlux migration smoke: "+message);}
    private static void checkCells(net.minecraft.server.level.ServerLevel level,List<Cell> cells){
        for(Cell c:cells){
            String actual=BuiltInRegistries.BLOCK.getKey(level.getBlockState(c.pos()).getBlock()).toString();
            require(actual.equals(id(c.state())),"estado "+c.pos()+": "+actual+" != "+c.state());
        }
    }
    private static void started(ServerStartedEvent event){
        var server=event.getServer();
        try {
            require(server.isDedicatedServer()&&Files.isRegularFile(GUARD)&&Files.readString(GUARD).trim().equals("MINEFLUX_ISOLATED_TEST_ONLY"),"diretório não autorizado");
            var level=server.getLevel(HubManager.HUB);
            require(level!=null,"dimensão HUB ausente");
            var data=HubData.get(level);
            int previous=Integer.parseInt(Files.readString(Path.of("migration-baseline-version.txt")).trim());
            require(previous==24||previous==25||previous==26||previous==27||previous==28,"versão de teste inválida");
            if("seed".equals(PHASE)){
                require(data.version()==0&&data.generation()==0,"save não está vazio");
                var baseline=read("migration-baseline.tsv");
                require(baseline.size()>10000,"fixture incompleta");
                HubManager.place(level,sink->{for(Cell c:baseline){var p=c.pos();sink.set(p.getX(),p.getY(),p.getZ(),c.state());}});
                data.markBuilt(previous);
                level.setBlock(SENTINEL,Blocks.DIAMOND_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS);
                checkCells(level,read("migration-before-check.tsv"));
            }else if("verify".equals(PHASE)){
                require(data.version()==previous&&data.generation()==1,"save v"+previous+" não persistiu");
                require(level.getBlockState(SENTINEL).is(Blocks.DIAMOND_BLOCK),"sentinela anterior ausente");
                checkCells(level,read("migration-before-check.tsv"));
                HubManager.ensureBuilt(server);
                require(data.version()==HubLayout.VERSION&&data.generation()==2,"migração não atualizou versão/geração");
                checkCells(level,read("migration-after-check.tsv"));
                require(level.getBlockState(SENTINEL).is(Blocks.DIAMOND_BLOCK),"alteração fora da geometria");
            }else {
                require(data.version()==HubLayout.VERSION&&data.generation()==2,"versão migrada não persistiu");
                checkCells(level,read("migration-after-check.tsv"));
                require(level.getBlockState(SENTINEL).is(Blocks.DIAMOND_BLOCK),"sentinela não persistiu");
                HubManager.ensureBuilt(server);
                require(data.generation()==2,"reabertura reconstruiu mapa atual");
            }
            require(server.saveEverything(false,true,true),"servidor não salvou");
            Files.writeString(Path.of("migration-"+PHASE+".ok"),"OK "+PHASE+" layout="+data.version()+" generation="+data.generation()+"\n");
            System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_MIGRATION_OK "+PHASE);
            server.halt(false);
        }catch(Exception ex){throw new IllegalStateException("Falha no teste isolado de migração "+PHASE,ex);}
    }
    private MigrationSmoke(){}
}
