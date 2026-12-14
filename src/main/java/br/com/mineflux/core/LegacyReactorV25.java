package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Posições acima do piso ocupadas pelo reator de 42 blocos da v25. */
final class LegacyReactorV25 {
    static void clear(Sink erase) {
        // As revisões v25 gravaram a mesma versão. A última inclui a base ampliada e as quatro lanternas.
        disc(erase, 0, F + 1, 0, 10, "air");
        band(erase, 1, 9, 10);
        disc(erase, 0, F + 2, 0, 8, "air");
        disc(erase, 0, F + 3, 0, 7, "air");
        band(erase, 3, 6, 7);
        disc(erase, 0, F + 4, 0, 8, "air");
        disc(erase, 0, F + 5, 0, 3, "air");
        band(erase, 5, 7, 8);
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            int x = sx * 16, z = sz * 8;
            box(erase, x - 1, F + 1, z - 1, x + 1, F + 1, z + 1, "air");
            erase.set(x, F + 2, z, "air");
            pylon(erase, sx, sz);
        }
        chamber(erase);
        crystal(erase);
        band(erase, 33, 15, 18);
        band(erase, 34, 14, 19);
        band(erase, 35, 14, 14);
        band(erase, 35, 15, 19);
        band(erase, 36, 14, 19);
        band(erase, 37, 16, 18);
    }

    private static void pylon(Sink erase, int sx, int sz) {
        int x = sx * 13, z = sz * 13;
        box(erase, x - 3, F + 1, z - 3, x + 3, F + 2, z + 3, "air");
        box(erase, x - 2, F + 3, z - 2, x + 2, F + 41, z + 2, "air");
        for (int h : new int[]{4, 10, 29, 38})
            box(erase, x - 3, F + h, z - 3, x + 3, F + h, z + 3, "air");
        box(erase, x - 1, F + 42, z - 1, x + 1, F + 42, z + 1, "air");
        line(erase, x, F + 30, z, sx * 10, F + 34, sz * 10, "air", 1);
    }

    private static void chamber(Sink erase) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            int d = Math.max(Math.abs(x), Math.abs(z)), sum = Math.abs(x) + Math.abs(z);
            if (sum <= 10 && (d == 7 || sum == 10))
                box(erase, x, F + 5, z, x, F + 30, z, "air");
        }
        erase.set(0, F + 30, 0, "air");
        disc(erase, 0, F + 31, 0, 7, "air");
        disc(erase, 0, F + 32, 0, 5, "air");
        disc(erase, 0, F + 33, 0, 3, "air");
        for (int sign : new int[]{-1, 1}) {
            box(erase, sign * 7, F + 31, -1, sign * 16, F + 32, 1, "air");
            box(erase, -1, F + 31, sign * 7, 1, F + 32, sign * 16, "air");
        }
    }

    private static void crystal(Sink erase) {
        for (int h = 12; h <= 26; h++) {
            double radius = 0.6 + 4.4 * (1 - Math.abs(h - 19) / 7.0);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
                double d = Math.max(Math.abs(x), Math.abs(z)) + 0.5 * Math.min(Math.abs(x), Math.abs(z));
                if (d <= radius) erase.set(x, F + h, z, "air");
            }
        }
    }

    private static void band(Sink erase, int h, int inner, int outer) {
        for (int x = -outer; x <= outer; x++) for (int z = -outer; z <= outer; z++) {
            double d = Math.hypot(x, z);
            if (d >= inner - 0.45 && d <= outer + 0.2) erase.set(x, F + h, z, "air");
        }
    }

    private LegacyReactorV25() {}
}
