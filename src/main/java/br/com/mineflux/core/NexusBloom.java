package br.com.mineflux.core;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;

/** Florada do Nexus. Cada instância pertence a uma única geração do mapa. */
final class NexusBloom {
    private static final int WIDTH = 257;
    private static final String ROSE = "cherry_leaves[persistent=true]";
    private static final String BLOOM = "flowering_azalea_leaves[persistent=true]";
    private static final String GREEN = "azalea_leaves[persistent=true]";
    private static final String BARK = "dark_oak_wood";
    private static final String LIGHT = "pearlescent_froglight";
    private final BitSet cliff = new BitSet(WIDTH*WIDTH*108);
    private final BitSet occupied = new BitSet(WIDTH*WIDTH*128);
    private final Map<Integer,String> additions = new LinkedHashMap<>();

    private static int key(int x,int y,int z) {
        return (y*WIDTH+z+128)*WIDTH+x+128;
    }

    void observe(int x,int y,int z,String block) {
        int id=key(x,y,z);
        occupied.set(id,!block.equals("minecraft:air"));
        if(y>=64 && (z< -96 || Math.abs(x)>109))
            cliff.set(id,block.equals("minecraft:tuff") || block.equals("minecraft:andesite")
                || block.equals("minecraft:moss_block"));
    }

    private static int noise(int x,int y,int z) {
        int n=x*73856093 ^ y*19349663 ^ z*83492791;
        n=(n^(n>>>16))*0x45d9f3b;
        return (n^(n>>>16))&255;
    }

    // As faixas de orientação e portais usam materiais próprios, que nunca entram aqui.
    String paving(int x,int y,int z,String block) {
        if(y!=64 || Math.abs(x)>29 || z>41 || z< -28) return block;
        switch(block) {
            case "mineflux:flux_steel_block","mineflux:flux_steel_tiles",
                 "mineflux:flux_dark_panels","minecraft:gray_concrete" -> {}
            default -> {return block;}
        }
        double r=Math.hypot(x,z);
        if(r<12) return block;
        int n=noise(x,0,z);
        double a=Math.atan2(z,x);
        double band=r-19-2.7*Math.cos(6*a);
        if(Math.abs(band)<.52) return n<44?"minecraft:pearlescent_froglight":"minecraft:amethyst_block";
        if(Math.abs(band)<1.42) return "minecraft:polished_blackstone_bricks";
        double trail=Math.abs(x)-4.6-1.7*Math.sin(z*.36);
        if(z>=23 && z<=35 && Math.abs(x)<=3) {
            int shape=Math.abs(x)*2+Math.abs(z-29);
            if(shape==4) return "minecraft:amethyst_block";
            if(shape==0 || shape==6 && x==0) return "minecraft:pearlescent_froglight";
            if(shape<4) return "minecraft:polished_blackstone_bricks";
        }
        if(z>21 && Math.abs(trail)<.65) return "minecraft:dark_prismarine";
        if(z>19 && trail<0) return n<55?"minecraft:polished_andesite":"minecraft:stone_bricks";
        if(Math.abs(x)>9 && Math.abs(z)>10 && Math.sin(.48*x)+Math.cos(.4*z)+n/320.>1.38)
            return n>188?"minecraft:moss_block":"minecraft:mossy_stone_bricks";
        if(n<78) return "minecraft:deepslate_tiles";
        if(n<120) return "minecraft:tuff_bricks";
        return block;
    }

    // Mantém o volume de circulação de quatro blocos sobre todo o piso anterior.
    private boolean protectedCell(int x,int y,int z) {
        return occupied.get(key(x,y,z)) ||
               (y>=65 && y<=68 && occupied.get(key(x,64,z)));
    }

    private void put(int x,int y,int z,String state) {
        if(Math.abs(x)>128 || Math.abs(z)>128 || y<1 || y>106)
            throw new IllegalStateException("Flora fora do Nexus: "+x+","+y+","+z);
        int id=key(x,y,z);
        if(!protectedCell(x,y,z)) additions.put(id,state);
    }

    private void leaves(int x,int y,int z,int rx,int ry,int rz,String color) {
        for(int i=-rx;i<=rx;i++) for(int j=-ry;j<=ry;j++) for(int k=-rz;k<=rz;k++) {
            double d=i*i/(double)(rx*rx)+j*j/(double)(ry*ry)+k*k/(double)(rz*rz);
            int n=noise(x+i,y+j,z+k);
            if(d>0.77+n*.00165) continue;
            int id=key(x+i,y+j,z+k);
            if(!protectedCell(x+i,y+j,z+k)) additions.putIfAbsent(id,j<0 && n<66 ? BLOOM:color);
        }
    }

    // Ramos ligados por faces em vez de diagonais soltas.
    private void limb(int x,int y,int z,int a,int b,int c,String wood) {
        int count=Math.abs(a-x)+Math.abs(b-y)+Math.abs(c-z);
        int px=x,py=y,pz=z;
        put(x,y,z,wood);
        for(int i=1;i<=count;i++) {
            int u=x+Math.round((a-x)*i/(float)count);
            int v=y+Math.round((b-y)*i/(float)count);
            int w=z+Math.round((c-z)*i/(float)count);
            if(u!=px) put(px=u,py,pz,wood);
            if(v!=py) put(px,py=v,pz,wood);
            if(w!=pz) put(px,py,pz=w,wood);
        }
    }

    private void lantern(int x,int y,int z,int length) {
        for(int i=1;i<length;i++) put(x,y-i,z,"chain");
        put(x,y-length,z,LIGHT);
        put(x,y-length-1,z,"amethyst_block");
    }

    private void tree(int x,int y,int z,int sign,int height,String shade) {
        int top=y+height;
        for(int j=0;j<=height;j++) {
            int drift=sign*(int)Math.round(1.6*Math.sin(j*4.6/height));
            int size=j<3?2:1;
            for(int i=-size;i<=size;i++) for(int k=-size;k<=size;k++) {
                if(i*i+k*k>size*size+1) continue;
                put(x+drift+i,y+j,z+k,j<3 && noise(i,j,k)<48?"moss_block":BARK);
            }
        }
        for(int i=0;i<6;i++) {
            double theta=i*2.4+sign*.42;
            int reach=i==5?2:5+i%3;
            int dx=(int)Math.round(Math.cos(theta)*reach);
            int dz=(int)Math.round(Math.sin(theta)*reach);
            int by=top-5+i;
            int tx=x+dx,ty=by+3+i%2,tz=z+dz;
            limb(x,by,z,x+dx/2,by+1,z+dz/2,BARK);
            limb(x+dx/2,by+1,z+dz/2,tx,ty,tz,BARK);
            leaves(tx,ty,tz,4+i%2,2+i%2,4,shade);
            leaves(tx+sign*2,ty-1,tz-2,3,2,3,i%2==0?BLOOM:shade);
            if(i%2==0) lantern(tx,ty,tz,4+i%3);
        }
        leaves(x-sign,top+3,z,5,3,5,shade);
        for(int j=0;j<4;j++) {
            int dx=j==0?1:j==1?-1:0, dz=j==2?1:j==3?-1:0;
            limb(x,y+3,z,x+dx*4,y,z+dz*4,BARK);
            leaves(x+dx*3,y+1,z+dz*3,2,1,2,GREEN);
        }
    }

    private void island(int x,int y,int z,int radius,int sign,String shade) {
        for(int i=-radius;i<=radius;i++) for(int k=-radius;k<=radius;k++) {
            double f=1-Math.hypot(i,k)/radius+.065*Math.sin(i*.69+k*.4);
            if(f<0) continue;
            int height=1+(int)(f*radius*1.5)+noise(x+i,y,z+k)%3;
            for(int j=0;j<height;j++) {
                String rock=j==0?"moss_block":j<3?"rooted_dirt":j<7?"tuff":"deepslate";
                if(j==height-1 && height>7 && noise(i,y,k)<50) rock="amethyst_block";
                put(x+i,y-j,z+k,rock);
            }
            if(f<.25 && noise(x+i,y,z+k)<30)
                leaves(x+i,y+1,z+k,2,1,2,BLOOM);
        }
        tree(x,y+1,z,sign,radius+4,shade);
        // Lâminas de cristal invertidas, sem fluxo de água ou atualizações de fluido.
        for(int i=-2;i<=2;i++) {
            int len=radius+noise(i,x,z)%6;
            for(int j=1;j<=len;j++)
                put(x+i,y-j,z+radius-2,j==len?LIGHT:i%2==0?"light_blue_stained_glass":"cyan_stained_glass");
        }
    }

    private void drape(int x,int y,int z,int side) {
        for(int j=0;j<=12;j++) {
            int a=x+side*(int)Math.round(Math.sin(j*.3)*3);
            int b=z+(int)Math.round(Math.cos(j*.3)*2);
            if(j>0) limb(x+side*(int)Math.round(Math.sin((j-1)*.3)*3),y+j-1,
                         z+(int)Math.round(Math.cos((j-1)*.3)*2),a,y+j,b,BARK);
            if(j%4==0) {
                leaves(a,y+j,b,3,2,3,j==12?ROSE:BLOOM);
                for(int k=0;k<2;k++) {
                    int n=2+noise(a,j,k)%4;
                    for(int l=1;l<n;l++) put(a+side*(k+1),y+j-l,b+k,GREEN);
                }
            }
        }
        lantern(x+side,y+11,z-3,6);
        // Galho voltado para o patamar, apoiado na pinça por dentro do raio do reator.
        int lift=side<0?84:81;
        limb(15*side,lift-2,z,14*side,lift,8,"dark_oak_wood");
        limb(14*side,lift,8,12*side,lift-1,12,BARK);
        leaves(14*side,lift,8,4,2,5,BLOOM);
        leaves(12*side,lift-1,12,4,2,4,ROSE);
        lantern(11*side,lift-1,14,6);
    }

    /** Bonsais de pedra levitando sobre as duas laterais do caminho de chegada. */
    private void lanternGrove(int x,int y,int z,int side,String canopy) {
        for(int i=-3;i<=3;i++) for(int k=-3;k<=3;k++) {
            double edge=Math.hypot(i,k);
            if(edge>3.1+noise(i,y,k)*.003) continue;
            int depth=1+(int)((3.8-edge)*.76);
            for(int j=0;j<depth;j++) {
                String material=j==0?"moss_block":j==depth-1?"amethyst_block":"tuff";
                put(x+i,y-j,z+k,material);
            }
            if(edge>2.2 && noise(x+i,y,z+k)<68)
                leaves(x+i,y,z+k,1,1,1,BLOOM);
        }
        put(x,y-3,z,LIGHT);
        put(x,y-4,z,"amethyst_block");
        for(int i=0;i<3;i++) {
            int u=x+side*(i-1)*2, v=z+2-(i%2);
            int len=i==1?5:3;
            for(int j=1;j<=len;j++) put(u,y-j,v,j==len?LIGHT:GREEN);
        }
        limb(x,y+1,z,x+side*2,y+4,z,BARK);
        limb(x+side*2,y+4,z,x-side,y+6,z+1,BARK);
        limb(x+side*2,y+4,z,x+side*5,y+5,z-1,BARK);
        leaves(x-side,y+6,z+1,4,2,3,canopy);
        leaves(x+side*4,y+5,z-1,4,2,3,BLOOM);
        leaves(x+side,y+7,z-1,3,2,4,canopy);
        lantern(x-side*3,y+6,z+2,5);
    }

    private void mountains() {
        // Silhuetas de ciprestes e geodos nos maciços, fora das áreas de serviço.
        for(int x=-119;x<=119;x++) for(int z=-117;z<=64;z++) {
            if(z>=-96 && Math.abs(x)<=109) continue;
            int y=105;
            while(y>=64 && !occupied.get(key(x,y,z))) y--;
            if(y<64 || y>95 || !cliff.get(key(x,y,z))) continue;
            int n=noise(x,133,z);
            if(n<6) {
                int height=5+noise(z,y,x)%5;
                if(y+height>104) continue;
                for(int j=1;j<height;j++) {
                    put(x,y+j,z,"spruce_wood");
                    if(j>=2 && j%2==0) {
                        int r=j<=height/2?3:2;
                        leaves(x,y+j,z,r,1,r,"spruce_leaves[persistent=true]");
                    }
                }
                put(x,y+height,z,"spruce_leaves[persistent=true]");
                if(n==0) put(x,y+height+1,z,"ochre_froglight");
            } else if(n==8) {
                for(int j=-1;j<=1;j++) {
                    int height=j==0?5:2+noise(x,j,z)%2;
                    for(int k=1;k<=height;k++)
                        put(x+j,y+k,z,k==height?LIGHT:"amethyst_block");
                }
            } else if(n<18) {
                leaves(x,y+1,z,2,1,2,n%3==0?BLOOM:GREEN);
            }
        }
    }

    // O recorte de circulação pode cortar pés de árvores na base das encostas.
    // Retém somente os componentes que tocam o relevo anterior, antes de criar ilhas.
    private void trimCliffs() {
        int[] steps={-1,1,-WIDTH,WIDTH,-WIDTH*WIDTH,WIDTH*WIDTH};
        var seen=new BitSet();
        var queue=new ArrayDeque<Integer>();
        for(int id:additions.keySet()) {
            for(int step:steps) if(occupied.get(id+step)) {
                seen.set(id);
                queue.addLast(id);
                break;
            }
        }
        while(!queue.isEmpty()) {
            int id=queue.removeFirst();
            for(int step:steps) {
                int next=id+step;
                if(!seen.get(next) && additions.containsKey(next)) {
                    seen.set(next);
                    queue.addLast(next);
                }
            }
        }
        additions.keySet().removeIf(id->!seen.get(id));
    }

    void build(HubLayout.Sink out) {
        mountains();
        trimCliffs();
        lanternGrove(-18,75,30,-1,ROSE);
        lanternGrove(17,76,22,1,BLOOM);
        // Terraços da chegada, fora da passagem entre o guia e o cristal.
        island(-16,65,47,8,1,ROSE);
        island(16,66,51,7,-1,BLOOM);
        island(-54,76,-56,11,1,BLOOM);
        island(-17,83,-64,8,-1,ROSE);
        island(18,69,-53,6,1,GREEN);
        island(-75,71,45,9,1,ROSE);
        island(86,77,52,10,-1,GREEN);
        island(-35,59,69,6,-1,BLOOM);
        // As estruturas originais continuam no interior dos dois arcos.
        drape(-15,77,-6,-1);
        drape(17,74,5,1);
        for(var entry:additions.entrySet()) {
            int id=entry.getKey();
            out.set(id%WIDTH-128,id/(WIDTH*WIDTH),id/WIDTH%WIDTH-128,"minecraft:"+entry.getValue());
        }
    }
}
