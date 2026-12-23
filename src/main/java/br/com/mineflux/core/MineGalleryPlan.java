package br.com.mineflux.core;

/** Silhuetas, materiais e acessos das seis frentes posteriores. Todos os números são locais ao slot. */
enum MineGalleryPlan {
    MAGMA(-6,-13,7,"east",-13,-7,"east","polished_blackstone_bricks","red_terracotta","shroomlight"){
        boolean footprint(int x,int z){return x>=-13&&x<=-9&&Math.abs(z)<=7 && !(x==-11&&Math.abs(z)<=4);}
        boolean rib(int x,int z){return Math.floorMod(z,3)==0;}
    },
    GLACIAL(-5,-6,-12,"south",6,-12,"south","smooth_quartz","light_blue_terracotta","sea_lantern"){
        boolean footprint(int x,int z){return Math.abs(x)<=8 && ((Math.abs(x)>0&&z==-9)||z==-10
                || Math.abs(x)>=3 && (z==-11||z==-12) || Math.abs(x)<=1 && z==-11);}
        boolean rib(int x,int z){return x==0 || Math.abs(x)==5;}
    },
    RADIOACTIVE(-7,13,6,"west",13,-6,"west","smooth_stone","green_terracotta","ochre_froglight"){
        boolean footprint(int x,int z){return Math.abs(z)<=7 && (x>=11&&x<=13 || x>=9&&x<=10&&(Math.abs(z)<=1||Math.abs(z)>=5));}
        boolean rib(int x,int z){return Math.abs(z)==3||Math.abs(z)==6||z==0;}
    },
    ABYSSAL(-10,-4,11,"north",-12,-3,"east","deepslate_tiles","polished_deepslate","sea_lantern"){
        boolean footprint(int x,int z){return x>=-12 && x<=-3 && z>=-3 && z<=11 && (x<=-9||z>=9);}
        boolean rib(int x,int z){return Math.floorMod(x-z,5)==0;}
    },
    COSMIC(-9,10,-3,"west",-10,-3,"east","smooth_basalt","purpur_block","pearlescent_froglight"){
        boolean footprint(int x,int z){return Math.abs(x)<=10 && z>=-11&&z<=-3
                && (z<=-9 || Math.abs(x)>=9) && !(x==0&&z==-9);}
        boolean rib(int x,int z){return (Math.abs(x)+Math.abs(z))%5==0;}
    },
    FLUX(-8,11,7,"west",-11,-7,"east","waxed_cut_copper","dark_prismarine","verdant_froglight"){
        boolean footprint(int x,int z){int r=Math.max(Math.abs(x),Math.abs(z));
            return r>=9&&r<=11&&!(x==0&&Math.abs(z)==9);}
        boolean rib(int x,int z){return Math.floorMod(x+z,6)==0;}
    };
    final int h;
    final MineWorkfaces.Access a,b;
    final String facingA,facingB,floor,band,light;
    MineGalleryPlan(int h,int ax,int az,String fa,int bx,int bz,String fb,String floor,String band,String light){
        this.h=h;a=new MineWorkfaces.Access(ax,az);b=new MineWorkfaces.Access(bx,bz);facingA=fa;facingB=fb;
        this.floor="minecraft:"+floor;this.band="minecraft:"+band;this.light="minecraft:"+light;
    }
    abstract boolean footprint(int x,int z);
    abstract boolean rib(int x,int z);
    static MineGalleryPlan of(int id){return id>=2 && id<CACHED.length+2?CACHED[id-2]:null;}
    private static final MineGalleryPlan[] CACHED=values();
}
