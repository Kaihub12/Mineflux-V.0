package br.com.mineflux.core;

import java.util.Random;

/**
 * Desenho das minas, sem dependência do Minecraft. Todas ficam na dimensão mineflux:mines,
 * separadas no eixo x. Cada uma é uma câmara com um poço de minério regenerável no centro.
 */
public final class MineLayout {
    /** Revisão da planta fixa. A sala privada é construída no início de uma nova rodada. */
    public static final int VERSION = 11;
    public static final int FLOOR = 64;
    public static final int PIT = 8;      // poço de 17x17
    public static final int DEPTH = 12;
    public static final int ROOM = 14;    // paredes em +-ROOM
    public static final int CEIL = FLOOR + 23;
    // A caixa de jogo continua com ROOM=14; a extensão é o palco cênico,
    // reservado à mesma arena gerada e separado do piso por um guarda-corpo.
    public static final int SCENIC_ROOM = 20;
    public static final int SCENIC_CEIL = FLOOR + 37;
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
                new int[] {42, 21, 10, 14, 8, 5}),
        GLACIAL(12000, 480, "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:sea_lantern",
                new String[] {"packed_ice", "blue_ice", "deepslate_lapis_ore", "deepslate_diamond_ore", "emerald_ore"},
                new int[] {35, 25, 20, 14, 6}),
        RADIOACTIVE(55000, 540, "minecraft:polished_blackstone", "minecraft:lime_concrete", "minecraft:ochre_froglight",
                new String[] {"deepslate_redstone_ore", "deepslate_emerald_ore", "deepslate_gold_ore", "deepslate_diamond_ore", "glowstone"},
                new int[] {30, 24, 20, 16, 10}),
        ABYSSAL(225000, 600, "minecraft:deepslate_tiles", "minecraft:crying_obsidian", "minecraft:sea_lantern",
                new String[] {"deepslate", "deepslate_lapis_ore", "deepslate_diamond_ore", "deepslate_emerald_ore", "amethyst_block"},
                new int[] {0, 8, 30, 50, 12}),
        COSMIC(1000000, 660, "minecraft:purpur_block", "minecraft:amethyst_block", "minecraft:end_rod",
                new String[] {"purpur_block", "nether_quartz_ore", "diamond_ore", "emerald_ore", "amethyst_block"},
                new int[] {0, 40, 25, 30, 5}),
        FLUX(5500000, 720, "minecraft:oxidized_copper", "minecraft:cyan_concrete", "minecraft:sea_lantern",
                new String[] {"copper_ore", "deepslate_gold_ore", "deepslate_diamond_ore", "deepslate_emerald_ore", "ancient_debris"},
                new int[] {25, 24, 21, 18, 12});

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
        if (y != HubLayout.FLOOR + 1) return null;
        for (Mine mine : Mine.values()) {
            int[] p = portalCenter(mine);
            if (z == p[1] && Math.abs(x - p[0]) <= 2) return mine;
        }
        return null;
    }

    /** Centros frontais da galeria, usados pelos gatilhos de entrada e pelos displays. */
    public static int[] portalCenter(Mine mine) {
        int i=mine.ordinal();return new int[]{70+(i%4)*12,i<4?-11:11};
    }

    public static int portalPlaneZ(Mine mine){return mine.ordinal()<4?-13:13;}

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
                for (int y = FLOOR - DEPTH + 1; y <= FLOOR; y++) {
                    String b = null;
                    if (ring == ROOM) b = mine.wall;
                    else if (y < FLOOR) b = ring == PIT + 1 ? "mineflux:steel_casing" : ring > PIT + 1 ? mine.wall : null;
                    else if (ring == PIT + 1) b = "mineflux:hazard_stripe";
                    else if (ring > PIT) b = "mineflux:steel_floor";
                    if (b != null) s.set(ox + dx, y, z, b);
                }
            }
        }
        for (int y = FLOOR - DEPTH + 1; y <= FLOOR; y++) {
            s.set(ox, y, -PIT, "minecraft:ladder[facing=south]");
            s.set(ox, y, PIT, "minecraft:ladder[facing=north]");
        }
        scenicEnvelope(mine,s);
        MineRelief.build(mine,s);
        MineGeology.build(mine,s);
        // Seção e marco acima da área de jogo, depois da rocha de fundo.
        MineSections.build(mine,s);
        MineFinishing.build(mine,s);
        RamalInterrompido.mine(mine,s);
        // Nenhuma máquina, ruína ou adereço pode abrir a borda da circulação.
        MineTheme theme=MineTheme.of(mine);
        for(int dx=-ROOM;dx<=ROOM;dx++) for(int z=-ROOM;z<=ROOM;z++){
            if(Math.max(Math.abs(dx),Math.abs(z))!=ROOM) continue;
            s.set(ox+dx,FLOOR+1,z,"mineflux:steel_casing");
            s.set(ox+dx,FLOOR+2,z,theme.glass);
        }
        exit(mine, s);
        MineWorkfaces.build(mine, s);
    }

    /** Reinstala apenas a caixa cênica do slot, inclusive o ar sobre o teto antigo. */
    private static void scenicEnvelope(Mine mine, HubLayout.Sink s){
        MineTheme theme=MineTheme.of(mine);
        int ox=mine.originX();
        for(int dx=-SCENIC_ROOM;dx<=SCENIC_ROOM;dx++) for(int z=-SCENIC_ROOM;z<=SCENIC_ROOM;z++){
            int ring=Math.max(Math.abs(dx),Math.abs(z));
            if(ring>ROOM) s.set(ox+dx,FLOOR,z,ring==ROOM+1?"mineflux:hazard_stripe":theme.wall);
            for(int y=FLOOR+1;y<=SCENIC_CEIL;y++){
                int h=y-FLOOR;
                String material="minecraft:air";
                if(y==SCENIC_CEIL)
                    material=(Math.abs(dx)==11||Math.abs(z)==11) && (dx%7==0||z%7==0)
                            ? theme.light : "mineflux:steel_casing";
                else if(ring==SCENIC_ROOM)
                    material=dx%8==0||z%8==0?"mineflux:steel_casing":h==4||h==29?theme.trim:theme.wall;
                s.set(ox+dx,y,z,material);
            }
        }
    }

    /** Oito ambientes com molduras, vitrais e luzes integradas. Não toca no poço nem na circulação central. */
    private static void architecture(Mine mine, HubLayout.Sink s) {
        MineTheme t=MineTheme.of(mine);int ox=mine.originX();
        for(int side:new int[]{-1,1}) {
            for(int a=-12;a<=12;a++) {
                for(int y=FLOOR+1;y<CEIL;y++) {
                    int h=y-FLOOR;
                    boolean frame=a%6==0||h==1||h==9;
                    String block=frame?t.column:(h==3||h==7)?t.trim:t.wall;
                    if(!frame&&Math.abs(a%6)==3&&h>=4&&h<=6)block=t.light;
                    s.set(ox+side*ROOM,y,a,block);
                    s.set(ox+a,y,side*ROOM,block);
                }
            }
            // Pilares de parede com vitrais iluminados, longe do spawn e da saída.
            for(int a:new int[]{-11,-5,5,11}) {
                for(int h=2;h<=7;h++) {
                    s.set(ox+side*13,FLOOR+h,a,h==2||h==7?t.trim:h==4||h==5?t.light:t.glass);
                    s.set(ox+a,FLOOR+h,side*13,h==2||h==7?t.trim:h==4||h==5?t.light:t.glass);
                }
            }
        }
        // Desenhos de teto distintos por mina, em blocos reais emissivos.
        for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
            int d=x*x+z*z; boolean pattern=switch(mine){
                case IRON -> Math.abs(x)==6||Math.abs(z)==6;
                case CRYSTAL -> Math.abs(x)+Math.abs(z)==11||Math.abs(x)+Math.abs(z)==6;
                case MAGMA -> Math.abs(z)==8||Math.abs(z)==3&&Math.abs(x)<9;
                case GLACIAL -> (x==z||x==-z)&&Math.abs(x)>2;
                case RADIOACTIVE -> Math.abs(x)==Math.abs(z)&&Math.abs(x)%3==0||Math.abs(x)==10||Math.abs(z)==10;
                case ABYSSAL -> d>=68&&d<=82||d>=16&&d<=24;
                case COSMIC -> d>=90&&d<=110||d>=32&&d<=45||x==0&&z==0;
                case FLUX -> (Math.abs(x)%5==0&&Math.abs(z)<11)||(Math.abs(z)%5==0&&Math.abs(x)<11);
            };
            if(pattern)s.set(ox+x,CEIL,z,t.light);
            else if((x+z)%7==0)s.set(ox+x,CEIL,z,t.trim);
        }
        // Bordas do piso: faixas seguras, sem gelo escorregadio, magma ou blocos que machucam.
        for(int a=-12;a<=12;a++)for(int side:new int[]{-1,1}){
            if(Math.abs(a)<=2)continue;
            String b=a%3==0?t.light:t.trim;
            s.set(ox+side*12,FLOOR,a,b);s.set(ox+a,FLOOR,side*12,b);
        }
    }

    /** Máquinas cenográficas próprias por bioma; deixam poço, spawn e saída livres. */
    private static void themedInstallations(Mine mine, HubLayout.Sink s) {
        int ox=mine.originX();
        for(int side:new int[]{-1,1}) {
            int x=ox+side*10, z=0;
            switch(mine) {
                case GLACIAL -> {
                    for(int y=FLOOR+1;y<=FLOOR+4;y++)s.set(x,y,z,"minecraft:packed_ice");
                    s.set(x,FLOOR+5,z,"minecraft:sea_lantern");s.set(x+side,FLOOR+2,z,"minecraft:blue_ice");
                    s.set(x,FLOOR+1,z+side*2,"minecraft:light_blue_stained_glass");
                }
                case RADIOACTIVE -> {
                    s.set(x,FLOOR+1,z,"minecraft:iron_block");s.set(x,FLOOR+2,z,"minecraft:lime_stained_glass");
                    s.set(x,FLOOR+3,z,"minecraft:lime_stained_glass");s.set(x,FLOOR+4,z,"minecraft:chain");
                    s.set(x+side,FLOOR+1,z,"minecraft:lightning_rod[facing=up]");
                }
                case ABYSSAL -> {
                    for(int y=FLOOR+1;y<=FLOOR+4;y++)s.set(x,y,z,"minecraft:crying_obsidian");
                    s.set(x,FLOOR+5,z,"minecraft:amethyst_cluster[facing=up]");
                    s.set(x-side,FLOOR+2,z,"minecraft:purple_stained_glass");
                }
                case COSMIC -> {
                    s.set(x,FLOOR+1,z,"minecraft:purpur_pillar[axis=y]");s.set(x,FLOOR+2,z,"minecraft:purpur_pillar[axis=y]");
                    s.set(x,FLOOR+3,z,"minecraft:end_rod[facing=up]");s.set(x+side*2,FLOOR+2,z,"minecraft:end_rod[facing=up]");
                }
                case FLUX -> {
                    s.set(x,FLOOR+1,z,"minecraft:cut_copper");s.set(x,FLOOR+2,z,"minecraft:cyan_stained_glass");
                    s.set(x,FLOOR+3,z,"minecraft:sea_lantern");s.set(x,FLOOR+4,z,"minecraft:lightning_rod[facing=up]");
                    s.set(x+side,FLOOR+2,z,"minecraft:oxidized_copper");
                }
                default -> { }
            }
        }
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
                s.set(ox + dx, CEIL - 3, sz, mine.lamp.endsWith("lantern") && !mine.lamp.endsWith("sea_lantern") ? mine.lamp + "[hanging=true]" : mine.lamp);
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

