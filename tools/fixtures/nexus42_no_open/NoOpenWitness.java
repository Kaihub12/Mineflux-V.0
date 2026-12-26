package br.com.mineflux.noopenqa;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Registry/constructor lifecycle witness ONLY. Not part of the shipping mod. */
public final class NoOpenWitness {
    private static final Set<String> EXPECT = Set.of("minecraft:overworld","minecraft:the_nether",
            "minecraft:the_end","mineflux:nexus_v2","mineflux:mines_v2","mineflux:sanctuary","mineflux:infinity_trial");
    private static final Set<String> LOADED = new TreeSet<>();
    private static final String NONCE = System.getenv("MINEFLUX_NO_OPEN_NONCE");
    private static boolean gate = false, started = false, stopped = false;
    private static int ticks = 0;
    private static void require(boolean ok, String why) {
        if (!ok) throw new IllegalStateException("NOOPEN_QA refusal: " + why);
    }
    private static void mark(String name, String value) {
        System.out.println("NOOPEN_QA|" + NONCE + "|" + name + "|" + value);
    }
    private static String names(Set<String> ids) { return String.join(",",new TreeSet<>(ids)); }

    public static void register(IEventBus bus) {
        require(Boolean.getBoolean("mineflux.noopen.qa"),"missing fixture-only flag");
        require(NONCE != null && NONCE.matches("[a-f0-9]{32}"),"missing nonce");
        bus.addListener(NoOpenWitness::load);
        bus.addListener(NoOpenWitness::started);
        bus.addListener(NoOpenWitness::tick);
    }

    /** Exact method HEAD before new ServerLevel. No SavedData, chunk or level-path lookup to diagnose. */
    public static void beforeLevels(MinecraftServer server) {
        require(!gate && LOADED.isEmpty() && !started,"gate reentry");
        require(server.isDedicatedServer(),"dedicated fixture only");
        require(!server.getAllLevels().iterator().hasNext(),"preexisting ServerLevel");
        Path path = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        require(path.equals(Path.of(System.getenv("MINEFLUX_NO_OPEN_ROOT")).toAbsolutePath().normalize()),
                "wrong synthetic world root");
        Path stamp=path.getParent().resolve("NOOPEN-"+NONCE);
        require(Files.isRegularFile(stamp,LinkOption.NOFOLLOW_LINKS),"world guard absent");
        try {
            require(Files.readString(stamp).equals("MINEFLUX_NO_OPEN_REGISTRY_ONLY_QA_V1"),"world guard mismatch");
        } catch(IOException ex) { throw new IllegalStateException("world guard unreadable",ex); }
        mark("PRE_PID",Long.toString(ProcessHandle.current().pid()));
        var registry = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        Set<String> actual = new TreeSet<>();
        registry.keySet().forEach(k -> actual.add(k.toString()));
        mark("PRE_CREATE",names(actual));
        if (!actual.equals(EXPECT)) {
            mark("REGISTRY_REJECT",names(actual)); 
            throw new IllegalStateException("Unexpected final LEVEL_STEM registry");
        }
        var typeRegistry = server.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE);
        var common = ResourceLocation.parse("mineflux:hub");
        require(typeRegistry.containsKey(common),"missing shared type");
        for (String name : List.of("mineflux:nexus_v2","mineflux:mines_v2","mineflux:sanctuary")) {
            var stem = registry.get(ResourceLocation.parse(name));
            require(stem != null && stem.type().unwrapKey().orElseThrow().location().equals(common),
                    "shared type drift " + name);
        }
        mark("TYPE_OK","mineflux:hub:nexus_v2,mines_v2,sanctuary");
        gate = true;
        mark("GATE_OK",names(actual));
    }
    private static void load(LevelEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        String id = level.dimension().location().toString();
        mark("LOAD",id);
        require(gate && EXPECT.contains(id) && LOADED.add(id),"level load outside pre-create allowlist");
    }
    private static void started(ServerStartedEvent e) {
        MinecraftServer server = e.getServer();
        require(gate && LOADED.equals(EXPECT),"missing/extra LevelEvent.Load");
        Set<String> actual = new TreeSet<>();
        server.getAllLevels().forEach(l -> actual.add(l.dimension().location().toString()));
        require(actual.equals(EXPECT),"incorrect live map");
        require(server.getPlayerList().getPlayers().isEmpty(),"players not allowed");
        require(!server.getCommands().getDispatcher().getRoot().getChildren().stream()
                .anyMatch(n -> n.getName().equals("mf_nexus42") || n.getName().equals("mf")),"gameplay ingress registered");
        mark("STARTED",names(actual));
        started = true;
    }
    private static void tick(ServerTickEvent.Post e) {
        require(started && gate,"ticks before gate");
        MinecraftServer server=e.getServer();
        require(server.getPlayerList().getPlayers().isEmpty(),"players not allowed");
        if (++ticks==25) {
            require(!stopped,"double stop");
            require(server.saveEverything(true,true,true),"forced save failed");
            mark("FORCED_SAVE","25");
            stopped=true;
            server.halt(false);
        }
    }
}
