package br.com.mineflux.core;

/** Contraluces e planos construídos em blocos; não interfere no piso nem no alcance do jogador. */
final class MineLateArrival {
    private static final String BEAM="mineflux:flux_reinforced_frame", PLATE="mineflux:flux_dark_panels",
        CONDUIT="mineflux:flux_conduit", HAZARD="mineflux:hazard_stripe", STEEL="mineflux:steel_casing",
        DARK="minecraft:polished_blackstone", BLACK="minecraft:black_concrete", BRICK="minecraft:deepslate_bricks",
        STONE="minecraft:cracked_deepslate_bricks", ANCIENT="minecraft:chiseled_deepslate",
        FUMED="minecraft:tinted_glass", AMBER="minecraft:ochre_froglight", VIOLET="minecraft:crying_obsidian",
        GILDED="minecraft:gilded_blackstone", LIME="minecraft:lime_stained_glass",
        STAR="minecraft:pearlescent_froglight", LAVENDER="minecraft:purple_stained_glass";

    static void build(MineLayout.Mine mine, HubLayout.Sink sink) {
        var p=new Placement(mine.originX(),sink);
        switch(mine) {
            case RADIOACTIVE -> lab(p);
            case ABYSSAL -> excavation(p);
            case COSMIC -> optics(p);
            case FLUX -> fault(p);
            default -> throw new IllegalArgumentException("Mina sem enquadramento avançado: "+mine);
        }
    }

    private record Placement(int ox, HubLayout.Sink sink) {
        void set(int x,int h,int z,String b){sink.set(ox+x,MineLayout.FLOOR+h,z,b);}
        void box(int x0,int y0,int z0,int x1,int y1,int z1,String b) {
            for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)set(x,y,z,b);
        }
    }

    private static void lab(Placement p) {
        // Os flashes âmbar encolhem em direção ao fundo. A abertura central deixa ver as cubas verdes no segundo plano.
        for(int s:new int[]{-1,1}) {
            int x=s*11;
            p.box(x-1,5,1,x+1,11,3,BEAM);
            for(int k=0;k<=4;k++) {
                int a=s*(10-k);
                p.box(a,10+k/2,1,a,11+k/2,3,k%2==0?STEEL:DARK);
                p.set(a,9+k/2,2,k%3==0?AMBER:HAZARD);
            }
            p.box(x-1,7,-6,x+1,7,1,PLATE);
            p.set(x,6,-4,AMBER);
            // A câmara de amostra por trás da vidraça é enquadrada, não coberta pela nova moldura.
            int inner=s*8,outer=s*17;
            for(int a=Math.min(inner,outer);a<=Math.max(inner,outer);a++) {
                p.set(a,5,-9,HAZARD);
                p.set(a,13,-9,STEEL);
            }
            p.box(outer,5,-9,outer,13,-9,STEEL);
            for(int h=6;h<=12;h+=3) p.set(outer,h,-9,AMBER);
            // Canal baixo de diagnóstico: duas pontas verdes deixam o centro visualmente desobstruído.
            p.box(s*3,6,-18,s*3,12,-18,STEEL);
            p.box(s*3,7,-17,s*3,11,-17,LIME);
            p.set(s*3,9,-16,AMBER);
        }
        p.box(-2,5,-18,2,5,-18,STEEL);
        p.box(-2,13,-18,2,13,-18,STEEL);
        p.box(-2,6,-19,2,12,-19,FUMED);
    }

    private static void excavation(Placement p) {
        // Pontas de arco em três planos. Não existe um arco completo que pareça um portal de jogo.
        for(int t=0;t<3;t++){
            int z=-6-t*4;
            for(int side:new int[]{-1,1}) {
                for(int h=6;h<=16+(side<0?2:0);h++){
                    if(side==1&&h>9+t)break;
                    int x=side*(13-(h-6)/2+t/2);
                    p.box(x-1,h,z,x+1,h,z,h%4==0?ANCIENT:STONE);
                    if(h==8&&t!=2)p.set(x,h,z+1,side<0?AMBER:BRICK);
                }
            }
        }
        // Planos escavados assimétricos: borda em pedra, fenda escura e veios ao fundo.
        for(int h=5;h<=22;h++) {
            int left=-6-(h/5)+(h/3)%3,right=6+(h/4)-(h/3)%2;
            p.box(left-3,h,-19,left,h,-18,BRICK);
            p.box(right,h,-19,right+3,h,-17,STONE);
            p.set(left,h,-17,h%3==0?ANCIENT:STONE);
            p.set(right,h,-16,h%4==0?VIOLET:ANCIENT);
            for(int x=-3;x<=3;x++) p.set(x,h,-19,BLACK);
            if(h%4==1) p.set(1-(h/5)%3,h,-19,VIOLET);
        }
        // Lâmpadas da escavação, quentes contra a pedra fria; instaladas na passarela externa.
        p.box(-17,7,-13,-17,7,-5,BEAM);
        for(int z:new int[]{-12,-9,-6}) p.set(-17,6,z,AMBER);
    }

    /** A objetiva fica voltada ao ponto de chegada e o corpo ascende à abóbada atrás dela. */
    private static void optics(Placement p) {
        String shell="minecraft:polished_blackstone_bricks", ring="minecraft:polished_basalt[axis=z]";
        p.box(-9,5,-19,-5,25,-17,BEAM);
        p.box(-8,26,-19,-4,29,-17,STEEL);
        for(int z=-19;z<=-8;z++) {
            int depth=-8-z;
            int x=2-depth/2,h=10+(depth*5)/3;
            int r=z>=-11?5:z>=-15?4:3;
            boolean flange=z==-19||z==-15||z==-12||z==-9||z==-8;
            for(int dx=-r;dx<=r;dx++)for(int dy=-r;dy<=r;dy++){
                int distance=dx*dx+dy*dy;
                if(distance>r*r+1)continue;
                if(z==-8){
                    String b=distance>=17?ring:distance>=10?LAVENDER:distance>2?FUMED:STAR;
                    p.set(x+dx,h+dy,z,b);
                } else if(distance>=(r-1)*(r-1)) p.set(x+dx,h+dy,z,flange?ring:shell);
            }
        }
        // Forquilha vista como contrapeso: cintas escuras deixam a lente clara recortar contra o tubo.
        for(int sign:new int[]{-1,1}) {
            int x=sign*7;
            p.box(x-1,12,-12,x+1,15,-11,STEEL);
            p.box(Math.min(x,1),16,-13,Math.max(x,1),16,-12,BEAM);
            p.set(x,11,-11,LAVENDER);
        }
        // Ponto de mira do teto cenográfico, antes da região de cúpula rompida.
        p.box(-6,32,-19,0,33,-18,shell);
        p.set(-3,32,-17,STAR);
    }

    private static void fault(Placement p) {
        // Perfis de contenção danificados em dois planos; âmbar local, sem outro aro à frente da ametista.
        for(int s:new int[]{-1,1}) {
            for(int i=0;i<5;i++){
                int x=s*(14-i),y=5+i;
                p.box(x-1,y,1,x+1,y+2,3,BEAM);
                p.set(x,y+1,4,i%2==0?GILDED:PLATE);
            }
            p.box(s*13-1,7,-5,s*13+1,7,1,STEEL);
            p.box(s*13,6,-5,s*13,6,-3,CONDUIT);
            // Placas deslocadas rasgam em direções opostas a partir da cicatriz existente.
            for(int h=5;h<=19;h++){
                int f=h/2-9+(h/4)%3-1;
                int x=f+s*(4+(h/3)%3),z=-19+(h/5)%2;
                p.box(x-1,h,z,x+1,h,z,PLATE);
                p.set(x,h,z+1,h%4==0?GILDED:DARK);
            }
            p.box(s*11,8,-13,s*11,10,-13,CONDUIT);
            p.set(s*11,10,-12,GILDED);
        }
        // Quadro de contraluz atrás da borda inferior. Não confundir com a saída no sentido oposto.
        p.box(-8,5,-20,-2,13,-20,BLACK);
        for(int h=6;h<=16;h+=3){
            int x=h/2-9+(h/4)%3-1;
            p.set(x-1,h,-18,VIOLET);
        }
    }

    private MineLateArrival() {}
}
