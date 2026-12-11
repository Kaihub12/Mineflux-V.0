package br.com.mineflux.hub;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ModContent;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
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

    public static ServerLevel ensureBuilt(MinecraftServer server) {
        ServerLevel level = server.getLevel(HUB);
        if (level == null) throw new IllegalStateException("Dimensão mineflux:hub não carregada");
        HubData data = HubData.get(level);
        if (data.version() != HubLayout.VERSION) {
            if (data.version() > HubLayout.VERSION) throw new IllegalStateException("Nexus de versão posterior; restaure a versão correta do mod.");
            build(level, data.version());
            data.markBuilt(HubLayout.VERSION);
            spawnNpcs(level, data.generation());
        }
        if (!data.gearDisplaysMounted()) {
            spawnGearDisplays(level);
            data.markGearDisplaysMounted();
        }
        if (!data.portalDisplaysMounted()) {
            spawnPortalDisplays(level);
            data.markPortalDisplaysMounted();
        }
        return level;
    }

    private static void build(ServerLevel level, int previous) {
        place(level, sink -> { if(previous>0&&previous<11) HubLayout.clearLegacy(sink); if(previous==11) HubLayout.clearProvisionalDistricts(sink); if(previous==11||previous==12) HubLayout.clearProvisionalEvolution(sink); HubLayout.build(sink); });
    }

    /** Coloca no mundo um desenho produzido pelo núcleo (HUB ou minas). */
    public static void place(ServerLevel level, Consumer<HubLayout.Sink> layout) {
        Map<String, BlockState> parsed = new HashMap<>();
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        layout.accept((x, y, z, text) -> plan.put(new BlockPos(x, y, z), parsed.computeIfAbsent(text, HubManager::parse)));
        // 1ª passada sem atualizar vizinhos; 2ª conecta grades e blocos semelhantes.
        plan.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        plan.forEach((pos, state) -> {
            if (state.isAir()) return;
            BlockState shaped = Block.updateFromNeighbourShapes(state, level, pos);
            if (shaped != state && !shaped.isAir()) {
                level.setBlock(pos, shaped, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
    }

    private static BlockState parse(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), text, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Bloco inválido no HubLayout: " + text, e);
        }
    }

    private static void spawnNpcs(ServerLevel level, int generation) {
        // Reconstruções do HUB removem entidades salvas da geração anterior antes do respawn.
        AABB hubBounds = new AABB(-HubLayout.HALF - 8, level.getMinBuildHeight(), -HubLayout.HALF - 8,
                HubLayout.HALF + 8, level.getMaxBuildHeight(), HubLayout.HALF + 8);
        for (HubNpc old : level.getEntitiesOfClass(HubNpc.class, hubBounds)) old.discard();
        for (HubLayout.Role role : HubLayout.Role.values()) {
            HubNpc npc = ModContent.HUB_NPC.get().create(level);
            if (npc == null) continue;
            npc.configure(role, generation);
            level.addFreshEntity(npc);
        }
    }

    private static void spawnGearDisplays(ServerLevel level) {
        AABB bounds=new AABB(-HubLayout.HALF-8,level.getMinBuildHeight(),-HubLayout.HALF-8,
                HubLayout.HALF+8,level.getMaxBuildHeight(),HubLayout.HALF+8);
        for(ItemFrame old:level.getEntitiesOfClass(ItemFrame.class,bounds))
            if(old.getTags().contains("mineflux_nexus_gear_display"))old.discard();
        for(HubLayout.GearDisplay point:HubLayout.gearDisplays()){
            ItemFrame display=new ItemFrame(level,new BlockPos(point.x(),point.y(),point.z()),Direction.EAST);
            display.setItem(new ItemStack(ModContent.gearItem(point.gear())),false);
            display.addTag("mineflux_wall_mounted");
            display.setInvulnerable(true);display.addTag("mineflux_nexus_gear_display");
            level.addFreshEntity(display);
        }
    }

    private static void spawnPortalDisplays(ServerLevel level) {
        AABB bounds = new AABB(-HubLayout.HALF - 8, level.getMinBuildHeight(), -HubLayout.HALF - 8,
                HubLayout.HALF + 8, level.getMaxBuildHeight(), HubLayout.HALF + 8);
        for (Display.ItemDisplay old : level.getEntitiesOfClass(Display.ItemDisplay.class, bounds))
            if (old.getTags().contains("mineflux_nexus_portal_display")) old.discard();
        for (MineLayout.Mine mine : MineLayout.Mine.values()) {
            int[] center = MineLayout.portalCenter(mine);
            int planeZ = MineLayout.portalPlaneZ(mine);
            ItemStack stack = new ItemStack(ModContent.PORTAL_PROJECTION.get());
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                    new net.minecraft.world.item.component.CustomModelData(mine.ordinal() + 1));
            Display.ItemDisplay display = new Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY, level);
            CompoundTag style = new CompoundTag();
            style.putString("item_display", "fixed");
            style.putFloat("view_range", 2.0F);
            CompoundTag brightness = new CompoundTag();
            brightness.putInt("sky",15);brightness.putInt("block",15);style.put("brightness",brightness);
            var transform = new com.mojang.math.Transformation(null,null,new org.joml.Vector3f(8.2F,12.2F,0.9F),null);
            style.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,transform).getOrThrow());
            style.put("item", stack.save(level.registryAccess()));
            display.load(style);
            display.addTag("mineflux_nexus_portal_display");
            display.setInvulnerable(true);
            display.setPos(center[0] + .5, HubLayout.FLOOR + 7.1, planeZ + .5);
            if (center[1] > 0) display.setYRot(180f);
            level.addFreshEntity(display);
        }
    }

    public static boolean inHub(ServerPlayer player) {
        return player.level().dimension() == HUB;
    }

    public static void travel(ServerPlayer player, HubLayout.Sector sector) {
        ServerLevel hub = ensureBuilt(player.server);
        rememberReturn(player);
        HubLayout.Point p = sector.pos;
        player.stopRiding();
        player.teleportTo(hub, p.x() + 0.5, p.y(), p.z() + 0.5, p.yaw(), 0);
        player.resetFallDistance();
    }

    /** Guarda a posição de origem apenas ao vir de fora do MineFlux. */
    public static void rememberReturn(ServerPlayer player) {
        if (inHub(player) || MineManager.inMines(player)) return;
        Profile.save(player, Profile.of(player).withReturn(
                player.level().dimension().location().toString(), player.getX(), player.getY(), player.getZ()));
    }

    /** Volta para onde o jogador estava antes de entrar no HUB. */
    public static void leave(ServerPlayer player) {
        if (!inHub(player)) return;
        Profile profile = Profile.of(player);
        ResourceLocation id = ResourceLocation.tryParse(profile.returnDimension());
        ServerLevel target = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        boolean hasReturn = target != null && target.dimension() != HUB
                && (profile.returnX() != 0 || profile.returnY() != 0 || profile.returnZ() != 0);
        if (hasReturn) {
            player.teleportTo(target, profile.returnX(), profile.returnY(), profile.returnZ(), player.getYRot(), 0);
        } else {
            ServerLevel overworld = player.server.overworld();
            BlockPos spawn = overworld.getSharedSpawnPos();
            player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0);
        }
        player.resetFallDistance();
    }

    private HubManager() {}
}

