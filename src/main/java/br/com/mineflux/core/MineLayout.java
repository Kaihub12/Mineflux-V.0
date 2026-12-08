package br.com.mineflux.core;

import java.util.Random;

/**
 * Desenho das minas, sem dependência do Minecraft. Todas ficam na dimensão mineflux:mines,
 * separadas no eixo x. Cada uma é uma câmara com um poço de minério regenerável no centro.
 */
public final class MineLayout {
    /** Aumente para reconstruir as câmaras em mundos existentes. */
    public static final int VERSION = 1;
    public static final int FLOOR = 64;
    public static final int PIT = 8;      // poço de 17x17
    public static final int DEPTH = 12;
    public static final int ROOM = 14;    // paredes em +-ROOM
    public static final int CEIL = FLOOR + 11;
    public static final int SPACING = 256;

    /** Ordinal usado em rede e salvamento: só acrescente no final. */
    public enum Mine {
        IRON(0, 300, "minecraft:deepslate_bricks", "minecraft:raw_iron_block", "minecraft:lantern",
                new String[] {"stone", "andesite", "coal_ore", "copper_ore", "iron_ore", "gold_ore"},
                new int[] {44, 14, 18, 12, 10, 2}),
        CRYSTAL(500, 360, "minecraft:smooth_basalt", "minecraft:amethyst_block", "minecraft:soul_lantern",
                new String[] {"calcite", "smooth_basalt", "redstone_ore", "lapis_ore", "gold_ore", "diamond_ore", "emerald_ore"},
                new int[] {40, 18, 16, 14, 7, 3, 2}),
        MAGMA(2500, 420, "minecraft:polished_blackstone_bricks", "minecraft:magma_block", "minecraft:lantern",
                new String[] {"blackstone", "basalt", "magma_block", "deepslate_gold_ore", "deepslate_diamond_ore", "deepslate_emerald_ore"},
                new int[] {42, 21, 10, 14, 8, 5});

        public final long unlockCost;
        public final int resetSeconds;
        final String wall;
        final String accent;
        final String lamp;
        private final String[] blocks;
        private final int[] weights;

        Mine(long unlockCost, int resetSeconds, String wall, String accent, String lamp, String[] blocks, int[] weights) {
            this.unlockCost = unlockCost;
            this.resetSeconds = resetSeconds;
            this.wall = wall;
            this.accent = accent;
            this.lamp = lamp;
            this.blocks = blocks;
            this.weights = weights;
        }

        public int originX() { return ordinal() * SPACING; }

        public HubLayout.Point spawn() { return new HubLayout.Point(originX(), FLOOR + 1, 10, 180f); }

        public boolean unlockedBy(int mask) { return unlockCost == 0 || (mask & (1 << ordinal())) != 0; }

        public static Mine byId(int id) { return id >= 0 && id < values().length ? values()[id] : IRON; }

        public boolean generates(String blockId) {
            if (!blockId.startsWith("minecraft:")) return false;
            for (String block : blocks) if (blockId.equals("minecraft:" + block)) return true;
            return false;
        }

        private String roll(Random random) {
            int total = 0;
            for (int w : weights) total += w;
            int pick = random.nextInt(total);
            for (int i = 0; ; i++) {
                pick -= weights[i];
                if (pick < 0) return "minecraft:" + blocks[i];
            }
        }
    }

    public static Mine mineAt(double x) {
        return Mine.byId((int) Math.floor((x + SPACING / 2.0) / SPACING));
    }

    private static boolean ladder(int dx, int z) { return dx == 0 && Math.abs(z) == PIT; }

    public static boolean inPit(Mine mine, int x, int y, int z) {
        return Math.abs(x - mine.originX()) <= PIT && Math.abs(z) <= PIT && y <= FLOOR && y > FLOOR - DEPTH;
    }

    public static boolean isMineable(Mine mine, int x, int y, int z) {
        return inPit(mine, x, y, z) && !ladder(x - mine.originX(), z);
    }

    /** Pé do jogador sobre a plataforma em frente a um portal do HUB. */
    public static Mine hubPortal(int x, int y, int z) {
        if (y != HubLayout.FLOOR + 1 || z != -24) return null;
        for (Mine mine : Mine.values())
            if (Math.abs(x - (mine.ordinal() - 1) * 12) <= 2) return mine;
        return null;
    }

    public static boolean onExit(Mine mine, int x, int y, int z) {
        return y == FLOOR + 1 && z == ROOM - 2 && Math.abs(x - mine.originX()) <= 1;
    }

    /** Preenche (ou regenera) o poço. As escadas são preservadas. */
    public static void fillPit(Mine mine, long seed, HubLayout.Sink s) {
        Random random = new Random(seed * 31 + mine.ordinal());
        int ox = mine.originX();
        for (int y = FLOOR - DEPTH + 1; y <= FLOOR; y++)
            for (int dx = -PIT; dx <= PIT; dx++)
                for (int z = -PIT; z <= PIT; z++)
                    if (!ladder(dx, z)) s.set(ox + dx, y, z, mine.roll(random));
    }

    /** Câmara fixa em volta do poço (não inclui o minério). */
    public static void buildRoom(Mine mine, HubLayout.Sink s) {
        int ox = mine.originX();
        for (int dx = -ROOM; dx <= ROOM; dx++) {
            for (int z = -ROOM; z <= ROOM; z++) {
                int ring = Math.max(Math.abs(dx), Math.abs(z));
                s.set(ox + dx, FLOOR - DEPTH, z, "minecraft:bedrock");
                s.set(ox + dx, CEIL, z, dx % 6 == 0 && z % 6 == 0 ? "mineflux:flux_panel" : mine.wall);
                for (int y = FLOOR - DEPTH + 1; y < CEIL; y++) {
                    String b = null;
                    if (ring == ROOM) b = y == FLOOR + 5 ? mine.accent : mine.wall;
                    else if (y < FLOOR) b = ring == PIT + 1 ? "mineflux:steel_casing" : ring > PIT + 1 ? mine.wall : null;
                    else if (y == FLOOR && ring == PIT + 1) b = "mineflux:hazard_stripe";
                    else if (y == FLOOR && ring > PIT) b = "mineflux:steel_floor";
                    else if (y > FLOOR) b = "minecraft:air";
                    if (b != null) s.set(ox + dx, y, z, b);
                }
            }
        }
        for (int y = FLOOR - DEPTH + 1; y <= FLOOR; y++) {
            s.set(ox, y, -PIT, "minecraft:ladder[facing=south]");
            s.set(ox, y, PIT, "minecraft:ladder[facing=north]");
        }
        supports(mine, s);
        exit(mine, s);
    }

    /** Pórticos de sustentação, lâmpadas e detalhes do tema. */
    private static void supports(Mine mine, HubLayout.Sink s) {
        int ox = mine.originX();
        int c = PIT + 2;
        for (int sx : new int[] {-c, c}) {
            for (int sz : new int[] {-c, 0, c}) {
                for (int y = FLOOR + 1; y < CEIL - 2; y++)
                    s.set(ox + sx, y, sz, y == FLOOR + 3 ? "mineflux:flux_panel" : "mineflux:steel_casing");
            }
        }
        for (int sz : new int[] {-c, 0, c}) {
            for (int dx = -c; dx <= c; dx++) s.set(ox + dx, CEIL - 2, sz, "mineflux:steel_casing");
            for (int dx : new int[] {-6, 0, 6})
                s.set(ox + dx, CEIL - 3, sz, mine.lamp + "[hanging=true]");
        }
        for (int t = -12; t <= 12; t += 4) {
            if (t == 0) continue;
            decoration(mine, s, ox - 13, t);
            decoration(mine, s, ox + 13, t);
            decoration(mine, s, ox + t, -13);
        }
    }

    private static void decoration(Mine mine, HubLayout.Sink s, int x, int z) {
        s.set(x, FLOOR + 1, z, mine.accent);
        if (mine == Mine.CRYSTAL) s.set(x, FLOOR + 2, z, "minecraft:amethyst_cluster[facing=up]");
        else if (mine == Mine.IRON) s.set(x, FLOOR + 2, z, mine.lamp);
    }

    /** Arco de saída (sul), volta ao HUB. */
    private static void exit(Mine mine, HubLayout.Sink s) {
        int ox = mine.originX();
        for (int dx = -2; dx <= 2; dx++)
            for (int y = FLOOR + 1; y <= FLOOR + 5; y++) {
                boolean frame = Math.abs(dx) == 2 || y == FLOOR + 5;
                s.set(ox + dx, y, ROOM - 1, frame ? "mineflux:steel_casing" : "minecraft:light_blue_stained_glass");
            }
        s.set(ox, FLOOR + 6, ROOM - 1, "mineflux:flux_panel");
        for (int dx = -1; dx <= 1; dx++) s.set(ox + dx, FLOOR, ROOM - 2, "mineflux:flux_panel");
    }

    private MineLayout() {}
}
