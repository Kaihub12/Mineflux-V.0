package br.com.mineflux.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import org.lwjgl.opengl.GL11;

/** Local only: no world data, network packets or system changes. */
final class PerformanceProfiles {
    enum Profile { MINIMUM, MEDIUM, MAXIMUM, AUTOMATIC }
    record Hardware(long ramMiB, int threads, String cpu, String gpu, String gl, String os) {
        static Hardware detect() {
            long ram = -1;
            try {
                if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean bean)
                    ram = bean.getTotalMemorySize() / 1048576L;
            } catch (RuntimeException ignored) {}
            String cpu = System.getenv("PROCESSOR_IDENTIFIER");
            if (cpu == null || cpu.isBlank()) cpu = "Unknown / " + System.getProperty("os.arch", "?");
            return new Hardware(ram, Runtime.getRuntime().availableProcessors(), cpu,
                    glString(GL11.GL_RENDERER), glString(GL11.GL_VERSION),
                    System.getProperty("os.name", "?") + " " + System.getProperty("os.version", "?"));
        }
        private static String glString(int name) {
            try {
                String value = GL11.glGetString(name);
                return value == null || value.isBlank() ? "Unknown" : value;
            } catch (RuntimeException e) { return "Unknown"; }
        }
        boolean softwareRenderer() {
            String renderer = gpu.toLowerCase(Locale.ROOT);
            return renderer.contains("llvmpipe") || renderer.contains("softpipe")
                    || renderer.contains("gdi generic") || renderer.contains("swiftshader")
                    || renderer.contains("software rasterizer") || renderer.contains("microsoft basic");
        }
        boolean modernGl() {
            try { return org.lwjgl.opengl.GL.getCapabilities().OpenGL45; }
            catch (RuntimeException e) { return false; }
        }
        Profile recommend() {
            String renderer = gpu.toLowerCase(Locale.ROOT);
            if (ramMiB < 6144 || threads <= 2 || cpu.toLowerCase(Locale.ROOT).contains("celeron")
                    || softwareRenderer() || !modernGl() || renderer.equals("unknown")) return Profile.MINIMUM;
            // GL version does not measure GPU throughput. Do not auto-select maximum.
            return Profile.MEDIUM;
        }
    }

    record Settings(int render, int simulation, int fps, double entities, int mipmap,
                    GraphicsStatus graphics, CloudStatus clouds, ParticleStatus particles,
                    boolean shadows, boolean ao, int intensity, boolean motion, boolean numbers,
                    boolean minimap, boolean twoHand, boolean camera) {
        static Settings forProfile(Profile profile, Hardware hw) {
            if (hw.softwareRenderer()) profile = Profile.MINIMUM;
            else if (profile == Profile.AUTOMATIC) profile = hw.recommend();
            return switch (profile) {
                case MINIMUM -> new Settings(4,5,30,.5,0,GraphicsStatus.FAST,CloudStatus.OFF,ParticleStatus.MINIMAL,
                        false,false,0,false,false,false,false,false);
                case MEDIUM -> new Settings(8,6,60,.75,2,GraphicsStatus.FAST,CloudStatus.OFF,ParticleStatus.DECREASED,
                        true,true,1,true,true,true,true,false);
                case MAXIMUM -> new Settings(16,10,120,1,4,GraphicsStatus.FANCY,CloudStatus.FANCY,ParticleStatus.ALL,
                        true,true,3,true,true,true,true,false);
                default -> throw new IllegalArgumentException("Unresolved profile");
            };
        }
        static Settings capture(Minecraft mc) {
            var o=mc.options;
            var fx=ImpactEffects.performanceValues();
            return new Settings(o.renderDistance().get(),o.simulationDistance().get(),o.framerateLimit().get(),
                    o.entityDistanceScaling().get(),o.mipmapLevels().get(),o.graphicsMode().get(),o.cloudStatus().get(),
                    o.particles().get(),o.entityShadows().get(),o.ambientOcclusion().get(),
                    fx.intensity(),fx.motion(),fx.numbers(),fx.minimap(),fx.twoHand(),fx.camera());
        }
        void apply(Minecraft mc) {
            var o=mc.options;
            o.renderDistance().set(render); o.simulationDistance().set(simulation); o.framerateLimit().set(fps);
            o.entityDistanceScaling().set(entities); o.mipmapLevels().set(mipmap);
            o.graphicsMode().set(graphics); o.cloudStatus().set(clouds); o.particles().set(particles);
            o.entityShadows().set(shadows); o.ambientOcclusion().set(ao);
            ImpactEffects.applyPerformance(new ImpactEffects.PerformanceValues(intensity,motion,numbers,minimap,twoHand,camera));
            o.save();
        }
        Properties encode() {
            var p=new Properties();
            p.setProperty("schema","1");
            p.setProperty("render",""+render); p.setProperty("simulation",""+simulation);
            p.setProperty("fps",""+fps); p.setProperty("entities",""+entities); p.setProperty("mipmap",""+mipmap);
            p.setProperty("graphics",graphics.name()); p.setProperty("clouds",clouds.name()); p.setProperty("particles",particles.name());
            p.setProperty("shadows",""+shadows); p.setProperty("ao",""+ao); p.setProperty("intensity",""+intensity);
            p.setProperty("motion",""+motion); p.setProperty("numbers",""+numbers); p.setProperty("minimap",""+minimap);
            p.setProperty("twoHand",""+twoHand); p.setProperty("camera",""+camera);
            return p;
        }
        static Settings decode(Properties p) {
            if (!"1".equals(p.getProperty("schema"))) throw new IllegalArgumentException("Unknown backup schema");
            int render=i(p,"render",2,32), sim=i(p,"simulation",5,32), fps=i(p,"fps",10,260);
            double entities=Double.parseDouble(p.getProperty("entities"));
            if (!Double.isFinite(entities)||entities<.5||entities>5) throw new IllegalArgumentException("Invalid entity distance");
            return new Settings(render,sim,fps,entities,i(p,"mipmap",0,4),GraphicsStatus.valueOf(p.getProperty("graphics")),
                    CloudStatus.valueOf(p.getProperty("clouds")),ParticleStatus.valueOf(p.getProperty("particles")),
                    b(p,"shadows"),b(p,"ao"),i(p,"intensity",0,3),b(p,"motion"),b(p,"numbers"),b(p,"minimap"),b(p,"twoHand"),b(p,"camera"));
        }
        private static int i(Properties p,String k,int min,int max) {
            int value=Integer.parseInt(p.getProperty(k));
            if(value<min||value>max) throw new IllegalArgumentException(k);
            return value;
        }
        private static boolean b(Properties p,String k) {
            String v=p.getProperty(k);
            if(!"true".equals(v)&&!"false".equals(v)) throw new IllegalArgumentException(k);
            return Boolean.parseBoolean(v);
        }
    }

    private static Path root(Minecraft mc) { return mc.gameDirectory.toPath().resolve("mineflux-performance-backups"); }
    static boolean canRestore(Minecraft mc) { return Files.isRegularFile(root(mc).resolve("latest.properties")); }

    private static Settings readBackup(Minecraft mc) throws IOException {
        var p=new Properties();
        try(InputStream in=Files.newInputStream(root(mc).resolve("latest.properties"))) { p.load(in); }
        return Settings.decode(p);
    }

    /** A new immutable archive before each write, plus atomic pointer snapshot. */
    private static void backup(Minecraft mc, Settings old) throws IOException {
        Path root=root(mc);
        Files.createDirectories(root);
        Path archive=Files.createTempDirectory(root,"backup-");
        Path options=mc.gameDirectory.toPath().resolve("options.txt");
        Path config=mc.gameDirectory.toPath().resolve("config").resolve("mineflux-client.toml");
        if(Files.isRegularFile(options)) Files.copy(options,archive.resolve("options.txt"));
        if(Files.isRegularFile(config)) Files.copy(config,archive.resolve("mineflux-client.toml"));
        Path state=archive.resolve("settings.properties");
        try(OutputStream out=Files.newOutputStream(state)) { old.encode().store(out,"MineFlux performance backup"); }
        Path temp=Files.createTempFile(root,"latest-",".tmp");
        try {
            Files.copy(state,temp,StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp,root.resolve("latest.properties"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temp); }
    }

    static void apply(Minecraft mc, Profile profile, Hardware hw) throws IOException {
        change(mc,Settings.forProfile(profile,hw));
    }
    static void restore(Minecraft mc) throws IOException {
        // Validate complete snapshot before changing anything. The current state is archived too.
        change(mc,readBackup(mc));
    }
    private static void change(Minecraft mc, Settings target) throws IOException {
        Settings old=Settings.capture(mc);
        backup(mc,old);
        try { target.apply(mc); }
        catch(RuntimeException failure) {
            try { old.apply(mc); } catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
    }
    private PerformanceProfiles() {}
}
