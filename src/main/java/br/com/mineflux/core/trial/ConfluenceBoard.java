package br.com.mineflux.core.trial;

import java.util.List;

/** Immutable evaluation of the four rotary T-junctions. No world blocks or mining resources. */
public final class ConfluenceBoard {
    private ConfluenceBoard() {}
    public static final int N = 1, E = 2, S = 4, W = 8;
    /** Indices TL, TR, BL, BR; orientation is the missing direction N,E,S,W. */
    public static int ports(int orientation) {
        if (orientation < 0 || orientation > 3) throw new IllegalArgumentException("orientation");
        return 15 ^ (1 << orientation);
    }

    public static ConfluenceTrial.Preview evaluate(ConfluenceTrial.Route route, List<Integer> plates) {
        if (route == null || plates == null || plates.size() != 4)
            throw new IllegalArgumentException("confluence board");
        int[] p = new int[4];
        for (int i = 0; i < 4; i++) p[i] = ports(plates.get(i));
        int root = route == ConfluenceTrial.Route.A ? 0 : route == ConfluenceTrial.Route.B ? 1 : -1;
        int reached = root >= 0 && (p[root] & N) != 0 ? 1 << root : 0;
        // Only four vertices, at most three extensions of any simple path. Fixed-cost relaxation.
        for (int i = 0; i < 3; i++) {
            reached = link(reached, p, 0, E, 1, W);
            reached = link(reached, p, 0, S, 2, N);
            reached = link(reached, p, 1, S, 3, N);
            reached = link(reached, p, 2, E, 3, W);
        }
        boolean left = live(reached, p, 2, S), right = live(reached, p, 3, S);
        boolean dissipator = live(reached, p, 0, W) || live(reached, p, 1, E);
        boolean shelterA = live(reached, p, 2, W), shelterB = live(reached, p, 3, E);
        ConfluenceTrial.Shelter shelter = shelterA == shelterB ? ConfluenceTrial.Shelter.NONE :
                shelterA ? ConfluenceTrial.Shelter.A : ConfluenceTrial.Shelter.B;
        int destinations = (left ? 1 : 0) + (right ? 1 : 0);
        return new ConfluenceTrial.Preview(reached, destinations, dissipator, shelter,
                destinations == 2 && !dissipator && shelter != ConfluenceTrial.Shelter.NONE, left, right);
    }
    private static int link(int reached, int[] p, int a, int ap, int b, int bp) {
        int pair = (1 << a) | (1 << b);
        return (reached & pair) != 0 && (p[a] & ap) != 0 && (p[b] & bp) != 0
                ? reached | pair : reached;
    }
    private static boolean live(int reached, int[] p, int tile, int port) {
        return (reached & (1 << tile)) != 0 && (p[tile] & port) != 0;
    }
}
