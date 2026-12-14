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
            s.set(x, F, z, floor);
        }
        disc(s, 0, F + 1, 0, 10, GRAPHITE);
        disc(s, 0, F + 2, 0, 8, SHELL);
    }

    private static void chamber(Sink s) {
        // Os dois polos compartilham o perfil. O vidro dos cantos deixa as quatro vistas abertas.
        for (int sign : new int[]{-1, 1}) {
            disc(s, 0, F + 11 + sign * 9, 0, 6, GRAPHITE);
            disc(s, 0, F + 11 + sign * 8, 0, 7, RECESS);
            disc(s, 0, F + 11 + sign * 7, 0, 3, PLATE);
            disc(s, 0, F + 11 + sign * 7, 0, 1, SOCKET);
            s.set(0, F + 11 + sign * 7, 0, LIGHT);
        }
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            box(s, sx * 5, F + 4, sz * 5, sx * 5, F + 18, sz * 5, BEAM);
            box(s, sx * 4, F + 4, sz * 5, sx * 4, F + 18, sz * 6, GLASS);
            box(s, sx * 5, F + 4, sz * 4, sx * 6, F + 18, sz * 4, GLASS);
        }
        disc(s, 0, F + 21, 0, 4, PLATE);
        disc(s, 0, F + 22, 0, 2, GRAPHITE);
    }

    private static void pylon(Sink s, int sx, int sz) {
        // Sapata chanfrada, fuste com duas nervuras e ombro inclinado preso à tampa.
        int x = sx * 7, z = sz * 7;
        for (int h = 1; h <= 19; h++) {
            boolean collar = h <= 4 || h >= 15 && h <= 18;
            int width = collar ? 2 : 1;
            String casing = h == 4 || h == 15 ? SHELL : GRAPHITE;
            for (int i = -width; i <= width; i++) for (int j = -width; j <= width; j++) {
                if (Math.abs(i) + Math.abs(j) <= 3) s.set(x + i, F + h, z + j, casing);
            }
            if (h >= 5 && h <= 14) {
                String inset = h == 5 || h == 14 ? SOCKET : h == 13 ? CONDUIT : RECESS;
                s.set(x + 2 * sx, F + h, z, BEAM);
                s.set(x, F + h, z + 2 * sz, BEAM);
                s.set(x + sx, F + h, z - sz, inset);
                s.set(x - sx, F + h, z + sz, inset);
            }
        }
        for (int i = 0; i < 3; i++) {
            // Contrafortes externos com a base mais larga que o fuste.
            int foot = 10 - i;
            box(s, sx * foot, F + 1, z - 1, sx * foot, F + 2 + i, z + 1, i == 0 ? PLATE : GRAPHITE);
            box(s, x - 1, F + 1, sz * foot, x + 1, F + 2 + i, sz * foot, i == 0 ? PLATE : GRAPHITE);
            int d = 6 - i;
            box(s, sx * (d - 1), F + 18 + i, sz * (d - 1),
                    sx * (d + 1), F + 19 + i, sz * (d + 1), i == 1 ? PLATE : GRAPHITE);
        }
    }

    private static void containmentRing(Sink s) {
        // Uma única cinta horizontal. A faixa de energia fica acima da ponta do cristal.
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
            double r = Math.hypot(x, z);
            if (r < 11.5 || r > 13.5) continue;
            s.set(x, F + 17, z, r < 12.5 && (x == 0 || z == 0) ? CONDUIT : SHELL);
            s.set(x, F + 18, z, x == 0 || z == 0 ? CONDUIT : "cyan_concrete");
            s.set(x, F + 19, z, GRAPHITE);
        }
    }

    private static void crystal(Sink s) {
        // Facetas contínuas de vidro ciano, com violeta apenas nas pontas.
        int[] widths = {0, 1, 1, 2, 2, 3, 2, 1, 0};
        for (int i = 0; i < widths.length; i++) {
            int w = widths[i];
            for (int x = -w; x <= w; x++) for (int z = -w; z <= w; z++) {
                int d = Math.abs(x) + Math.abs(z);
                if (d > w + w / 2) continue;
                String facet = "cyan_stained_glass";
                if (w == 0) facet = PURPLE;
                else if (d == 0 && i == 4) facet = LIGHT;
                else if (d < w) facet = i == 4 ? "light_blue_stained_glass" : "light_blue_concrete";
                s.set(x, F + 7 + i, z, facet);
            }
        }
    }

    static void validate(Map<P, String> world) {
        for (int h : new int[]{5, 6, 16, 17})
            if (world.containsKey(new P(0, F + h, 0))) throw new IllegalStateException("Cristal sem suspensão");
        if (!LIGHT.equals(world.get(new P(0, F + 11, 0)))) throw new IllegalStateException("Núcleo ausente");
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            for (int h = 1; h <= 19; h++)
                if (!world.containsKey(new P(sx * 7, F + h, sz * 7))) throw new IllegalStateException("Pilar interrompido");
            if (!GLASS.equals(world.get(new P(sx * 4, F + 11, sz * 5))))
                throw new IllegalStateException("Vidro da câmara ausente");
        }
        for (int d : new int[]{-13, 13}) {
            if (!CONDUIT.equals(world.get(new P(d, F + 18, 0))) || !CONDUIT.equals(world.get(new P(0, F + 18, d))))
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
        if (remaining.stream().anyMatch(p -> p.y() < F+7 || p.y() > F+15 || Math.abs(p.x()) > 3 || Math.abs(p.z()) > 3))
            throw new IllegalStateException("Peça suspensa fora do cristal");
        removeComponent(remaining, new P(0, F + 11, 0));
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
