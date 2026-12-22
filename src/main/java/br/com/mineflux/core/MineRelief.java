package br.com.mineflux.core;

/** Frisos da parede norte, dois blocos de profundidade. As seções e a geologia
 * têm precedência. O envelope limpa a camada ao reutilizar o slot privado. */
final class MineRelief {
    private static final String RIB="mineflux:flux_reinforced_frame", LAMP="minecraft:ochre_froglight";
    private static final String COLD="minecraft:sea_lantern", ROCK="minecraft:polished_blackstone_bricks";
    private static final String ROOT="minecraft:dark_oak_wood";
    private final int origin;
    private final HubLayout.Sink out;
    private MineRelief(MineLayout.Mine m,HubLayout.Sink s){origin=m.originX();out=s;}

    private void tile(int x,int h,String state){
        if(Math.abs(x)>18||h<5||h>34)throw new IllegalArgumentException("Friso fora do fundo");
        out.set(origin+x,MineLayout.FLOOR+h,-19,state);
    }
    static void build(MineLayout.Mine m,HubLayout.Sink s){
        var wall=new MineRelief(m,s);
        for(int x=-17;x<=17;x++){
            int u=Math.abs(x);
            switch(m){
                case IRON -> {
                    wall.tile(x,12,ROOT);
                    wall.tile(x,13,RIB);
                    if(u%8==0){
                        for(int h=6;h<=18;h++)wall.tile(x,h,ROOT);
                        wall.tile(x,11,LAMP);
                    }
                    if(u%8==1)wall.tile(x,11,RIB);
                }
                case CRYSTAL -> {
                    int height=11+(17-u)/2+(u%5==0?5:0);
                    for(int h=9;h<=height;h++)wall.tile(x,h,h==height?COLD:
                        u%5<2?"minecraft:purple_stained_glass":"minecraft:purpur_pillar");
                }
                case MAGMA -> {
                    int top=9+u/2+u%3;
                    for(int h=6;h<=top;h++)wall.tile(x,h,h==top?"minecraft:shroomlight":
                        h==top-1?"minecraft:orange_terracotta":ROCK);
                }
                case GLACIAL -> {
                    int end=17-(u*7%11);
                    for(int h=end;h<=21;h++)wall.tile(x,h,h==21?"minecraft:snow_block":
                        h==end?COLD:"minecraft:light_blue_stained_glass");
                }
                case RADIOACTIVE -> {
                    for(int h=7;h<=16;h++)wall.tile(x,h,h==7||h==16?
                        ((x+h&2)==0?"minecraft:yellow_concrete":ROCK):
                        u%6==0?RIB:h==14?"minecraft:verdant_froglight":"minecraft:green_terracotta");
                }
                case ABYSSAL -> {
                    if(u%7<=2)for(int h=5;h<=27-u/2;h++)
                        wall.tile(x,h,h%8==0?"minecraft:chiseled_deepslate":ROCK);
                    if(u%7==1)wall.tile(x,20-u/2,COLD);
                }
                case COSMIC -> {
                    for(int h=7;h<=31;h++){
                        int r=x*x+(h-19)*(h-19);
                        if(r<=6||Math.abs(r-121)<=10||Math.abs(r-49)<=6)
                            wall.tile(x,h,u%6==0?COLD:"minecraft:purpur_block");
                    }
                }
                case FLUX -> {
                    for(int h=6;h<=22;h++)if(u<=1||Math.abs(h-10-u/2)<=1||Math.abs(h-8+u/3)<=1)
                        wall.tile(x,h,u==0||h==10+u/2?"mineflux:flux_conduit":ROOT);
                    if(u<=3)wall.tile(x,23-u,LAMP);
                }
            }
        }
    }
}
