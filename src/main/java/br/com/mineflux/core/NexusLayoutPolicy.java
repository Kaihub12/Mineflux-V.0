package br.com.mineflux.core;

/** Two independently fingerprinted geometries, never two plans under the same saved number.
 * VERSION=40 is the target used for old saves; GALLERY=41 is the structural plan for new worlds.
 * A later release needs a snapshot and a transition for EACH supported ID, not an integer range. */
public final class NexusLayoutPolicy {
    public static final int COMPAT=40, GALLERY=41;
    public static boolean usable(int version){return version==COMPAT||version==GALLERY;}
    public static boolean known(int version){return (version>=29&&version<=39)||usable(version);}
    /** A historical baseline still needs one generation increment. Never take it to the
     * unsupported sentinel value and make a previously openable world inaccessible. */
    public static boolean persistedGenerationUsable(int version,int generation){
        if(!known(version)||generation<=0||generation==Integer.MAX_VALUE)return false;
        return usable(version)||generation<Integer.MAX_VALUE-1;
    }
    /** Caller must independently rule out persisted chunks, live content, or corrupted header for zero. */
    public static int target(int origin,boolean verifiedVirgin){
        if(origin==0&&verifiedVirgin)return GALLERY;
        if(origin>=29&&origin<=39)return COMPAT;
        if(usable(origin))return origin;
        throw new IllegalArgumentException("Unverified Nexus origin: "+origin);
    }
    private NexusLayoutPolicy(){}
}
