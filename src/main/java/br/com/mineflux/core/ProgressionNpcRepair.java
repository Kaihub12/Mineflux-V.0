package br.com.mineflux.core;

import java.util.function.BooleanSupplier;

/** Reconciliation policy for the one moved v39 service anchor, without editing terrain or saved IDs. */
public final class ProgressionNpcRepair {
    private ProgressionNpcRepair() {}
    public static final HubLayout.Point LEGACY = new HubLayout.Point(61,HubLayout.FLOOR+1,-63,0);
    public enum Action { WAIT, KEEP, MOVE, SPAWN }

    public static boolean atAnchor(HubLayout.Point p,double x,double y,double z) {
        final double epsilon=1.0/128;
        return Math.abs(x-p.x()-.5)<=epsilon && Math.abs(y-p.y())<=epsilon && Math.abs(z-p.z()-.5)<=epsilon;
    }

    // Absence is meaningful only after entities of BOTH canonical chunks are ready.
    // A known current entity can move in place without a second creation.
    public static Action decide(boolean targetReady,boolean legacyReady,boolean exists,
            boolean identityMatches,boolean atTarget,BooleanSupplier destinationSafe) {
        if(!targetReady)return Action.WAIT;
        if(exists) {
            if(!identityMatches)return Action.WAIT;
            if(atTarget)return Action.KEEP;
            return destinationSafe.getAsBoolean()?Action.MOVE:Action.WAIT;
        }
        return legacyReady && destinationSafe.getAsBoolean()?Action.SPAWN:Action.WAIT;
    }
}
