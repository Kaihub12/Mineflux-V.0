package br.com.mineflux.core;

/** Quatro câmaras da expedição inicial. Coordenadas relativas ao centro e ao piso do poço. */
final class MineRebuildEarly {
    static boolean build(MineLayout.Mine mine, HubLayout.Sink sink) {
        var b = new Builder(mine, sink);
        switch (mine) {
            case IRON -> b.ferrousYard();
            case CRYSTAL -> b.geodeNave();
            case MAGMA -> b.furnaceHall();
            case GLACIAL -> b.frozenStation();
            default -> { return false; }
        }
        return true;
    }

    private record Builder(MineLayout.Mine mine, HubLayout.Sink sink) {
        void put(int x, int h, int z, String material) {
            sink.set(mine.originX() + x, MineLayout.FLOOR + h, z, "minecraft:" + material);
        }
        void box(int x0,int y0,int z0,int x1,int y1,int z1,String material) {
            for (int x=x0;x<=x1;x++) for (int y=y0;y<=y1;y++) for (int z=z0;z<=z1;z++)
                put(x,y,z,material);
        }
        // O invólucro já fecha a câmara. O revestimento troca a textura e o perfil visual
        // das faces internas sem abrir vãos para fora e sem invadir a sala adjacente.
        void cladding() {
            for(int a=-14;a<=14;a++) for(int y=1;y<23;y++) {
                String b=switch(mine) {
                    case IRON -> y==12||y==15?"polished_deepslate":Math.floorMod(a,7)==0?
                        "polished_basalt[axis=y]":y<3?"andesite":"deepslate_tiles";
                    case CRYSTAL -> {
                        int facet=Math.floorMod(a+y/2,13);
                        yield facet==0?"calcite":facet<=2?"amethyst_block":"smooth_basalt";
                    }
                    case MAGMA -> y==2||y==9||y==18?"polished_blackstone":
                        (y>9&&Math.floorMod(a,7)==0?"cracked_polished_blackstone_bricks":"polished_blackstone_bricks");
                    case GLACIAL -> y<4?"polished_andesite":Math.floorMod(a-y,14)==0?
                        "blue_ice":y>17?"snow_block":"packed_ice";
                    default -> throw new IllegalStateException();
                };
                put(a,y,-14,b);put(a,y,14,b);put(-14,y,a,b);put(14,y,a,b);
            }
            for(int x=-13;x<=13;x++) for(int z=-13;z<=13;z++) {
                String b=switch(mine){
                    case IRON -> Math.floorMod(z,7)==0?"polished_basalt[axis=x]":"deepslate_tiles";
                    case CRYSTAL -> Math.abs(x)+Math.abs(z)>18?"amethyst_block":
                        (Math.floorMod(x-z,9)==0?"calcite":"smooth_basalt");
                    case MAGMA -> Math.abs(x)==7?"red_nether_bricks":"polished_blackstone";
                    case GLACIAL -> Math.floorMod(x+z/2,9)==0?"blue_ice":"packed_ice";
                    default -> throw new IllegalStateException();
                };
                put(x,23,z,b);
            }
        }
        // As duas faixas da galeria não elevam o piso. Nenhuma peça alcança o minério.
        void galleryFloor(String edge, String paving, String joint, String light) {
            cladding();
            for (int x=-13;x<=13;x++) for (int z=-13;z<=13;z++) {
                int r=Math.max(Math.abs(x),Math.abs(z));
                if (r <= MineLayout.PIT || (Math.abs(x)<=1 && z==12)) continue;
                int along=Math.abs(x)>Math.abs(z)?z:x;
                String block=r==9?edge : r==12&&Math.floorMod(along,6)==3?light
                    : r==12 || (r==13&&along%4==0)?joint : paving;
                put(x,0,z,block);
            }
            // Luminária de serviço na parede leste; saída e eixo das escadas livres.
            put(14,4,3,light);
        }

        void ferrousYard() {
            galleryFloor("polished_andesite","deepslate_tiles","polished_basalt[axis=y]","shroomlight");
            // Dois trilhos de translação na parede, pilares e contraventamento do pórtico.
            for (int side:new int[]{-1,1}) {
                for(int z=-12;z<=12;z++){
                    put(side*13,13,z,"polished_deepslate");
                    put(side*13,14,z,"smooth_stone");
                }
                for(int z:new int[]{-11,-5,1,8,12}) {
                    box(side*13,1,z,side*13,12,z,"polished_basalt[axis=y]");
                    put(side*12,12,z,"polished_andesite");
                }
                for(int h=14;h<=18;h++) {
                    put(side*12,h,-3,"deepslate_bricks");
                    put(side*12,h,1,"deepslate_bricks");
                    put(side*12,h,h-17,"polished_andesite");
                }
            }
            for(int x=-12;x<=12;x++) for(int z:new int[]{-3,0}) {
                put(x,15,z,"polished_deepslate");
                put(x,18,z,"smooth_stone");
                put(x,16+(Math.floorMod(x,4)==0||Math.floorMod(x,4)==3?0:1),z,"polished_andesite");
            }
            // Talha sobre o poço; o vão dos mordentes deixa ver o minério por baixo.
            box(-1,16,-3,1,17,0,"iron_block");
            put(0,17,0,"shroomlight");
            box(0,10,0,0,15,0,"chain[axis=y]");
            put(0,9,0,"shroomlight");
            box(-2,8,0,2,8,0,"polished_deepslate");
            put(-2,7,0,"iron_block");put(2,7,0,"iron_block");
            // Três moegas cheias encostadas ao paredão norte, longe da circulação.
            for(int x:new int[]{-8,0,8}) {
                box(x-2,1,-13,x+2,4,-12,"deepslate_bricks");
                box(x-1,3,-12,x+1,4,-12,"raw_iron_block");
                box(x-2,5,-13,x+2,5,-12,"polished_andesite");
                box(x-1,6,-13,x+1,6,-13,"raw_iron_block");
            }
        }

        void geodeNave() {
            galleryFloor("smooth_basalt","polished_deepslate","calcite","sea_lantern");
            // Três arcos apontados de calcita contornam uma nave aberta, sem colunas no poço.
            for(int z:new int[]{-9,0,9}) {
                for(int side:new int[]{-1,1}) {
                    box(side*13,1,z,side*13,9,z,"smooth_basalt");
                    for(int a=0;a<=13;a++) {
                        int x=side*a,h=21-a/2-Math.max(0,a-8);
                        put(x,h,z,"calcite");
                        put(x,h+1,z,"smooth_basalt");
                        if (a==3||a==8||a==12) put(x,h-1,z,"amethyst_block");
                    }
                }
            }
            // Rosácea escavada no paredão: fundo luminoso, duas bordas, quatro lóbulos.
            for(int x=-9;x<=9;x++) for(int dy=-8;dy<=8;dy++) {
                int d=Math.abs(x)+Math.abs(dy);
                if(d>9)continue;
                String block=d==9?"calcite":d==8?"smooth_basalt":
                    d==0?"sea_lantern":x==0||dy==0?"calcite":
                    Math.abs(x)==Math.abs(dy)?"amethyst_block":"purple_stained_glass";
                put(x,11+dy,-14,"sea_lantern");put(x,11+dy,-13,block);
            }
            // Espinha central, cravada na abóbada; prisma estreito, sem tampar a vista.
            box(0,10,0,0,20,0,"amethyst_block");
            for(int h=13;h<=17;h++) for(int side:new int[]{-1,1}) {
                put(side,h,0,"purple_stained_glass");put(0,h,side,"purple_stained_glass");
            }
            put(0,17,0,"sea_lantern");put(0,9,0,"sea_lantern");
            put(0,8,0,"amethyst_block");
            // Veios sólidos nas paredes. Clusters só sobre blocos de apoio.
            for(int side:new int[]{-1,1}) for(int z:new int[]{-11,-4,5,11}){
                int h=2+Math.floorMod(z+side,4);
                box(side*13,1,z,side*13,h,z,"amethyst_block");
                put(side*13,h+1,z,"amethyst_cluster[facing=up]");
            }
        }

        void furnaceHall() {
            galleryFloor("nether_bricks","polished_blackstone","red_nether_bricks","shroomlight");
            // Dois fornos verticais. O material incandescente é sólido; nenhum fogo, fluido ou magma no piso.
            for(int center:new int[]{-7,7}) {
                for(int h=1;h<=21;h++){
                    int w=h<=8?3:h<=11?2:1;
                    for(int dx=-w;dx<=w;dx++) {
                        put(center+dx,h,-13,h==1||h==8||h==11?"polished_blackstone":"nether_bricks");
                        if (h>=3&&h<=6&&Math.abs(dx)<w) {
                            put(center+dx,h,-13,"shroomlight");
                            put(center+dx,h,-12,dx==0?"polished_blackstone":"orange_stained_glass");
                        }
                    }
                }
                box(center-3,2,-12,center+3,2,-12,"gilded_blackstone");
            }
            // Duas galerias de alimentação com guias/juntas e bocas de inspeção.
            for(int side:new int[]{-1,1}) for(int z=-12;z<=10;z++){
                put(side*13,4,z,"polished_blackstone_bricks");
                put(side*13,5,z,z%5==0?"shroomlight":"red_nether_bricks");
                put(side*13,6,z,"polished_blackstone_bricks");
                if(z%5==0)put(side*12,5,z,"orange_stained_glass");
            }
            // Coletor de fumos octogonal afunila do capuz ao duto do teto.
            for(int h=9;h<=18;h++) {
                int r=h<12?4:h<15?3:2;
                for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                    int ax=Math.abs(x),az=Math.abs(z);
                    if(ax+az<=r+2 && (ax==r||az==r||ax+az==r+2))
                        put(x,h,z,h==9||h==12||h==15?"gilded_blackstone":"polished_blackstone_bricks");
                }
            }
            for(int z=-13;z<=0;z++)box(-1,18,z,1,20,z,"polished_blackstone");
            box(0,10,0,0,17,0,"chain[axis=y]");
            put(0,9,0,"shroomlight");put(0,17,0,"shroomlight");
        }

        void frozenStation() {
            galleryFloor("smooth_quartz","polished_andesite","smooth_stone","sea_lantern");
            // Plataforma técnica embutida na parede leste, com janelas vistas do centro.
            box(11,1,-10,13,7,-3,"polished_deepslate");
            for(int z=-9;z<=-4;z++){
                box(11,3,z,11,5,z,z%3==0?"iron_block":"light_blue_stained_glass");
                if(z%3!=0)box(12,3,z,12,5,z,"sea_lantern");
            }
            box(10,8,-11,13,8,-2,"smooth_stone");
            // Frente da geleira: altura desigual, paredes densas e exposição em camadas.
            for(int x=-13;x<=13;x++){
                int h=11+(13-x)/4 + (3-Math.abs(Math.floorMod(x+2,7)-3));
                for(int y=1;y<=h;y++){
                    int depth=y>h-3?1:y>h-8?2:3;
                    if (Math.abs(x)<3) depth=1;
                    for(int d=0;d<depth;d++)put(x,y,-14+d,
                        y==h?"snow_block":y+d==h-4?"blue_ice":"packed_ice");
                }
            }
            // Pórticos inclinados, teto de estação e pingentes presos ao teto.
            for(int z:new int[]{-8,0,8}) {
                for(int x=-13;x<=13;x++){
                    int h=18-Math.floorDiv(x+13,6);
                    put(x,h,z,"smooth_stone");put(x,h+1,z,"polished_deepslate");
                    if(x%6==0){put(x,h-1,z,"sea_lantern");put(x,h-2,z,"light_blue_stained_glass");}
                }
                for(int y=1;y<=18;y++)put(-13,y,z,"polished_basalt[axis=y]");
                for(int y=1;y<=14;y++)put(13,y,z,"polished_basalt[axis=y]");
            }
            box(0,10,0,0,15,0,"chain[axis=y]");
            put(0,17,0,"sea_lantern");put(0,9,0,"sea_lantern");
            // Sondas de gelo a oeste: o gelo nunca ocupa o caminho de piso metálico.
            for(int z:new int[]{-6,3,10}){
                box(-13,1,z,-12,3,z,"packed_ice");put(-12,4,z,"blue_ice");
                put(-12,5,z,"light_blue_stained_glass");
            }
        }
    }

    private MineRebuildEarly() {}
}
