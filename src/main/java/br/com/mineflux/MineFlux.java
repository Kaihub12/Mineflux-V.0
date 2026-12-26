package br.com.mineflux;

import br.com.mineflux.client.ClientSetup;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.hub.HubEvents;
import br.com.mineflux.mine.MineEvents;
import br.com.mineflux.net.Network;
import br.com.mineflux.registry.ModContent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import br.com.mineflux.mine.MiningConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@Mod(MineFlux.MODID)
public final class MineFlux {
    public static final String MODID = "mineflux";

    public MineFlux(IEventBus modBus, ModContainer container) {
        var source = MineFlux.class.getProtectionDomain().getCodeSource();
        var pkg = MineFlux.class.getPackage();
        String commit = "local-unverified";
        if (source != null) {
            try (var jar = new java.util.jar.JarFile(java.nio.file.Path.of(source.getLocation().toURI()).toFile())) {
                var manifest = jar.getManifest();
                if (manifest != null) commit = java.util.Objects.toString(manifest.getMainAttributes().getValue("MineFlux-Commit"), commit);
            } catch (Exception ignored) { /* Execução de desenvolvimento ou origem não convencional. */ }
        }
        System.getLogger("MineFlux").log(System.Logger.Level.INFO,
                "MineFlux version=" + pkg.getImplementationVersion() + " commit=" + commit + " source=" + (source == null ? "unknown" : source.getLocation()));
        ModContent.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, MiningConfig.SPEC);
        modBus.addListener(Network::register);
        modBus.addListener(br.com.mineflux.player.ProfileAdmission::register);
        modBus.addListener((EntityAttributeCreationEvent e) ->
                e.put(ModContent.HUB_NPC.get(), HubNpc.createMobAttributes().build()));
        modBus.addListener((EntityAttributeCreationEvent e) ->
                e.put(ModContent.GUARDIAN.get(),Mob.createMobAttributes().build()));
        HubEvents.register(NeoForge.EVENT_BUS);
        // QA-only explicit staging; production does not register command or switch generation.
        if(Boolean.getBoolean("mineflux.nexus42.staging.qa"))
            br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.register(NeoForge.EVENT_BUS);
        br.com.mineflux.hub.MigrationSmoke.register(NeoForge.EVENT_BUS);
        MineEvents.register(NeoForge.EVENT_BUS);
        br.com.mineflux.sanctuary.SanctuaryWorld.register(NeoForge.EVENT_BUS);
        br.com.mineflux.sanctuary.SanctuaryService.register(NeoForge.EVENT_BUS);
        br.com.mineflux.guardian.GuardianService.register(NeoForge.EVENT_BUS);
        br.com.mineflux.trial.world.TrialWorld.register(NeoForge.EVENT_BUS);
        br.com.mineflux.trial.TrialService.register(NeoForge.EVENT_BUS);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            container.registerConfig(ModConfig.Type.CLIENT, br.com.mineflux.client.ImpactEffects.SPEC);
            ClientSetup.init(modBus);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
