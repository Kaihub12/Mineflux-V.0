package br.com.mineflux.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;

/** Candidatos secundários. A validação de cada posição pertence ao poço que chamou o padrão. */
public final class MiningPattern {
    public record Point(int x, int y, int z) {
        Point offset(int dx, int dy, int dz) { return new Point(x + dx, y + dy, z + dz); }
    }

    public enum Axis { X, Y, Z }

    private static final List<Point> SIDES = List.of(new Point(1, 0, 0), new Point(-1, 0, 0),
            new Point(0, 1, 0), new Point(0, -1, 0), new Point(0, 0, 1), new Point(0, 0, -1));

    public static List<Point> area(Point center, Axis normal, int radius, Predicate<Point> allowed) {
        List<Point> result = new ArrayList<>();
        for (int a = -radius; a <= radius; a++) {
            for (int b = -radius; b <= radius; b++) {
                if (a == 0 && b == 0) continue;
                Point point = switch (normal) {
                    case X -> center.offset(0, a, b);
                    case Y -> center.offset(a, 0, b);
                    case Z -> center.offset(a, b, 0);
                };
                if (allowed.test(point)) result.add(point);
            }
        }
        return result;
    }

    /** Passiva de ferramenta: corta dois vizinhos no caso de um módulo sem área anterior. */
    public static List<Point> toolArea(Point center, Axis normal, Axis across, int radius, boolean wideOnly,
                                       Predicate<Point> allowed) {
        if (radius <= 0) return List.of();
        // Uma área obtida por outro efeito mantém o plano completo, inclusive quando o raio foi ampliado.
        if (!wideOnly || radius > 1) return area(center, normal, radius, allowed);
        if (across == Axis.Y || across == normal) throw new IllegalArgumentException("Faixa lateral fora do plano");
        var sides = across == Axis.X ? List.of(center.offset(-1,0,0),center.offset(1,0,0))
                : List.of(center.offset(0,0,-1),center.offset(0,0,1));
        return sides.stream().filter(allowed).toList();
    }

    public static List<Point> chain(Point center, int limit, Predicate<Point> allowed) {
        List<Point> result = new ArrayList<>();
        var queue = new ArrayDeque<Point>();
        var visited = new HashSet<Point>();
        queue.add(center);
        visited.add(center);
        while (!queue.isEmpty() && result.size() < limit) {
            Point current = queue.remove();
            for (Point side : SIDES) {
                Point next = current.offset(side.x, side.y, side.z);
                if (!visited.add(next) || !allowed.test(next)) continue;
                result.add(next);
                if (result.size() == limit) break;
                queue.add(next);
            }
        }
        return result;
    }

    private MiningPattern() {}
}
