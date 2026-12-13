package br.com.mineflux.core;

import java.util.Set;

/** Palette of registered full-cube materials. Geometry, station coordinates and air stay intact. */
public final class NexusMaterials {
    public static final Set<String> IDS=Set.of(
        "mineflux:flux_steel_block",
        "mineflux:flux_steel_tiles",
        "mineflux:flux_dark_bricks",
        "mineflux:flux_dark_panels",
        "mineflux:flux_beam",
        "mineflux:flux_reinforced_frame",
        "mineflux:flux_machine_casing",
        "mineflux:flux_gear_block",
        "mineflux:flux_pipe",
        "mineflux:flux_conduit",
        "mineflux:flux_hazard_panel",
        "mineflux:flux_core_block",
        "mineflux:flux_core_glass",
        "mineflux:flux_arcane_lamp",
        "mineflux:flux_rune_tile",
        "mineflux:flux_prism_block",
        "mineflux:flux_crystal_cluster",
        "mineflux:flux_reactor_shell",
        "mineflux:flux_library_panel",
        "mineflux:flux_market_trim",
        "mineflux:flux_sanctuary_trim",
        "mineflux:flux_garden_stone"
    );
    private static String material(String id){return "mineflux:flux_"+id;}
    public static String at(int x,int y,int z,String state){
        if(!state.startsWith("minecraft:"))return state;
        if(NexusLore.at(x,y,z)!=null&&!state.equals("minecraft:air"))return material("rune_tile");
        String b=state.substring(10);
        int h=y-HubLayout.FLOOR;
        boolean reactor=Math.hypot(x,z)<=23, workshop=Math.abs(x+88)<=19&&Math.abs(z)<=18,
                archive=Math.abs(x+61)<=20&&Math.abs(z+77)<=20,
                market=Math.hypot(x,z-93)<25, garden=Math.hypot(x-61,z+77)<22;
        // Central structure stays graphite. Energy is confined to explicit accents.
        if(reactor){
            if(b.equals("cyan_concrete"))return material("conduit");
            if(b.equals("cyan_stained_glass")&&h>=5&&Math.hypot(x,z)<=8.1)return material("core_glass");
            if(b.equals("purple_stained_glass")&&h>=12&&h<=26&&Math.hypot(x,z)<=6)return state;
            if(b.equals("amethyst_block")&&h>=12&&h<=26)return material("core_block");
            if(b.equals("sea_lantern"))return state;
            if(b.equals("polished_deepslate"))return material("steel_block");
            if(b.equals("deepslate_tiles"))return material("steel_tiles");
            if(b.equals("deepslate_bricks"))return material("dark_bricks");
            if(b.equals("polished_blackstone_bricks"))return material("reactor_shell");
            if(b.contains("copper"))return material("beam");
        }
        if(b.contains("copper")){
            if(archive)return material("sanctuary_trim");
            if(market)return material("market_trim");
            if(garden)return material("garden_stone");
            if(workshop)return material(h>=11?"pipe":h<=2?"hazard_panel":"reinforced_frame");
            if(reactor)return material(h<=1?"conduit":"reactor_shell");
            return material(b.contains("oxidized")?"conduit":"beam");
        }
        return switch(b){
            case "deepslate_bricks" -> material(workshop&&h>1?
                (h>6&&Math.floorMod(x+z+h,17)==0?"gear_block":"machine_casing"):"dark_bricks");
            case "deepslate_tiles" -> material(h<=1?(archive&&Math.floorMod(x+z,7)==0?"rune_tile":"steel_tiles"):"dark_panels");
            case "polished_deepslate" -> material(h==0?"steel_block":"reinforced_frame");
            case "polished_blackstone_bricks","polished_blackstone" -> material(reactor?"reactor_shell":"dark_panels");
            case "sea_lantern" -> material("arcane_lamp");
            case "amethyst_block" -> reactor&&h>=8?material("core_block"):
                garden&&h>6?material("crystal_cluster"):state;
            case "purple_stained_glass" -> reactor&&h>=8?material("core_glass"):state;
            case "prismarine_bricks","dark_prismarine" -> material("prism_block");
            case "purpur_block" -> archive&&h<=1?material("rune_tile"):state;
            case "iron_block" -> workshop?material("gear_block"):state;
            case "bookshelf" -> archive?material("library_panel"):state;
            default -> state;
        };
    }
    private NexusMaterials(){}
}
