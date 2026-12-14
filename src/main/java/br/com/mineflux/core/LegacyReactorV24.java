package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Coordenadas ocupadas pelo reator v11–24. O piso é reposto pela ilha durante a geração. */
final class LegacyReactorV24 {
    static void clear(int previous, Sink erase) {
        // Degraus e bordas do pedestal.
        for (int h = 1; h <= 4; h++) {
            int radius = 14 - 2 * h;
            disc(erase, 0, F + h, 0, radius, "air");
            ring(erase, 0, F + h, 0, h == 4 ? 5 : radius, "air");
        }
        crystal(erase);
        pylons(erase);
        hoop(erase, 0, Math.PI / 2, 19);
        if (previous < 15) {
            // A partir da v15 estes dois aros passaram a existir apenas no cliente.
            hoop(erase, Math.PI / 2, Math.PI / 2, 19);
            hoop(erase, Math.PI / 4, Math.PI / 7, 17);
        }
    }

    private static void crystal(Sink erase) {
        for (int h = 8; h <= 35; h++) {
            double t = h <= 21 ? (h - 8) / 13.0 : (35 - h) / 14.0;
            double radius = 0.5 + 7.5 * t;
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                double shape = Math.max(Math.abs(x), Math.abs(z)) + 0.48 * Math.min(Math.abs(x), Math.abs(z));
                if (shape <= radius) erase.set(x, F + h, z, "air");
            }
        }
        for (int k = 0; k < 6; k++) {
            double angle = k * Math.PI / 3 + 0.23;
            int x = (int) Math.round(11 * Math.cos(angle)), z = (int) Math.round(11 * Math.sin(angle));
            int y = F + 17 + (k % 3) * 4;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int height = 3 - Math.abs(dx) - Math.abs(dz);
                box(erase, x + dx, y - height, z + dz, x + dx, y + height, z + dz, "air");
            }
        }
    }

    private static void pylons(Sink erase) {
        // Os reforços da v24 só trocavam materiais nestas mesmas posições.
        for (int x : new int[]{-11, 11}) for (int z : new int[]{-11, 11}) {
            box(erase, x - 2, F + 1, z - 2, x + 2, F + 2, z + 2, "air");
            box(erase, x - 1, F + 3, z - 1, x + 1, F + 16, z + 1, "air");
            for (int d : new int[]{-2, 2}) {
                box(erase, x + d, F + 3, z, x + d, F + 12, z, "air");
                box(erase, x, F + 3, z + d, x, F + 12, z + d, "air");
            }
            box(erase, x - 2, F + 13, z - 2, x + 2, F + 13, z + 2, "air");
            line(erase, x, F + 14, z, 9 * Integer.signum(x), F + 21, 9 * Integer.signum(z), "air", 1);
        }
    }

    // Mantém a amostragem e o arredondamento originais para não atingir os vãos entre os aros.
    private static void hoop(Sink erase, double angle, double tilt, int radius) {
        double ca = Math.cos(angle), sa = Math.sin(angle), ct = Math.cos(tilt), st = Math.sin(tilt);
        for (int i = 0; i < 1440; i++) {
            double t = i * Math.PI * 2 / 1440;
            for (int r = radius - 1; r <= radius + 1; r++) {
                double u = r * Math.cos(t), v = r * Math.sin(t);
                int x = (int) Math.round(u * ca - v * ct * sa), z = (int) Math.round(u * sa + v * ct * ca);
                for (int d = -1; d <= 1; d++) {
                    int h = (int) Math.round(21 + (v * st + d));
                    if (h > 0) erase.set(x, F + h, z, "air");
                }
            }
        }
    }

    private LegacyReactorV24() {}
}
