package br.com.mineflux.core;

import br.com.mineflux.core.HubLayout.Sink;

/** Camada estática v39. As alturas são relativas ao piso da praça. */
final class FluxHeritage {
    private static final String BEAM="mineflux:flux_beam", RIM="mineflux:flux_reinforced_frame",
        AMBER="ochre_froglight", IVORY="cut_sandstone", DARK="dark_oak_planks", BAR="chain";
    private static void put(Sink s,int x,int h,int z,String b) {
        s.set(x,HubLayout.FLOOR+h,z,b.contains(":")?b:"minecraft:"+b);
    }
    static void build(Sink s) {
        // Liga a sala das caldeiras à forja e à mesa de módulos. Duas coifas de bocas diferentes.
        for(int x:new int[]{-96,-80}) {
            for(int h=10;h<=14;h++){
                put(s,x,h,-5,h==11?RIM:"mineflux:flux_pipe");
                if(h%2==0)put(s,x+1,h,-5,"mineflux:flux_gear_block");
            }
            for(int h=7;h<=9;h++){
                int width=10-h;
                for(int dx=-width;dx<=width;dx++)for(int dz=-1;dz<=1;dz++){
                    boolean border=Math.abs(dx)==width||Math.abs(dz)==1;
                    if(border||h==9)put(s,x+dx,h,-5+dz,h==7?RIM:"mineflux:flux_machine_casing");
                }
            }
            for(int dx=-2;dx<=2;dx++)
                put(s,x+dx,7,-5,dx%2==0?(x==-96?"shroomlight":"sea_lantern"):BEAM);
        }
        // Uma balança suspensa acompanha o lado de compra; os cofres recebem um facho único.
        for(int z:new int[]{43,51,59})for(int x:new int[]{28,58}){
            put(s,x,6,z,DARK);
            int n=x==28?2:1;
            for(int u=1;u<=n;u++)for(int side:new int[]{-1,1})put(s,x,6,z+side*u,u==n?AMBER:DARK);
        }
        // Luminárias em losango nas duas lombadas do arquivo.
        for(int z:new int[]{2,14}){
            for(int h=12;h<=14;h++)put(s,-46,h,z,BAR);
            for(int dx=-2;dx<=2;dx++)for(int dh=-2;dh<=2;dh++){
                int r=Math.abs(dx)+Math.abs(dh);
                if(r<=2)put(s,-46+dx,9+dh,z,r==2?IVORY:r==1?"purple_stained_glass":"pearlescent_froglight");
            }
        }
        // Nervuras da nave lateral, fora do eixo dos altares.
        for(int x:new int[]{53,69}){
            int dir=x==53?1:-1;
            for(int h=1;h<=9;h++)put(s,x,h,-66,h==1||h==8?IVORY:"mossy_stone_bricks");
            for(int u=1;u<=4;u++){
                put(s,x+dir*u,9+u,-66,IVORY);
                put(s,x+dir*u,8+u,-66,"dark_oak_wood");
            }
            put(s,x,10,-66,"moss_block");
            put(s,x+dir*3,10,-66,AMBER);
        }
        for(int x=58;x<=64;x++)put(s,x,13,-66,x==61?"mineflux:flux_sanctuary_trim":IVORY);
        canopy(s);
        gallery(s);
        // Cabo de carga sob a longarina da Doca. Não cruza os letreiros.
        for(int x=50;x<=52;x++){
            put(s,x,7,38,x==51?RIM:BAR);
            put(s,x,6,38,x==51?AMBER:"mineflux:flux_machine_casing");
        }
    }

    private static void canopy(Sink s){
        // Dois galhos em alturas diferentes guiam o olhar para a órbita sem invadi-la.
        for(int side:new int[]{-1,1}){
            int y=side<0?13:7, x=32+side*3;
            for(int t=1;t<=3;t++)
                put(s,32+side*t,y,-15,t==3?"stripped_dark_oak_wood":"dark_oak_wood");
            put(s,x,y+1,-15,"flowering_azalea_leaves[persistent=true]");
            put(s,x,y,-14,"azalea_leaves[persistent=true]");
            put(s,x,y-1,-15,"mangrove_roots");
            put(s,x,y-2,-15,AMBER);
            put(s,x-side,y+1,-15,"moss_block");
            put(s,x-side,y,-14,"amethyst_block");
        }
    }

    private static void gallery(Sink s){
        // O recorte da cornija repete o perfil da rocha. A chave e a passagem ficam livres.
        for(var mine:MineLayout.Mine.values()){
            int center=MineLayout.portalCenter(mine)[0];
            int z=MineLayout.portalPlaneZ(mine);
            int face=z-Integer.signum(z)*2;
            String stone=switch(mine){
                case IRON -> "stripped_spruce_wood";
                case CRYSTAL -> "amethyst_block";
                case MAGMA -> "polished_blackstone_bricks";
                case GLACIAL -> "packed_ice";
                case RADIOACTIVE -> "yellow_terracotta";
                case ABYSSAL -> "chiseled_deepslate";
                case COSMIC -> "purpur_pillar";
                case FLUX -> "mineflux:flux_prism_block";
            };
            int[] teeth=switch(mine){
                case IRON -> new int[]{3,1,1,1,1,1,3};
                case CRYSTAL -> new int[]{1,2,3,4,3,2,1};
                case MAGMA -> new int[]{3,2,1,3,1,2,3};
                case GLACIAL -> new int[]{1,4,1,2,3,1,2};
                case RADIOACTIVE -> new int[]{2,2,1,4,1,2,2};
                case ABYSSAL -> new int[]{4,2,2,1,2,2,4};
                case COSMIC -> new int[]{1,3,2,1,2,3,1};
                case FLUX -> new int[]{2,1,4,3,4,1,2};
            };
            put(s,center,13,face-Integer.signum(face-z),RIM);
            for(int j=0;j<7;j++)for(int t=0;t<teeth[j];t++){
                String material=t==0?BEAM:stone;
                if(t==teeth[j]-1 && t>1 && j%3==0)
                    material=mine.ordinal()<3?AMBER:"sea_lantern";
                put(s,center+j-3,13-t,face,material);
            }
        }
    }
    private FluxHeritage(){}
}
