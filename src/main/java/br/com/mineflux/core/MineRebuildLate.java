package br.com.mineflux.core;

/** Quatro câmaras finais. Coordenadas locais: h=0 é o piso; o poço não é cenografia. */
final class MineRebuildLate {
    private static final String BRICK="minecraft:deepslate_bricks", DARK="minecraft:polished_blackstone",
            TILE="minecraft:deepslate_tiles", BASALT="minecraft:smooth_basalt", BLACK="minecraft:black_concrete",
            STEEL="mineflux:steel_casing", BEAM="mineflux:flux_reinforced_frame", PIPE="mineflux:flux_pipe",
            PLATE="mineflux:flux_steel_tiles", HAZARD="mineflux:hazard_stripe",
            LENS="minecraft:tinted_glass", RAIL="minecraft:iron_bars", CHAIN="minecraft:chain",
            FROST="minecraft:light_gray_stained_glass";

    static boolean build(MineLayout.Mine mine,HubLayout.Sink sink) {
        var p=new Room(mine.originX(),sink,MineTheme.of(mine).light);
        switch (mine) {
            case RADIOACTIVE -> { p.shell(BRICK,STEEL); laboratory(p); }
            case ABYSSAL -> { p.shell("minecraft:polished_deepslate",BRICK); excavation(p); }
            case COSMIC -> { p.shell(BLACK,BASALT); observatory(p); }
            case FLUX -> { p.shell(TILE,DARK); firstReactor(p); }
            default -> { return false; }
        }
        return true;
    }

    private record Room(int ox,HubLayout.Sink sink,String light) {
        void set(int x,int h,int z,String state) {sink.set(ox+x,MineLayout.FLOOR+h,z,state);}
        void fill(int x1,int h1,int z1,int x2,int h2,int z2,String b) {
            for(int x=x1;x<=x2;x++) for(int h=h1;h<=h2;h++)
                for(int z=z1;z<=z2;z++) set(x,h,z,b);
        }
        // Sobre a casca fechada da buildRoom, sem alargar a mina nem invadir a vizinha.
        // Ao nível dos pés, os anéis r=9 e r=10 continuam livres ao redor do poço.
        void shell(String wall,String rib) {
            int r=MineLayout.ROOM,roof=MineLayout.CEIL-MineLayout.FLOOR;
            for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) {
                int edge=Math.max(Math.abs(x),Math.abs(z));
                if(edge>MineLayout.PIT) {
                    boolean route=edge==12 && (Math.abs(x)==3 || Math.abs(z)==3);
                    String floor=route?light:edge==9?DARK:edge==11?rib:PLATE;
                    set(x,0,z,floor);
                }
                set(x,roof,z,wall);
                if(edge!=r) continue;
                int along=Math.abs(x)==r ? z : x;
                for(int h=1;h<roof;h++) {
                    String b=h==1||h==roof-1||Math.abs(along)==13 ? rib : wall;
                    // Placas de rota recuadas, também legíveis nas câmaras escuras.
                    if(h==4 && (Math.abs(along)==3 || Math.abs(along)==11)) b=light;
                    set(x,h,z,b);
                }
            }
        }
    }

    /** Ala de contenção: duas cubas e suas tubulações levam à cabine de observação. */
    private static void laboratory(Room p) {
        for(int x:new int[]{-7,6}) {
            for(int h=1;h<=8;h++) for(int dx=-2;dx<=2;dx++) for(int dz=-1;dz<=1;dz++) {
                if(Math.abs(dx)==2&&Math.abs(dz)==1) continue;
                String b;
                if(h==1||h==7||h==8) b=h==1?HAZARD:STEEL;
                else if(dx==0&&dz==0) b=h%3==0?p.light:"minecraft:lime_concrete";
                else b="minecraft:lime_stained_glass";
                p.set(x+dx,h,-12+dz,b);
            }
            p.fill(x,9,-12,x,13,-12,PIPE);
        }
        p.fill(-7,13,-12,6,13,-12,PIPE);
        // Cabine envidraçada encaixada na parede leste (não atravessa o corredor).
        p.fill(11,1,-6,13,1,2,STEEL);
        p.fill(11,6,-6,13,6,2,BEAM);
        for(int z=-6;z<=2;z++) for(int h=2;h<=5;h++)
            p.set(11,h,z,z==-6||z==2||h==2?STEEL:FROST);
        p.fill(12,2,-6,13,5,-6,STEEL);
        p.fill(12,2,2,13,5,2,STEEL);
        p.fill(14,9,-11,14,9,11,PIPE);
        p.fill(-14,9,-11,-14,9,11,PIPE);
        for(int x:new int[]{-12,12}) {
            p.fill(x,1,0,x,18,0,BEAM);
            p.fill(x,15,-4,x,15,4,STEEL);
        }
        // Monotrilho da sonda, apoiado nas extremidades, não uma segunda argola.
        p.fill(-12,18,0,12,18,0,STEEL);
        p.fill(-2,17,-1,2,17,1,BEAM);
        p.set(0,17,0,p.light);
        p.fill(0,11,0,0,16,0,CHAIN);
        p.fill(-1,10,0,1,10,0,HAZARD);
        p.set(0,9,0,p.light);
    }

    /** Escavação abissal: ruína quebrada no fundo e um andaime moderno só de um lado. */
    private static void excavation(Room p) {
        String ancient="minecraft:chiseled_deepslate", stone="minecraft:cracked_deepslate_bricks";
        for(int z:new int[]{-11,6}) {
            for(int side:new int[]{-1,1}) {
                p.fill(side*12,1,z-1,side*12,8,z+1,BRICK);
                for(int h=9;h<=16;h++) {
                    int x=side*(12-(h-8));
                    // Falta um ombro no arco mais antigo; a borda quebrada fica aparente.
                    if(z<0&&side>0&&h>=13) break;
                    p.fill(x,h,z-1,x+1,h+1,z+1,h%3==0?ancient:stone);
                }
                p.set(side*12,3,z,ancient);
            }
            if(z>0) {p.fill(-4,17,z-1,5,18,z+1,BRICK);p.set(0,17,z-1,ancient);}
        }
        // Plataforma de registro e travessas. Não são necessárias para subir ou sair.
        for(int z:new int[]{-8,0,8}) p.fill(-12,1,z,-12,10,z,STEEL);
        p.fill(-13,8,-10,-11,8,10,PLATE);
        p.fill(-11,9,-10,-11,9,10,RAIL);
        p.fill(-13,9,-10,-11,9,-10,RAIL);
        p.fill(-13,9,10,-11,9,10,RAIL);
        for(int z=-9;z<=6;z+=5) for(int i=0;i<4;i++) p.set(-12,4+i,z+i,BEAM);
        // Selo descoberto na parede norte, iluminado por trás da incisão.
        for(int x=-5;x<=5;x++) for(int h=3;h<=13;h++) {
            int d=Math.abs(x)+Math.abs(h-8);
            if(d<=5) p.set(x,h,-14,d==5?ancient:d==3?"minecraft:crying_obsidian":DARK);
        }
        p.fill(0,17,0,0,17,5,BEAM);
        p.set(0,17,0,p.light);p.fill(0,11,0,0,16,0,CHAIN);
        p.set(0,10,0,"minecraft:chiseled_deepslate");p.set(0,9,0,p.light);
    }

    /** Cúpula interrompida e telescópio inclinado; piso contínuo, sem salto obrigatório. */
    private static void observatory(Room p) {
        String casing="minecraft:polished_blackstone_bricks", rim="minecraft:polished_basalt[axis=y]";
        // Meridianos escalonados. A cunha nordeste se perdeu: o envoltório externo selado fica visível.
        for(int sx:new int[]{-1,1}) for(int sz:new int[]{-1,1}) {
            for(int i=0;i<=12;i++) {
                if(sx>0&&sz<0&&i>=3&&i<=9) continue;
                int a=12-i,h=8+(int)Math.round(13*Math.sqrt(1-a*a/144.0));
                int prev=i==0?8:8+(int)Math.round(13*Math.sqrt(1-(a+1)*(a+1)/144.0));
                p.fill(sx*a,Math.max(8,prev),sz*a,sx*a,h,sz*a,casing);
                p.set(sx*a,h,sz*a,i==3||i==9?"minecraft:amethyst_block":rim);
            }
        }
        // Pontos da constelação no forro escuro são luzes reais, não partículas.
        for(int[] star:new int[][]{{-11,-6},{-9,-4},{-5,-4},{-3,0},{4,-9},{6,-8},{8,-4},{5,8},{9,10},{-7,8}})
            p.set(star[0],23,star[1],p.light);
        // Forquilha presa à parede do fundo e tubo óptico em diagonal sobre o poço.
        p.fill(-2,6,-14,2,6,-10,BEAM);
        p.fill(0,6,-10,0,6,0,BEAM);
        for(int x:new int[]{-2,2}) {p.fill(x,6,-1,x,9,1,BASALT);p.set(x,9,0,"minecraft:chiseled_polished_blackstone");}
        for(int i=-4;i<=5;i++){
            int h=9+Math.floorDiv(i,2),z=-i;
            p.fill(i,h,z-1,i,h+1,z+1,Math.floorMod(i,3)==0?rim:casing);
            p.set(i,h+1,z+1,LENS);
        }
        p.set(0,9,0,p.light);
        p.fill(5,11,-6,5,13,-4,"minecraft:amethyst_block");
        p.set(5,12,-6,LENS);
        p.fill(0,18,0,0,21,0,CHAIN);p.set(0,17,0,p.light);
    }

    /** Câmara original do Fluxo: quatro patas e um só anel, com tubulações expostas. */
    private static void firstReactor(Room p) {
        String shell="mineflux:flux_reactor_shell",pipe="mineflux:flux_conduit", brass="minecraft:gilded_blackstone";
        for(int sx:new int[]{-1,1}) for(int sz:new int[]{-1,1}) {
            int x=sx*12,z=sz*9;
            p.fill(x-1,1,z-1,x+1,4,z+1,shell);
            p.fill(x,5,z,x,15,z,BEAM);
            p.set(x,4,z-sz,brass);
            // O antebraço volta ao único anel; o caminho no chão passa pelo lado de fora.
            for(int k=0;k<=7;k++) {
                int a=sx*(12-k),b=sz*(9-Math.min(k,5));
                p.fill(a,15-k/2,b,a,16-k/2,b,shell);
            }
            p.fill(x,18,Math.min(0,z),x,18,Math.max(0,z),pipe);
            p.fill(x,15,z,x,18,z,pipe);
        }
        for(int x=-7;x<=7;x++) for(int z=-7;z<=7;z++) {
            int d=x*x+z*z;
            if(d>=33&&d<=49) p.set(x,13,z,(x==0||z==0)?brass:shell);
        }
        p.fill(-12,18,0,12,18,0,pipe);p.fill(-2,17,-1,2,17,1,shell);p.set(0,17,0,p.light);
        p.fill(0,13,0,0,16,0,CHAIN);
        for(int h=8;h<=12;h++) {
            int r=2-Math.abs(h-10);
            for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++)
                if(Math.abs(x)+Math.abs(z)<=r) p.set(x,h,z,x==0&&z==0?p.light:"minecraft:amethyst_block");
        }
        for(int side:new int[]{-1,1}) {
            p.fill(side*13,3,-11,side*13,3,11,pipe);
            for(int z:new int[]{-9,9}) {
                p.fill(side*13,3,z,side*13,10,z,pipe);
                p.set(side*13,6,z,brass);
            }
        }
    }

    private MineRebuildLate() {}
}
