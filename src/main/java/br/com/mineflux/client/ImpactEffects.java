package br.com.mineflux.client;

import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.MiningFeedback;
import br.com.mineflux.core.CollectionVisuals;
import br.com.mineflux.core.IronPulse;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.hub.HubManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.ArrayList;
import java.util.Locale;

public final class ImpactEffects {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    private static final ModConfigSpec.IntValue INTENSITY = B.defineInRange("particleIntensity", 2, 0, 3);
    private static final ModConfigSpec.BooleanValue SOUNDS = B.define("impactSounds", true);
    private static final ModConfigSpec.BooleanValue NUMBERS = B.define("floatingNumbers", true);
    private static final ModConfigSpec.BooleanValue CAMERA = B.define("cameraEffects", false);
    private static final ModConfigSpec.BooleanValue NEXUS_MOTION = B.define("nexusMotion", true);
    private static final ModConfigSpec.BooleanValue MINIMAP=B.define("nexusMinimap",true);
    static boolean minimap(){return MINIMAP.get();}
    private static final ModConfigSpec.BooleanValue TUTORIAL=B.define("contextTutorial",true);
    static boolean tutorial(){return TUTORIAL.get();}
    static boolean nexusMotion(){return NEXUS_MOTION.get();}
    static boolean sounds(){return SOUNDS.get();}
    static int intensity(){return INTENSITY.get();}
    private static final ModConfigSpec.BooleanValue TWO_HAND_VIEW=B.define("twoHandView",true);
    static boolean twoHandView(){return TWO_HAND_VIEW.get();}
    public static final ModConfigSpec SPEC = B.build();
    record PerformanceValues(int intensity, boolean motion, boolean numbers, boolean minimap, boolean twoHand, boolean camera) {}
    static PerformanceValues performanceValues() {
        return new PerformanceValues(INTENSITY.get(),NEXUS_MOTION.get(),NUMBERS.get(),MINIMAP.get(),TWO_HAND_VIEW.get(),CAMERA.get());
    }
    static void applyPerformance(PerformanceValues p) {
        INTENSITY.set(p.intensity()); NEXUS_MOTION.set(p.motion()); NUMBERS.set(p.numbers());
        MINIMAP.set(p.minimap()); TWO_HAND_VIEW.set(p.twoHand()); CAMERA.set(p.camera());
        SPEC.save();
    }
    private record Label(Display.TextDisplay entity, Vec3 start, long born) {}
    private record Fragment(Display.ItemDisplay entity, Vec3 start, Vec3 burst, long born,
                            int lifetime, float spin, float phase) {}
    private static final ArrayList<Label> LABELS = new ArrayList<>();
    private static final ArrayList<Fragment> FRAGMENTS = new ArrayList<>();
    private static ClientLevel level;
    private static long impulse = -10;

    private static String pulsedIron = "";
    private static long lastDockPulse = Long.MIN_VALUE;

    static void resetIronPulse() {
        pulsedIron = "";
        lastDockPulse = Long.MIN_VALUE;
    }

    private static int pulseParticles(Minecraft mc) {
        if (!NEXUS_MOTION.get() || mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL) return 0;
        return Math.min(3,INTENSITY.get());
    }

    static void firstIron(MiningRound before, MiningRound after) {
        if (!IronPulse.firstCollection(before,after) || pulsedIron.equals(after.id())) return;
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null || !MineManager.MINES.equals(mc.level.dimension())) return;
        pulsedIron=after.id();
        if (SOUNDS.get()) mc.level.playLocalSound(mc.player.getX(),mc.player.getY(),mc.player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.38F,1.22F,false);
        int count=pulseParticles(mc)*2;
        for(int i=0;i<count;i++){
            double angle=2*Math.PI*i/count;
            mc.level.addParticle(ParticleTypes.END_ROD,mc.player.getX()+Math.cos(angle)*.55,mc.player.getY()+.8,
                    mc.player.getZ()+Math.sin(angle)*.55,Math.cos(angle)*.025,.05,Math.sin(angle)*.025);
        }
    }

    static void dockPulse(Minecraft mc) {
        if (mc.player==null || mc.level==null || mc.screen!=null || !HubManager.HUB.equals(mc.level.dimension())
                || ClientHandlers.mining==null || IronPulse.testimony(ClientHandlers.mining.round())<=0
                || !ClientHandlers.mining.round().pending() || pulseParticles(mc)==0) return;
        long now=mc.level.getGameTime();
        if (now==lastDockPulse || now%32!=0) return;
        lastDockPulse=now;
        // Os dois marcos têm linha de visão verificada em NexusJourneyTest. Não muda blocos nem sinaliza a seta do chão.
        dockSpark(mc,59.5,HubLayout.FLOOR+8.4,14.5);
        dockSpark(mc,37.5,HubLayout.FLOOR+10.4,48.5);
    }

    private static void dockSpark(Minecraft mc,double x,double y,double z) {
        if (!mc.player.position().closerThan(new Vec3(x,y,z),24)) return;
        for(int i=-1;i<=1;i++)
            mc.level.addParticle(ParticleTypes.WAX_ON,x+i*.28,y,z,0,-.025,0);
    }

    public static void show(MiningFeedback p) {
        var mc = Minecraft.getInstance();
        tick();
        if (level == null || mc.player == null || level.dimension() != MineManager.MINES
                || !mc.player.position().closerThan(p.pos().getCenter(), 16)) return;
        Vec3 pos = p.pos().getCenter();
        var rarity = CollectionVisuals.rarity(p.resource().toString());
        int intensity = p.derived() ? Math.min(INTENSITY.get(), 1) : INTENSITY.get();
        if(mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL)intensity=0;
        if(!p.derived())FoundryRenderer.strike(pos,intensity);
        int count = CollectionVisuals.fragments(p.quantity(), intensity);
        DustParticleOptions glint = glint(rarity);
        for (int i = 0; i < count; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            double vertical = level.random.nextDouble() * 2 - 1;
            double radial = Math.sqrt(Math.max(0, 1 - vertical * vertical));
            Vec3 burst = new Vec3(Math.cos(angle) * radial, vertical, Math.sin(angle) * radial);
            addFragment(pos, rarity, burst);
            if (i < Math.min(8, count))
                level.addParticle(glint, pos.x, pos.y, pos.z, burst.x * .04, burst.y * .04, burst.z * .04);
        }
        if(!p.derived()&&intensity>=2&&mc.options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL){
            int sparks=rarity.ordinal()>=2?16:8;
            for(int i=0;i<sparks;i++){
                double a=i*Math.PI*2/sparks;
                level.addParticle(glint,pos.x+Math.cos(a)*.5,pos.y+.15,pos.z+Math.sin(a)*.5,Math.cos(a)*.07,.03,Math.sin(a)*.07);
            }
        }
        if (SOUNDS.get()) {
            var sound = switch (rarity) {
                case COMMON -> SoundEvents.STONE_BREAK;
                case UNCOMMON -> SoundEvents.AMETHYST_BLOCK_HIT;
                case RARE -> SoundEvents.AMETHYST_BLOCK_CHIME;
                case EPIC -> SoundEvents.BEACON_ACTIVATE;
            };
            float volume = (p.derived() ? .14F : .3F) + rarity.ordinal() * .08F;
            level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS,
                    volume, 1.35F - rarity.ordinal() * .12F, false);
        }
        if (CAMERA.get() && !p.derived()) impulse = level.getGameTime();
        if (NUMBERS.get()) {
            if (LABELS.size() >= 10) LABELS.removeFirst().entity.discard();
            var entity = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
            var tag = new CompoundTag();
            var text = Component.translatable("visual.mineflux.rarity." + rarity.name().toLowerCase(Locale.ROOT), p.quantity())
                    .withColor(color(rarity));
            tag.putString("text", Component.Serializer.toJson(text, level.registryAccess()));
            tag.putString("billboard", "center");
            tag.putBoolean("shadow", true);
            tag.putInt("background", 0x70100B20);
            entity.load(tag);
            entity.setId(-entity.getId());
            entity.setPos(pos.x, pos.y, pos.z);
            level.addEntity(entity);
            LABELS.add(new Label(entity, pos, level.getGameTime()));
        }
    }

    private static DustParticleOptions glint(CollectionVisuals.Rarity rarity) {
        float r, g, b;
        switch (rarity) {
            case UNCOMMON -> { r = .30F; g = .95F; b = .62F; }
            case RARE -> { r = .25F; g = .70F; b = 1.0F; }
            case EPIC -> { r = 1.0F; g = .55F; b = .22F; }
            default -> { r = .78F; g = .62F; b = 1.0F; }
        }
        return new DustParticleOptions(new Vector3f(r, g, b), .8F + rarity.ordinal() * .12F);
    }

    private static int color(CollectionVisuals.Rarity rarity) {
        return switch (rarity) {
            case COMMON -> 0xE6B6FF;
            case UNCOMMON -> 0x72F5A0;
            case RARE -> 0x65C8FF;
            case EPIC -> 0xFF9B42;
        };
    }

    static void tick() {
        var current = Minecraft.getInstance().level;
        if (level != current) {
            LABELS.forEach(label -> label.entity.discard());
            LABELS.clear();
            FRAGMENTS.forEach(fragment -> fragment.entity.discard());
            FRAGMENTS.clear();
            level = current;
            impulse = -10;
        }
        if (level == null) return;
        var player = Minecraft.getInstance().player;
        FRAGMENTS.removeIf(fragment -> {
            long age = level.getGameTime() - fragment.born;
            if (age >= fragment.lifetime || player == null) {
                fragment.entity.discard();
                return true;
            }
            double t = age / (double) fragment.lifetime;
            double eased = t * t * (3 - 2 * t);
            Vec3 target = player.position().add(0, .85, 0);
            Vec3 path = fragment.start.lerp(target, eased);
            Vec3 drift = fragment.burst.scale(.34 * Math.sin(Math.PI * t));
            fragment.entity.setPos(path.x + drift.x, path.y + drift.y + .42 * Math.sin(Math.PI * t), path.z + drift.z);
            fragment.entity.setYRot(fragment.phase + age * fragment.spin);
            fragment.entity.setXRot((float) (Math.sin(age * .38 + fragment.phase) * 36));
            return false;
        });
        LABELS.removeIf(label -> {
            long age = level.getGameTime() - label.born;
            if (age >= 22 || !NUMBERS.get()) {
                label.entity.discard();
                return true;
            }
            label.entity.setPos(label.start.x, label.start.y + .55 * (1-Math.exp(-age*.10)), label.start.z);
            return false;
        });
    }

    private static void addFragment(Vec3 pos, CollectionVisuals.Rarity rarity, Vec3 burst) {
        while (FRAGMENTS.size() >= 96) FRAGMENTS.removeFirst().entity.discard();
        var item = new ItemStack(br.com.mineflux.registry.ModContent.FRAGMENT_PROJECTION.get());
        item.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                new net.minecraft.world.item.component.CustomModelData(rarity.ordinal() + 1));
        var entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        var style = new CompoundTag();
        style.putString("item_display", "fixed");
        style.putFloat("view_range", 1.0F);
        style.put("item", item.save(level.registryAccess()));
        entity.load(style);
        entity.setId(-entity.getId());
        entity.setPos(pos.x, pos.y, pos.z);
        level.addEntity(entity);
        FRAGMENTS.add(new Fragment(entity, pos, burst, level.getGameTime(), 14,
                15 + level.random.nextFloat() * 22, level.random.nextFloat() * 360));
    }

    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (level == null || !CAMERA.get() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        double age = level.getGameTime() - impulse + event.getPartialTick();
        if (age >= 0 && age < 3) event.setRoll(event.getRoll() + (float)(.5 * Math.sin(age * Math.PI / 3)));
    }
    private ImpactEffects() {}
}
