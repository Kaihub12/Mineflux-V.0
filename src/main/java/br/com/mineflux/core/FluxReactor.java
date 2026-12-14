package br.com.mineflux.core;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static br.com.mineflux.core.NexusCandidate.*;

/** Câmara estática do Nexus. Alturas relativas ao piso, com o núcleo entre os dois polos. */
public final class FluxReactor {
    static final int PLAZA_RADIUS = 28;
    private static final String GRAPHITE = "gray_concrete", RECESS = "black_concrete";
    private static final String PLATE = "polished_blackstone", BEAM = "cut_copper";
    private static final String SHELL = "polished_blackstone_bricks";
    private static final String SOCKET = "waxed_cut_copper", CONDUIT = "waxed_oxidized_cut_copper";
    private static final String GLASS = "light_gray_stained_glass";

    static void build(Sink s) {
        plaza(s);
        chamber(s);
        containmentRing(s);
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) pylon(s, sx, sz);
        crystal(s);
    }

    private static void plaza(Sink s) {
        // O piso termina antes dos guarda-corpos. Os cinco caminhos seguem o eixo de cada ponte.
        for (int x = -PLAZA_RADIUS; x <= PLAZA_RADIUS; x++) for (int z = -PLAZA_RADIUS; z <= PLAZA_RADIUS; z++) {
            double r = Math.hypot(x, z);
            if (r > PLAZA_RADIUS) continue;
            String floor = r < 13 ? PLATE : r < 14 ? STONE : GRAPHITE;
            if (r >= 14) for (var route : NexusConnections.SEGMENTS) {
                if (!route.a().equals(NexusConnections.ISLANDS[0]) || route.t(x, z) < 0) continue;
                double w = Math.abs(route.w(x, z));
                if (w > 3.5) continue;
                floor = w > 2.5 ? STONE : TILE;
                if (w < .6 && r >= 25) floor = r < 26 ? LIGHT : CONDUIT;
                break;
            }
            // Selo de entrada e trilhos de latão embutidos no piso.
            if (z>=14 && Math.abs(x)+Math.abs(z-20)==6) floor=BRASS;
            if (z>=17 && z<=22 && (x==20-z || z==18 && Math.abs(x)<=2)) floor="gold_block";
            s.set(x, F, z, floor);
        }
        disc(s, 0, F + 1, 0, 10, GRAPHITE);
        disc(s, 0, F + 2, 0, 8, SHELL);
    }

    private static void chamber(Sink s) {
        // Polo inferior e quatro janelas. O eixo central fica aberto até o céu.
        disc(s,0,F+3,0,8,RECESS);
        disc(s,0,F+4,0,4,PLATE);
        disc(s,0,F+4,0,2,SOCKET);
        s.set(0,F+4,0,LIGHT);
        for (int sx : new int[]{-1,1}) for (int sz : new int[]{-1,1}) {
            box(s,6*sx,F+4,6*sz,6*sx,F+25,6*sz,BEAM);
            box(s,5*sx,F+4,6*sz,5*sx,F+24,7*sz,GLASS);
            box(s,6*sx,F+4,5*sz,7*sx,F+24,5*sz,GLASS);
        }
    }

    private static final String BRASS = "raw_gold_block";

    private static void pylon(Sink s, int sx, int sz) {
        // Ombros escalonados e quatro pontas voltadas para o eixo de contenção.
        for (int h=1; h<=36; h++) {
            int d = h<15 ? 8 : h<28 ? 7 : 7-(h-27)/3;
            int w = h<=4 ? 3 : h<=28 ? 2 : 1;
            boolean joint = h==4 || h==24 || h==29 || h==35;
            for (int i=-w;i<=w;i++) for (int j=-w;j<=w;j++) {
                if (Math.abs(i)+Math.abs(j)>w+1 || Math.hypot(d+i,d+j)>13.3) continue;
                String m = joint ? SHELL : i==w || j==w ? BEAM : GRAPHITE;
                if (joint && (i==w && j==0 || j==w && i==0)) m=BRASS;
                s.set(sx*(d+i),F+h,sz*(d+j),m);
            }
            if (h>=6 && h<=23) {
                // Losango rúnico em baixo-relevo nas duas faces externas.
                for (int i=-1;i<=1;i++) {
                    int dy=Math.abs(h-18);
                    String rune = dy+2*Math.abs(i)==3 || dy==0 && Math.abs(i)==1 ? CONDUIT : RECESS;
                    s.set(sx*(d+i),F+h,sz*(d+w),rune);
                    s.set(sx*(d+w),F+h,sz*(d+i),rune);
                }
            }
            if (h==36) s.set(sx*d,F+h,sz*d,"pearlescent_froglight");
        }
    }

    private static void containmentRing(Sink s) {
        for (int x=-14;x<=14;x++) for (int z=-14;z<=14;z++) {
            double r=Math.hypot(x,z);
            if (r<11 || r>14.5) continue;
            boolean clamp = x==0 || z==0;
            s.set(x,F+25,z,clamp ? BRASS : SHELL);
            s.set(x,F+26,z,clamp ? CONDUIT : "cyan_concrete");
            s.set(x,F+27,z,clamp ? BRASS : PLATE);
        }
    }

    private static void crystal(Sink s) {
        // Dezessete camadas facetadas com luz sob o vidro.
        int[] profile={0,1,1,2,3,3,4,5,5,5,4,3,3,2,1,1,0};
        for (int i=0;i<profile.length;i++) {
            int radius=profile[i];
            for (int x=-radius;x<=radius;x++) for (int z=-radius;z<=radius;z++) {
                int d=Math.abs(x)+Math.abs(z);
                if (d>radius+radius/2) continue;
                String facet;
                if (radius==0) facet=PURPLE;
                else if (radius==1 && d>0) facet="purple_stained_glass";
                else if (d>=radius) facet=x+z>radius-1?"light_blue_stained_glass":"cyan_stained_glass";
                else if (d==0 || i==8 && d<=2) facet=LIGHT;
                else if (i==8 || d==radius-1) facet="light_blue_stained_glass";
                else facet=i<6?"blue_stained_glass":x<0?"cyan_concrete":"light_blue_concrete";
                s.set(x,F+7+i,z,facet);
            }
        }
    }

    static void validate(Map<P, String> world) {
        for (int h : new int[]{5, 6, 24, 25})
            if (world.containsKey(new P(0, F + h, 0))) throw new IllegalStateException("Cristal sem suspensão");
        if (!LIGHT.equals(world.get(new P(0, F + 15, 0)))) throw new IllegalStateException("Núcleo ausente");
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            for (int h = 1; h <= 27; h++)
                if (!world.containsKey(new P(sx * 8, F + h, sz * 8))) throw new IllegalStateException("Pilar interrompido");
            if (!GLASS.equals(world.get(new P(sx * 5, F + 10, sz * 6))))
                throw new IllegalStateException("Vidro da câmara ausente");
        }
        for (int d : new int[]{-13, 13}) {
            if (!CONDUIT.equals(world.get(new P(d, F + 26, 0))) || !CONDUIT.equals(world.get(new P(0, F + 26, d))))
                throw new IllegalStateException("Anel sem contato de energia");
        }
        int max = world.keySet().stream().filter(p -> Math.hypot(p.x(), p.z()) <= 23)
                .mapToInt(P::y).max().orElseThrow();
        if (max != F + HubLayout.REACTOR_HEIGHT) throw new IllegalStateException("Altura do reator: " + max);
        for (var route : NexusConnections.SEGMENTS) {
            if (!route.a().equals(NexusConnections.ISLANDS[0])) continue;
            for (int t = 14; t <= 29; t++) for (int w = -2; w <= 2; w++) {
                int x = (int)Math.round(route.ux() * t - route.uz() * w);
                int z = (int)Math.round(route.uz() * t + route.ux() * w);
                if (!NexusConnections.stand(world, new P(x, F + 1, z)))
                    throw new IllegalStateException("Acesso radial bloqueado em " + x + "," + z);
            }
        }
        // Uma máquina ligada ao chão e um único cristal suspenso, conectados por faces em cada volume.
        Set<P> remaining = new HashSet<>();
        for (var p : world.keySet()) {
            if (p.y() > F && Math.hypot(p.x(), p.z()) <= 21) remaining.add(p);
        }
        removeComponent(remaining, new P(0, F + 1, 0));
        if (remaining.stream().anyMatch(p -> p.y() < F+7 || p.y() > F+23 || Math.abs(p.x()) > 5 || Math.abs(p.z()) > 5))
            throw new IllegalStateException("Peça suspensa fora do cristal");
        removeComponent(remaining, new P(0, F + 15, 0));
        if (!remaining.isEmpty()) throw new IllegalStateException("Fragmentos desconectados");
        System.out.println("Reator validado: altura " + HubLayout.REACTOR_HEIGHT + ", núcleo suspenso e cinco acessos livres.");
    }

    private static void removeComponent(Set<P> blocks, P start) {
        if (!blocks.remove(start)) throw new IllegalStateException("Base ausente ou cristal ligado à estrutura");
        var queue = new ArrayDeque<P>();
        queue.add(start);
        int[][] directions = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        while (!queue.isEmpty()) {
            var p = queue.remove();
            for (var d : directions) {
                var n = new P(p.x()+d[0], p.y()+d[1], p.z()+d[2]);
                if (blocks.remove(n)) queue.add(n);
            }
        }
    }

    private FluxReactor() {}
}
