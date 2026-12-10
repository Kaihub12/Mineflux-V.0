package br.com.mineflux.core;

import java.util.List;

/** Geração procedural do Nexus Flux. O salão ocupa 145x145 blocos no vazio subterrâneo. */
public final class HubLayout {
    /** Incrementado para reconstruir o mapa sem mexer em perfis/rodadas dos jogadores. */
    public static final int VERSION = 10;
    public static final int FLOOR = 64;
    public static final int HALF = 72;
    public static final int CEIL = FLOOR + 30;
    public static final int REACTOR_HEIGHT = 18;
    private static final int INNER = 68;

    @FunctionalInterface public interface Sink { void set(int x,int y,int z,String blockState); }
    public record Point(int x,int y,int z,float yaw) {}
    public record GearDisplay(Gear gear,int x,int y,int z) {}
    public static List<GearDisplay> gearDisplays(){
        return List.of(new GearDisplay(Gear.INDUSTRIAL,-26,FLOOR+2,-10),new GearDisplay(Gear.CRYSTAL,-26,FLOOR+2,-7),
                new GearDisplay(Gear.VOLCANIC,-26,FLOOR+2,-2),new GearDisplay(Gear.PLASMA,-26,FLOOR+2,2),
                new GearDisplay(Gear.ABYSSAL,-26,FLOOR+2,7),new GearDisplay(Gear.QUANTUM,-26,FLOOR+2,10));
    }
    public static final Point SPAWN = new Point(0,FLOOR+1,11,180f);

    /** Coordenadas preservadas para compatibilidade com menu, NPCs e teletransportes existentes. */
    public enum Role {
        GUIDE(new Point(4,FLOOR+1,8,45f)), MERCHANT(new Point(21,FLOOR+1,0,90f)),
        ENGINEER(new Point(-21,FLOOR+1,0,-90f)), CURATOR(new Point(0,FLOOR+1,22,180f)),
        OPERATOR(new Point(0,FLOOR+1,-19,0f)), PROGRESSION(new Point(8,FLOOR+1,-8,135f));
        public final Point pos; Role(Point p){pos=p;}
        public static Role byId(int id){return id>=0&&id<values().length?values()[id]:GUIDE;}
    }
    public enum Sector {
        PLAZA(SPAWN), MARKET(new Point(19,FLOOR+1,0,-90f)), WORKSHOP(new Point(-19,FLOOR+1,0,90f)),
        ARCHIVE(new Point(0,FLOOR+1,20,0f)), PORTALS(new Point(0,FLOOR+1,-17,180f));
        public final Point pos; Sector(Point p){pos=p;}
        public static Sector at(double x,double z){
            if(z < -12 && Math.abs(x)<=-z)return PORTALS;
            if(z > 12 && Math.abs(x)<=z)return ARCHIVE;
            if(x>12)return MARKET;if(x< -12)return WORKSHOP;return PLAZA;
        }
    }

    public static void build(Sink s){
        clearPrevious(s); foundation(s); floor(s); shell(s); dome(s); supports(s); reactor(s);
        conduits(s); walkways(s); portals(s); market(s); workshop(s); archive(s);
        progressionStation(s); plaza(s); expansionBays(s); hiddenNexus(s); arcaneArchitecture(s); accessPads(s);
    }
    private static void set(Sink s,int x,int y,int z,String b){s.set(x,y,z,b);}
    private static void fill(Sink s,int x1,int y1,int z1,int x2,int y2,int z2,String b){
        for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)
            for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)set(s,x,y,z,b);
    }
    private static int radius(int x,int z){return (int)Math.round(Math.sqrt((long)x*x+(long)z*z));}
    private static boolean inside(int x,int z,int r){return (long)x*x+(long)z*z<= (long)r*r;}
    private static int hash(int x,int z){int h=x*73428767^z*912931;h^=h>>>13;return Math.floorMod(h*1274126177,100);}

    /** Limpa o disco inteiro antes do rebuild, removendo restos de layouts anteriores em mundos existentes. */
    private static void clearPrevious(Sink s){
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF))
            for(int y=FLOOR-2;y<=CEIL+2;y++)set(s,x,y,z,"minecraft:air");
    }
    private static void foundation(Sink s){
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF)){
            set(s,x,FLOOR-2,z,"minecraft:deepslate");set(s,x,FLOOR-1,z,"minecraft:polished_deepslate");
        }
    }
    private static void floor(Sink s){
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF)){
            int r=radius(x,z);String b;
            if(r>=70)b="minecraft:polished_blackstone_bricks";
            else if(r>=68)b=(Math.abs(x+z)%4==0)?"minecraft:lightning_rod[facing=up]":"minecraft:cut_copper";
            else if(r>=19&&r<=21)b=(x+z)%3==0?"minecraft:oxidized_cut_copper":"minecraft:polished_deepslate";
            else if(Math.abs(x)<=3||Math.abs(z)<=3)b=(x==0||z==0)?"minecraft:cyan_stained_glass":"minecraft:polished_deepslate";
            else if(r<=8)b="minecraft:polished_deepslate";
            else b=hash(x,z)<28?"minecraft:deepslate_tiles":hash(x,z)<38?"minecraft:polished_blackstone":"minecraft:polished_deepslate";
            set(s,x,FLOOR,z,b);
        }
        // Corrimão contínuo no perímetro, com seis acessos largos às passarelas radiais.
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF)&&!inside(x,z,HALF-1)){
            boolean gate=(Math.abs(x)<=4&&Math.abs(z)>=66)||(Math.abs(z)<=4&&Math.abs(x)>=66);
            if(!gate)set(s,x,FLOOR+1,z,"minecraft:iron_bars");
        }
    }
    private static void shell(Sink s){
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++){
            int r=radius(x,z);if(r<INNER||r>HALF)continue;
            for(int y=FLOOR+1;y<=FLOOR+19;y++){
                String b=(r>=49)?"minecraft:deepslate_bricks":(y%5==0?"minecraft:cut_copper":"minecraft:deepslate_tiles");
                if(y==FLOOR+4||y==FLOOR+12||y==FLOOR+19)b="minecraft:polished_blackstone_bricks";
                if((Math.abs(x)%8==0||Math.abs(z)%8==0)&&y>=FLOOR+5&&y<=FLOOR+17)b="minecraft:oxidized_copper";
                set(s,x,y,z,b);
            }
            // Interior ribbing and stained-glass light wells.
            if(r==INNER||r==INNER+1){
                for(int y=FLOOR+5;y<=FLOOR+17;y++)set(s,x,y,z,"minecraft:iron_bars");
            }
        }
    }
    private static void dome(Sink s){
        // Stepped vaulted roof, not a flat lid; radial rings resemble a pressure-vessel shell.
        for(int y=FLOOR+20;y<=CEIL;y++){
            double t=(double)(y-(FLOOR+20))/10.0;
            int r=(int)Math.round(68*Math.sqrt(Math.max(0,1-t*t)));
            if(r<5)r=5;
            for(int x=-70;x<=70;x++)for(int z=-70;z<=70;z++){
                int d=radius(x,z);if(d>r||d<r-1)continue;
                String b=(y%4==0)?"minecraft:cut_copper":"minecraft:deepslate_bricks";
                if((x%12==0||z%12==0)&&y<CEIL-1)b="minecraft:lightning_rod[facing=up]";
                set(s,x,y,z,b);
            }
            // Clear the volume below each roof course so old terrain cannot seal the hall.
            if(y<FLOOR+29)for(int x=-68;x<=68;x++)for(int z=-68;z<=68;z++)if(inside(x,z,r-2))set(s,x,y,z,"minecraft:air");
        }
        for(int x=-67;x<=67;x++)for(int z=-67;z<=67;z++)if(inside(x,z,67)){
            for(int y=FLOOR+1;y<=FLOOR+19;y++)set(s,x,y,z,"minecraft:air");
        }
    }
    private static void supports(Sink s){
        // Dozen angled-looking buttresses, layered with copper ribs and lanterns.
        for(int a=0;a<12;a++){
            double angle=Math.PI*2*a/12;int x=(int)Math.round(Math.cos(angle)*54),z=(int)Math.round(Math.sin(angle)*54);
            // O eixo norte fica livre para o corredor e para a galeria de portais.
            if(z < -40 && Math.abs(x) <= 48)continue;
            for(int y=FLOOR+1;y<=FLOOR+19;y++){
                int inset=(y-FLOOR)/7;int px=x-(int)Math.signum(x)*inset,pz=z-(int)Math.signum(z)*inset;
                fill(s,px-1,y,pz-1,px+1,y,pz+1,"minecraft:polished_blackstone_bricks");
                if(y%4==0)set(s,px,y,pz,"minecraft:cut_copper");
            }
            set(s,x,FLOOR+8,z,"minecraft:sea_lantern");set(s,x,FLOOR+9,z,"minecraft:cyan_stained_glass");
        }
    }
    private static void reactor(Sink s){
        // 18-bloco central: anéis concêntricos suspensos, pilares de cristal e núcleo ciano/roxo.
        for(int y=FLOOR+5;y<=FLOOR+REACTOR_HEIGHT;y++){
            int h=y-FLOOR;
            for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
                int r=radius(x,z);if(r==7||r==8){
                    String b=(h%3==0)?"minecraft:cut_copper":"minecraft:iron_block";set(s,x,y,z,b);
                }
                if(r==5&&h>=2&&h<=18)set(s,x,y,z,"minecraft:cyan_stained_glass");
                if(r==4&&h>=2&&h<=18)set(s,x,y,z,(h%2==0)?"minecraft:amethyst_block":"minecraft:purple_stained_glass");
                if((Math.abs(x)==1&&Math.abs(z)==1)&&h>=1&&h<=18)set(s,x,y,z,"minecraft:sea_lantern");
                if(r<=2&&h>=2&&h<=18)set(s,x,y,z,(h%2==0)?"minecraft:light_blue_stained_glass":"minecraft:sea_lantern");
            }
            if(h==6||h==12||h==18)ring(s,y,10,"minecraft:oxidized_cut_copper");
        }
        ring(s,FLOOR+5,11,"minecraft:polished_blackstone_bricks");
    }
    private static void ring(Sink s,int y,int r,String b){
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(radius(x,z)==r)set(s,x,y,z,b);
    }
    private static void conduits(Sink s){
        // Energia corre em cruzes protegidas por guarda-corpo até o perímetro.
        for(int d=10;d<=65;d++)for(int side:new int[]{-1,1}){
            set(s,side*d,FLOOR,0,"minecraft:sea_lantern");
            set(s,side*d,FLOOR+1,1,"minecraft:iron_bars");set(s,side*d,FLOOR+1,-1,"minecraft:iron_bars");
            set(s,0,FLOOR,side*d,"minecraft:sea_lantern");
        }
        for(int x=-64;x<=64;x+=8)for(int z=-64;z<=64;z+=8)if(inside(x,z,65)){
            if((x+z)%16==0)set(s,x,CEIL-5,z,"minecraft:lantern[hanging=true]");
        }
    }
    private static void walkways(Sink s){
        // Quatro passarelas radiais planas, iluminadas e com guarda-corpo baixo.
        for(int d=10;d<=64;d++)for(int q=-3;q<=3;q++){
            for(int[] p:new int[][]{{q,d},{q,-d},{d,q},{-d,q}}){
                set(s,p[0],FLOOR,p[1],Math.abs(q)==3?"minecraft:polished_blackstone":"minecraft:cut_copper");
                if(q==0&&d%8==0)set(s,p[0],FLOOR,p[1],"minecraft:sea_lantern");
            }
        }
        // As ligações aos pontos existentes permanecem sem degraus nem bloqueios.
        for(int[] p:new int[][]{{17,0},{-17,0},{0,17},{0,-15},{0,12}})
            for(int d=0;d<=Math.max(Math.abs(p[0]),Math.abs(p[1]));d++){
                int x=Integer.signum(p[0])*Math.min(d,Math.abs(p[0]));int z=Integer.signum(p[1])*Math.min(d,Math.abs(p[1]));
                if(radius(x,z)<=10)continue; // a praça mantém o desenho luminoso no piso
                set(s,x,FLOOR,z,"minecraft:polished_deepslate");set(s,x,FLOOR+1,z,"minecraft:air");set(s,x,FLOOR+2,z,"minecraft:air");
            }
    }
    private static void portals(Sink s){
        String[] fields={"minecraft:light_gray_stained_glass","minecraft:purple_stained_glass","minecraft:orange_stained_glass",
                "minecraft:light_blue_stained_glass","minecraft:lime_stained_glass","minecraft:purple_stained_glass",
                "minecraft:magenta_stained_glass","minecraft:cyan_stained_glass"};
        String[] frames={"minecraft:polished_andesite","minecraft:purpur_block","minecraft:polished_blackstone_bricks",
                "minecraft:packed_ice","minecraft:oxidized_copper","minecraft:crying_obsidian","minecraft:purpur_block","minecraft:cut_copper"};
        String[] accents={"minecraft:raw_iron_block","minecraft:amethyst_block","minecraft:magma_block",
                "minecraft:blue_ice","minecraft:lime_concrete","minecraft:amethyst_block","minecraft:end_rod","minecraft:sea_lantern"};
        // Oito arcos monumentais em uma galeria; cada um tem 11x12 blocos e acesso frontal.
        for(MineLayout.Mine mine:MineLayout.Mine.values()){
            int[] p=MineLayout.portalCenter(mine);int cx=p[0],cz=p[1],planeZ=cz-1,i=mine.ordinal();
            fill(s,cx-6,FLOOR+1,planeZ-1,cx+6,FLOOR+12,planeZ-1,frames[i]);
            for(int y=FLOOR+1;y<=FLOOR+12;y++)for(int dx=-5;dx<=5;dx++){
                boolean frame=Math.abs(dx)==5||y==FLOOR+1||y==FLOOR+12;
                set(s,cx+dx,y,planeZ,frame?frames[i]:fields[i]);
            }
            for(int dx=-6;dx<=6;dx++){
                set(s,cx+dx,FLOOR,cz+1,frames[i]);
                if(Math.abs(dx)==6)set(s,cx+dx,FLOOR+1,cz+1,accents[i]);
            }
            set(s,cx-4,FLOOR+13,planeZ,accents[i]);set(s,cx,FLOOR+13,planeZ,"minecraft:sea_lantern");
            set(s,cx+4,FLOOR+13,planeZ,accents[i]);
            for(int side:new int[]{-1,1}){
                fill(s,cx+side*6,FLOOR+2,planeZ-2,cx+side*6,FLOOR+9,planeZ-2,frames[i]);
                set(s,cx+side*6,FLOOR+10,planeZ-2,accents[i]);
            }
        }
    }
    private static void market(Sink s){
        stall(s,31,0,"minecraft:yellow_wool","minecraft:raw_gold_block");stall(s,38,10,"minecraft:orange_wool","minecraft:raw_iron_block");
        // Depósitos e duas esteiras decorativas; nada ocupa o corredor ao NPC Mercador.
        for(int i=0;i<4;i++){
            int x=29+i*3;String[] ore={"minecraft:raw_iron_block","minecraft:raw_copper_block","minecraft:raw_gold_block","minecraft:amethyst_block"};
            set(s,x,FLOOR+1,14,"minecraft:barrel[facing=up,open=false]");set(s,x,FLOOR+2,14,ore[i]);
            set(s,x,FLOOR+1,16,"minecraft:chest[facing=north,type=single,waterlogged=false]");
        }
        for(int z:new int[]{-10,10}){
            for(int x=26;x<=42;x++){
                set(s,x,FLOOR,z,"minecraft:cut_copper");
                set(s,x,FLOOR+1,z,"minecraft:rail[shape=east_west]");
            }
            for(int x:new int[]{28,34,40}){
                set(s,x,FLOOR+1,z+Integer.signum(z),"minecraft:blast_furnace[facing=north]");
                set(s,x,FLOOR+2,z+Integer.signum(z),"minecraft:copper_bulb[lit=true]");
                set(s,x,FLOOR+1,z-Integer.signum(z),"minecraft:piston[facing=up]");
            }
        }
        for(int x=27;x<=41;x+=7){set(s,x,FLOOR+5,0,"minecraft:chain");set(s,x,FLOOR+6,0,"minecraft:lantern[hanging=true]");}
    }
    private static void stall(Sink s,int x,int z,String cloth,String display){
        fill(s,x-3,FLOOR+1,z-2,x-3,FLOOR+4,z+2,"minecraft:spruce_log");fill(s,x+3,FLOOR+1,z-2,x+3,FLOOR+4,z+2,"minecraft:spruce_log");
        fill(s,x-3,FLOOR+5,z-3,x+3,FLOOR+5,z+3,cloth);set(s,x,FLOOR+1,z,display);set(s,x,FLOOR+2,z,"minecraft:lantern");
    }
    private static void workshop(Sink s){
        fill(s,-29,FLOOR+1,-8,-27,FLOOR+7,8,"minecraft:deepslate_bricks");
        for(int z=-8;z<=8;z+=4){set(s,-26,FLOOR+1,z,"minecraft:blast_furnace[facing=east]");set(s,-26,FLOOR+2,z,"minecraft:iron_bars");set(s,-27,FLOOR+6,z,"minecraft:lightning_rod[facing=up]");}
        for(int[] p:new int[][]{{-23,-4},{-23,4},{-19,-4},{-19,4}})set(s,p[0],FLOOR+1,p[1],"minecraft:smithing_table");
        // Linha de montagem, com fornalhas, pistões, cobre e seis vitrines de ferramentas 3D.
        for(int z=-10;z<=10;z+=4){
            set(s,-34,FLOOR+1,z,"minecraft:blast_furnace[facing=east]");
            set(s,-33,FLOOR+1,z,"minecraft:piston[facing=west]");
            set(s,-34,FLOOR+2,z,"minecraft:copper_bulb[lit=true]");
            set(s,-32,FLOOR+1,z,"minecraft:chiseled_copper");
        }
        for(GearDisplay d:gearDisplays()){
            set(s,d.x(),FLOOR+1,d.z(),"minecraft:oxidized_copper");
            set(s,d.x(),FLOOR,d.z(),"minecraft:light_gray_concrete");
            for(int y=FLOOR+1;y<=FLOOR+4;y++)set(s,d.x()-1,y,d.z(),"minecraft:cut_copper");
        }
        for(int y=FLOOR+8;y<=FLOOR+12;y++)set(s,-35,y,0,y%2==0?"minecraft:chain":"minecraft:copper_block");
        set(s,-35,FLOOR+13,0,"minecraft:lantern[hanging=true]");
    }
    private static void progressionStation(Sink s){
        // Console própria da Mentora; mantém livre o bloco de interação em (8,-8).
        fill(s,11,FLOOR+1,-13,15,FLOOR+1,-3,"minecraft:polished_deepslate");
        for(int z=-12;z<=-4;z+=4){
            set(s,12,FLOOR+1,z,"minecraft:amethyst_block");set(s,13,FLOOR+1,z,"minecraft:lightning_rod[facing=up]");
            set(s,14,FLOOR+1,z,"minecraft:sea_lantern");set(s,14,FLOOR+2,z,"minecraft:cyan_stained_glass");
        }
        for(int x=10;x<=16;x+=6){
            fill(s,x,FLOOR+1,-14,x,FLOOR+7,-14,"minecraft:cut_copper");
            set(s,x,FLOOR+8,-14,"minecraft:amethyst_cluster[facing=up]");
        }
        for(int x=11;x<=15;x++)set(s,x,FLOOR+5,-15,"minecraft:purple_stained_glass");
    }
    private static void plaza(Sink s){
        // Rosa dos ventos e marcos de cor conduzem da praça ao reator e aos cinco setores.
        for(int d=12;d<=17;d++)for(int q=-1;q<=1;q++){
            set(s,q,FLOOR,d,"minecraft:cyan_concrete");set(s,q,FLOOR,-d,"minecraft:purple_concrete");
            set(s,d,FLOOR,q,"minecraft:yellow_concrete");set(s,-d,FLOOR,q,"minecraft:orange_concrete");
        }
        for(int[] p:new int[][]{{0,15},{0,-15},{15,0},{-15,0}}){
            set(s,p[0],FLOOR,p[1],"minecraft:sea_lantern");
        }
        // Aro luminoso amarra visualmente a praça à base do reator sem criar barreira.
        for(int x=-9;x<=9;x++)for(int z=-9;z<=9;z++)if(radius(x,z)==9)set(s,x,FLOOR,z,"minecraft:sea_lantern");
    }
    public static final int CARD_WALL_Z = 28;
    public static int cardWallSlot(int x, int y, int z) {
        if (z != CARD_WALL_Z || y < FLOOR + 1 || y > FLOOR + 3 || Math.abs(x) > 2) return -1;
        return Integer.signum(x) + 1;
    }

    private static void archive(Sink s){
        for (int x = -2; x <= 2; x++) {
            for (int y = FLOOR + 1; y <= FLOOR + 3; y++) {
                set(s, x, y, CARD_WALL_Z, y == FLOOR + 1 ? "minecraft:crying_obsidian" : "minecraft:purpur_block");
            }
            set(s, x, FLOOR, CARD_WALL_Z - 1, "minecraft:sea_lantern");
        }
        for(int x=-9;x<=9;x+=3){set(s,x,FLOOR+1,30,"minecraft:bookshelf");set(s,x,FLOOR+2,30,"minecraft:amethyst_block");}
        for(int x:new int[]{-8,-5,5,8}){set(s,x,FLOOR+1,25,"minecraft:gilded_blackstone");set(s,x,FLOOR+2,25,"minecraft:purple_stained_glass");set(s,x,FLOOR+3,25,"minecraft:end_rod[facing=up]");}
        // Vitrines em nichos alternados de ametista, vidro violeta e lanternas.
        for(int x=-12;x<=12;x+=4){
            fill(s,x,FLOOR+1,34,x,FLOOR+5,34,"minecraft:purpur_pillar[axis=y]");
            set(s,x,FLOOR+2,33,"minecraft:amethyst_block");set(s,x,FLOOR+3,33,"minecraft:purple_stained_glass");
            set(s,x,FLOOR+4,33,"minecraft:sea_lantern");
        }
        for(int z=26;z<=34;z+=4){set(s,-13,FLOOR+4,z,"minecraft:lantern[hanging=true]");set(s,13,FLOOR+4,z,"minecraft:lantern[hanging=true]");}
        // Quinze placas/vitrines em gradiente de raridade, como galeria física de cartas.
        String[] rarity={"minecraft:light_gray_stained_glass","minecraft:lime_stained_glass","minecraft:cyan_stained_glass",
                "minecraft:magenta_stained_glass","minecraft:orange_stained_glass"};
        for(int i=0;i<15;i++){
            int x=-14+i*2, z=38, tier=Math.min(4,i/3);
            set(s,x,FLOOR+1,z,"minecraft:polished_blackstone_bricks");
            set(s,x,FLOOR+2,z,"minecraft:purple_stained_glass");
            set(s,x,FLOOR+3,z,rarity[tier]);
            set(s,x,FLOOR+4,z,"minecraft:amethyst_cluster[facing=up]");
            set(s,x-1,FLOOR+2,z,"minecraft:iron_bars");set(s,x+1,FLOOR+2,z,"minecraft:iron_bars");
        }
    }
    /** Arcane-industrial district landmarks. Ground-level routes and all interaction coordinates remain unchanged. */
    private static void arcaneArchitecture(Sink s){
        // Gold-inlaid radial wayfinding; keep the central reactor and portal collision volume intact.
        String[] accents={"minecraft:amethyst_block","minecraft:cut_copper","minecraft:gilded_blackstone","minecraft:oxidized_copper"};
        for(int axis=0;axis<4;axis++){
            for(int d=12;d<=19;d++)for(int side:new int[]{-3,3}){
                int x=axis<2?side:(axis==2?d:-d),z=axis<2?(axis==0?d:-d):side;
                set(s,x,FLOOR,z,d%2==0?accents[axis]:"minecraft:polished_blackstone");
            }
        }
        // Tall framed entry arches distinguish the existing four districts.
        for(int axis=0;axis<4;axis++){
            int dist=18; String accent=accents[axis];
            for(int side:new int[]{-1,1})for(int h=1;h<=9;h++){
                // Pillars are outside the seven-block main route.
                int q=side*7;
                int x=axis<2?q:(axis==2?dist:-dist),z=axis<2?(axis==0?dist:-dist):q;
                set(s,x,FLOOR+h,z,h==2||h==8?accent:"minecraft:polished_blackstone_bricks");
                if(h==1||h==7){int dx=axis<2?side:0,dz=axis<2?0:side;set(s,x+dx,FLOOR+h,z+dz,"minecraft:chiseled_polished_blackstone");}
            }
            for(int q=-7;q<=7;q++){
                int h=9+(7-Math.abs(q))/2;
                int x=axis<2?q:(axis==2?dist:-dist),z=axis<2?(axis==0?dist:-dist):q;
                set(s,x,FLOOR+h,z,accent);
                set(s,x,FLOOR+h-1,z,"minecraft:polished_blackstone_bricks");
                if(q%3==0)set(s,x,FLOOR+h-2,z,"minecraft:sea_lantern");
            }
        }
        // Suspended second halo and crystal crown retain existing core and walkway clearance.
        ring(s,FLOOR+20,9,"minecraft:gilded_blackstone");
        ring(s,FLOOR+21,8,"minecraft:amethyst_block");
        for(int[] p:new int[][]{{0,8},{0,-8},{8,0},{-8,0}}){
            for(int h=19;h<=23;h++)set(s,p[0],FLOOR+h,p[1],h%2==0?"minecraft:sea_lantern":"minecraft:purple_stained_glass");
        }
        // Sanctuary canopy over the three interactive niches, not a new gameplay wall.
        for(int x=-10;x<=10;x++)for(int z=24;z<=31;z++){
            if(z==24||z==31||Math.abs(x)==10||x%5==0)
                set(s,x,FLOOR+9,z,"minecraft:gilded_blackstone");
            else if((x+z)%2==0)set(s,x,FLOOR+9,z,"minecraft:purple_stained_glass");
        }
        for(int x:new int[]{-10,10})for(int z:new int[]{24,31})for(int h=1;h<=8;h++)
            set(s,x,FLOOR+h,z,h%3==0?"minecraft:gilded_blackstone":"minecraft:polished_blackstone_bricks");
        for(int x=-8;x<=8;x+=4)set(s,x,FLOOR+8,27,"minecraft:sea_lantern");
    }

    private static void expansionBays(Sink s){
        // Três alcovas temáticas futuras; são cenário, não novos menus ou sistemas.
        int[][] centers={{-22,30},{0,42},{22,30}};
        for(int i=0;i<3;i++){
            int cx=centers[i][0],z=centers[i][1];String[] mats={"minecraft:cut_copper","minecraft:amethyst_block","minecraft:oxidized_copper"};
            ringLocal(s,cx,z,FLOOR+1,5,mats[i]);
            for(int dx=-4;dx<=4;dx++)set(s,cx+dx,FLOOR,z,"minecraft:polished_deepslate");
            for(int x=cx-4;x<=cx+4;x+=2){set(s,x,FLOOR+1,z+4,"minecraft:cyan_stained_glass");set(s,x,FLOOR+2,z+4,"minecraft:sea_lantern");}
            set(s,cx-4,FLOOR+1,z-3,"minecraft:lantern");set(s,cx+4,FLOOR+1,z-3,"minecraft:lantern");
            for(int y=FLOOR+1;y<=FLOOR+5;y++){
                set(s,cx-5,y,z-4,"minecraft:polished_blackstone_bricks");set(s,cx+5,y,z-4,"minecraft:polished_blackstone_bricks");
            }
        }
    }
    private static void hiddenNexus(Sink s){
        // Câmaras laterais cenográficas: passagens permanecem no piso principal, sem queda ou teleporte.
        int[][] sites={{-40,0},{-38,9},{-38,-9},{39,0}};
        String[][] palette={{"minecraft:deepslate_bricks","minecraft:chain","minecraft:lantern"},
                {"minecraft:polished_blackstone","minecraft:lime_stained_glass","minecraft:ochre_froglight"},
                {"minecraft:crying_obsidian","minecraft:amethyst_block","minecraft:sea_lantern"},
                {"minecraft:cut_copper","minecraft:cyan_stained_glass","minecraft:lightning_rod[facing=up]"}};
        for(int i=0;i<sites.length;i++){
            int cx=sites[i][0],cz=sites[i][1];
            for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)if(Math.max(Math.abs(dx),Math.abs(dz))==3)
                for(int y=FLOOR+1;y<=FLOOR+4;y++)set(s,cx+dx,y,cz+dz,palette[i][0]);
            for(int side:new int[]{-1,1}){
                set(s,cx+side*2,FLOOR+2,cz,palette[i][1]);set(s,cx+side*2,FLOOR+3,cz,palette[i][2]);
            }
            int doorway=cx<0?3:-3;
            for(int dz=-1;dz<=1;dz++)for(int y=FLOOR+1;y<=FLOOR+2;y++)set(s,cx+doorway,y,cz+dz,"minecraft:air");
            set(s,cx,FLOOR+1,cz,"minecraft:air");set(s,cx,FLOOR+2,cz,"minecraft:air");
            set(s,cx,FLOOR+1,cz+2,palette[i][2]);
        }
        for(int z=-12;z<=0;z++)secretWalk(s,-17,z);
        for(int x=-35;x<=-17;x++)secretWalk(s,x,-12);
        for(int z=-12;z<=-9;z++)secretWalk(s,-35,z);
        for(int z=-9;z<=9;z++)secretWalk(s,-38,z);
        for(int x=-40;x<=-37;x++)secretWalk(s,x,0);
        for(int x=-38;x<=-35;x++)secretWalk(s,x,9);
        for(int z=0;z<=20;z++)secretWalk(s,17,z);
        for(int x=17;x<=39;x++)secretWalk(s,x,20);
        for(int z=0;z<=20;z++)secretWalk(s,39,z);
    }
    private static void secretWalk(Sink s,int x,int z){
        set(s,x,FLOOR,z,"minecraft:polished_deepslate");set(s,x,FLOOR+1,z,"minecraft:air");set(s,x,FLOOR+2,z,"minecraft:air");
    }
    private static void ringLocal(Sink s,int cx,int cz,int y,int r,String b){
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(radius(x,z)==r)set(s,cx+x,y,cz+z,b);
    }
    private static void accessPads(Sink s){
        // Reserva os pontos de surgimento/interação após gerar decoração e iluminações.
        for(Role role:Role.values())pad(s,role.pos.x(),role.pos.z());
        for(Sector sector:Sector.values())pad(s,sector.pos.x(),sector.pos.z());
        for(int x=-1;x<=1;x++)for(int dx=-2;dx<=2;dx++){
            int px=dx+(x*12); // acessos frontais aos três arcos existentes
            set(s,px,FLOOR, -24,"minecraft:polished_deepslate");
            set(s,px,FLOOR+1,-24,"minecraft:air");set(s,px,FLOOR+2,-24,"minecraft:air");
        }
        for(MineLayout.Mine mine:MineLayout.Mine.values())if(mine.ordinal()>=3){
            int[] p=MineLayout.portalCenter(mine);
            for(int dx=-2;dx<=2;dx++){
                set(s,p[0]+dx,FLOOR,p[1],"minecraft:polished_deepslate");
                set(s,p[0]+dx,FLOOR+1,p[1],"minecraft:air");set(s,p[0]+dx,FLOOR+2,p[1],"minecraft:air");
            }
        }
    }
    private static void pad(Sink s,int x,int z){
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            set(s,x+dx,FLOOR,z+dz,"minecraft:polished_deepslate");
            set(s,x+dx,FLOOR+1,z+dz,"minecraft:air");set(s,x+dx,FLOOR+2,z+dz,"minecraft:air");
        }
    }
    private HubLayout(){}
}

