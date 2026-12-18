package br.com.mineflux.core;

import java.util.List;

/** Um vestígio nos dois lados da extração. Nenhum estado, senha, prêmio ou etapa obrigatória. */
final class RamalInterrompido {
    private static final String ARMOR="mineflux:flux_reinforced_frame",
            WALL="mineflux:flux_machine_casing", BEAM="mineflux:flux_beam",
            STEEL="minecraft:polished_andesite", WARM="minecraft:yellow_terracotta",
            LAMP="minecraft:ochre_froglight", WOOD="minecraft:stripped_dark_oak_wood",
            CARGO="minecraft:raw_iron_block";
    // A mandíbula antiga tem dois degraus no lado esquerdo e um no direito.
    // O encaixe vazio e a peça encontrada usam o MESMO perfil, independente da cor.
    private static final List<String> JAW=List.of("#....","##..#",".#..#",".####");

    private RamalInterrompido(){}

    static void hub(HubLayout.Sink sink){
        int f=HubLayout.FLOOR+1;
        // Trilhos incrustados no piso no flanco dos roletes. Uma travessa desalinhada mostra a interrupção.
        for(int x=-100;x<=-88;x++){
            if(x==-94||x==-93)continue;
            for(int z:new int[]{10,12})sink.set(x,f,z,BEAM);
            if(Math.floorMod(x+100,3)==0)sink.set(x,f,11,WOOD);
        }
        sink.set(-94,f,12,WOOD);sink.set(-93,f,10,WARM);
        // Desvio curto no estrado já caminhável, marcado discretamente a partir da boca da Oficina.
        for(int z=5;z<=10;z++)sink.set(-77,f,z,z==5||z==10?WARM:BEAM);
        // Berço preparado para receber carga: fundo fechado, interior oco e mesma mandíbula da Ferro.
        // Só o relevo fica no nível do olhar; passagem e área de descarga preexistentes não são fechadas.
        part(sink,-97,f,12,+1,false);
    }

    static void mine(MineLayout.Mine mine,HubLayout.Sink sink){
        if(mine!=MineLayout.Mine.IRON)return;
        int f=MineLayout.FLOOR,x=mine.originX()+7;
        // A peça carregada está além da guarda, alinhada com o patamar de chegada.
        // As marcas terminam atrás dela; nada é escrito no poço, nos degraus ou na área caminhável.
        for(int z=-19;z<=-15;z++){
            if(z==-17)continue;
            for(int u:new int[]{-2,2})sink.set(x+u,f,z,BEAM);
            if(z%2==0)sink.set(x,f,z,WOOD);
        }
        sink.set(x-2,f,-17,WARM);
        part(sink,x,f,-15,-1,true);
    }

    /** O painel norte e o encaixe no sul projetam o mesmo motivo de frente para a circulação. */
    private static void part(HubLayout.Sink sink,int x,int y,int z,int back,boolean loaded){
        for(int u=-3;u<=3;u++){
            sink.set(x+u,y+3,z+back,ARMOR);
            sink.set(x+u,y+8,z+back,ARMOR);
        }
        // A parede do pórtico suspende o berço sem novos pés sobre o piso jogável.
        for(int u:new int[]{-3,3})for(int h=3;h<=(loaded?8:11);h++)sink.set(x+u,y+h,z+back,WALL);
        for(int row=0;row<JAW.size();row++)for(int u=-2;u<=2;u++){
            int h=7-row;
            // Direita em coordenada de quem se aproxima da peça, não em coordenada global.
            int px=x-u*back;
            sink.set(px,y+h,z+back,loaded&&Math.abs(u)<=1&&h<=6?CARGO:WALL);
            if(JAW.get(row).charAt(u+2)=='#')sink.set(px,y+h,z,STEEL);
        }
        sink.set(x-3*back,y+5,z,WARM);
        sink.set(x+3*back,y+5,z,LAMP);
        if(loaded)sink.set(x,y+5,z,CARGO);
    }
}
