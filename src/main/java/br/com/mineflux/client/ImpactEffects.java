package br.com.mineflux.client;

import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.MiningFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.ArrayList;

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
        int count = INTENSITY.get() * (p.derived() ? 1 : 3);
        for (int i = 0; i < count; i++) {
            double dx = (level.random.nextDouble() - .5) * .18;
            double dz = (level.random.nextDouble() - .5) * .18;
            level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, stack), pos.x, pos.y, pos.z, dx, .12, dz);
            if (p.rare()) level.addParticle(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, dx, .06, dz);
        }
        if (SOUNDS.get()) level.playLocalSound(pos.x, pos.y, pos.z,
                p.rare() ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.STONE_BREAK,
                SoundSource.BLOCKS, p.derived() ? .15F : .4F, p.rare() ? 1.5F : 1.15F, false);
        if (CAMERA.get() && !p.derived()) impulse = level.getGameTime();
        if (NUMBERS.get()) {
            if (LABELS.size() >= 10) LABELS.removeFirst().entity.discard();
            var entity = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
            var tag = new CompoundTag();
            var text = Component.literal((p.rare() ? "✦ +" : "+") + p.quantity()).withColor(p.rare() ? 0xFFDB73 : 0xE6B6FF);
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
