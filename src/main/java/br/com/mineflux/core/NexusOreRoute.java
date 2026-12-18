package br.com.mineflux.core;

import java.util.List;

/** Caminho do Minério: o corrimão anuncia a estação de destino antes da travessia. */
final class NexusOreRoute {
    private static final int F = HubLayout.FLOOR;
    private static final String DARK = "mineflux:flux_reactor_shell";
    private static final String FRAME = "mineflux:flux_reinforced_frame";
    private static final String PALE = "minecraft:calcite";
    private static final String GUIDE = "minecraft:ochre_froglight";

    enum Profile { ROLLS, CRADLE, DUCT }
    record Foot(int x, int z) {}
    record Head(int endX, Profile profile, List<Foot> rail) {}
    // Os pontos são os apoios do guarda-corpo no v33, do mais próximo ao mais distante
    // da plataforma de origem. Não ocupar os cabos, o tabuleiro nem a faixa central.
    static final List<Head> HEADS = List.of(
            new Head(-88, Profile.ROLLS, List.of(new Foot(-17,69),new Foot(-18,68),new Foot(-19,67),new Foot(-20,66))),
            new Head(88, Profile.DUCT, List.of(new Foot(22,76),new Foot(23,75),new Foot(24,74),new Foot(25,73))),
            new Head(0, Profile.CRADLE, List.of(new Foot(-70,25),new Foot(-69,26),new Foot(-68,27))),
            new Head(0, Profile.CRADLE, List.of(new Foot(69,26),new Foot(68,27),new Foot(67,29)))
    );

    static void build(HubLayout.Sink sink) {
        for (var head : HEADS) for (int i=0;i<head.rail().size();i++) {
            Foot p = head.rail().get(i);
            int last = head.rail().size()-1;
            switch (head.profile()) {
                case ROLLS -> {
                    // Dois dentes rasos sobre uma linha clara lembram os roletes da Oficina.
                    put(sink,p,2,PALE);
                    if (i%2==0) put(sink,p,3,i==0 ? GUIDE : FRAME);
                }
                case CRADLE -> {
                    // Mesa larga com baliza central, repetida nos dois caminhos para o cais.
                    put(sink,p,2,DARK);
                    put(sink,p,3,i==1 ? GUIDE : PALE);
                }
                case DUCT -> {
                    // Duas pontas em pé anunciam o terminal sem repetir os glifos das minas.
                    put(sink,p,2,FRAME);
                    if (i==0 || i==last) {
                        put(sink,p,3,i==0 ? GUIDE : PALE);
                        put(sink,p,4,FRAME);
                    }
                }
            }
        }
    }

    private static void put(HubLayout.Sink sink,Foot p,int h,String material) {
        sink.set(p.x(),F+h,p.z(),material);
    }

    private NexusOreRoute() {}
}
