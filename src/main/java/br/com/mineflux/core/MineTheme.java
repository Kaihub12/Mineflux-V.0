package br.com.mineflux.core;

/** Identidade visual e evento de cada mina; sem dependência do cliente. */
public enum MineTheme {
    IRON("iron", 0xFFE5AF75, 1.15, 240, "deepslate_tiles", "cut_copper", "shroomlight", "iron_block", "orange_stained_glass"),
    CRYSTAL("crystal", 0xFFCDA4FF, 1.20, 0, "smooth_basalt", "amethyst_block", "sea_lantern", "calcite", "purple_stained_glass"),
    MAGMA("magma", 0xFFFF8056, 0.85, 720, "polished_blackstone_bricks", "red_nether_bricks", "shroomlight", "gilded_blackstone", "orange_stained_glass"),
    GLACIAL("glacial", 0xFF84DFFF, 1.30, 120, "snow_block", "blue_ice", "sea_lantern", "packed_ice", "light_blue_stained_glass"),
    RADIOACTIVE("radioactive", 0xFFB8F56D, 1.25, 420, "polished_blackstone_bricks", "lime_concrete", "ochre_froglight", "iron_block", "lime_stained_glass"),
    ABYSSAL("abyssal", 0xFFBD8EFF, 1.35, 600, "deepslate_tiles", "crying_obsidian", "sea_lantern", "obsidian", "purple_stained_glass"),
    COSMIC("cosmic", 0xFFF0C2FF, 1.40, 300, "purpur_block", "amethyst_block", "pearlescent_froglight", "purpur_pillar", "magenta_stained_glass"),
    FLUX("flux", 0xFF55F0E0, 1.45, 480, "oxidized_copper", "cyan_concrete", "sea_lantern", "cut_copper", "cyan_stained_glass");
    public final String key, wall, trim, light, column, glass;
    public final int color, warningAt;
    public final double multiplier;
    MineTheme(String key,int color,double multiplier,int warningAt,String wall,String trim,String light,String column,String glass) {
        this.key=key;this.color=color;this.multiplier=multiplier;this.warningAt=warningAt;
        this.wall="minecraft:"+wall;this.trim="minecraft:"+trim;this.light="minecraft:"+light;
        this.column="minecraft:"+column;this.glass="minecraft:"+glass;
    }
    public static MineTheme of(MineLayout.Mine mine){return valueOf(mine.name());}
    public int percent(){return (int)Math.round((multiplier-1)*100);}
}
