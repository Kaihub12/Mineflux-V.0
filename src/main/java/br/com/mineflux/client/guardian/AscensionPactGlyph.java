package br.com.mineflux.client.guardian;
import br.com.mineflux.core.ascension.AscensionEncounter.Route;

/** Inset reliefs on the private owner's existing pad (not the public guardian).
 * Each shape is legible by silhouette alone; no textures, particles, timers or draw calls added.
 * Same stamp at commitment and on the actual activeExit, not always the original pledge.
 * Coordinates in 0.025-block units about pad center; drawn on the existing batch. */
public final class AscensionPactGlyph {
    private AscensionPactGlyph(){}
    public record Band(int x0,int z0,int x1,int z1){}
    // Breach: two separated halves of a broken barrier; gap is the fast, exposed crossing.
    private static final Band[] BREACH={new Band(-12,-4,-3,-1),new Band(3,1,12,4),
        new Band(-6,-8,-3,-4),new Band(3,4,6,8)};
    // Anchor: shelter lintel and its two piers; broad, protected route.
    private static final Band[] ANCHOR={new Band(-11,-9,11,-6),new Band(-11,-6,-8,8),
        new Band(8,-6,11,8),new Band(-4,5,4,8)};
    // Relay: two distinct feet/echo footprints linked by a short trace.
    private static final Band[] RELAY={new Band(-11,-8,-5,0),new Band(-5,-4,-1,-2),
        new Band(-1,-4,1,4),new Band(1,2,5,4),new Band(5,0,11,8)};
    private static Band[] shape(Route r){return switch(r){case BREACH->BREACH;case ANCHOR->ANCHOR;case RELAY->RELAY;};}
    public static int count(Route r){return r==null?0:shape(r).length;}
    public static Band band(Route r,int i){return shape(r)[i];}
}
