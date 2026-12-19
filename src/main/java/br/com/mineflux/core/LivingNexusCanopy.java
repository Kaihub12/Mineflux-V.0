package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A Árvore da Vida nasce na fratura leste da praça. O perfil é desenhado para o
 * norte visto da chegada: os dois braços se abrem em alturas diferentes. Sua
 * posição não é um novo destino, NPC ou requisito de progressão.
 *
 * Todos os estados são estáticos e sem tick de bloco próprio. O único elemento
 * móvel, renderizado separadamente, usa as coordenadas de órbita abaixo.
 */
public final class LivingNexusCanopy {
    public static final int ROOT_X = 32, ROOT_Z = -16;
    public static final double ORBIT_X = ROOT_X + .5, ORBIT_Y = 75.5, ORBIT_Z = ROOT_Z + .5, ORBIT_RADIUS = 4.8;
    private static final String BARK = "dark_oak_wood", WORN = "stripped_dark_oak_wood",
            ROOT = "mangrove_roots", MOSS = "moss_block", LIGHT = "ochre_froglight";
    private static final String CROWN = "azalea_leaves[persistent=true]", DEEP = "spruce_leaves[persistent=true]",
            OLIVE = "birch_leaves[persistent=true]", GOLD = "honeycomb_block";
    private record Cell(int x, int y, int z) {}
    // Caixa local: evita ler, percorrer ou regravar o resto do Nexus.
    private final Map<Cell, String> shape = new LinkedHashMap<>();

    public static void build(HubLayout.Sink sink) {
        var tree = new LivingNexusCanopy();
        tree.shelf();
        tree.wood();
        tree.foliage();
        tree.shape.forEach((p, id) ->
                sink.set(ROOT_X+p.x, p.y, ROOT_Z+p.z, "minecraft:"+id));
    }

    /** Raízes no piso, sem erguer degrau na faixa de circulação. A bacia tem
     * água contida em lajes, com bordas maciças, sem cascata de fluido. */
    public static void buildCourt(HubLayout.Sink sink){
        var tree=new LivingNexusCanopy();
        tree.rootCourt();
        tree.shape.forEach((p,id)->sink.set(ROOT_X+p.x,p.y,ROOT_Z+p.z,"minecraft:"+id));
    }
    private void rootCourt(){
        int i=0;
        for(int[] p:TreeArrival.ROOT_PATH){
            set(p[0]-ROOT_X,64,p[1]-ROOT_Z,i++%5==2?WORN:BARK);
        }
        // Abertura na antiga mureta: dois blocos de largura, com piso suportado.
        for(int z=4;z<=5;z++){
            set(-3,65,z,"moss_carpet");
            for(int x=-3;x<=0;x++) set(x,64,z,(x==-3||z==5)?WORN:MOSS);
        }
        set(-3,66,5,"air"); // Só o bloco acima do segundo acesso.
        for(int x=-2;x<=0;x++){
            set(x,64,6,BARK);
            set(x,65,6,ROOT);
        }
        trace(ROOT,-2,64,2, -4,64,3, -6,64,4, -7,64,6, -9,64,7);
        trace(WORN,-1,64,-2, -4,64,-3, -6,64,-4, -8,64,-4);
        trace(BARK,3,65,3, 6,64,4, 7,63,5, 8,61,6, 8,58,7);
        trace(ROOT,6,64,-2, 8,63,-3, 9,61,-4, 9,58,-4);
        trace(WORN,4,63,5, 6,61,6, 7,59,7, 7,56,8);
        for(int x=3;x<=7;x++) for(int z=-1;z<=3;z++){
            boolean bank=x==3||x==7||z==-1||z==3;
            if(bank) around(x,65,z,(x+z)%3==0?ROOT:MOSS);
            else set(x,64,z,"prismarine_slab[type=bottom,waterlogged=true]");
            if(bank) set(x,64,z,(x+z)%3==0?BARK:MOSS);
            else set(x,63,z,(x+z)%3==0?LIGHT:"prismarine");
        }
    }

    private void set(int x, int y, int z, String id) { shape.put(new Cell(x,y,z), id); }
    private void around(int x, int y, int z, String id) { shape.putIfAbsent(new Cell(x,y,z), id); }
    private static int grain(int x, int y, int z) {
        int h = x*1299721 ^ y*350003 ^ z*27077;
        h ^= h >>> 16;
        return (h*0x45d9f3b >>> 22);
    }
    // A face ocidental encosta na borda existente sem substituir um único bloco
    // do guarda-corpo/piso. A face oriental é mais baixa e expõe estratos e raízes.
    private void shelf() {
        for (int x=-2;x<=7;x++) for (int z=-6;z<=7;z++) {
            double u=(x-1.0)/5.4, v=(z+.3)/6.1, d=u*u+v*v;
            if (d>1.02+.08*Math.sin(z*1.4)) continue;
            int top=64-(d>.72?1:0)-(x>4?1:0);
            int bottom=60-(int)((1-d)*5.2)-(x<0?1:0);
            for (int y=bottom;y<=top;y++) {
                // Pequena gruta aberta no flanco sudeste; o veio é visível
                // no corte em vez de flutuar no vazio.
                if (z>=2 && x>=2 && y>=59 && y<62 && (y==60 || x>=3)) continue;
                int fleck=grain(x,y,z);
                String rock=y==top?(fleck<135?"rooted_dirt":MOSS):
                        y>=top-2?(fleck<360?"rooted_dirt":"muddy_mangrove_roots"):
                        y==58?(fleck<124?"raw_iron_block":"dripstone_block"):
                        y<58?"deepslate":"tuff";
                if (x==2 && z>=2 && y==59) rock="shroomlight";
                set(x,y,z,rock);
            }
        }
        // Ombrelas de fungos incrustadas na face oriental e veio exposto na fenda.
        line(3,58,3,4,58,3,"mushroom_stem");
        line(4,59,2,4,59,4,"brown_mushroom_block");
        set(4,58,4,"shroomlight");
        set(5,59,3,"brown_mushroom_block");
        for (int x=0;x<=2;x++) set(x,64,3-x, x==1?LIGHT:"gilded_blackstone");
    }

    // Supercover: ao arredondar duas coordenadas de uma vez não deixa um
    // espaço diagonal entre segmentos, inclusive nas raízes descendentes.
    private void line(int x,int y,int z,int ex,int ey,int ez,String id) {
        int count=Math.max(1,Math.abs(ex-x)+Math.abs(ey-y)+Math.abs(ez-z));
        int px=x,py=y,pz=z; set(px,py,pz,id);
        for(int i=1;i<=count;i++){
            int a=x+Math.round((ex-x)*i/(float)count);
            int b=y+Math.round((ey-y)*i/(float)count);
            int c=z+Math.round((ez-z)*i/(float)count);
            if(a!=px) set(px=a,py,pz,id);
            if(b!=py) set(px,py=b,pz,id);
            if(c!=pz) set(px,py,pz=c,id);
        }
    }
    private void trace(String id, int... p) {
        for(int i=3;i<p.length;i+=3) line(p[i-3],p[i-2],p[i-1],p[i],p[i+1],p[i+2],id);
    }
    private void wood() {
        // O fuste parece torcido de todos os lados, sem a pilha de discos
        // concêntricos de uma árvore gerada por ruído.
        for(int y=64;y<=86;y++) {
            double h=(y-64)/22.;
            double cx=.9*Math.sin(h*5.4), cz=-.8*Math.sin(h*4.8);
            double r=y<=69?1.45+(69-y)*.16:1.5-.72*h;
            for(int i=-2;i<=3;i++) for(int k=-2;k<=2;k++) {
                double phi=Math.atan2(k-cz,i-cx), rib=r+.32*Math.cos(phi*3-h*7.5);
                if(Math.hypot(i-cx,k-cz)>rib) continue;
                set(i,y,k,Math.sin(phi*2+h*9)>.73?WORN:BARK);
            }
        }
        // Sapopemas que abrem a rocha e agarram o lado de fora da praça.
        trace(BARK,0,71,0, 2,66,1, 3,64,3, 5,63,4, 5,59,5);
        trace(ROOT,2,65,0, 4,64,0, 6,63,-2, 6,60,-3);
        trace(BARK,0,70,-1, 0,66,-3, -1,64,-5, -2,63,-5);
        trace(WORN,0,69,1, -1,66,2, -2,64,4, -2,62,4);
        trace(ROOT,0,67,1, 1,65,4, 1,64,5, 2,62,6, 2,60,6);
        // Dois garfos em planos diferentes deixam uma janela acima do cubo.
        trace(BARK,0,77,0, -2,80,0, -5,81,1, -8,83,2, -9,85,2);
        trace(WORN,-5,81,1, -7,82,0, -7,85,-2);
        trace(BARK,0,78,0, 2,81,-1, 4,82,-1, 8,86,-2, 10,87,-3);
        trace(WORN,4,82,-1, 5,84,-3, 5,88,-6);
        trace(BARK,0,81,0, -2,84,-2, -2,88,-4, 0,91,-6);
        trace(WORN,-2,86,-3, -4,88,-5, -5,89,-6);
        // Dois bicos da copa passam pelas janelas entre as pinças antigas.
        // O lado do núcleo cresce como árvore inclinada pelo vento, não como domo.
        trace(BARK,-4,88,-5, -9,89,-7, -12,90,-8, -16,93,-10);
        trace(WORN,-9,89,-7, -13,91,-10, -14,92,-12);
        trace(BARK,-14,92,-9, -17,94,-9, -20,95,-10, -21,97,-11);
        trace(WORN,-17,94,-9, -18,95,-8, -18,96,-7);
        trace(BARK,8,86,-2, 9,89,0, 11,91,1);
        trace(WORN,10,90,1, 10,92,0, 12,94,0);
        trace(WORN,4,85,5, 8,87,5, 10,89,6);
        trace(BARK,0,81,0, 1,84,2, 4,85,5, 5,87,6);
        trace(WORN,1,84,2, 0,85,5, -2,86,6);
    }

    /** Copas em prateleiras: parte superior abaulada, face inferior irregular
     * e mais escura. Folhas nunca substituem galhos ou arrancam a sua casca. */
    private void frond(int cx,int cy,int cz,int rx,int ry,int rz) {
        for(int i=-rx;i<=rx;i++) for(int k=-rz;k<=rz;k++) for(int j=-ry;j<=ry;j++) {
            int n=grain(cx+i,cy+j,cz+k);
            double crown=i*i/(double)(rx*rx)+k*k/(double)(rz*rz)+j*j/(double)(ry*ry);
            if(ROOT_Z+cz+k< -30 || crown> .84 + n/3200. + .08*Math.sin(i*.9-k)) continue;
            String state=j<0 && n<785 ? DEEP : i+k>2 && n>530 ? OLIVE : CROWN;
            around(cx+i,cy+j,cz+k,state);
        }
    }
    // Racimos âmbar: a luz nasce na folhagem, não em órbitas ou partículas extras.
    private void catkin(int x,int y,int z,int length) {
        String[] pod={GOLD,"shroomlight","yellow_stained_glass",GOLD};
        for(int j=0;j<length;j++) set(x,y-j,z,pod[j]);
    }
    private void foliage() {
        frond(-9,85,2,5,2,4); frond(-7,86,-2,4,3,4);
        frond(-5,89,-6,5,2,4); frond(0,91,-6,5,3,4);
        frond(5,88,-6,4,3,5); frond(10,87,-3,5,2,4);
        frond(5,87,6,5,2,4); frond(-2,86,6,4,2,3);
        frond(-21,97,-11,4,2,4); frond(-18,96,-7,4,2,4); frond(12,94,0,4,2,3);
        frond(-16,93,-10,5,2,4); frond(-14,92,-12,4,2,4);
        frond(-10,91,-8,4,2,3); frond(11,91,1,4,3,4); frond(10,89,6,4,2,3);
        // Pontas pendentes com folhas persistentes, não trepadeiras que crescem.
        for(int[] p:new int[][]{{-11,85,3,3},{-8,84,4,3},{-3,86,7,3},{5,86,8,4},{12,87,-1,3},{2,91,-8,2}}) {
            for(int j=0;j<p[3];j++) around(p[0],p[1]-j,p[2],j+1==p[3]?OLIVE:CROWN);
        }
        catkin(-10,84,2,3); catkin(-6,85,-1,2); catkin(-2,85,6,3);
        catkin(-21,96,-9,3); catkin(-18,95,-6,4); catkin(13,93,1,3);
        catkin(-17,92,-9,3); catkin(-15,92,-8,3); catkin(13,90,2,3); catkin(10,88,7,3);
        catkin(7,86,7,3); catkin(12,86,-2,3); catkin(1,90,-6,3);
    }
    private LivingNexusCanopy(){}
}
