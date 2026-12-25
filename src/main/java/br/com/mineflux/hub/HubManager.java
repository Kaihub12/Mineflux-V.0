package br.com.mineflux.hub;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusLayoutPolicy;
import br.com.mineflux.core.NexusGallery41;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.NexusMaintenance;
import br.com.mineflux.core.NexusSnapshots;
import br.com.mineflux.core.ProgressionNpcRepair;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ModContent;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.List;
import net.minecraft.world.entity.Entity;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.Display;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/** Geração do mapa e viagens. Somente servidor. */
public final class HubManager {
    public static final ResourceKey<Level> HUB = ResourceKey.create(Registries.DIMENSION, MineFlux.id("hub"));

    /** Returns null when a missing/unsupported baseline makes rebuilding unsafe. Never edits a held world. */
    @javax.annotation.Nullable
    public static ServerLevel ensureBuilt(MinecraftServer server) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(server))return null;
        ServerLevel level = server.getLevel(HUB);
        if (level == null) return null;
        HubData data = HubData.get(level);
        if(!HubRecovery.mayBuild(level,data))return null;
        int origin=data.version();
        // HubRecovery returned false above unless disk AND live dimension prove a new origin.
        int target=NexusLayoutPolicy.target(origin,origin==0);
        if (origin != target) {
            try(var write=LegacyMaintenanceFence.beginWrite(server)){
                build(level, origin,target);
                LegacyMaintenanceFence.requireOpen(server);
                data.markBuilt(target);
                // Alguns chunks antigos carregam durante a colocação, antes de a geração avançar.
                // Não dependa da distância às novas âncoras para retirar projeções e NPCs antigos.
                List<Entity> obsolete=new java.util.ArrayList<>();
                for(Entity entity:level.getAllEntities())if(managed(entity)&&!validManaged(level,entity))obsolete.add(entity);
                LegacyMaintenanceFence.requireOpen(server);
                obsolete.forEach(Entity::discard);
            }
        }
        // Serviços são reconciliados perto dos jogadores, após o carregamento dos chunks.
        // Flags históricas permanecem no save, mas não impedem reparar entidades ausentes.
        return level;
    }

    private static void build(ServerLevel level, int previous,int target) {
        if(level.dimension()!=HUB)throw new IllegalStateException("A migração do Nexus só pode escrever no HUB.");
        if(previous==0 && target==NexusLayoutPolicy.GALLERY){
            place(level,NexusGallery41::build);
            // Signs are filled only once on the new layout; never touch existing player block entities.
            for(var label:NexusGallery41.labels()){
                var pos=new BlockPos(label.x(),label.y(),label.z());
                if(!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign))
                    throw new IllegalStateException("Missing gallery plaque at "+pos);
                var text=sign.getFrontText().setMessage(1,net.minecraft.network.chat.Component.translatable(label.translation()));
                LegacyMaintenanceFence.requireOpen(level.getServer());
                sign.setText(text,true);sign.setWaxed(true);sign.setChanged();
            }
            return;
        }
        if(previous<29 || previous>=NexusLayoutPolicy.COMPAT || target!=NexusLayoutPolicy.COMPAT)
            throw new IllegalStateException("Layout sem retrato: escrita proibida");
        Map<String,BlockState> oldStates=new HashMap<>();
        place(level,sink->NexusSnapshots.changes(previous,HubLayout::build,(x,y,z,oldText,newText)->{
            var pos=new BlockPos(x,y,z);
            if(level.getBlockEntity(pos)!=null)return; // baús, sinais, conteúdo e dados adicionados nunca são destruídos
            var current=level.getBlockState(pos);
            var old=oldStates.computeIfAbsent(oldText,HubManager::parse);
            if(current.getBlock()!=old.getBlock())return;
            if(current.equals(old)||current.equals(Block.updateFromNeighbourShapes(old,level,pos)))
                sink.set(x,y,z,newText);
        }));
    }

    /** Coloca no mundo um desenho produzido pelo núcleo (HUB ou minas). */
    public static void place(ServerLevel level, Consumer<HubLayout.Sink> layout) {
        br.com.mineflux.hub.LegacyMaintenanceFence.requireOpen(level.getServer());
        Map<String, BlockState> parsed = new HashMap<>();
        Map<Long,Map<BlockPos,BlockState>> chunks=new TreeMap<>();
        // Valida todos os estados antes da primeira escrita; última escrita por coordenada vence.
        layout.accept((x,y,z,text)->{
            long key=((long)(x>>4)<<32)|((z>>4)&0xffffffffL);
            chunks.computeIfAbsent(key,k->new LinkedHashMap<>()).put(new BlockPos(x,y,z),parsed.computeIfAbsent(text,HubManager::parse));
        });
        br.com.mineflux.hub.LegacyMaintenanceFence.requireOpen(level.getServer()); // Caller Consumer may have re-entered maintenance.
        try(var write=LegacyMaintenanceFence.beginWrite(level.getServer())){
            long started=System.nanoTime();int writes=0,skipped=0;
            for(var chunk:chunks.values())for(var e:chunk.entrySet()){
                var pos=e.getKey();var state=e.getValue();
                if(level.getBlockState(pos).equals(state)){skipped++;continue;}
                br.com.mineflux.hub.LegacyMaintenanceFence.requireOpen(level.getServer());
                level.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);writes++;
            }
            // Mantém uma segunda passada global: fronteiras entre chunks já existem.
            for(var chunk:chunks.values())for(var e:chunk.entrySet()){
                var pos=e.getKey();var state=e.getValue();if(state.isAir())continue;
                BlockState shaped=Block.updateFromNeighbourShapes(state,level,pos);
                if(!shaped.isAir()&&!level.getBlockState(pos).equals(shaped)){
                    br.com.mineflux.hub.LegacyMaintenanceFence.requireOpen(level.getServer());
                    level.setBlock(pos,shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);writes++;
                }
            }
            if(level.dimension()==HUB)com.mojang.logging.LogUtils.getLogger().info("MineFlux HUB: {} chunks, {} escritas, {} blocos inalterados, {} ms",chunks.size(),writes,skipped,(System.nanoTime()-started)/1_000_000);
        }
    }

    static BlockState parse(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), text, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Bloco inválido no HubLayout: " + text, e);
        }
    }

    /** Apenas entidades do mod; UUID por geração + âncora, inclusive após recarregar chunks. */
    static boolean managed(Entity e){
        return e instanceof HubNpc||e.getTags().contains("mineflux_nexus_gear_display")||e.getTags().contains("mineflux_nexus_portal_display")||e.getTags().contains("mineflux_nexus_arcana_display")||e.getTags().contains("mineflux_nexus_service_sign");
    }

    static boolean validManaged(ServerLevel level,Entity e){
        int generation=HubData.get(level).generation();
        for(var a:NexusMaintenance.ANCHORS)if(e.getTags().contains(a.tag())&&e.getUUID().equals(a.uuid(generation))){
            return switch(a.kind()){
                case NPC -> e instanceof HubNpc npc&&npc.role().ordinal()==a.index();
                case GEAR -> e instanceof ItemFrame&&e.getTags().contains("mineflux_nexus_gear_display")&&e.getTags().contains("mineflux_wall_mounted");
                case PORTAL -> e instanceof Display.ItemDisplay&&e.getTags().contains("mineflux_nexus_portal_display");
                case ARCANA -> e instanceof Display.ItemDisplay&&e.getTags().contains("mineflux_nexus_arcana_display");
                case SIGN -> e instanceof Display.TextDisplay&&e.getTags().contains("mineflux_nexus_service_sign");
            };
        }
        return false;
    }

    static void reconcile(ServerPlayer player){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        ServerLevel level=player.serverLevel();if(level.dimension()!=HUB)return;
        HubData data=HubData.get(level);if(!isCurrentHub(level))return;
        for(var a:NexusMaintenance.ANCHORS){
            double dx=player.getX()-a.x(),dz=player.getZ()-a.z();
            if(dx*dx+dz*dz>32*32||!level.hasChunkAt(new BlockPos(a.x(),a.y(),a.z())))continue;
            if(a.kind()==NexusMaintenance.Kind.NPC && a.index()==HubLayout.Role.PROGRESSION.ordinal()){
                reconcileProgressionNpc(level,a,data.generation());
                continue;
            }
            Entity existing=level.getEntity(a.uuid(data.generation()));
            if(existing!=null&&!existing.isRemoved()&&validManaged(level,existing))continue;
            if(existing!=null)existing.discard();
            var bounds=new AABB(a.x()-1,a.y()-1,a.z()-1,a.x()+2,a.y()+2,a.z()+2);
            for(Entity old:level.getEntitiesOfClass(Entity.class,bounds))
                if(managed(old)&&!validManaged(level,old))old.discard();
            Entity e=createAnchor(level,a,data.generation());if(e==null)continue;
            e.addTag(a.tag());e.setUUID(a.uuid(data.generation()));
            level.addFreshEntity(e);
        }
    }

    /** Repairs this persisted NPC in place; never invalidates its current UUID or generation. */
    private static void reconcileProgressionNpc(ServerLevel level,NexusMaintenance.Anchor anchor,int generation) {
        var point=HubLayout.Role.PROGRESSION.pos;
        var target=new BlockPos(point.x(),point.y(),point.z());
        var legacy=ProgressionNpcRepair.LEGACY;
        var old=new BlockPos(legacy.x(),legacy.y(),legacy.z());
        boolean targetReady=readyNpcChunk(level,target);
        if(!targetReady)return;
        boolean legacyReady=readyNpcChunk(level,old);
        var uuid=anchor.uuid(generation);
        Entity found=level.getEntity(uuid);
        HubNpc npc=found instanceof HubNpc n?n:null;
        if(found==null && legacyReady) {
            npc=ModContent.HUB_NPC.get().create(level);
            if(npc==null)return;
        }
        var candidate=npc;
        boolean identity=found!=null && npc!=null && npc.isAlive() && !npc.isRemoved()
                && validManaged(level,npc) && npc.belongsToGeneration(generation);
        var action=ProgressionNpcRepair.decide(targetReady,legacyReady,found!=null,identity,
                identity && ProgressionNpcRepair.atAnchor(point,npc.getX(),npc.getY(),npc.getZ()),
                ()->candidate!=null && !candidate.isPassenger() && !candidate.isVehicle()
                    && safeNpcDestination(level,candidate,target));
        switch(action){
            case MOVE -> {
                candidate.moveTo(point.x()+.5,point.y(),point.z()+.5,point.yaw(),0);
                candidate.setYBodyRot(point.yaw());
                candidate.setYHeadRot(point.yaw());
                candidate.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                candidate.resetFallDistance();
            }
            case SPAWN -> {
                // The entity lookup is still on the server thread and neither known source is pending.
                candidate.configure(HubLayout.Role.PROGRESSION,generation);
                candidate.addTag(anchor.tag());
                candidate.setUUID(uuid);
                level.addFreshEntity(candidate);
            }
            default -> { /* Unsafe, occupied, unloaded or wrong identity: leave everything intact. */ }
        }
    }

    private static boolean readyNpcChunk(ServerLevel level,BlockPos pos) {
        long key=net.minecraft.world.level.ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4);
        return level.hasChunkAt(pos) && level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(key);
    }

    /** Only inspect loaded, generated positions; do not evict players, blocks or other NPCs. */
    private static boolean safeNpcDestination(ServerLevel level,HubNpc npc,BlockPos feet) {
        var floorPos=feet.below();
        var head=feet.above();
        if(!level.isInWorldBounds(floorPos)||!level.isInWorldBounds(head))return false;
        var floor=level.getBlockState(floorPos);
        if(!floor.isFaceSturdy(level,floorPos,Direction.UP) || !floor.getFluidState().isEmpty()
                || floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                || floor.is(net.minecraft.world.level.block.Blocks.CACTUS)
                || floor.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                || floor.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE))return false;
        var lower=level.getBlockState(feet);var upper=level.getBlockState(head);
        if(!lower.isAir()||!upper.isAir()||!lower.getFluidState().isEmpty()||!upper.getFluidState().isEmpty())return false;
        var body=npc.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(feet.getBottomCenter());
        if(body.minX<feet.getX() || body.maxX>feet.getX()+1 || body.minZ<feet.getZ()
                || body.maxZ>feet.getZ()+1 || body.maxY>feet.getY()+2)return false;
        var border=level.getWorldBorder();
        if(body.minX<border.getMinX() || body.maxX>border.getMaxX() || body.minZ<border.getMinZ()
                || body.maxZ>border.getMaxZ() || body.maxY>level.getMaxBuildHeight() || !level.noCollision(npc,body))return false;
        return level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,body,
                e->e!=npc && e.isAlive() && !e.isSpectator()).isEmpty();
    }

    private static Entity createAnchor(ServerLevel level,NexusMaintenance.Anchor a,int generation){
        switch(a.kind()){
            case NPC -> {
                HubNpc npc=ModContent.HUB_NPC.get().create(level);if(npc==null)return null;
                npc.configure(HubLayout.Role.byId(a.index()),generation);return npc;
            }
            case GEAR -> {
                ItemFrame d=new ItemFrame(level,new BlockPos(a.x(),a.y(),a.z()),Direction.EAST);
                d.setItem(new ItemStack(ModContent.gearItem(br.com.mineflux.core.Gear.values()[a.index()])),false);
                d.addTag("mineflux_wall_mounted");d.addTag("mineflux_nexus_gear_display");d.setInvulnerable(true);return d;
            }
            case PORTAL -> {
                MineLayout.Mine mine=MineLayout.Mine.byId(a.index());
                ItemStack stack=new ItemStack(ModContent.PORTAL_PROJECTION.get());
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(mine.ordinal()+1));
                Display.ItemDisplay d=new Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY,level);
                CompoundTag style=new CompoundTag(),brightness=new CompoundTag();
                style.putString("item_display","fixed");style.putFloat("view_range",2.0F);
                brightness.putInt("sky",15);brightness.putInt("block",15);style.put("brightness",brightness);
                var transform=new com.mojang.math.Transformation(null,null,new org.joml.Vector3f(8.2F,12.2F,3.0F),null);
                style.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,transform).getOrThrow());
                style.put("item",stack.save(level.registryAccess()));d.load(style);
                d.addTag("mineflux_nexus_portal_display");d.setInvulnerable(true);
                d.setCustomName(net.minecraft.network.chat.Component.translatable("mine.mineflux."+br.com.mineflux.core.MineTheme.of(mine).key));
                d.setCustomNameVisible(true);
                d.setPos(a.x()+.5,HubLayout.FLOOR+7.1,a.z()+.5);
                if(MineLayout.portalCenter(mine)[1]>0)d.setYRot(180f);return d;
            }
            case ARCANA -> {
                var card=br.com.mineflux.core.FluxCard.values()[a.index()];
                var exhibit=br.com.mineflux.core.ArcanaPavilion.EXHIBITS.get(card.arcanaNumber());
                var stack=new ItemStack(ModContent.CARD_PROJECTION.get());
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(card.ordinal()+1));
                var d=new Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY,level);
                CompoundTag style=new CompoundTag(),brightness=new CompoundTag();
                style.putString("item_display","fixed");style.putFloat("view_range",.8F);
                brightness.putInt("sky",15);brightness.putInt("block",15);style.put("brightness",brightness);
                var transform=new com.mojang.math.Transformation(null,null,new org.joml.Vector3f(2.2F,2.6F,.12F),null);
                style.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,transform).getOrThrow());
                style.put("item",stack.save(level.registryAccess()));d.load(style);
                d.setPos(a.x()+.5,a.y()+.5,a.z()+.5+exhibit.side()*.62);
                d.setYRot(exhibit.side()>0?0f:180f);
                d.setCustomName(net.minecraft.network.chat.Component.literal(card.numeral+" · ")
                        .append(net.minecraft.network.chat.Component.translatable("gui.mineflux.arcana.name."+card.id()))
                        .append(" · ").append(net.minecraft.network.chat.Component.translatable("gui.mineflux.arcana.rarity."+card.rarity)));
                d.addTag("mineflux_nexus_arcana_display");d.setInvulnerable(true);return d;
            }
            case SIGN -> {
                var station=br.com.mineflux.core.NexusStations.byIndex(a.index());
                if(station==null)return null;
                var d=new Display.TextDisplay(net.minecraft.world.entity.EntityType.TEXT_DISPLAY,level);
                var style=new CompoundTag();
                var text=net.minecraft.network.chat.Component.translatable(station.key());
                style.putString("text",net.minecraft.network.chat.Component.Serializer.toJson(text,level.registryAccess()));
                style.putString("billboard","center");style.putInt("background",0xC0181526);
                style.putFloat("view_range",.8F);style.putBoolean("shadow",true);style.putInt("line_width",180);
                var transform=new com.mojang.math.Transformation(null,null,new org.joml.Vector3f(1.2F),null);
                style.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,transform).getOrThrow());
                d.load(style);d.setPos(a.x()+.5,a.y()+.15,a.z()+.5);
                d.addTag("mineflux_nexus_service_sign");d.setInvulnerable(true);return d;
            }
        }
        throw new IllegalStateException("Tipo de âncora inválido");
    }

    public static boolean inHub(ServerPlayer player) {
        return isCurrentHub(player.serverLevel());
    }

    public static boolean isCurrentHub(ServerLevel level) { return HubRecovery.current(level); }
    private static final Map<ServerPlayer,Integer> lastHoldNotice = new java.util.WeakHashMap<>();
    static void heldTravel(ServerPlayer player){
        if(player.level().dimension()==HUB || MineManager.inMines(player)) externalReturn(player,true);
        Integer last=lastHoldNotice.get(player);
        if(last==null || player.tickCount < last || player.tickCount-last>=200){
            lastHoldNotice.put(player,player.tickCount);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("msg.mineflux.hub_recovery_hold"));
        }
    }

    public static void travel(ServerPlayer player, HubLayout.Sector sector) {
        travelTo(player,sector.pos);
    }

    /** A saída da mina encara a via de carga; o atalho da Galeria mantém sua câmera de entrada. */
    public static void returnFromMine(ServerPlayer player) {
        travelTo(player,br.com.mineflux.core.NexusNavigation.MINE_RETURN);
    }

    private static void travelTo(ServerPlayer player,HubLayout.Point p) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        ServerLevel hub = ensureBuilt(player.server);
        if(hub==null){heldTravel(player);return;}
        rememberReturn(player);
        player.stopRiding();
        player.teleportTo(hub, p.x() + 0.5, p.y(), p.z() + 0.5, p.yaw(), 0);
        player.resetFallDistance();
    }

    /** Guarda a posição de origem apenas ao vir de fora do MineFlux. */
    public static void rememberReturn(ServerPlayer player) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (player.level().dimension()==HUB || MineManager.inMines(player) || br.com.mineflux.trial.TrialService.protectedActivity(player)) return;
        Profile.save(player, Profile.of(player).withReturn(
                player.level().dimension().location().toString(), player.getX(), player.getY(), player.getZ()));
    }

    /** Volta para onde o jogador estava antes de entrar no HUB. */
    public static void leave(ServerPlayer player) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if (player.level().dimension()!=HUB) return;
        externalReturn(player,false);
    }
    /** Does not call ensureBuilt, cannot send a stranded player back to a protected dimension. */
    private static void externalReturn(ServerPlayer player, boolean recovering) {
        player.stopRiding();
        Profile profile = Profile.of(player);
        ResourceLocation id = ResourceLocation.tryParse(profile.returnDimension());
        ServerLevel target = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        boolean hasReturn = target != null && target.dimension() != HUB && target.dimension()!=MineManager.MINES && !br.com.mineflux.trial.TrialService.protectedActivity(target.dimension())
                && Double.isFinite(profile.returnX()) && Double.isFinite(profile.returnY()) && Double.isFinite(profile.returnZ())
                && (profile.returnX() != 0 || profile.returnY() != 0 || profile.returnZ() != 0);
        if(hasReturn && recovering) {
            BlockPos feet=BlockPos.containing(profile.returnX(),profile.returnY(),profile.returnZ());
            hasReturn=target.isInWorldBounds(feet) && target.getWorldBorder().isWithinBounds(feet)
                    && target.getBlockState(feet).getFluidState().isEmpty()
                    && !target.getBlockState(feet.below()).getCollisionShape(target,feet.below()).isEmpty()
                    && target.noCollision(new AABB(profile.returnX()-.3,profile.returnY(),profile.returnZ()-.3,
                            profile.returnX()+.3,profile.returnY()+1.8,profile.returnZ()+.3));
        }
        if (hasReturn) {
            player.teleportTo(target, profile.returnX(), profile.returnY(), profile.returnZ(), player.getYRot(), 0);
        } else {
            ServerLevel overworld = player.server.overworld();
            BlockPos spawn = overworld.getSharedSpawnPos();
            if(recovering)spawn=player.adjustSpawnLocation(overworld,spawn); // vanilla, without consuming a respawn anchor
            player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0);
        }
        player.resetFallDistance();
    }

    private HubManager() {}
}

