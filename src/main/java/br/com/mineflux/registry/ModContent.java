package br.com.mineflux.registry;

import br.com.mineflux.MineFlux;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.item.ServicePickaxe;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.NexusLore;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import br.com.mineflux.player.Profile;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MineFlux.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MineFlux.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MineFlux.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MineFlux.MODID);

    private static final List<DeferredBlock<Block>> HUB_BLOCKS = new ArrayList<>();

    private static final Map<NexusLore.Site, DeferredBlock<Block>> SEALS = new HashMap<>();

    public static boolean isSeal(NexusLore.Site site, Block block) {
        return SEALS.get(site).get()==block;
    }

    static {
        block("steel_floor", 0);
        block("steel_casing", 0);
        block("hazard_stripe", 0);
        block("flux_panel", 14);
        block("flux_core", 15);
        block("flux_steel_block", 0);
        block("flux_steel_tiles", 0);
        block("flux_dark_bricks", 0);
        block("flux_dark_panels", 0);
        block("flux_beam", 0);
        block("flux_reinforced_frame", 0);
        block("flux_machine_casing", 0);
        block("flux_gear_block", 0);
        block("flux_pipe", 0);
        block("flux_conduit", 7);
        block("flux_hazard_panel", 0);
        block("flux_core_block", 12);
        block("flux_core_glass", 0);
        block("flux_arcane_lamp", 15);
        block("flux_rune_tile", 3);
        for(var site:NexusLore.SITES) SEALS.put(site, block(site.block(), 3));
        block("flux_prism_block", 5);
        block("flux_crystal_cluster", 5);
        block("flux_reactor_shell", 0);
        block("flux_library_panel", 0);
        block("flux_market_trim", 0);
        block("flux_sanctuary_trim", 0);
        block("flux_garden_stone", 0);
        for(String id:br.com.mineflux.core.NexusDevices.IDS) {
            var props=BlockBehaviour.Properties.of().strength(4F,12F).sound(SoundType.METAL).noOcclusion();
            boolean mobile=br.com.mineflux.core.NexusDevices.moving(id);
            DeferredBlock<Block> device=BLOCKS.register(id,()->mobile?new ServiceBlock(props):new Block(props));
            ITEMS.registerSimpleBlockItem(device);
            HUB_BLOCKS.add(device);
        }
    }

    public static final Supplier<EntityType<br.com.mineflux.guardian.GuardianEntity>> GUARDIAN = ENTITIES.register("guardian",
            () -> EntityType.Builder.<br.com.mineflux.guardian.GuardianEntity>of(br.com.mineflux.guardian.GuardianEntity::new, MobCategory.MISC)
                    .sized(.9F,2.6F).noSave().noSummon().clientTrackingRange(8).updateInterval(2).build("guardian"));

    public static final Supplier<EntityType<HubNpc>> HUB_NPC = ENTITIES.register("hub_npc",
            () -> EntityType.Builder.<HubNpc>of(HubNpc::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build("hub_npc"));

    public static final Supplier<AttachmentType<Profile>> PROFILE = ATTACHMENTS.register("profile",
            () -> AttachmentType.builder(() -> Profile.EMPTY).serialize(Profile.CODEC).copyOnDeath().build());

    public static final Supplier<ServicePickaxe> SERVICE_PICKAXE = ITEMS.register("service_pickaxe", ServicePickaxe::new);

    public static final Supplier<net.minecraft.world.item.Item> CARD_PROJECTION = ITEMS.registerSimpleItem("card_projection");
    public static final Supplier<net.minecraft.world.item.Item> PORTAL_PROJECTION = ITEMS.registerSimpleItem("portal_projection");
    public static final Supplier<net.minecraft.world.item.Item> FRAGMENT_PROJECTION = ITEMS.registerSimpleItem("fragment_projection");
    public static final Supplier<net.minecraft.world.item.Item> GAUNTLET = ITEMS.registerSimpleItem("infinity_gauntlet");

    private static final Map<Gear, Supplier<EvolvingTool>> GEAR = new EnumMap<>(Gear.class);
    static {
        for (Gear gear : Gear.values()) {
            GEAR.put(gear, ITEMS.register(gear.id, () -> new EvolvingTool(gear)));
        }
    }

    public static EvolvingTool gearItem(Gear gear) { return GEAR.get(gear).get(); }

    private static DeferredBlock<Block> block(String name, int light) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .strength(4.0F, 12.0F).sound(SoundType.METAL).lightLevel(state -> light);
        if (name.equals("flux_core_glass")) props.noOcclusion();
        DeferredBlock<Block> block = name.equals("flux_core_glass")
                ? BLOCKS.register(name, () -> new net.minecraft.world.level.block.TransparentBlock(props))
                : BLOCKS.registerSimpleBlock(name, props);
        ITEMS.registerSimpleBlockItem(block);
        HUB_BLOCKS.add(block);
        return block;
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) HUB_BLOCKS.forEach(b -> e.accept(b.get()));
        });
    }

    private ModContent() {}
}
