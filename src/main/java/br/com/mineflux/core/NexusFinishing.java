package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Acabamento passivo. Silhuetas baixas e balizas dão leitura às funções sem virar estações. */
final class NexusFinishing {
    private static final String STEEL="mineflux:flux_reinforced_frame", CASE="mineflux:flux_machine_casing",
        TRIM="mineflux:flux_beam", AMBER="ochre_froglight", RIB="polished_basalt",
        GOLDEN="yellow_terracotta", WOOD="stripped_dark_oak_wood", PALE="polished_andesite";

    static void build(Sink s) {
        workshop(s);
        dock(s);
        archive(s);
        roots(s);
        terminal(s);
        rift(s);
    }

    private static void workshop(Sink s) {
        // Ranhuras de serviço assentadas nos flancos do corredor existente, sem trilhos funcionais.
        for(int z:new int[]{-3,3})for(int x=-99;x<=-76;x++){
            int step=x+99;
            s.set(x,F+1,z,step%8==3 ? AMBER : step%4==0 ? RIB : TRIM);
        }
        // Duas mós/grampos de gabarito sobre os roletes; deixam aparecer a correia entre as peças.
        for(int x:new int[]{-93,-89}){
            box(s,x-1,F+4,7,x+1,F+4,9,STEEL);
            s.set(x-1,F+5,8,RIB);s.set(x+1,F+5,8,RIB);
            s.set(x,F+4,7,GOLDEN);
            s.set(x,F+4,9,AMBER);
        }
    }

    private static void dock(Sink s) {
        // Borda do estrado numerada visualmente por grupos de encaixes, nas filas da expedição.
        for(int k=0;k<3;k++)for(int side:new int[]{-1,1}){
            int z=81+12*k;
            for(int a=-1;a<=1;a++)s.set(side*7,F,z+a,a==0 ? AMBER : PALE);
            for(int dz=-1;dz<=1;dz++)s.set(side*18,F+4,z+dz,dz==0 ? GOLDEN : STEEL);
        }
        // Contrapesos baixos amarrados na coluna da balança; o corredor por baixo continua livre.
        for(int x:new int[]{-8,8}){
            box(s,x-1,F+4,95,x+1,F+6,96,CASE);
            s.set(x,F+4,94,STEEL);
            s.set(x,F+5,94,AMBER);
            s.set(x,F+6,94,RIB);
            s.set(x,F+7,95,TRIM);
            s.set(x,F+7,96,TRIM);
        }
    }

    private static void archive(Sink s) {
        // Nichos de catalogação sob as estantes laterais, acima do olhar e atrás das vitrines.
        int x=ArcanaSanctuary.X,z=ArcanaSanctuary.Z;
        for(int side:new int[]{-1,1})for(int center:new int[]{-12,-3,6,12}){
            int wall=x+side*17, face=x+side*16;
            for(int dz=-1;dz<=1;dz++){
                s.set(wall,F+5,z+center+dz,dz==0 ? "bookshelf" : WOOD);
                s.set(wall,F+6,z+center+dz,dz==0 ? AMBER : WOOD);
                s.set(face,F+7,z+center+dz,side*dz==0 ? PALE : WOOD);
            }
            s.set(face,F+6,z+center,"light_gray_stained_glass");
            s.set(face,F+7,z+center-2,STEEL);
            s.set(face,F+7,z+center+2,STEEL);
        }
    }

    private static void roots(Sink s) {
        // Pequenas fendas de luz entre a linha velha da raiz e o piso, sem tocar nos altares.
        int x=EvolutionSanctuary.X,z=EvolutionSanctuary.Z;
        for(var a:EvolutionSanctuary.ALTARS){
            double dx=a.x()-x,dz=a.z()-z,norm=Math.hypot(dx,dz);
            double ux=dx/norm,uz=dz/norm;
            for(int d=6;d<=10;d++){
                int px=x+(int)Math.round(ux*d-uz),pz=z+(int)Math.round(uz*d+ux);
                s.set(px,F,pz,d==6||d==9 ? AMBER : d==8 ? "moss_block" : WOOD);
            }
        }
    }

    private static void terminal(Sink s) {
        // Segmentos de espera entre baias: ficam fora das figuras e soleiras do terminal.
        for(int z:new int[]{-4,4}){
            for(int c:new int[]{76,88,100})for(int d=-1;d<=1;d++)
                s.set(c+d,F,z,d==0 ? AMBER : TRIM);
            for(int x:new int[]{61,66}){
                s.set(x,F+2,z,AMBER);
                s.set(x,F+3,z,STEEL);
            }
        }
    }

    private static void rift(Sink s) {
        // Duas marcas táteis só no piso; sem mais roxo nem brilho sobre a Fenda.
        for(int sign:new int[]{-1,1}){
            for(int a=5;a<=7;a++)s.set(sign*a,F,13,a==6 ? AMBER : GOLDEN);
            for(int a=7;a<=9;a++)s.set(sign*a,F,16,a==8 ? AMBER : RIB);
        }
    }

    private NexusFinishing(){}
}
