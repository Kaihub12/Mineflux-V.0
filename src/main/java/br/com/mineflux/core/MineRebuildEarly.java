package br.com.mineflux.core;

/** Quatro câmaras da expedição inicial. As peças monumentais não são mineráveis. */
final class MineRebuildEarly {
    static boolean build(MineLayout.Mine mine, HubLayout.Sink sink) {
        var b = new Builder(mine, sink);
        switch (mine) {
            case IRON -> b.excavator();
            case CRYSTAL -> b.geode();
            case MAGMA -> b.furnace();
            case GLACIAL -> b.glacier();
            default -> { return false; }
        }
        return true;
    }

    private record Builder(MineLayout.Mine mine, HubLayout.Sink sink) {
        void put(int x, int h, int z, String material) {
            sink.set(mine.originX() + x, MineLayout.FLOOR + h, z, "minecraft:" + material);
        }

        void box(int x0,int y0,int z0,int x1,int y1,int z1,String material) {
            for(int x=x0;x<=x1;x++) for(int y=y0;y<=y1;y++) for(int z=z0;z<=z1;z++)
                put(x,y,z,material);
        }

        void beam(int x0,int y0,int z0,int x1,int y1,int z1,int radius,String material) {
            int n=Math.max(Math.abs(x1-x0),Math.max(Math.abs(y1-y0),Math.abs(z1-z0)));
            for(int i=0;i<=n;i++) {
                int x=x0+(int)Math.round((x1-x0)*(double)i/n);
                int y=y0+(int)Math.round((y1-y0)*(double)i/n);
                int z=z0+(int)Math.round((z1-z0)*(double)i/n);
                box(x-radius,y-radius,z-radius,x+radius,y+radius,z+radius,material);
            }
        }

        // Sinalização familiar dentro da galeria; o monumento fica longe dos patamares.
        void galleryFloor(String edge,String paving,String joint,String light) {
            for(int x=-13;x<=13;x++) for(int z=-13;z<=13;z++) {
                int r=Math.max(Math.abs(x),Math.abs(z));
                if(r<=MineLayout.PIT || (Math.abs(x)<=1 && z==12)) continue;
                int along=Math.abs(x)>Math.abs(z)?z:x;
                put(x,0,z,r==9?edge:r==12&&Math.floorMod(along,6)==3?light:
                        r==12||r==13&&along%4==0?joint:paving);
            }
            // Preserva a pequena baliza de inspeção a leste, sob a cenografia maior.
            box(14,3,3,14,5,3,paving);
            put(14,4,3,light);
        }

        // O jogador chega em z=10, de frente para -z. A placa em V abre para as
        // duas galerias laterais, não para o poço. É tinta no piso, sem degraus.
        void arrivalDeck(String stripe,String edging,String lamp) {
            for(int side:new int[]{-1,1}) {
                for(int a=1;a<=13;a++){
                    int x=side*a;
                    int z=a<5?10:9;
                    put(x,0,z,a==6||a==11?lamp:stripe);
                    put(x,0,z+1,edging);
                }
                // Balizas nos cantos, não sobre o gatilho de saída em z=12.
                for(int z:new int[]{5,0,-5,-10}) put(side*11,0,z,lamp);
            }
        }

        void excavator() {
            galleryFloor("polished_andesite","deepslate_tiles","polished_basalt","shroomlight");
            arrivalDeck("yellow_terracotta","polished_deepslate","shroomlight");
            // 1º plano: garras do ponto de inspeção, afastadas dos olhos e da cabeça.
            for(int side:new int[]{-1,1}) {
                int x=side*5;
                box(x-1,4,6,x+1,7,7,"polished_deepslate");
                box(x,6,6,x,15,6,"iron_block");
                put(x-side,4,7,"shroomlight");
                put(x-side,5,7,"yellow_concrete");
                box(Math.min(side*5,side*14),13,6,Math.max(side*5,side*14),13,7,"polished_deepslate");
            }
            // 2º plano: os berços de carga dirigem a vista para o braço, sem bloquear o poço.
            for(int z:new int[]{1,-4,-9}) {
                box(-13,4,z-1,-11,5,z+1,"polished_deepslate");
                box(-13,6,z,-11,6,z,"iron_block");
                put(-11,5,z+1,"shroomlight");
            }
            // A máquina fica no recuo noroeste. As duas esteiras deixam o chassi vazado.
            for(int axle:new int[]{-18,-15}) {
                box(axle-1,2,-17,axle+1,4,-5,"deepslate_tiles");
                box(axle-1,1,-16,axle+1,5,-6,"polished_deepslate");
                for(int z=-16;z<=-6;z+=2) {
                    box(axle-1,1,z,axle+1,1,z,"iron_block");
                    box(axle-1,5,z,axle+1,5,z,"polished_andesite");
                    put(axle-1,3,z,"smooth_stone");
                    put(axle+1,3,z,"smooth_stone");
                }
            }
            box(-18,6,-17,-10,7,-5,"polished_deepslate");
            box(-17,8,-16,-11,12,-8,"yellow_terracotta");
            box(-17,8,-16,-11,8,-7,"yellow_concrete");
            for(int z=-15;z<=-12;z++) {
                put(-11,10,z,"deepslate_tiles");
                put(-11,11,z,"deepslate_tiles");
            }
            box(-17,13,-9,-14,16,-6,"polished_deepslate");
            box(-16,14,-6,-15,15,-6,"light_blue_stained_glass");
            // O indicador azul no plano baixo deixa ler a cabine sem olhar para cima.
            box(-16,9,-7,-12,10,-7,"light_blue_stained_glass");
            box(-16,9,-8,-12,10,-8,"sea_lantern");
            put(-14,8,-7,"iron_block");
            box(-14,14,-8,-14,15,-7,"light_blue_stained_glass");
            box(-18,17,-10,-14,17,-5,"yellow_terracotta");
            put(-14,14,-6,"shroomlight");

            // Dois perfis da lança e a biela hidráulica exposta criam uma silhueta articulada.
            for(int offset:new int[]{-1,1}) {
                beam(-14,12,-14+offset,-7,30,-9+offset,1,"yellow_terracotta");
                beam(-7,30,-9+offset,2,29,-5+offset,1,"yellow_terracotta");
                beam(2,29,-5+offset,5,16,-9+offset,1,"polished_deepslate");
                beam(-13,11,-16+offset,-6,24,-12+offset,0,"iron_block");
                beam(-13,11,-16+offset,-10,17,-14+offset,1,"polished_basalt");
                beam(-7,29,-9+offset,-1,25,-7+offset,0,"iron_block");
            }
            for(var joint:new int[][]{{-14,13,-14},{-7,30,-9},{2,29,-5},{5,16,-9}}) {
                box(joint[0]-1,joint[1]-1,joint[2]-3,joint[0]+1,joint[1]+1,joint[2]+3,"polished_deepslate");
                box(joint[0],joint[1],joint[2]-3,joint[0],joint[1],joint[2]+3,"iron_block");
            }
            put(-7,32,-9,"shroomlight");
            // Pá aberta para a galeria. Dentes independentes mostram o vazio por dentro.
            box(2,13,-11,8,15,-10,"polished_deepslate");
            box(2,11,-10,8,13,-9,"polished_deepslate");
            box(2,10,-9,8,10,-6,"smooth_stone");
            for(int x:new int[]{2,8}) {
                box(x,11,-9,x,14,-6,"yellow_terracotta");
                put(x,11,-6,"shroomlight");
            }
            for(int x=2;x<=8;x+=2) {
                put(x,10,-5,"iron_block");
                put(x,9,-4,"iron_block");
                put(x,10,-4,"iron_block");
            }
            put(5,12,-7,"shroomlight");

            // Rochas em patamares e carregamento a leste, menores que a máquina.
            for(int x=-18;x<=18;x++) for(int h=3;h<=34;h++) {
                int z=-19+(Math.floorMod(x*x+7*(h/4),13)<4?1:0);
                put(x,h,z,h%8==0?"polished_deepslate":
                    Math.floorMod(x+h/3,11)==0?"raw_iron_block":"deepslate_bricks");
            }
            for(int z:new int[]{-12,0,11}) {
                box(17,3,z-2,19,6,z+2,"polished_deepslate");
                box(16,7,z-3,19,7,z+3,"polished_andesite");
                box(17,8,z-1,18,8,z+1,"raw_iron_block");
            }
        }

        void geode() {
            galleryFloor("smooth_basalt","polished_deepslate","calcite","sea_lantern");
            arrivalDeck("amethyst_block","smooth_basalt","sea_lantern");
            // Dentes de calcita em primeiro plano, com a navalha roxa voltada à câmera.
            for(int side:new int[]{-1,1}) {
                for(int h=4;h<=13;h++){
                    int x=side*(4+(h-4)/4);
                    box(x-1,h,6,x+1,h,7,"calcite");
                    put(x,h,7,h%4==0?"sea_lantern":"amethyst_block");
                }
                beam(side*6,13,6,side*15,24,6,0,"smooth_basalt");
                // Facetas de transição em segundo plano mantêm livre o eixo óptico.
                beam(side*12,4,2,side*9,11,-5,1,"smooth_basalt");
                beam(side*11,5,2,side*8,11,-5,0,"amethyst_block");
                put(side*10,8,-2,"sea_lantern");
            }
            // Costelas de 37 blocos no vão: piso junto às paredes, corredor central sempre livre.
            for(int z:new int[]{-13,0,13}) for(int side:new int[]{-1,1}) {
                box(side*18,2,z-1,side*18,18,z+1,"smooth_basalt");
                box(side*17,7,z,side*17,16,z,"calcite");
                for(int a=0;a<=18;a++) {
                    int h=34-a/2-Math.max(0,a-11),x=side*a;
                    box(x,h-2,z-1,x,h,z+1,"calcite");
                    box(x,h+1,z-1,x,h+1,z+1,"smooth_basalt");
                    put(x,h-3,z,(a==4||a==11||a==17)?"sea_lantern":"amethyst_block");
                }
            }
            // Geodo: face aberta em camadas, não um vitral retangular na parede.
            for(int x=-18;x<=18;x++) for(int h=4;h<=35;h++) {
                int a=Math.abs(x),b=Math.abs(h-20);
                int depth=2*a+3*b+Math.floorMod(31*x+17*h,7)/2;
                int z=-19+Math.max(0,(depth-26)/8);
                if(z>-14) z=-14;
                String block=depth<13?"sea_lantern":depth<29?(depth%6<2?"calcite":"amethyst_block"):
                        depth<43?"amethyst_block":depth<49?"calcite":"smooth_basalt";
                put(x,h,z,block);
                if(depth<20) put(x,h,z+1,depth%5==0?"magenta_stained_glass":"purple_stained_glass");
                if(depth>=49&&depth<58&&h%3==0) put(x,h,z+1,"calcite");
            }
            // Prisma facetado: afunila no ápice inferior, e balizas surgem nas arestas.
            shard(0,8,-6,7,26,0);
            shard(-12,12,-12,4,22,2);
            shard(12,14,-13,4,20,-2);
            put(0,8,-6,"sea_lantern");
            for (int h=10;h<=19;h+=3) {
                int r=Math.min(7,Math.min((h-8)/2,1+(34-h)/3));
                put(0,h,-6+r,"sea_lantern");
            }
            for(int side:new int[]{-1,1}) for(int z:new int[]{-15,-7,6,13}) {
                int h=7+Math.floorMod(z+side,5);
                box(side*17,3,z,side*17,h,z,"amethyst_block");
                put(side*17,h+1,z,"amethyst_cluster[facing=up]");
                put(side*16,h,z,"sea_lantern");
            }
        }

        void shard(int cx,int foot,int cz,int size,int height,int drift) {
            for(int i=0;i<=height;i++) {
                int r=Math.min(size,Math.min(i/2,1+(height-i)/3));
                int mid=cx+drift*i/height;
                for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) {
                    int d=Math.abs(x)+Math.abs(z);
                    if(d>r+Math.max(0,r-2)) continue;
                    if(Math.abs(x)==r||Math.abs(z)==r||d==r+Math.max(0,r-2)||i%4==0) {
                        put(mid+x,foot+i,cz+z,(x==-r||z==-r)&&i%6==2?"sea_lantern":
                            x==r||z==r?"purple_stained_glass":"amethyst_block");
                    }
                }
            }
        }

        void furnace() {
            galleryFloor("nether_bricks","polished_blackstone","red_nether_bricks","shroomlight");
            arrivalDeck("red_nether_bricks","polished_blackstone","shroomlight");
            // Dutos no limiar: metal escuro, com uma junta laranja para cada lado.
            for(int side:new int[]{-1,1}) {
                int x=side*5;
                box(x-1,4,6,x+1,6,8,"polished_blackstone");
                box(x,6,7,x,14,7,"gilded_blackstone");
                put(x-side,5,8,"orange_stained_glass");
                put(x-side,5,7,"shroomlight");
                box(Math.min(x,side*13),13,6,Math.max(x,side*13),14,7,"polished_blackstone_bricks");
                // Os respiradouros baixos seguem para a boca, não para o caminho do jogador.
                for(int z:new int[]{2,-4,-10}){
                    box(side*12,4,z-1,side*12,6,z+1,"gilded_blackstone");
                    put(side*12,5,z+1,"orange_stained_glass");
                    put(side*12,5,z,"shroomlight");
                }
            }
            // A boca é um vão recuado em vez de textura na parede. Todo o material quente é sólido.
            for(int h=3;h<=31;h++) {
                int w=h<=20?13:13-(h-20)/2;
                for(int x=-w;x<=w;x++) {
                    int recess=Math.min(w-Math.abs(x),Math.min(h-3,31-h));
                    if(recess>=4) {
                        int flow=x-Math.floorDiv(h-11,3);
                        boolean bright=Math.abs(flow)<=1 || Math.abs(flow+6)<=1 && h<20 ||
                                Math.abs(flow-5)<=1 && h<15;
                        put(x,h,-18,bright?"shroomlight":"red_nether_bricks");
                        put(x,h,-17,bright?"orange_stained_glass":"red_stained_glass");
                        if(Math.abs(x)==7&&h<19) put(x,h,-16,"polished_blackstone_bricks");
                    } else {
                        box(x,h,-18,x,h,-13+(recess/2),recess<=1?"polished_blackstone":
                            (h+x)%4==0?"gilded_blackstone":"polished_blackstone_bricks");
                        if(recess==3&&(x%3==0||h%3==0)) put(x,h,-14,"shroomlight");
                    }
                }
            }
            // Dois respiradouros enormes e o tubo de tiragem fundem o forno com a abóbada.
            for(int side:new int[]{-1,1}) {
                int x=side*16;
                box(x-2,3,-18,x+2,11,-14,"polished_blackstone");
                for(int h=12;h<=36;h++) {
                    String ring=h%6==0?"gilded_blackstone":"polished_blackstone_bricks";
                    box(x-1,h,-17,x+1,h,-15,ring);
                    put(x,h,-14,h%6==0?"shroomlight":"red_nether_bricks");
                }
                // Canal de escória selado; escorre visualmente para fora do forno e segue na parede.
                for(int z=-16;z<=13;z++) {
                    int y=8-(z+16)/8;
                    box(x-1,y-1,z,x+1,y+3,z,"polished_blackstone_bricks");
                    put(x,y,z,z%4==0?"red_nether_bricks":"shroomlight");
                    put(x-side,y,z,"orange_stained_glass");
                    put(x-side,y+1,z,"orange_stained_glass");
                    put(x,y+2,z,"red_stained_glass");
                    if(z%6==0) put(x-side,y+2,z,"gilded_blackstone");
                }
            }
            box(-13,33,-18,13,35,-15,"polished_blackstone_bricks");
            for(int x=-12;x<=12;x+=4) put(x,33,-14,"shroomlight");
        }

        void glacier() {
            galleryFloor("smooth_quartz","polished_andesite","smooth_stone","sea_lantern");
            arrivalDeck("blue_ice","smooth_quartz","sea_lantern");
            // Piso continua áspero nos corredores; as duas faixas azuis são de vidro,
            // sem o deslizamento de um bloco de gelo onde o jogador entra.
            for(int side:new int[]{-1,1}) {
                for(int a=1;a<=13;a++) if(a!=6&&a!=11)
                    put(side*a,0,a<5?10:9,"light_blue_stained_glass");
                int x=side*5;
                box(x-1,4,6,x+1,7,7,"smooth_quartz");
                put(x-side,4,7,"light_blue_stained_glass");
                put(x-side,4,6,"sea_lantern");
                box(x,6,7,x,14,7,"packed_ice");
                box(Math.min(x,side*13),13,6,Math.max(x,side*13),14,7,"polished_deepslate");
            }
            // Segundo plano: uma lasca da fratura à direita e suportes baixos à esquerda.
            beam(13,4,1,8,10,-7,1,"packed_ice");
            beam(12,5,0,7,10,-7,0,"blue_ice");
            put(8,11,-7,"sea_lantern");
            box(-13,4,-3,-11,6,-3,"polished_deepslate");
            put(-11,5,-2,"sea_lantern");
            // Parede quebrada em diagonais: o rasgo irregular recua e mostra estratos azuis.
            for(int x=-19;x<=19;x++) for(int h=3;h<=36;h++) {
                int seam=10-h/2+Math.floorMod(h,9)/2;
                int d=Math.abs(x-seam);
                int flare=2+(h/6)+Math.floorMod(h/2,3);
                int z=d<flare?-19:-18+
                    Math.min(5,(d-flare+Math.floorMod(x*x+h*h,7))/5);
                for(int k=-19;k<=z;k++)
                    put(x,h,k,k<z?"packed_ice":d<flare?(d<2&&h%4==1?"sea_lantern":"blue_ice"):
                        (x+2*h+k)%11==0?"blue_ice":h>31||Math.floorMod(h+x/3,8)==0?"snow_block":"packed_ice");
                if(d==flare) put(x,h,z+1,h%4==0?"light_blue_stained_glass":"blue_ice");
            }
            // A estação cruza a fratura abaixo da linha do teto: a janela inteira entra no visor.
            for(int x:new int[]{-16,-8,0}) {
                box(x-1,3,-13,x+1,6,-12,"polished_deepslate");
                beam(x,4,-13,x,9,-9,0,"iron_block");
                beam(x,4,-13,x+3,7,-13,0,"polished_andesite");
            }
            box(-18,7,-14,4,8,-9,"polished_deepslate");
            box(-17,9,-14,3,15,-10,"smooth_quartz");
            box(-18,16,-15,4,16,-9,"polished_deepslate");
            box(-16,17,-13,2,17,-10,"smooth_quartz");
            box(-17,9,-9,3,9,-9,"orange_terracotta");
            box(-17,14,-9,3,14,-9,"orange_terracotta");
            for(int x=-16;x<=2;x++) {
                box(x,10,-9,x,13,-9,x%5==0?"polished_deepslate":"yellow_stained_glass");
                if(x%5!=0) box(x,11,-10,x,12,-10,"shroomlight");
            }
            // Antena acima da estação; três sondas com refletores dos lados da geleira.
            box(-14,17,-11,-14,30,-11,"polished_deepslate");
            box(-18,27,-11,-10,27,-11,"iron_block");
            put(-14,31,-11,"sea_lantern");
            for(int z:new int[]{-9,2,12}) {
                box(16,3,z-1,18,7,z+1,"polished_deepslate");
                box(17,8,z,17,11,z,"smooth_quartz");
                put(17,12,z,"sea_lantern");
                put(16,10,z,"light_blue_stained_glass");
            }
        }
    }

    private MineRebuildEarly() {}
}
