package br.com.mineflux.core;

/** Geração procedural do Nexus Flux. O salão ocupa 101x101 blocos no vazio subterrâneo. */
public final class HubLayout {
    /** Incrementado para reconstruir o mapa sem mexer em perfis/rodadas dos jogadores. */
    public static final int VERSION = 3;
    public static final int FLOOR = 64;
    public static final int HALF = 50;
    public static final int CEIL = FLOOR + 30;
    public static final int REACTOR_HEIGHT = 18;
    private static final int INNER = 46;

    @FunctionalInterface public interface Sink { void set(int x,int y,int z,String blockState); }
    public record Point(int x,int y,int z,float yaw) {}
    public static final Point SPAWN = new Point(0,FLOOR+1,12,180f);

    /** Coordenadas preservadas para compatibilidade com menu, NPCs e teletransportes existentes. */
    public enum Role {
        GUIDE(new Point(4,FLOOR+1,8,45f)), MERCHANT(new Point(21,FLOOR+1,0,90f)),
        ENGINEER(new Point(-21,FLOOR+1,0,-90f)), CURATOR(new Point(0,FLOOR+1,22,180f)),
        OPERATOR(new Point(0,FLOOR+1,-19,0f)), PROGRESSION(new Point(8,FLOOR+1,-8,135f));
        public final Point pos; Role(Point p){pos=p;}
        public static Role byId(int id){return id>=0&&id<values().length?values()[id]:GUIDE;}
    }
    public enum Sector {
        PLAZA(SPAWN), MARKET(new Point(17,FLOOR+1,0,-90f)), WORKSHOP(new Point(-17,FLOOR+1,0,90f)),
        ARCHIVE(new Point(0,FLOOR+1,17,0f)), PORTALS(new Point(0,FLOOR+1,-15,180f));
        public final Point pos; Sector(Point p){pos=p;}
        public static Sector at(double x,double z){
            if(z < -12 && Math.abs(x)<=-z)return PORTALS;
            if(z > 12 && Math.abs(x)<=z)return ARCHIVE;
            if(x>12)return MARKET;if(x< -12)return WORKSHOP;return PLAZA;
        }
    }

    public static void build(Sink s){
        clearPrevious(s); foundation(s); floor(s); shell(s); dome(s); supports(s); reactor(s);
        conduits(s); walkways(s); portals(s); market(s); workshop(s); archive(s); expansionBays(s); accessPads(s);
    }
    private static void set(Sink s,int x,int y,int z,String b){s.set(x,y,z,b);}
    private static void fill(Sink s,int x1,int y1,int z1,int x2,int y2,int z2,String b){
        for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)
            for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)set(s,x,y,z,b);
    }
    private static int radius(int x,int z){return (int)Math.round(Math.sqrt((long)x*x+(long)z*z));}
    private static boolean inside(int x,int z,int r){return (long)x*x+(long)z*z<= (long)r*r;}
    private static int hash(int x,int z){int h=x*73428767^z*912931;h^=h>>>13;return Math.floorMod(h*1274126177,100);}

    /** A versão anterior cabia neste prisma; limpá-lo remove piso, teto e decoração antigos. */
    private static void clearPrevious(Sink s){
        for(int x=-31;x<=31;x++)for(int z=-31;z<=31;z++)for(int y=FLOOR-1;y<=FLOOR+14;y++)set(s,x,y,z,"minecraft:air");
    }
    private static void foundation(Sink s){
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF)){
            set(s,x,FLOOR-2,z,"minecraft:deepslate");set(s,x,FLOOR-1,z,"minecraft:polished_deepslate");
        }
    }
    private static void floor(Sink s){
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF)){
            int r=radius(x,z);String b;
            if(r>=48)b="minecraft:polished_blackstone_bricks";
            else if(r>=46)b=(Math.abs(x+z)%4==0)?"minecraft:lightning_rod[facing=up]":"minecraft:cut_copper";
            else if(r>=19&&r<=21)b=(x+z)%3==0?"minecraft:oxidized_cut_copper":"minecraft:polished_deepslate";
            else if(Math.abs(x)<=3||Math.abs(z)<=3)b=(x==0||z==0)?"minecraft:cyan_stained_glass":"minecraft:polished_deepslate";
            else if(r<=8)b="minecraft:polished_deepslate";
            else b=hash(x,z)<28?"minecraft:deepslate_tiles":hash(x,z)<38?"minecraft:polished_blackstone":"minecraft:polished_deepslate";
            set(s,x,FLOOR,z,b);
        }
        // Corrimão contínuo no perímetro, com seis acessos largos às passarelas radiais.
        for(int x=-HALF;x<=HALF;x++)for(int z=-HALF;z<=HALF;z++)if(inside(x,z,HALF)&&!inside(x,z,HALF-1)){
            boolean gate=(Math.abs(x)<=4&&Math.abs(z)>=45)||(Math.abs(z)<=4&&Math.abs(x)>=45);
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
            int r=(int)Math.round(46*Math.sqrt(Math.max(0,1-t*t)));
            if(r<5)r=5;
            for(int x=-48;x<=48;x++)for(int z=-48;z<=48;z++){
                int d=radius(x,z);if(d>r||d<r-1)continue;
                String b=(y%4==0)?"minecraft:cut_copper":"minecraft:deepslate_bricks";
                if((x%12==0||z%12==0)&&y<CEIL-1)b="minecraft:lightning_rod[facing=up]";
                set(s,x,y,z,b);
            }
            // Clear the volume below each roof course so old terrain cannot seal the hall.
            if(y<FLOOR+29)for(int x=-46;x<=46;x++)for(int z=-46;z<=46;z++)if(inside(x,z,r-2))set(s,x,y,z,"minecraft:air");
        }
        for(int x=-45;x<=45;x++)for(int z=-45;z<=45;z++)if(inside(x,z,45)){
            for(int y=FLOOR+1;y<=FLOOR+19;y++)set(s,x,y,z,"minecraft:air");
        }
    }
    private static void supports(Sink s){
        // Dozen angled-looking buttresses, layered with copper ribs and lanterns.
        for(int a=0;a<12;a++){
            double angle=Math.PI*2*a/12;int x=(int)Math.round(Math.cos(angle)*37),z=(int)Math.round(Math.sin(angle)*37);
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
        for(int y=FLOOR+1;y<=FLOOR+REACTOR_HEIGHT;y++){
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
        ring(s,FLOOR+2,11,"minecraft:polished_blackstone_bricks");
    }
    private static void ring(Sink s,int y,int r,String b){
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(radius(x,z)==r)set(s,x,y,z,b);
    }
    private static void conduits(Sink s){
        // Energia corre em cruzes protegidas por guarda-corpo até o perímetro.
        for(int d=10;d<=45;d++)for(int side:new int[]{-1,1}){
            set(s,side*d,FLOOR,0,"minecraft:sea_lantern");
            set(s,side*d,FLOOR+1,1,"minecraft:iron_bars");set(s,side*d,FLOOR+1,-1,"minecraft:iron_bars");
            set(s,0,FLOOR,side*d,"minecraft:sea_lantern");
        }
        for(int x=-44;x<=44;x+=8)for(int z=-44;z<=44;z+=8)if(inside(x,z,45)){
            if((x+z)%16==0)set(s,x,CEIL-5,z,"minecraft:lantern[hanging=true]");
        }
    }
    private static void walkways(Sink s){
        // Quatro passarelas radiais planas, iluminadas e com guarda-corpo baixo.
        for(int d=10;d<=44;d++)for(int q=-3;q<=3;q++){
            for(int[] p:new int[][]{{q,d},{q,-d},{d,q},{-d,q}}){
                set(s,p[0],FLOOR,p[1],Math.abs(q)==3?"minecraft:polished_blackstone":"minecraft:cut_copper");
                if(Math.abs(q)==3)set(s,p[0],FLOOR+1,p[1],"minecraft:iron_bars");
                if(q==0&&d%8==0)set(s,p[0],FLOOR+1,p[1],"minecraft:sea_lantern");
            }
        }
        // As ligações aos pontos existentes permanecem sem degraus nem bloqueios.
        for(int[] p:new int[][]{{17,0},{-17,0},{0,17},{0,-15},{0,12}})
            for(int d=0;d<=Math.max(Math.abs(p[0]),Math.abs(p[1]));d++){
                int x=Integer.signum(p[0])*Math.min(d,Math.abs(p[0]));int z=Integer.signum(p[1])*Math.min(d,Math.abs(p[1]));
                if(radius(x,z)<=10)continue; // preserva a base/anel do reator; há circulação pelo lado externo
                set(s,x,FLOOR,z,"minecraft:polished_deepslate");set(s,x,FLOOR+1,z,"minecraft:air");set(s,x,FLOOR+2,z,"minecraft:air");
            }
    }
    private static void portals(Sink s){
        String[] glass={"minecraft:light_gray_stained_glass","minecraft:purple_stained_glass","minecraft:orange_stained_glass"};
        String[] accents={"minecraft:raw_iron_block","minecraft:amethyst_block","minecraft:magma_block"};int z=-25;
        for(int i=0;i<3;i++){
            int cx=(i-1)*12;
            fill(s,cx-4,FLOOR+1,z-1,cx+4,FLOOR+9,z-1,"minecraft:polished_blackstone_bricks");
            for(int y=FLOOR+1;y<=FLOOR+8;y++)for(int dx=-3;dx<=3;dx++){
                boolean frame=Math.abs(dx)==3||y==FLOOR+8;
                set(s,cx+dx,y,z,frame?"minecraft:cut_copper":glass[i]);
            }
            set(s,cx-3,FLOOR+9,z,accents[i]);set(s,cx,FLOOR+9,z,"minecraft:sea_lantern");set(s,cx+3,FLOOR+9,z,accents[i]);
            for(int dx=-4;dx<=4;dx++)set(s,cx+dx,FLOOR,z+2,"minecraft:polished_blackstone");
        }
    }
    private static void market(Sink s){stall(s,31,0,"minecraft:yellow_wool","minecraft:raw_gold_block");stall(s,38,10,"minecraft:orange_wool","minecraft:raw_iron_block");}
    private static void stall(Sink s,int x,int z,String cloth,String display){
        fill(s,x-3,FLOOR+1,z-2,x-3,FLOOR+4,z+2,"minecraft:spruce_log");fill(s,x+3,FLOOR+1,z-2,x+3,FLOOR+4,z+2,"minecraft:spruce_log");
        fill(s,x-3,FLOOR+5,z-3,x+3,FLOOR+5,z+3,cloth);set(s,x,FLOOR+1,z,display);set(s,x,FLOOR+2,z,"minecraft:lantern");
    }
    private static void workshop(Sink s){
        fill(s,-29,FLOOR+1,-8,-27,FLOOR+7,8,"minecraft:deepslate_bricks");
        for(int z=-8;z<=8;z+=4){set(s,-26,FLOOR+1,z,"minecraft:blast_furnace[facing=east]");set(s,-26,FLOOR+2,z,"minecraft:iron_bars");set(s,-27,FLOOR+6,z,"minecraft:lightning_rod[facing=up]");}
        for(int[] p:new int[][]{{-23,-4},{-23,4},{-19,-4},{-19,4}})set(s,p[0],FLOOR+1,p[1],"minecraft:smithing_table");
    }
    private static void archive(Sink s){
        for(int x=-9;x<=9;x+=3){set(s,x,FLOOR+1,30,"minecraft:bookshelf");set(s,x,FLOOR+2,30,"minecraft:amethyst_block");}
        for(int x:new int[]{-8,-5,5,8}){set(s,x,FLOOR+1,25,"minecraft:gilded_blackstone");set(s,x,FLOOR+2,25,"minecraft:purple_stained_glass");set(s,x,FLOOR+3,25,"minecraft:end_rod[facing=up]");}
    }
    private static void expansionBays(Sink s){
        // Três alcovas reservadas e legíveis, fechadas por arcos mas sem novas mecânicas.
        for(int i=0;i<3;i++){
            int cx=(i-1)*24,z=40;ringLocal(s,cx,z,FLOOR+1,6,"minecraft:cut_copper");
            fill(s,cx-5,FLOOR+1,z+5,cx+5,FLOOR+1,z+5,"minecraft:polished_blackstone");
            for(int x=cx-4;x<=cx+4;x++)set(s,x,FLOOR+2,z+5,"minecraft:cyan_stained_glass");
            set(s,cx,FLOOR+1,z,"minecraft:polished_deepslate");
        }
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
    }
    private static void pad(Sink s,int x,int z){
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            set(s,x+dx,FLOOR,z+dz,"minecraft:polished_deepslate");
            set(s,x+dx,FLOOR+1,z+dz,"minecraft:air");set(s,x+dx,FLOOR+2,z+dz,"minecraft:air");
        }
    }
    private HubLayout(){}
}
