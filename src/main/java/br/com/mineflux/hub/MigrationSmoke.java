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
import java.util.Map;
import java.util.HashMap;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Isolated dedicated-server integration check; never activated by normal gameplay. */
public final class MigrationSmoke {
    private static final String PHASE=System.getenv("MINEFLUX_MIGRATION_SMOKE");
    private static final Path GUARD=Path.of("mineflux-migration-test.guard");
    private static final BlockPos SENTINEL=new BlockPos(124,120,124);
    public static void register(IEventBus bus){
        if(Boolean.getBoolean("mineflux.npcRepairSmoke"))ProgressionNpcRepairSmoke.register(bus);
        if(Boolean.getBoolean("mineflux.hubRecoverySmoke"))bus.addListener(HubRecoverySmoke::run);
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
    private static void checkCells(net.minecraft.server.level.ServerLevel level,List<Cell> cells,List<Cell> kept){
        Map<BlockPos,String> retained=new HashMap<>();
        for(Cell c:kept)retained.put(c.pos(),c.state());
        for(Cell c:cells){
            String actual=BuiltInRegistries.BLOCK.getKey(level.getBlockState(c.pos()).getBlock()).toString();
            String expected=id(retained.getOrDefault(c.pos(),c.state()));
            require(actual.equals(expected),"estado "+c.pos()+": "+actual+" != "+expected);
        }
    }
    private record Marker(String kind,BlockPos pos,String before,String state,String after){}
    private static List<Marker> protectedMarkers(int revision)throws Exception{
        var markers=new ArrayList<Marker>();
        var expected=new HashMap<>(Map.of("chest","minecraft:chest","addition","minecraft:diamond_block",
                "replaced","minecraft:emerald_block","deleted","minecraft:air"));
        if(revision==39)expected.put("axis","minecraft:ochre_froglight[axis=x]");
        var seenKinds=new java.util.HashSet<String>();
        var seenPositions=new java.util.HashSet<BlockPos>();seenPositions.add(SENTINEL);
        for(String line:Files.readAllLines(Path.of("migration-protected.tsv"))){
            var p=line.split("\t",7);
            require(p.length==7,"manifesto de sentinelas inválido");
            var pos=new BlockPos(Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]));
            require(p[5].equals(expected.get(p[0]))&&seenKinds.add(p[0])&&seenPositions.add(pos),"sentinela inválida/duplicada");
            if("axis".equals(p[0])){
                require(p[4].equals("minecraft:ochre_froglight") && id(p[4]).equals(id(p[5]))
                        && !HubManager.parse(p[4]).equals(HubManager.parse(p[5]))
                        && !id(p[6]).equals(id(p[5])),"eixo alterado sem conflito real no delta");
            }else require(!id(p[4]).equals(p[5])&&!id(p[6]).equals(p[5]),"sentinela não distingue perda");
            if("addition".equals(p[0]))require(id(p[4]).equals("minecraft:air"),"adição não é ar antigo");
            if("replaced".equals(p[0])||"deleted".equals(p[0]))
                require(!id(p[4]).equals("minecraft:air")&&!id(p[6]).equals("minecraft:air"),"edição não substitui sólido");
            markers.add(new Marker(p[0],pos,p[4],p[5],p[6]));
        }
        require(seenKinds.equals(expected.keySet()),"manifesto de sentinelas incompleto");
        return markers;
    }
    private static ItemStack chestStack(int slot){
        return switch(slot){
            case 0 -> new ItemStack(Items.DIAMOND,7);
            case 13 -> new ItemStack(Items.GOLD_INGOT,11);
            case 26 -> new ItemStack(Items.REDSTONE,64);
            default -> ItemStack.EMPTY;
        };
    }
    // Todas as origens exercitam baú, adição, substituição e remoção deliberadas.
    // A v39 → 40 só troca piso: adição do jogador sobre o piso fica fora do delta;
    // o baú, um bloco trocado, escavação e rotação de eixo ficam dentro dele.
    private static void seedProtected(net.minecraft.server.level.ServerLevel level,List<Cell> before,List<Marker> markers)throws Exception{
        var kept=new HashMap<BlockPos,String>();
        for(Cell c:before)if(level.getBlockEntity(c.pos())!=null)kept.put(c.pos(),c.state());
        for(Marker marker:markers){
            require(level.getBlockEntity(marker.pos())==null,"sentinela sobre entidade de bloco existente");
            require(level.getBlockState(marker.pos()).equals(HubManager.parse(marker.before())),"base divergente na sentinela "+marker.kind());
            level.setBlock(marker.pos(),HubManager.parse(marker.state()),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            if(marker.kind().equals("chest")){
                require(level.getBlockEntity(marker.pos()) instanceof Container,"baú de teste ausente");
                var chest=(Container)level.getBlockEntity(marker.pos());
                require(chest.getContainerSize()==27,"baú com tamanho inesperado");
                for(int slot=0;slot<27;slot++)chest.setItem(slot,chestStack(slot));
                chest.setChanged();
            }
            kept.put(marker.pos(),marker.state());
        }
        StringBuilder out=new StringBuilder();
        kept.forEach((p,state)->out.append(p.getX()).append('\t').append(p.getY()).append('\t').append(p.getZ()).append('\t').append(state).append('\n'));
        Files.writeString(Path.of("migration-kept.tsv"),out);
    }
    private static void checkProtected(net.minecraft.server.level.ServerLevel level,List<Marker> markers){
        require(level.getBlockState(SENTINEL).is(Blocks.DIAMOND_BLOCK),"sentinela externa alterada");
        // Não iterar apenas as células do delta: as marcas fora dele também devem persistir.
        for(Marker marker:markers){
            var state=level.getBlockState(marker.pos());
            require(state.equals(HubManager.parse(marker.state())),"sentinela "+marker.kind()+" alterada em "+marker.pos());
            if(marker.kind().equals("chest")){
                require(level.getBlockEntity(marker.pos()) instanceof Container,"entidade do baú perdido");
                var chest=(Container)level.getBlockEntity(marker.pos());
                require(chest.getContainerSize()==27,"tamanho do baú alterado");
                for(int slot=0;slot<27;slot++){
                    var actual=chest.getItem(slot);var expected=chestStack(slot);
                    require(expected.isEmpty()?actual.isEmpty():actual.is(expected.getItem())&&actual.getCount()==expected.getCount(),
                            "baú divergente no slot "+slot);
                }
            }
        }
    }
    /** Valida IDs e propriedades das oito salas no registro vivo, sem escrever na dimensão. */
    private static void checkMineStates(){
        var seen=new java.util.HashSet<String>();
        for(var mine:br.com.mineflux.core.MineLayout.Mine.values()){
            var roomStates=new java.util.TreeSet<String>();
            int[] writes={0};
            HubLayout.Sink validate=(x,y,z,state)->{
                writes[0]++;
                roomStates.add(state);
                if(seen.add(state)) HubManager.parse(state);
            };
            br.com.mineflux.core.MineLayout.buildRoom(mine,validate);
            br.com.mineflux.core.MineLayout.fillPit(mine,42L,validate);
            require(writes[0]>10000&&roomStates.size()>=25,"fixture de mina incompleta: "+mine);
            System.getLogger("MineFlux").log(System.Logger.Level.INFO,
                    "MINEFLUX_MINE_ROOM_OK "+mine+" "+writes[0]+" escritas; "+String.join(", ",roomStates));
        }
        require(seen.size()>=40,"paleta da mina não exercitada");
        System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_MINE_STATES_OK "+seen.size());
    }
    /** Exercita no codec NeoForge tanto o estado vivo da Veia como o recibo final. */
    private static void checkRoundWire(){
        var prices=br.com.mineflux.core.Economy.PRICES;
        var old=new br.com.mineflux.core.MiningRound("smoke",0,0,30_000,64,1,1,
                Map.of("minecraft:coal",2),-1,0,false,"",0);
        var costs=java.util.Collections.nCopies(br.com.mineflux.core.MineLayout.Mine.values().length,0L);
        var started=br.com.mineflux.core.StrataSample.STARTED;
        int complete=started;
        for(int depth:new int[]{0,4,8}){
            complete=br.com.mineflux.core.StrataSample.collect(complete,br.com.mineflux.core.MineLayout.FLOOR-depth,true,1,true);
        }
        require(br.com.mineflux.core.StrataSample.complete(complete),"fixture de estratos não concluiu as três faixas");
        for(int contract:new int[]{br.com.mineflux.core.StrataSample.NONE,started,complete}){
            for(int vein=0;vein<=br.com.mineflux.core.FerroUnstableVein.HUD_STABILIZED;vein++){
                boolean active=vein!=0;
                long bonus=!active && contract==complete?br.com.mineflux.core.FerroUnstableVein.BONUS:0;
                var snapshot=active?old:old.finish(19_000,prices,bonus);
                var sample=new br.com.mineflux.net.Network.MineState(snapshot,active?11:0,0,1,64,100,prices,
                        costs,"",0,0,0,true,contract,vein,active?1024:Integer.MIN_VALUE,vein>=2?3:-1,72,168);
                var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try{
                    br.com.mineflux.net.Network.MineState.CODEC.encode(buffer,sample);
                    var received=br.com.mineflux.net.Network.MineState.CODEC.decode(buffer);
                    require(buffer.readableBytes()==0 && received.strataSample()==contract && received.veinStatus()==vein
                            && received.round().exitBonus()==bonus && received.round().payout()==snapshot.payout()
                            && received.round().active()==active && received.secondsLeft()==(active?11:0)
                            && received.chamberX()==(active?1024:Integer.MIN_VALUE) && received.veinZone()==(vein>=2?3:-1)
                            && received.nextBag()==72 && received.upgradedBag()==168
                            && received.round().resources().equals(snapshot.resources())
                            && received.open(),"pacote de recibo não preservou coleta/veia/estratos: esperado "+contract+"/"+bonus
                                    +", recebido "+received.strataSample()+"/"+received.round().exitBonus());
                }finally{buffer.release();}
            }
        }
        System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_ROUND_WIRE_OK");
    }
    /** Usa o mesmo stream codec que o registrador envia ao cliente. */
    private static void checkPresetWire(){
        var ready=new br.com.mineflux.core.PresetComparison.Preview(1,
                br.com.mineflux.core.PresetComparison.Status.READY,br.com.mineflux.core.Arsenal.ModuleSet.EMPTY,
                java.util.List.of(new br.com.mineflux.core.PresetComparison.Delta(
                        br.com.mineflux.core.BuildComparison.Metric.SPEED,1.0,1.1,false)));
        var codec=net.minecraft.network.codec.ByteBufCodecs.fromCodec(br.com.mineflux.net.Curator.View.CODEC);
        for(var presets:java.util.List.of(java.util.List.<br.com.mineflux.core.PresetComparison.Preview>of(),java.util.List.of(ready))){
            var view=new br.com.mineflux.net.Curator.View(br.com.mineflux.core.CardAlbum.EMPTY,73,false,3,0,true,"",false,presets);
            var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                codec.encode(buffer,view);
                var received=codec.decode(buffer);
                require(buffer.readableBytes()==0 && received.equals(view),"prévia de build mudou no pacote do Curador");
            } finally { buffer.release(); }
        }
        var duplicate=new br.com.mineflux.net.Curator.View(br.com.mineflux.core.CardAlbum.EMPTY,
                73,false,3,0,true,"",false,java.util.List.of(ready,ready));
        require(br.com.mineflux.net.Curator.View.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,duplicate)
                .error().isPresent(),"prévia de build aceitou dois resultados para a mesma posição");
        System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_PRESET_WIRE_OK");
    }

    /** Lê o formato da 0.24 no codec NeoForge, sem usar ProfileStore nem um save pessoal. */
    private static void checkProfileCompatibility(){
        var fixture=new net.minecraft.nbt.CompoundTag();
        fixture.putLong("coins",73L);
        fixture.putBoolean("visited",true);
        fixture.putInt("tier",2);
        int crystalMask=1<<br.com.mineflux.core.MineLayout.Mine.CRYSTAL.ordinal();
        fixture.putInt("unlocked",crystalMask);
        var progression=new net.minecraft.nbt.CompoundTag();
        progression.putInt("level",7);
        progression.putLong("experience",93L);
        progression.putInt("skillPoints",3);
        progression.put("skills",new net.minecraft.nbt.CompoundTag());
        progression.put("upgrades",new net.minecraft.nbt.CompoundTag());
        fixture.put("progression",progression);
        var round=new net.minecraft.nbt.CompoundTag();
        round.putString("id","primeira-024");
        round.putInt("mine",0);
        round.putLong("startedAt",0L);
        round.putLong("endsAt",60_000L);
        round.putInt("capacity",128);
        round.putDouble("mineMultiplier",1.0);
        round.putDouble("equipmentMultiplier",1.0);
        var resources=new net.minecraft.nbt.CompoundTag();
        resources.putInt("minecraft:raw_iron",7);
        round.put("resources",resources);
        round.putInt("duration",30);
        round.putLong("payout",42L);
        round.putBoolean("sold",true);
        fixture.put("round",round);
        var codec=br.com.mineflux.player.Profile.CODEC;
        var ops=net.minecraft.nbt.NbtOps.INSTANCE;
        var profile=codec.parse(ops,fixture).getOrThrow();
        require(profile.coins()==73L&&profile.tier()==2&&profile.unlocked()==crystalMask
                &&profile.progression().level()==7&&profile.progression().experience()==93L
                &&profile.progression().skillPoints()==3,"saldo, desbloqueio ou progressão da 0.24 alterado");
        var receipt=profile.round();
        require(receipt.sold()&&!receipt.pending()&&receipt.id().equals("primeira-024")&&receipt.payout()==42L
                &&receipt.resources().equals(Map.of("minecraft:raw_iron",7)),"recibo liquidado da 0.24 alterado");
        var encoded=codec.encodeStart(ops,profile).getOrThrow();
        require(codec.parse(ops,encoded).getOrThrow().equals(profile),"perfil não preservado no ciclo NBT");
        System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_PROFILE_COMPAT_OK");
    }
    private static void started(ServerStartedEvent event){
        var server=event.getServer();
        try {
            require(server.isDedicatedServer()&&Files.isRegularFile(GUARD)&&Files.readString(GUARD).trim().equals("MINEFLUX_ISOLATED_TEST_ONLY"),"diretório não autorizado");
            var level=server.getLevel(HubManager.HUB);
            require(level!=null,"dimensão HUB ausente");
            var data=HubData.get(level);
            int previous=Integer.parseInt(Files.readString(Path.of("migration-baseline-version.txt")).trim());
            require(previous>=29&&previous<HubLayout.VERSION,"versão de teste inválida");
            require(Integer.toString(previous).equals(System.getenv("MINEFLUX_MIGRATION_BASE")),
                    "fixture não corresponde ao diretório de teste");
            var markers=protectedMarkers(previous);
            if("seed".equals(PHASE)){
                require(data.version()==0&&data.generation()==0,"save não está vazio");
                var baseline=read("migration-baseline.tsv");
                require(baseline.size()>10000,"fixture incompleta");
                HubManager.place(level,sink->{for(Cell c:baseline){var p=c.pos();sink.set(p.getX(),p.getY(),p.getZ(),c.state());}});
                data.markBuilt(previous);
                level.setBlock(SENTINEL,Blocks.DIAMOND_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS);
                checkCells(level,read("migration-before-check.tsv"),List.of());
                seedProtected(level,read("migration-before-check.tsv"),markers);
                checkProtected(level,markers);
            }else if("verify".equals(PHASE)){
                require(data.version()==previous&&data.generation()==1,"save v"+previous+" não persistiu");
                checkProtected(level,markers);
                checkCells(level,read("migration-before-check.tsv"),read("migration-kept.tsv"));
                net.minecraft.world.entity.Display.ItemDisplay stale=null, unrelated=null;
                if(previous==34){
                    var anchor=br.com.mineflux.core.NexusMaintenance.ANCHORS.stream()
                            .filter(a->a.kind()==br.com.mineflux.core.NexusMaintenance.Kind.ARCANA).findFirst().orElseThrow();
                    // Simula uma projeção antiga já carregada longe do novo pavilhão.
                    stale=new net.minecraft.world.entity.Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY,level);
                    stale.setPos(-60.5,68,-77.5);
                    stale.setUUID(anchor.uuid(data.generation()));
                    stale.addTag(anchor.tag());
                    stale.addTag("mineflux_nexus_arcana_display");
                    require(level.addFreshEntity(stale),"projeção antiga de teste não carregou");
                    unrelated=new net.minecraft.world.entity.Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY,level);
                    unrelated.setPos(-60.5,68,-76.5);
                    require(level.addFreshEntity(unrelated),"projeção sem marca do mod não carregou");
                }
                HubManager.ensureBuilt(server);
                if(previous==34){
                    require(stale.isRemoved()&&!unrelated.isRemoved(),"limpeza tocou o display errado durante a migração");
                    System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_MOVED_ANCHORS_OK");
                    checkMineStates();checkRoundWire();checkPresetWire();checkProfileCompatibility();
                }
                require(data.version()==HubLayout.VERSION&&data.generation()==2,"migração não atualizou versão/geração");
                checkCells(level,read("migration-after-check.tsv"),read("migration-kept.tsv"));
                checkProtected(level,markers);
            }else {
                require(data.version()==HubLayout.VERSION&&data.generation()==2,"versão migrada não persistiu");
                checkCells(level,read("migration-after-check.tsv"),read("migration-kept.tsv"));
                checkProtected(level,markers);
                require(HubManager.ensureBuilt(server)==level,"reabertura recusou mapa migrado");
                require(data.version()==HubLayout.VERSION&&data.generation()==2,"reabertura reconstruiu mapa atual");
                checkProtected(level,markers);
            }
            require(server.saveEverything(false,true,true),"servidor não salvou");
            Files.writeString(Path.of("migration-"+PHASE+".ok"),"OK "+PHASE+" layout="+data.version()+" generation="+data.generation()+"\n");
            System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_MIGRATION_PROTECTED_OK v"+previous+" "+PHASE);
            System.getLogger("MineFlux").log(System.Logger.Level.INFO,"MINEFLUX_MIGRATION_OK "+PHASE);
            server.halt(false);
        }catch(Exception ex){throw new IllegalStateException("Falha no teste isolado de migração "+PHASE,ex);}
    }
    private MigrationSmoke(){}
}
