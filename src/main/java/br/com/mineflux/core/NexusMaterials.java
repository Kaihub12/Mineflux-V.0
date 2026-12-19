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
                archive=Math.abs(x-NexusPlan.ARCHIVE_X)<=21&&Math.abs(z-NexusPlan.ARCHIVE_Z)<=21,
                market=Math.hypot(x-NexusPlan.MARKET_X,z-NexusPlan.MARKET_Z)<25, garden=Math.hypot(x-61,z+77)<22;
        // A base e as colunas usam grafite. Só as juntas oxidadas alimentam o anel.
        if(reactor){
            if(b.equals("light_gray_stained_glass") && h>0)return material("core_glass");
            if(b.equals("amethyst_block") && (h>=7 || h==4 && x==0 && z==0))return material("core_block");
            if(b.equals("sea_lantern"))return state;
            if(b.equals("polished_deepslate"))return material("steel_block");
            if(b.equals("polished_blackstone_bricks"))return material("reactor_shell");
            if(b.equals("waxed_cut_copper") && h>0)return material("reinforced_frame");
            if(b.contains("copper"))return material(h>0&&b.contains("oxidized")?"conduit":"beam");
        }
        if(b.contains("copper")){
            if(archive)return material("sanctuary_trim");
            if(market)return material("market_trim");
            if(garden)return material("garden_stone");
            if(workshop)return material(h>=11?"pipe":h<=2?"hazard_panel":"reinforced_frame");
            return material(b.contains("oxidized")?"conduit":"beam");
        }
        return switch(b){
            case "deepslate_bricks" -> material(workshop&&h>1?
                (h>6&&Math.floorMod(x+z+h,17)==0?"gear_block":"machine_casing"):"dark_bricks");
            case "deepslate_tiles" -> material(h<=1?(archive&&Math.floorMod(x+z,7)==0?"rune_tile":"steel_tiles"):"dark_panels");
            case "polished_deepslate" -> material(h==0?"steel_block":"reinforced_frame");
            case "polished_blackstone_bricks","polished_blackstone" -> material("dark_panels");
            case "sea_lantern" -> material("arcane_lamp");
            case "amethyst_block" -> garden&&h>6?material("crystal_cluster"):state;
            case "prismarine_bricks","dark_prismarine" -> material("prism_block");
            case "purpur_block" -> archive&&h<=1?material("rune_tile"):state;
            case "iron_block" -> workshop?material("gear_block"):state;
            case "bookshelf" -> archive?material("library_panel"):state;
            default -> state;
        };
    }
    private NexusMaterials(){}
}
