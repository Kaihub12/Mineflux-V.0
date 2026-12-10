package br.com.mineflux.client;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.Gear;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.PowerState;
import br.com.mineflux.registry.ModContent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Selects the precompiled Blockbench V2 animation frames for this item. */
final class QuantumAnimation {
    private static final int IDLE_TICKS = 80;
    private static final int MINING_TICKS = 20;
    private static final int CHARGED_TICKS = 40;
    private static long chargedUntil = -1;
    private static String chargedRound = "";

    static void powerState(PowerState previous, PowerState next) {
        Minecraft mc = Minecraft.getInstance();
        if (previous == null || mc.level == null || next.tool() != ActivePower.QUANTUM_PULSE
                || !previous.round().equals(next.round()) || next.toolReadyAt() <= previous.toolReadyAt()) return;
        chargedRound = next.round();
        chargedUntil = mc.level.getGameTime() + CHARGED_TICKS;
    }

    static void reset() { chargedUntil = -1; chargedRound = ""; }

    static float value(ItemStack stack, Entity entity) {
        if (entity == null || !stack.is(ModContent.gearItem(Gear.QUANTUM))) return 0;
        Minecraft mc = Minecraft.getInstance();
        float idle = phase(entity, IDLE_TICKS) * .30F;
        if (entity != mc.player) {
            return entity instanceof LivingEntity living && living.swinging
                    && entity.level().dimension().equals(MineManager.MINES)
                    ? .33F + phase(entity, MINING_TICKS) * .33F : idle;
        }
        if (mc.level == null) return idle;
        boolean inMine = entity.level().dimension().equals(MineManager.MINES);

        if (inMine && charged(mc.level.getGameTime()))
            return .66F + phase(entity, CHARGED_TICKS) * .34F;

        var mining = ClientHandlers.mining;
        if (inMine && mc.screen == null && mc.options.keyAttack.isDown()
                && mining != null && mining.round().active()
                && mining.round().toolId().equals(Gear.QUANTUM.id))
            return .33F + phase(entity, MINING_TICKS) * .33F;
        return idle;
    }

    private static float phase(Entity entity, int ticks) {
        return (entity.tickCount % ticks) / (float) ticks;
    }

    private static boolean charged(long tick) {
        var mining = ClientHandlers.mining;
        return tick < chargedUntil && mining != null && mining.round().active()
                && mining.round().id().equals(chargedRound);
    }

    private QuantumAnimation() {}
}
