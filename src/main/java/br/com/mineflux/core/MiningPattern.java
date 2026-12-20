package br.com.mineflux.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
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

    // Ordem fixa no plano: laterais, cruz, cantos e, por último, a segunda casa de cada braço.
    private static final int[][] CUT = {{-1,0},{1,0},{0,-1},{0,1}, {-1,-1},{1,1},{-1,1},{1,-1},
            {-2,0},{2,0},{0,-2},{0,2}};

    /** O limite inclui o centro já quebrado. Uma posição bloqueada não amplia o alcance do golpe. */
    public static List<Point> cut(Point center, Axis normal, Axis across, int targets, Predicate<Point> allowed) {
        if (targets <= 1) return List.of();
        if (across == Axis.Y || across == normal) throw new IllegalArgumentException("Faixa lateral fora do plano");
        int count = Math.min(targets - 1, CUT.length);
        List<Point> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int a = CUT[i][0], b = CUT[i][1];
            Point point = switch (normal) {
                case X -> center.offset(0, b, a);
                case Y -> across == Axis.X ? center.offset(a, 0, b) : center.offset(b, 0, a);
                case Z -> center.offset(a, b, 0);
            };
            if (allowed.test(point)) result.add(point);
        }
        return result;
    }

    /** Corte, corrente, detonação e atração disputam o mesmo limite de vizinhos únicos. */
    public record Passive(int targets, int chainLimit, boolean blast, int attraction) {
        public List<Point> points(Point center, Axis normal, Axis across, Predicate<Point> allowed,
                                  Predicate<Point> sameOre, Predicate<Point> ore) {
            if (targets <= 1 && chainLimit <= 0 && !blast && attraction <= 0) return List.of();
            var points = new LinkedHashSet<>(cut(center, normal, across, targets, allowed));
            int cap = MiningAttributes.MAX_EXTRAS;
            if (chainLimit > 0) {
                for (Point p : chain(center, Math.min(chainLimit, cap), allowed.and(sameOre))) {
                    points.add(p);
                    if (points.size() == cap) return List.copyOf(points);
                }
            }
            if (blast) {
                for (Point side : SIDES) {
                    Point p = center.offset(side.x, side.y, side.z);
                    if (!points.contains(p) && allowed.test(p)) points.add(p);
                    if (points.size() == cap) return List.copyOf(points);
                }
            }
            int remaining = attraction;
            for (int distance = 1; distance <= 3 && remaining > 0; distance++) {
                for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) != distance) continue;
                    Point p = center.offset(x, y, z);
                    if (points.contains(p) || !allowed.test(p) || !ore.test(p)) continue;
                    points.add(p);
                    if (--remaining == 0 || points.size() == cap) return List.copyOf(points);
                }
            }
            return List.copyOf(points);
        }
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
