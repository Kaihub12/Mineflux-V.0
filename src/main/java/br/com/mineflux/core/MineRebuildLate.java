package br.com.mineflux.core;

/** Quatro macroestruturas que partilham o poço e a circulação, mas não a silhueta. */
final class MineRebuildLate {
    private static final String BRICK="minecraft:deepslate_bricks", DARK="minecraft:polished_blackstone",
            TILE="minecraft:deepslate_tiles", BASALT="minecraft:smooth_basalt", BLACK="minecraft:black_concrete",
            OBSIDIAN="minecraft:obsidian", CRYING="minecraft:crying_obsidian", AMETHYST="minecraft:amethyst_block",
            GILT="minecraft:gilded_blackstone", ANCIENT="minecraft:chiseled_deepslate",
            STEEL="mineflux:steel_casing", BEAM="mineflux:flux_reinforced_frame", PIPE="mineflux:flux_pipe",
            PLATE="mineflux:flux_steel_tiles", HAZARD="mineflux:hazard_stripe", LENS="minecraft:tinted_glass",
            RAIL="minecraft:iron_bars", CHAIN="minecraft:chain", FRAME="mineflux:flux_reactor_shell",
            CONDUIT="mineflux:flux_conduit", PALE="minecraft:light_gray_stained_glass";

    static boolean build(MineLayout.Mine mine,HubLayout.Sink sink) {
        var p=new Room(mine.originX(),sink,MineTheme.of(mine).light);
        switch(mine) {
            case RADIOACTIVE -> {p.cladding(BRICK,STEEL); containment(p);}
            case ABYSSAL -> {p.cladding(BASALT,BRICK); ruin(p);}
            case COSMIC -> {p.cladding(BLACK,BASALT); observatory(p);}
            case FLUX -> {p.cladding(TILE,DARK); rupture(p);}
            default -> {return false;}
        }
        p.routeMarkers();
        return true;
    }

    private record Room(int ox,HubLayout.Sink sink,String light) {
        void set(int x,int h,int z,String b){sink.set(ox+x,MineLayout.FLOOR+h,z,b);}
        void box(int x1,int h1,int z1,int x2,int h2,int z2,String b) {
            for(int h=h1;h<=h2;h++) for(int x=x1;x<=x2;x++) for(int z=z1;z<=z2;z++) set(x,h,z,b);
        }
        void cladding(String wall,String rib) {
            int r=MineLayout.SCENIC_ROOM,cap=MineLayout.SCENIC_CEIL-MineLayout.FLOOR;
            for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) {
                int edge=Math.max(Math.abs(x),Math.abs(z));
                if(edge>MineLayout.PIT)
                    set(x,0,z,edge==9?DARK:edge==11||edge==19?rib:PLATE);
                if(edge!=r)continue;
                int a=Math.abs(x)==r?z:x;
                for(int h=1;h<cap;h++) {
                    String b=h<=2||h==cap-1||Math.abs(a)%9==0?rib:wall;
                    if(h==4&&Math.abs(a)%6==3)b=light;
                    set(x,h,z,b);
                }
            }
        }
        void routeMarkers() {
            for(int a:new int[]{-9,-3,3,9})
                for(int sign:new int[]{-1,1}) {
                    set(a,0,sign*12,light);
                    set(sign*12,0,a,light);
                }
            // Balizas no círculo interno: o piso, o arco e a boca das escadas não dependem da decoração.
            box(14,1,3,14,3,3,STEEL);set(14,4,3,light);
        }
    }

    /** Dois silos de 30 blocos e gaiola aérea, com passarela de observação fora do anel de mineração. */
    private static void containment(Room p) {
        String green="minecraft:lime_stained_glass", charge="minecraft:lime_concrete";
        for(int side:new int[]{-1,1}) {
            int cx=side*13;
            for(int dx=-5;dx<=5;dx++) for(int dz=-5;dz<=5;dz++) {
                int d=dx*dx+dz*dz;
                if(d>27)continue;
                for(int h=1;h<=30;h++) {
                    int x=cx+dx,z=-13+dz;
                    if(h<3&&Math.max(Math.abs(x),Math.abs(z))<=10)continue;
                    if(h<=3||h>=27||h==11||h==20) {
                        if(d>=12||h>=27)p.set(x,h,z,h==3||h==27?HAZARD:STEEL);
                    } else if(d>=17) {
                        boolean seam=(dx==0||dz==0)&&Math.max(Math.abs(dx),Math.abs(dz))==5;
                        p.set(x,h,z,seam?BEAM:green);
                    } else if(Math.abs(dx)<=1&&Math.abs(dz)<=1) {
                        p.set(x,h,z,h%4==0?p.light:charge);
                    }
                }
            }
            p.box(cx-1,31,-14,cx+1,33,-12,PIPE);
            p.box(cx-1,34,-14,cx+1,34,-1,STEEL);
            p.box(cx,34,0,cx,36,0,PIPE);
            p.box(cx-1,1,2,cx+1,28,4,BEAM);
            p.box(cx-2,22,-2,cx+2,23,2,STEEL);
            p.box(cx-2,26,-2,cx+2,28,4,HAZARD);
            p.box(cx-1,4,6,cx+1,4,13,PLATE);
            p.box(cx-2,5,6,cx-2,8,13,PALE);
        }
        // Gaiola de captura: quatro flanges ligadas a torres, barras nas faces diagonais.
        p.box(-13,27,-1,13,29,1,STEEL);
        p.box(-1,28,-16,1,30,12,BEAM);
        p.box(-1,25,-1,1,27,1,PIPE);
        for(int x=-11;x<=11;x++) for(int z=-11;z<=11;z++) {
            int d=x*x+z*z;
            if(d<80||d>125)continue;
            int oct=Math.abs(Math.abs(x)-Math.abs(z));
            p.set(x,12,z,oct<=2?HAZARD:STEEL);
            p.set(x,23,z,oct<=2?HAZARD:BEAM);
            if(oct<=1&&Math.max(Math.abs(x),Math.abs(z))<=8)
                p.box(x,13,z,x,22,z,((x+z)&1)==0?RAIL:CHAIN);
            if((Math.abs(x)==9&&z==0)||(Math.abs(z)==9&&x==0))
                p.box(x,13,z,x,22,z,BEAM);
        }
        // Sonda baixa e o plasma no centro evoluem de uma cabine/monotrilho pequenos para a máquina do salão.
        p.box(-2,24,-2,2,24,2,HAZARD);
        p.box(0,18,0,0,23,0,CHAIN);
        p.box(-2,16,-2,2,17,2,STEEL);
        p.box(-1,11,-1,1,15,1,green);
        p.box(0,11,0,0,15,0,p.light);
        p.box(-2,10,-2,2,10,2,HAZARD);
        p.set(0,9,0,p.light);p.set(0,17,0,p.light);
    }

    /** A rocha escavada guarda um vão escuro atrás dos arcos, sem abrir uma queda no trajeto. */
    private static void ruin(Room p) {
        String stone="minecraft:cracked_deepslate_bricks";
        p.box(-19,1,-20,19,36,-20,BLACK);
        // Boca de caverna irregular, dois planos reais de rocha atrás do grande vão.
        for(int h=1;h<=36;h++) {
            int reach=8+(int)Math.round(7*Math.sin(Math.PI*h/40.0));
            int bias=(h/5)%3-1;
            for(int x=-19;x<=19;x++) {
                int gap=Math.abs(x-bias)-reach;
                if(gap>=0||h>=34) {
                    int front=-17+Math.floorMod(x*13+h/3,3);
                    String m=gap<=1?ANCIENT:Math.floorMod(x+h,7)<2?stone:BRICK;
                    p.box(x,h,front-2,x,h,front,m);
                } else if(gap==-2&&Math.floorMod(h+2*x,6)<=1) p.set(x,h,-19,CRYING);
            }
        }
        for(int h=3;h<=30;h++) {
            int x=7-h/3+Math.floorMod(h/3,3);
            p.set(x,h,-20,h%8==0?p.light:CRYING);
            if(h%4==0)p.set(x-1,h,-19,OBSIDIAN);
        }
        // As duas gerações de arcos: residual alto no fundo, truncado e assimétrico na frente.
        for(int z:new int[]{-11,4}) for(int side:new int[]{-1,1}) {
            p.box(side*16-1,1,z-1,side*16+1,12,z+1,BRICK);
            for(int h=12;h<=(z<0&&side>0?23:32);h++) {
                int x=side*(16-(h-12)*4/5);
                String b=h%5==0?ANCIENT:stone;
                p.box(x-1,h,z-1,x+1,h,z+1,b);
                if(h==16||h==24)p.set(x,h,z+2,CRYING);
            }
        }
        p.box(-2,31,3,2,33,5,ANCIENT);
        // Passarela industrial em balanço, apoios fora da área escavada.
        p.box(-18,8,-14,-13,9,12,PLATE);
        p.box(-13,10,-14,-13,11,11,RAIL);
        for(int z:new int[]{-12,-4,4,12}) {
            p.box(-18,1,z,-17,8,z+1,BEAM);
            for(int i=0;i<=4;i++)p.box(-18+i,10+i,z,-18+i,10+i,z+1,BEAM);
            p.set(-15,8,z,p.light);
        }
        // Luzes no lado cênico da guarda comum enquadram a boca da fenda.
        for(int x:new int[]{-12,-8,0,8,12})p.set(x,3,-15,p.light);
        p.box(0,18,-12,0,18,2,BEAM);
        p.box(0,10,0,0,16,0,CHAIN);
        p.set(0,9,0,p.light);p.set(0,17,0,p.light);
    }

    /** O tubo tem 31 blocos ponta a ponta. Costelas interrompidas mostram o céu atrás da cúpula. */
    private static void observatory(Room p) {
        String barrel="minecraft:polished_blackstone_bricks", ring="minecraft:polished_basalt[axis=x]",
            glass="minecraft:purple_stained_glass", pale="minecraft:white_stained_glass";
        for(int[] dir:new int[][]{{0,1},{1,1},{1,0},{1,-1},{0,-1},{-1,-1},{-1,0},{-1,1}}) {
            int dx=dir[0],dz=dir[1],limit=dx!=0&&dz!=0?13:18;
            for(int r=0;r<=limit;r++) {
                if(dx==1&&dz<=0&&r>3&&r<limit-1)continue;
                int h=13+(int)Math.round(21*Math.sqrt(1-(double)r*r/(limit*limit)));
                int next=r==limit?10:13+(int)Math.round(21*Math.sqrt(1-(double)(r+1)*(r+1)/(limit*limit)));
                int x=dx*r,z=dz*r;
                p.box(x-1,next,z-1,x+1,h,z+1,barrel);
                if(r%4==0)p.set(x,next,z,AMETHYST);
            }
        }
        // Cúpula e janela cenográfica são independentes: o forro escuro e as paredes nunca se abrem.
        for(int x=-19;x<=19;x++)for(int z=-19;z<=19;z++) {
            int star=Math.floorMod(x*37+z*73+x*z*11,113);
            p.set(x,36,z,star<2?p.light:star<5?PALE:BLACK);
        }
        for(int d=1;d<=30;d++) {
            int h=16+d/2+((d/5)%2),a=-16+d;
            p.set(20,h,a,p.light);p.set(20,h-1,a,glass);
            p.set(a,h,-20,glass);
            if(d%5==0){p.set(20,h+2,a+2,pale);p.set(a,h+5,-20,p.light);}
        }
        p.box(-17,1,-7,-13,8,0,BASALT);
        p.box(-16,9,-6,-12,14,-1,BEAM);
        p.box(-13,13,-6,-4,15,-1,STEEL);
        // Eixo ascendente do tubo, ombros, flanges e lente apontada para a fenda no setor leste.
        for(int x=-15;x<=15;x++) {
            int h=20+Math.floorDiv(x,2);
            int r=x>=10?5:x>=-5?4:3;
            boolean collar=x==-15||x==-9||x==0||x==9||x>=13;
            for(int dy=-r;dy<=r;dy++)for(int dz=-r;dz<=r;dz++) {
                int d=dy*dy+dz*dz;
                if(d>r*r+1)continue;
                if(x==15) p.set(x,h+dy,-3+dz,d>=17?ring:d>=5?glass:d>1?LENS:p.light);
                else if(d>=(r-1)*(r-1)) p.set(x,h+dy,-3+dz,collar?ring:barrel);
            }
        }
        p.box(-5,15,1,0,17,2,BEAM);
        p.box(-5,15,-8,0,17,-7,BEAM);
        p.box(-6,18,-3,-1,19,2,STEEL);
        p.box(0,18,0,0,20,0,CHAIN);
    }

    /** O Nexus é uma cópia contida: aqui as garras da matriz sustentam o que restou do anel. */
    private static void rupture(Room p) {
        for(int h=1;h<=36;h++) {
            int x=h/2-9+Math.floorMod(h/4,3)-1;
            for(int dx=-3;dx<=3;dx++) {
                String m=Math.abs(dx)>=2?OBSIDIAN:dx==0?(h%3==0?p.light:AMETHYST):CRYING;
                p.set(x+dx,h,-19,m);
                if(Math.abs(dx)==3)p.set(x+dx,h,-18,BASALT);
            }
        }
        for(int z=-18;z<=-11;z++) {
            int x=-10+(z+18)/2;
            p.set(x,0,z,GILT);p.set(x+1,0,z,CONDUIT);
        }
        // Duas mandíbulas com quatro fundações, uma em cada quadrante, recuadas dos anéis livres.
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}) {
            int x=sx*16,z=sz*11;
            p.box(x-2,1,z-2,x+2,4,z+2,FRAME);
            p.box(x-1,5,z-1,x+1,10,z+1,BEAM);
            for(int h=11;h<=30;h++) {
                int a=sx*(16-(h-11)/4),b=sz*(11-(h-11)/6);
                p.box(a-1,h,b-1,a+1,h,b+1,FRAME);
                p.set(a,h,b-sz*2,h%5==0?GILT:BEAM);
            }
            for(int i=0;i<=4;i++){
                int a=sx*(12-i),b=sz*(8-i/2);
                p.box(a,28+i/2,b-2,a,30+i/2,b+2,FRAME);
                p.set(a,30+i/2,b,GILT);
            }
            p.box(x,4,Math.min(0,z),x,4,Math.max(0,z),PIPE);
            p.box(x,5,0,x,25,0,PIPE);
            p.box(x,26,Math.min(0,z),x,26,Math.max(0,z),CONDUIT);
        }
        // Anel rompido na direção da cicatriz; topo sem acabamento escondendo os pontos de contato.
        for(int x=-13;x<=13;x++)for(int z=-13;z<=13;z++) {
            int d=x*x+z*z;
            if(d<109||d>170||(z<-5&&Math.abs(x)<=5))continue;
            int h=z<0?23:21;
            p.set(x,h,z,FRAME);p.set(x,h+1,z,(Math.abs(x)<=1||Math.abs(z)<=1)?GILT:DARK);
            if(z<-5&&Math.abs(x)==6)p.set(x,h+2,z,GILT);
        }
        // Prisma inclinado: sobe da ponta baixa, atravessa o anel e rasga para o lado direito.
        for(int h=8;h<=32;h++) {
            int cx=(h-17)/3;
            int r=Math.min((h-8)/2,(32-h)/2);
            for(int dx=-r;dx<=r;dx++)for(int z=-r;z<=r;z++) {
                int d=Math.abs(dx)+Math.abs(z);
                if(d>r)continue;
                String m=d>=r-1?AMETHYST:(h%4==0||d==0?p.light:"mineflux:flux_core_glass");
                if(d==r&&Math.floorMod(h+dx-z,11)==0)m=CRYING;
                p.set(cx+dx,h,z,m);
            }
        }
        p.box(-8,32,4,-8,36,4,CHAIN);
        p.box(8,33,-4,8,36,-4,CHAIN);
        p.box(-13,20,0,-10,23,0,FRAME);p.box(10,20,0,13,23,0,FRAME);
    }

    private MineRebuildLate(){}
}
