package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.registry.ModContent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Drives the pre-baked Blockbench poses through vanilla item predicates. */
final class GearAnimation {
    static float value(ItemStack stack, Entity entity) {
        if (entity == null) return 0;
        Gear gear = null;
        for (Gear candidate : new Gear[]{Gear.INDUSTRIAL, Gear.CRYSTAL, Gear.VOLCANIC, Gear.PLASMA, Gear.ABYSSAL}) {
            if (stack.is(ModContent.gearItem(candidate))) { gear = candidate; break; }
        }
        if (gear == null) return 0;

        int state = 0;
        int states = switch (gear) {
            case INDUSTRIAL -> 4;
            case CRYSTAL, VOLCANIC -> 5;
            case PLASMA -> 3;
            case ABYSSAL -> 5;
            default -> 1;
        };
        int mining = switch (gear) {
            case INDUSTRIAL, CRYSTAL, VOLCANIC -> 3;
            case PLASMA -> 1;
            case ABYSSAL -> 3;
            default -> 0;
        };
        int action = states - 1;
        Minecraft mc = Minecraft.getInstance();
        boolean inMine = entity.level().dimension().equals(MineManager.MINES);
        if (entity instanceof LivingEntity living && living.swinging && inMine) {
            state = action;
        } else if (entity == mc.player && mc.level != null && inMine && mc.screen == null
                && mc.options.keyAttack.isDown() && ClientHandlers.mining != null
                && ClientHandlers.mining.round().active()
                && ClientHandlers.mining.round().toolId().equals(gear.id)) {
            state = mining;
        } else if (entity.getDeltaMovement().horizontalDistanceSqr() > .003) {
            boolean sprinting = entity.isSprinting();
            state = sprinting ? 2 : 1;
        }

        int ticks = state == 0 ? 96 : state == action ? 8 : state == mining ? 12 : state == 1 ? 32 : 24;
        float phase = (entity.tickCount % ticks) / (float) ticks;
        return Math.min(.99999F, (state + phase) / states);
    }

    private GearAnimation() {}
}
