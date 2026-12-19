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
    record Head(int route, Profile profile, List<Foot> rail) {}
    // Da primeira face visível da guarda para dentro do ramal. Os índices referem a planta compartilhada.
    static final List<Head> HEADS = List.of(
            new Head(1, Profile.ROLLS, List.of(new Foot(-19,38),new Foot(-20,38),new Foot(-21,38),new Foot(-22,38))),
            new Head(2, Profile.DUCT, List.of(new Foot(17,29),new Foot(18,28),new Foot(19,28),new Foot(20,27))),
            new Head(3, Profile.CRADLE, List.of(new Foot(12,40),new Foot(13,41),new Foot(14,41))),
            new Head(4, Profile.CRADLE, List.of(new Foot(55,7),new Foot(55,8),new Foot(55,9)))
    );

    static void build(HubLayout.Sink sink) {
        for (var head : HEADS) for (int i=0;i<head.rail().size();i++) {
            Foot p = head.rail().get(i);
            int last = head.rail().size()-1;
            put(sink,p,1,DARK); // Todos os perfis se apoiam no tabuleiro, mesmo em ripas chanfradas.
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
