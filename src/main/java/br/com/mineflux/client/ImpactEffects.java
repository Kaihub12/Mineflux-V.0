package br.com.mineflux.client;

import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.MiningFeedback;
import br.com.mineflux.core.CollectionVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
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
    public static final ModConfigSpec SPEC = B.build();
    private record Label(Display.TextDisplay entity, Vec3 start, long born) {}
    private static final ArrayList<Label> LABELS = new ArrayList<>();
    private static ClientLevel level;
    private static long impulse = -10;

    public static void show(MiningFeedback p) {
        var mc = Minecraft.getInstance();
        tick();
        if (level == null || mc.player == null || level.dimension() != MineManager.MINES
                || !mc.player.position().closerThan(p.pos().getCenter(), 16)) return;
        Vec3 pos = p.pos().getCenter();
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(p.resource()));
        var rarity = CollectionVisuals.rarity(p.resource().toString());
        int intensity = p.derived() ? Math.min(INTENSITY.get(), 1) : INTENSITY.get();
        int count = CollectionVisuals.fragments(p.quantity(), intensity);
        Vec3 pull = mc.player.getEyePosition().subtract(pos).normalize().scale(.34);
        DustParticleOptions glint = glint(rarity);
        for (int i = 0; i < count; i++) {
            double dx = (level.random.nextDouble() - .5) * .16 + pull.x;
            double dy = (level.random.nextDouble() - .5) * .12 + pull.y + .08;
            double dz = (level.random.nextDouble() - .5) * .16 + pull.z;
            level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, stack), pos.x, pos.y, pos.z, dx, dy, dz);
            if (i < Math.min(8, count)) level.addParticle(glint, pos.x, pos.y, pos.z, dx * .25, dy * .25, dz * .25);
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
            tag.putInt("background", 0x50140722);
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
            level = current;
            impulse = -10;
        }
        if (level == null) return;
        LABELS.removeIf(label -> {
            long age = level.getGameTime() - label.born;
            if (age >= 16 || !NUMBERS.get()) {
                label.entity.discard();
                return true;
            }
            label.entity.setPos(label.start.x, label.start.y + .035 * age, label.start.z);
            return false;
        });
    }

    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (level == null || !CAMERA.get() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        double age = level.getGameTime() - impulse + event.getPartialTick();
        if (age >= 0 && age < 3) event.setRoll(event.getRoll() + (float)(.5 * Math.sin(age * Math.PI / 3)));
    }
    private ImpactEffects() {}
}
