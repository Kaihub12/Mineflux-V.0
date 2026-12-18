package br.com.mineflux.core;

/** Instalação estática atrás da guarda: uma peça de serviço distinta e luz filtrada. */
final class MineFinishing {
    private static final String CASE="mineflux:steel_casing", FRAME="mineflux:flux_reinforced_frame",
            AMBER="minecraft:ochre_froglight", PANEL="mineflux:flux_hazard_panel";

    // Faces ocupam apenas o estrado baixo que as seções deixam livre. Não invadem os planos da rocha.
    private record Station(int side,int z,String body,String face,String trim,boolean cold) {}

    static void build(MineLayout.Mine mine,HubLayout.Sink sink){
        Station station=switch(mine){
            case IRON -> new Station(1,-7,"iron_block","polished_andesite","yellow_terracotta",false);
            case CRYSTAL -> new Station(-1,-3,"smooth_basalt","calcite","amethyst_block",true);
            case MAGMA -> new Station(1,-2,"polished_blackstone_bricks","smooth_basalt","red_nether_bricks",false);
            case GLACIAL -> new Station(-1,1,"packed_ice","snow_block","blue_ice",true);
            case RADIOACTIVE -> new Station(1,1,"polished_andesite","iron_block","lime_terracotta",false);
            case ABYSSAL -> new Station(-1,-7,"cobbled_deepslate","polished_deepslate","polished_basalt",false);
            case COSMIC -> new Station(1,0,"purpur_block","calcite","purple_terracotta",true);
            case FLUX -> new Station(-1,2,"obsidian","polished_deepslate","cyan_terracotta",false);
        };
        int ox=mine.originX(),side=station.side,z=station.z;
        for(int a=-2;a<=2;a++){
            // Berço, fonte de luz atrás do vidro e cobertura escura: só a boca ilumina a faixa.
            set(sink,ox+side*16,1,z+a,a==0 ? PANEL : CASE);
            set(sink,ox+side*17,1,z+a,"minecraft:"+station.body);
            set(sink,ox+side*17,2,z+a,Math.abs(a)==1 ? station.cold ? "minecraft:sea_lantern" : AMBER :
                    "minecraft:"+station.face);
            set(sink,ox+side*16,2,z+a,Math.abs(a)==1 ?
                    station.cold ? "minecraft:light_blue_stained_glass" : "minecraft:orange_stained_glass"
                    : a==0 ? "minecraft:"+station.trim : FRAME);
            set(sink,ox+side*17,3,z+a,Math.abs(a)==2 ? FRAME : "minecraft:"+station.body);
            set(sink,ox+side*16,3,z+a,FRAME);
        }
        // Canal curto sobre o estrado externo do outro lado: marca manutenção, não um novo caminho.
        for(int a=-1;a<=1;a++)set(sink,ox-side*16,0,z+a,a==0 ? AMBER : FRAME);
    }

    private static void set(HubLayout.Sink s,int x,int h,int z,String id){
        s.set(x,MineLayout.FLOOR+h,z,id);
    }

    private MineFinishing(){}
}
