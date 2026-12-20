package br.com.mineflux.item;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.Gear;
import br.com.mineflux.registry.ModContent;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Tool;

public final class EvolvingTool extends ServicePickaxe {
    public static final String RANK = "mineflux_rank";
    private final Gear gear;

    public EvolvingTool(Gear gear) { this.gear = gear; }

    public static int level(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(RANK),
                1, Gear.MAX_LEVEL);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int level = level(stack);
        Gear.Stats stats = gear.stats(level);
        tooltip.add(Component.translatable(gear.rarity.key()).withColor(gear.rarity.color & 0xFFFFFF));
        tooltip.add(label("rank", level, Gear.MAX_LEVEL));
        tooltip.add(label("speed", decimal(stats.speed())));
        tooltip.add(label("payout", decimal(stats.payout())));
        tooltip.add(ability(gear, level));
        var power = ActivePower.fromTool(gear);
        tooltip.add(Component.translatable("power.mineflux.tooltip",
                Component.translatable(power.nameKey()), power.energy, power.cooldownTicks / 20));
        tooltip.add(label("price", gear.price));
        tooltip.add(requirement(gear));
        if (level < Gear.MAX_LEVEL) tooltip.add(label("next_cost", gear.upgradeCost(level)));
    }

    public static Component label(String key, Object... args) {
        return Component.translatable("gear.mineflux." + key, args);
    }

    public static Component requirement(Gear gear) {
        return label("requirement", Component.translatable("mine.mineflux."
                + gear.requiredMine.name().toLowerCase(Locale.ROOT)), gear.requiredBagTier);
    }

    public static Component ability(Gear gear, int level) {
        Gear.Stats stats = gear.stats(level);
        Object[] args = switch (gear) {
            case INDUSTRIAL, PLASMA -> new Object[] {decimal(stats.speed())};
            case CRYSTAL -> new Object[] {stats.fortune(), Math.round(stats.procChance() * 100)};
            case QUANTUM -> new Object[] {Math.round(stats.procChance() * 100)};
            case VOLCANIC -> new Object[] {br.com.mineflux.core.MiningAttributes.volcanicTargets(level), 2 * stats.radius() + 1};
            case ABYSSAL -> new Object[] {stats.chainLimit()};
        };
        return label(gear.id + ".ability", args);
    }

    public static String decimal(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    public static ItemStack display(Gear gear, int level) {
        ItemStack stack = new ItemStack(ModContent.gearItem(gear));
        CompoundTag data = new CompoundTag();
        data.putInt(RANK, level);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        Tool tool = stack.get(DataComponents.TOOL);
        if (tool != null) {
            float factor = (float) gear.stats(level).speed();
            var rules = tool.rules().stream()
                    .map(rule -> new Tool.Rule(rule.blocks(), rule.speed().map(speed -> speed * factor),
                            rule.correctForDrops()))
                    .toList();
            stack.set(DataComponents.TOOL, new Tool(rules, tool.defaultMiningSpeed(), tool.damagePerBlock()));
        }
        return stack;
    }
}
