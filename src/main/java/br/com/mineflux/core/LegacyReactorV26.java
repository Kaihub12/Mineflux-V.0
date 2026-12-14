package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Geometria congelada acima do piso para limpar somente as posições da v26. */
final class LegacyReactorV26 {
    private static final String GRAPHITE = "gray_concrete", RECESS = "black_concrete";
    private static final String PLATE = "polished_blackstone", BEAM = "cut_copper";
    private static final String SHELL = "polished_blackstone_bricks";
    private static final String SOCKET = "waxed_cut_copper", CONDUIT = "waxed_oxidized_cut_copper";
    private static final String GLASS = "light_gray_stained_glass";

    static void clear(Sink s) {
        plaza(s);
        chamber(s);
        containmentRing(s);
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) pylon(s, sx, sz);
        crystal(s);
    }

    private static void plaza(Sink s) {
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

}
