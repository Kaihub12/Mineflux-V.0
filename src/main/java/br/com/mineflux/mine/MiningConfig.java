package br.com.mineflux.mine;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.MineLayout.Mine;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class MiningConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final Map<Mine, ModConfigSpec.IntValue> TIMES = new EnumMap<>(Mine.class);
    private static final Map<Mine, ModConfigSpec.IntValue> RESETS = new EnumMap<>(Mine.class);
    private static final Map<Mine, ModConfigSpec.LongValue> UNLOCKS = new EnumMap<>(Mine.class);
    private static final Map<Mine, ModConfigSpec.DoubleValue> MULTIPLIERS = new EnumMap<>(Mine.class);
    private static final Map<String, ModConfigSpec.LongValue> PRICES = new LinkedHashMap<>();

    static {
        for (Mine mine : Mine.values()) {
            BUILDER.push(mine.name().toLowerCase(Locale.ROOT));
            TIMES.put(mine, BUILDER.defineInRange("roundSeconds", 180, 5, 3600));
            RESETS.put(mine, BUILDER.defineInRange("resetSeconds", mine.resetSeconds, 10, 7200));
            UNLOCKS.put(mine, BUILDER.defineInRange("unlockCost", mine.unlockCost, 0L, 1_000_000_000L));
            MULTIPLIERS.put(mine, BUILDER.defineInRange("multiplier", Economy.defaultMineMultiplier(mine), 0.01, 100.0));
            BUILDER.pop();
        }
        BUILDER.push("prices");
        Economy.PRICES.forEach((item, price) -> PRICES.put(item,
                BUILDER.defineInRange(item.substring(item.indexOf(':') + 1), price, 1L, 1_000_000L)));
        BUILDER.pop();
    }

    private static final ModConfigSpec.IntValue BASE_CAPACITY = BUILDER.defineInRange("baseCapacity", 128, 1, 10000);
    private static final ModConfigSpec.IntValue CAPACITY_STEP = BUILDER.defineInRange("capacityPerUpgrade", 96, 1, 1000);
    private static final ModConfigSpec.LongValue UPGRADE_COST = BUILDER.defineInRange("upgradeBaseCost", 250L, 1L, 1_000_000L);
    private static final ModConfigSpec.DoubleValue EQUIPMENT_BONUS = BUILDER.defineInRange("equipmentBonusPerUpgrade", 0.10, 0, 5);
    private static final ModConfigSpec.IntValue HUB_PARTICLE_INTENSITY = BUILDER.defineInRange("hubParticleIntensity", 2, 0, 3);
    private static final ModConfigSpec.BooleanValue HUB_AMBIENT_SOUND = BUILDER.define("hubAmbientSound", true);
    private static final ModConfigSpec.IntValue COMBO_WINDOW = BUILDER.defineInRange("comboWindowTicks", 60, 1, 1200);
    public static int comboWindow() { return COMBO_WINDOW.get(); }
    public static final ModConfigSpec SPEC = BUILDER.build();
    public static final int MAX_TIER = 10;

    public static int roundSeconds(Mine mine) { return TIMES.get(mine).get(); }
    public static int resetSeconds(Mine mine) { return RESETS.get(mine).get(); }
    public static long unlockCost(Mine mine) { return mine == Mine.IRON ? 0 : UNLOCKS.get(mine).get(); }
    public static boolean unlocked(Mine mine, int mask) { return unlockCost(mine) == 0 || mine.unlockedBy(mask); }
    public static double mineMultiplier(Mine mine) { return MULTIPLIERS.get(mine).get(); }
    public static double equipmentMultiplier(int tier) { return 1.0 + tier * EQUIPMENT_BONUS.get(); }
    public static int capacity(int tier) { return BASE_CAPACITY.get() + tier * CAPACITY_STEP.get(); }
    public static long upgradeCost(int tier) { return Economy.exponentialCost(UPGRADE_COST.get(), tier); }
    public static int hubParticleIntensity() { return HUB_PARTICLE_INTENSITY.get(); }
    public static boolean hubAmbientSound() { return HUB_AMBIENT_SOUND.get(); }

    public static Map<String, Long> prices() {
        Map<String, Long> prices = new LinkedHashMap<>();
        PRICES.forEach((item, value) -> prices.put(item, value.get()));
        return prices;
    }

    private MiningConfig() {}
}
