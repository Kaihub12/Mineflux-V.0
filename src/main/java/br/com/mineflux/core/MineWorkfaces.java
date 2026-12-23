package br.com.mineflux.core;

/**
 * Frentes opcionais nas salas privadas. A triagem na borda conduz às galerias sob o piso;
 * as janelas expõem a face lateral do poço já existente, nunca adicionam minério ou recompensa.
 * Coordenadas locais ao centro de cada slot; h é relativo à superfície da mina.
 */
final class MineWorkfaces {
    private static final String AIR="minecraft:air", STEEL="mineflux:steel_casing",
            IRON_TREAD="minecraft:polished_andesite", CRYSTAL_TREAD="minecraft:smooth_basalt",
            AMBER="minecraft:ochre_froglight", PALE="minecraft:pearlescent_froglight";
    private record Brush(int ox, HubLayout.Sink sink) {
        void set(int x,int h,int z,String state){ sink.set(ox+x,MineLayout.FLOOR+h,z,state); }
    }
    static void build(MineLayout.Mine mine,HubLayout.Sink sink) {

        var b=new Brush(mine.originX(),sink);
        if(mine==MineLayout.Mine.IRON) buildIron(b);
        else if(mine==MineLayout.Mine.CRYSTAL) buildCrystal(b);
        else buildLater(b,MineGalleryPlan.of(mine.ordinal()));
    }
    private static void buildIron(Brush b) {
        // Bancada de triagem de entrada: linha âmbar conduz ao primeiro desembarque.
        for(int x=-11;x<=-2;x++) b.set(x,0,10,x%4==0?AMBER:IRON_TREAD);
        for(int z=8;z<=9;z++) b.set(-11,0,z,IRON_TREAD);
        // Frente industrial reta: proteja a fileira exterior para que dois mineiros possam passar.
        // A viga acende só na extremidade de cada baia. Parede de minério: x=-8.
        for(int x=-11;x<=-9;x++)for(int z=-6;z<=7;z++){
            boolean rib=Math.floorMod(z,4)==0;
            b.set(x,-6,z,x==-11&&rib?AMBER:IRON_TREAD);
            for(int h=-5;h<=-3;h++) b.set(x,h,z,AIR);
            b.set(x,-2,z,rib?STEEL:"minecraft:deepslate_bricks");
        }
        // Duas subidas independentes; nunca use o próprio minério como suporte de escada.
        hatch(b,-11,7,-6,"east"); hatch(b,-11,-6,-6,"east");
        b.set(-10,0,-6,AMBER); b.set(-10,0,7,AMBER);
    }
    private static void buildCrystal(Brush b) {
        // Leito claro sai da triagem em direção à abertura; calcita no chão não é minério coletável.
        for(int x=2;x<=11;x++) b.set(x,0,10,x%4==0?PALE:"minecraft:calcite");
        for(int z=6;z<=9;z++) b.set(11,0,z,"minecraft:calcite");
        // Geodo em L: galeria da face leste e câmara de inspeção na face norte, com saída própria.
        for(int x=3;x<=11;x++) for(int z=-11;z<=5;z++) {
            if(x<9 && z> -9) continue;
            boolean node=(x==10 && (z==-10||z==-4||z==3)) || (z==-10 && x==5);
            b.set(x,-8,z,node?PALE:CRYSTAL_TREAD);
            for(int h=-7;h<=-5;h++) b.set(x,h,z,AIR);
            b.set(x,-4,z,node?"minecraft:amethyst_block":"minecraft:calcite");
        }
        hatch(b,11,5,-8,"west"); hatch(b,4,-11,-8,"south");
        b.set(10,0,5,PALE); b.set(4,0,-10,PALE);
    }
    private static void buildLater(Brush b,MineGalleryPlan p) {
        // Follow the outer deck to the first landing without crossing the ore pit or exit.
        int side=p.a.x()<0?-1:1,turnX=p.a.z()>=9?p.a.x():side*12;
        for(int x=side*2;side*x<=side*turnX;x+=side)band(b,p,x,10);
        int zDir=Integer.compare(p.a.z(),10);
        for(int z=10;z!=p.a.z();z+=zDir)band(b,p,turnX,z);
        int xDir=Integer.compare(p.a.x(),turnX);
        for(int x=turnX;x!=p.a.x();x+=xDir)band(b,p,x,p.a.z());
        for(int x=-13;x<=13;x++)for(int z=-13;z<=13;z++) {
            if(!p.footprint(x,z))continue;
            boolean rib=p.rib(x,z);
            // Light recessed in the floor. No slippery ice, burning magma or hanging props in the path.
            b.set(x,p.h,z,rib?p.light:p.floor);
            for(int h=p.h+1;h<=p.h+3;h++)b.set(x,h,z,AIR);
            b.set(x,p.h+4,z,rib?p.band:p.floor);
        }
        hatch(b,p.a.x(),p.a.z(),p.h,p.facingA);
        hatch(b,p.b.x(),p.b.z(),p.h,p.facingB);
    }
    private static void band(Brush b,MineGalleryPlan p,int x,int z) {
        // Retain the canonical emissive marker on the equipment lane for all eight mines.
        if(x!=12||z!=3)b.set(x,0,z,Math.floorMod(x+z,5)==0?p.light:p.band);
    }

    private static void hatch(Brush b,int x,int z,int floor,String facing) {
        String ladder="minecraft:ladder[facing="+facing+"]";
        // O apoio existe no maciço original entre a galeria e o limite da sala.
        for(int h=floor+1;h<=0;h++) b.set(x,h,z,ladder);
    }
    record Access(int x,int z) {}
    private static final Access IRON_S=new Access(-11,7),IRON_N=new Access(-11,-6),
            CRYSTAL_E=new Access(11,5),CRYSTAL_N=new Access(4,-11);

    /** Outside the ore volume only. Both arms of the geode are convex; never cut diagonally through ore. */
    static Access ladderExit(int mineId,int x,int z,double y) {
        if(y>=MineLayout.FLOOR+1) return null;
        double h=y-MineLayout.FLOOR;
        if(mineId==MineLayout.Mine.IRON.ordinal() && h>= -5
                && x>=-11 && x<=-9 && z>=-6 && z<=7) return z<=0?IRON_N:IRON_S;
        if(mineId==MineLayout.Mine.CRYSTAL.ordinal() && h>= -7) {
            boolean north=z>=-11 && z<=-9 && x>=3 && x<=11;
            boolean east=x>=9 && x<=11 && z>=-11 && z<=5;
            if(north)return CRYSTAL_N;
            if(east)return CRYSTAL_E;
        }
        MineGalleryPlan plan=MineGalleryPlan.of(mineId);
        if(plan!=null && h>=plan.h+1 && plan.footprint(x,z))
            return LATER_LOWER[mineId-2].aim(x,z);
        return null;
    }
    /** Small fixed routing grids (27×27); no graph traversal or chunk queries during play. */
    private static final class DeckRoutes {
        static final int N=27, O=13;
        static int idx(int x,int z){return (z+O)*N+x+O;}
        static boolean has(int x,int z){return Math.abs(x)<=O && Math.abs(z)<=O;}
        static final int[][] D={{0,1},{1,0},{-1,0},{0,-1}};
        private final int[] next=new int[N*N];
        DeckRoutes(Access a,Access b){this(a,b,null);}
        DeckRoutes(Access a,Access b,MineGalleryPlan lower){
            java.util.Arrays.fill(next,-1);
            int[] queue=new int[N*N];int read=0,write=0;
            if(lower==null)for(int x=-1;x<=1;x++){int e=idx(x,12);queue[write++]=e;next[e]=e;}
            else for(Access e:new Access[]{a,b}){int key=idx(e.x,e.z);queue[write++]=key;next[key]=key;}
            while(read<write){
                int k=queue[read++],x=k%N-O,z=k/N-O;
                for(var d:D){
                    int nx=x+d[0],nz=z+d[1];
                    if(!has(nx,nz))continue;
                    if(lower!=null){if(!lower.footprint(nx,nz))continue;}
                    else if(Math.max(Math.abs(nx),Math.abs(nz))<=8 || nz==13&&Math.abs(nx)<=2
                            || (nx==a.x && nz==a.z)||(nx==b.x && nz==b.z))continue;
                    int n=idx(nx,nz);if(next[n]<0){next[n]=k;queue[write++]=n;}
                }
            }
        }
        Access aim(int x,int z){
            if(!has(x,z))return null;
            int c=idx(x,z),n=next[c];
            if(n<0)return null;
            int delta=n-c;
            while(next[n]!=n && next[n]-n==delta)n=next[n];
            return new Access(n%N-O,n/N-O);
        }
    }
    private static final DeckRoutes IRON_DECK=new DeckRoutes(IRON_N,IRON_S),CRYSTAL_DECK=new DeckRoutes(CRYSTAL_N,CRYSTAL_E);
    private static final DeckRoutes[] LATER_DECK=new DeckRoutes[6],LATER_LOWER=new DeckRoutes[6];
    static {
        for(var p:MineGalleryPlan.values()){
            LATER_DECK[p.ordinal()]=new DeckRoutes(p.a,p.b);
            LATER_LOWER[p.ordinal()]=new DeckRoutes(p.a,p.b,p);
        }
    }
    static boolean onHatch(int id,int x,int z){
        var p=MineGalleryPlan.of(id);
        return p==null || (p.a.x==x&&p.a.z==z) || (p.b.x==x&&p.b.z==z);
    }
    static Access deckExit(int id,int x,int z){
        if(id==MineLayout.Mine.IRON.ordinal())return IRON_DECK.aim(x,z);
        if(id==MineLayout.Mine.CRYSTAL.ordinal())return CRYSTAL_DECK.aim(x,z);
        var p=MineGalleryPlan.of(id);
        return p==null?null:LATER_DECK[p.ordinal()].aim(x,z);
    }
    private MineWorkfaces(){}
}
