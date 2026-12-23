package br.com.mineflux.core;

import java.util.List;

/** A alameda começa no distribuidor leste e termina diante das raízes. Mantém o piso, não cria
 * uma ponte sobre o vazio nem desvia quem vai direto a uma mina. Piso embutido, sem displays/ticks. */
final class NexusTreeWalk {
    static final List<NexusPlan.Node> AXIS=List.of(
            new NexusPlan.Node(31,5), new NexusPlan.Node(26,0), new NexusPlan.Node(26,-5), new NexusPlan.Node(26,-8));
    private static final String BORDER="mineflux:flux_reinforced_frame",
        AMBER="minecraft:ochre_froglight", EDGE="minecraft:tuff_bricks",
        WOOD="minecraft:stripped_dark_oak_wood[axis=z]", MOSS="mineflux:flux_garden_stone";

    static void build(HubLayout.Sink s){
        // Veio no entroncamento real da rota guiada, em (31,5); o piso principal segue livre.
        for(int i=1;i<=5;i++){
            int x=26+i;
            s.set(x,HubLayout.FLOOR,i,i==5?AMBER:WOOD);
            s.set(x-1,HubLayout.FLOOR,i,i%2==0?EDGE:BORDER);
        }
        // Entre duas bordas contínuas há três blocos livres para o grupo, sem subir degraus.
        for(int z=-8;z<=-1;z++)for(int x=24;x<=28;x++){
            int lane=x-26;
            String b=Math.abs(lane)==2?(z==-1||z==-6?AMBER:z>=-3?BORDER:MOSS)
                    :lane==0?WOOD:(z%3==0?MOSS:EDGE);
            s.set(x,HubLayout.FLOOR,z,b);
        }
        // Faixa de soleira transversal, reconhecível inclusive sem cor e sem partículas.
        for(int x=24;x<=28;x++)s.set(x,HubLayout.FLOOR,0,
                x==26?WOOD:Math.abs(x-26)==2?BORDER:EDGE);
        // Uma inflexão no veio conduz o olhar ao tronco e deixa a área de raízes existente intacta.
        s.set(26,HubLayout.FLOOR,-9,WOOD);
        s.set(27,HubLayout.FLOOR,-9,WOOD);
        s.set(27,HubLayout.FLOOR,-10,WOOD);
    }
    private NexusTreeWalk(){}
}
