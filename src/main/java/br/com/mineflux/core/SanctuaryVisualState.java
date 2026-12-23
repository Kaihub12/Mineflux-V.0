package br.com.mineflux.core;

import java.util.List;
import java.util.Optional;

/**
 * Client-side presentation of the confirmed Sanctuary snapshot. This has no
 * effect on mastery, world blocks, inventories, powers, or progression.
 * Revisions are monotonic throughout a connection/visit; close retains its
 * watermark and only a new world/connection may reset it.
 */
public final class SanctuaryVisualState {
    public static final int CHALLENGE=0, PREPARED=1, COMPLETE=2, FAILED=3;
    public static final int PHASES=4;
    public static final List<String> CASES=List.of("plug","seam","span","relay","barrier","floor",
            "lost","choir","strain","ruin","aperture","dark");
    public record View(String scenario,int phase,long revision) {
        public View {
            if(!CASES.contains(scenario) || phase<0 || phase>=PHASES || revision<0)
                throw new IllegalArgumentException("Invalid Sanctuary visual state");
        }
        public int stone(){return CASES.indexOf(scenario)/2;}
        public String modelPath(){return "sanctuary/"+scenario+"_"+phase;}
    }
    private View active;
    private long revision=-1;
    public Optional<View> active(){return Optional.ofNullable(active);}
    public long revision(){return revision;}

    /**
     * Accept the confirmed state (only from the network/View handler on the
     * client thread). Null/empty + -1 is a confirmed close; unknown IDs or
     * non-increasing revisions have no effect.
     */
    public boolean accept(String scenario,int phase,long next){
        if(next<0 || next<=revision)return false;
        if(scenario==null || scenario.isEmpty()){
            if(phase!=-1)return false;
            active=null;
        }else{
            if(!CASES.contains(scenario) || phase<0 || phase>=PHASES)return false;
            active=new View(scenario,phase,next);
        }
        revision=next;
        return true;
    }
    /** Local close can immediately clear the picture without discarding the watermark. */
    public void hide(){active=null;}
    public void reset(){active=null;revision=-1;}
    private static boolean transition(View before,View after) {
        return before!=null && after!=null && before.scenario().equals(after.scenario())
                && before.phase()!=after.phase();
    }
    /** No replay on opening, retransmission, failure, or re-sent phase. */
    public static boolean cue(View before,View after){
        return transition(before,after) && (after.phase()==PREPARED || after.phase()==COMPLETE);
    }
}
