package br.com.mineflux.core;

/**
 * Desenho procedural do HUB. Sem dependência do Minecraft: pode ser testado e renderizado fora do jogo.
 * Coordenadas absolutas na dimensão mineflux:hub; centro em x=0,z=0; piso em y=FLOOR. Norte = -z.
 */
public final class HubLayout {
    /** Aumente para forçar a reconstrução do HUB em mundos já existentes. */
    public static final int VERSION = 2;
    public static final int FLOOR = 64;
    public static final int HALF = 30;
    public static final int CEIL = FLOOR + 14;

    @FunctionalInterface
    public interface Sink {
        void set(int x, int y, int z, String blockState);
    }

    public record Point(int x, int y, int z, float yaw) {}

    public static final Point SPAWN = new Point(0, FLOOR + 1, 12, 180f);

    /** Papéis dos NPCs; a ordem é salva no mundo, só acrescente no final. */
    public enum Role {
        GUIDE(new Point(4, FLOOR + 1, 8, 45f)),
        MERCHANT(new Point(21, FLOOR + 1, 0, 90f)),
        ENGINEER(new Point(-21, FLOOR + 1, 0, -90f)),
        CURATOR(new Point(0, FLOOR + 1, 22, 180f)),
        OPERATOR(new Point(0, FLOOR + 1, -19, 0f)),
        PROGRESSION(new Point(8, FLOOR + 1, -8, 135f));

        public final Point pos;
        Role(Point pos) { this.pos = pos; }

        public static Role byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : GUIDE;
        }
    }

    /** Setores para onde se pode viajar pelo menu. */
    public enum Sector {
        PLAZA(SPAWN),
        MARKET(new Point(17, FLOOR + 1, 0, -90f)),
        WORKSHOP(new Point(-17, FLOOR + 1, 0, 90f)),
        ARCHIVE(new Point(0, FLOOR + 1, 17, 0f)),
        PORTALS(new Point(0, FLOOR + 1, -15, 180f));

        public final Point pos;
        Sector(Point pos) { this.pos = pos; }

        public static Sector at(double x, double z) {
            if (z < -12 && Math.abs(x) <= -z) return PORTALS;
            if (z > 12 && Math.abs(x) <= z) return ARCHIVE;
            if (x > 12) return MARKET;
            if (x < -12) return WORKSHOP;
            return PLAZA;
        }
    }

    public static void build(Sink s) {
        shell(s);
        floor(s);
        core(s);
        ceiling(s);
        pillars(s);
        portals(s);
        market(s);
        workshop(s);
        archive(s);
    }

    private static void fill(Sink s, int x1, int y1, int z1, int x2, int y2, int z2, String b) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    s.set(x, y, z, b);
    }

    private static int noise(int x, int y, int z) {
        int h = x * 73428767 ^ y * 912931 ^ z * 423481;
        h ^= h >>> 13;
        return Math.floorMod(h * 1274126177, 100);
    }

    private static String rock(int x, int y, int z) {
        int n = noise(x, y, z);
        if (n < 40) return "minecraft:stone";
        if (n < 62) return "minecraft:andesite";
        if (n < 82) return "minecraft:tuff";
        if (n < 96) return "minecraft:cobbled_deepslate";
        return n < 98 ? "minecraft:iron_ore" : "minecraft:copper_ore";
    }

    private static void shell(Sink s) {
        int w = HALF + 1;
        for (int x = -w; x <= w; x++) {
            for (int z = -w; z <= w; z++) {
                s.set(x, FLOOR - 1, z, "minecraft:deepslate");
                s.set(x, CEIL, z, rock(x, CEIL, z));
                boolean wall = Math.abs(x) == w || Math.abs(z) == w;
                boolean rough = !wall && (Math.abs(x) == HALF || Math.abs(z) == HALF);
                for (int y = FLOOR; y < CEIL; y++) {
                    if (wall) s.set(x, y, z, rock(x, y, z));
                    else if (y > FLOOR) s.set(x, y, z, rough && noise(x, y, z) < 35 ? rock(x, y, z) : "minecraft:air");
                }
            }
        }
    }

    private static void floor(Sink s) {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                boolean avenue = Math.abs(x) <= 3 || Math.abs(z) <= 3;
                String b;
                if (ring == 11) b = "mineflux:hazard_stripe";
                else if (ring < 11) b = (ring % 4 == 0) ? "minecraft:polished_deepslate" : "mineflux:steel_floor";
                else if (avenue && (Math.abs(x) == 3 || Math.abs(z) == 3)) b = "mineflux:hazard_stripe";
                else if (avenue) b = (x == 0 || z == 0) && (x + z) % 4 == 0 ? "mineflux:flux_panel" : "mineflux:steel_floor";
                else b = noise(x, 0, z) < 70 ? "minecraft:deepslate_tiles" : "minecraft:cracked_deepslate_tiles";
                s.set(x, FLOOR, z, b);
            }
        }
    }

    private static void core(Sink s) {
        fill(s, -2, FLOOR + 1, -2, 2, FLOOR + 1, 2, "minecraft:polished_deepslate_slab");
        fill(s, -1, FLOOR + 1, -1, 1, FLOOR + 1, 1, "mineflux:steel_casing");
        for (int y = FLOOR + 2; y < CEIL; y++) s.set(0, y, 0, "mineflux:flux_core");
        for (int y : new int[] {FLOOR + 3, FLOOR + 7, FLOOR + 11}) {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) s.set(dx, y, dz, "minecraft:waxed_copper_grate");
        }
    }

    private static void ceiling(Sink s) {
        for (int line = -24; line <= 24; line += 12) {
            for (int t = -HALF; t <= HALF; t++) {
                if (line != 0 || Math.abs(t) > 1) {
                    s.set(t, CEIL - 1, line, "mineflux:steel_casing");
                    s.set(line, CEIL - 1, t, "mineflux:steel_casing");
                }
            }
        }
        for (int x = -18; x <= 18; x += 12) {
            for (int z = -18; z <= 18; z += 12) {
                s.set(x, CEIL - 1, z, "mineflux:flux_panel");
                s.set(x, CEIL - 2, z, "minecraft:chain");
                s.set(x, CEIL - 3, z, "minecraft:chain");
                s.set(x, CEIL - 4, z, "minecraft:lantern[hanging=true]");
            }
        }
        for (int x = -24; x <= 24; x += 8)
            for (int z = -24; z <= 24; z += 8)
                s.set(x, CEIL, z, "mineflux:flux_panel");
    }

    private static void pillars(Sink s) {
        int[][] at = {{-12, -12}, {12, -12}, {-12, 12}, {12, 12}, {-24, -24}, {24, -24}, {-24, 24}, {24, 24}};
        for (int[] p : at) {
            for (int y = FLOOR + 1; y < CEIL - 1; y++)
                s.set(p[0], y, p[1], y % 5 == 0 ? "mineflux:flux_panel" : "mineflux:steel_casing");
        }
        // tubulação de cobre ao longo das paredes
        for (int t = -HALF + 1; t < HALF; t++) {
            s.set(t, FLOOR + 9, -HALF + 1, "minecraft:waxed_cut_copper");
            s.set(t, FLOOR + 9, HALF - 1, "minecraft:waxed_cut_copper");
            s.set(-HALF + 1, FLOOR + 9, t, "minecraft:waxed_cut_copper");
            s.set(HALF - 1, FLOOR + 9, t, "minecraft:waxed_cut_copper");
        }
    }

    /** Três arcos de mina (norte). Ficam selados até o módulo de minas. */
    private static void portals(Sink s) {
        String[] glass = {"minecraft:light_gray_stained_glass", "minecraft:purple_stained_glass", "minecraft:orange_stained_glass"};
        String[] accent = {"minecraft:raw_iron_block", "minecraft:amethyst_block", "minecraft:magma_block"};
        int z = -25;
        for (int i = 0; i < 3; i++) {
            int cx = (i - 1) * 12;
            fill(s, cx - 4, FLOOR + 1, z - 1, cx + 4, FLOOR + 8, z - 1, "minecraft:polished_blackstone_bricks");
            fill(s, cx - 3, FLOOR + 1, z, cx + 3, FLOOR + 7, z, "mineflux:steel_casing");
            fill(s, cx - 2, FLOOR + 1, z, cx + 2, FLOOR + 6, z, glass[i]);
            s.set(cx - 3, FLOOR + 8, z, accent[i]);
            s.set(cx, FLOOR + 8, z, "mineflux:flux_panel");
            s.set(cx + 3, FLOOR + 8, z, accent[i]);
            fill(s, cx - 4, FLOOR + 1, z + 1, cx - 4, FLOOR + 2, z + 1, accent[i]);
            fill(s, cx + 4, FLOOR + 1, z + 1, cx + 4, FLOOR + 2, z + 1, accent[i]);
            fill(s, cx - 2, FLOOR, z + 1, cx + 2, FLOOR, z + 4, "mineflux:hazard_stripe");
        }
    }

    /** Loja (leste). */
    private static void market(Sink s) {
        for (int z : new int[] {-7, 7}) {
            for (int x = 19; x <= 26; x += 7)
                fill(s, x, FLOOR + 1, z - 2, x, FLOOR + 4, z - 2, "minecraft:spruce_log");
            for (int x = 19; x <= 26; x++)
                fill(s, x, FLOOR + 5, z - 2, x, FLOOR + 5, z + 2, x % 2 == 0 ? "minecraft:yellow_wool" : "minecraft:black_wool");
            for (int x = 19; x <= 26; x += 7)
                fill(s, x, FLOOR + 1, z + 2, x, FLOOR + 4, z + 2, "minecraft:spruce_log");
        }
        fill(s, 23, FLOOR + 1, -3, 23, FLOOR + 1, 3, "minecraft:spruce_planks");
        String[] goods = {"minecraft:raw_iron_block", "minecraft:raw_gold_block", "minecraft:raw_copper_block", "minecraft:coal_block"};
        for (int i = 0; i < goods.length; i++) {
            s.set(27, FLOOR + 1, -6 + i * 4, goods[i]);
            s.set(27, FLOOR + 2, -6 + i * 4, goods[(i + 1) % goods.length]);
            s.set(23, FLOOR + 2, -3 + i * 2, "minecraft:lantern");
        }
    }

    /** Oficina (oeste). */
    private static void workshop(Sink s) {
        fill(s, -28, FLOOR + 1, -9, -28, FLOOR + 6, 9, "minecraft:bricks");
        for (int z = -8; z <= 8; z += 4) {
            s.set(-27, FLOOR + 1, z, "minecraft:blast_furnace[facing=east]");
            s.set(-27, FLOOR + 2, z, "minecraft:iron_bars");
            fill(s, -28, FLOOR + 7, z, -28, CEIL - 2, z, "minecraft:waxed_copper_block");
            s.set(-27, FLOOR + 4, z, "minecraft:waxed_copper_bulb[lit=true]");
        }
        s.set(-23, FLOOR + 1, -4, "minecraft:anvil[facing=north]");
        s.set(-23, FLOOR + 1, 4, "minecraft:smithing_table");
        s.set(-23, FLOOR + 1, -6, "minecraft:grindstone[face=floor,facing=east]");
        s.set(-23, FLOOR + 1, 6, "minecraft:crafting_table");
        for (int z = -9; z <= 9; z += 18)
            fill(s, -27, FLOOR + 1, z, -20, FLOOR + 1, z, "minecraft:iron_bars");
    }

    /** Arquivo de cartas (sul). */
    private static void archive(Sink s) {
        fill(s, -9, FLOOR + 1, 28, 9, FLOOR + 6, 28, "minecraft:bookshelf");
        for (int x = -9; x <= 9; x += 6) {
            fill(s, x, FLOOR + 1, 27, x, FLOOR + 6, 27, "minecraft:crying_obsidian");
            s.set(x, FLOOR + 7, 27, "minecraft:amethyst_block");
        }
        fill(s, -3, FLOOR, 18, 3, FLOOR, 26, "minecraft:purpur_block");
        String[] pedestals = {"minecraft:light_blue_stained_glass", "minecraft:purple_stained_glass",
                "minecraft:magenta_stained_glass", "minecraft:orange_stained_glass"};
        int[] xs = {-8, -5, 5, 8};
        for (int i = 0; i < 4; i++) {
            s.set(xs[i], FLOOR + 1, 22, "minecraft:gilded_blackstone");
            s.set(xs[i], FLOOR + 2, 22, pedestals[i]);
            s.set(xs[i], FLOOR + 3, 22, "minecraft:end_rod[facing=up]");
        }
    }

    private HubLayout() {}
}
