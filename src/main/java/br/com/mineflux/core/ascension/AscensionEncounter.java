package br.com.mineflux.core.ascension;

import java.util.*;

/**
 * Isolated 0.55 candidate: owner-only optional arena encounter.
 * Each tick/interaction is a fact already validated by the logical server. Never bind
 * this class to a packet that accepts client time, position, gaze, role, power masks,
 * success, health or rewards. This model cannot mutate any world, inventory or save.
 */
public final class AscensionEncounter {
    // Match Infinity order; tested against v0.53 Infinity constants.
    public static final int POWER=1, SPACE=2, REALITY=4, SOUL=8, TIME=16, MIND=32, ALL=63;
    public static final int HARD_TICKS=4800, FOCUS_BUDGET=3, MAX_MISSES=3, TELEGRAPH_TICKS=100, WINDOW_TICKS=300;
    public enum Phase { PACT, TELEGRAPH, OPEN, ESCAPE, COMPLETE, FAILED, CANCELLED }
    public enum Route { BREACH, ANCHOR, RELAY }
    public enum Guard { BULWARK, LOCK, MIRROR, HUNT, TRACK } // family exact counters; TRACK reacts to ordinary positioning
    public enum Technique {
        POWER_CUT(POWER,Guard.BULWARK), SPACE_FOLD(SPACE,Guard.LOCK),
        REALITY_MIRROR(REALITY,Guard.MIRROR), SOUL_ECHO(SOUL,Guard.HUNT),
        TIME_SUSTAIN(TIME,Guard.MIRROR), MIND_FOCUS(MIND,Guard.HUNT),
        COLLAPSE(POWER|SPACE,Guard.BULWARK), PARADOX(REALITY|TIME,Guard.MIRROR),
        LEGION(SOUL|MIND,Guard.HUNT), RUPTURE(POWER|SPACE|REALITY,Guard.LOCK);
        public final int mask; public final Guard response;
        Technique(int m,Guard g){mask=m;response=g;}
        public int cost(){return Integer.bitCount(mask);}
        public int cooldown(){return 20*(12+6*cost());}
    }
    public enum Mark {
        ENTRY(0,6), SW(-3,3), SE(3,3), W(-4,0), E(4,0), NW(-3,-3), NE(3,-3), S(0,4), N(0,-4);
        public final double x,z;
        Mark(double x,double z){this.x=x;this.z=z;}
        public Mark across(){return switch(this){case SW -> SE;case SE -> SW;case W->E;case E->W;case NW->NE;case NE->NW;default->this;};}
    }
    public enum Notice { PACT, CHOSEN, TELEGRAPH, OPEN, READ_FEINT, ADAPTED, PLEDGED, SEALED, WARNING, RECOVER, COMPLETE, FAILED, CANCELLED }
    public enum Result { ACCEPTED, REJECTED, COMPLETE, FAILED }
    public record Frame(double x,double z,boolean ground,boolean looking) {}
    /** All fields are read-only server profile facts, not payload data. */
    public record Loadout(int unlockedMask,int masteryMask,int selectedMask) {
        public Loadout {
            if(unlockedMask!=ALL || (masteryMask&~ALL)!=0 || (selectedMask&~ALL)!=0 || Integer.bitCount(selectedMask)>3)
                throw new IllegalArgumentException("unlicensed loadout");
        }
        public boolean allows(Technique t) {
            return t!=null && ((masteryMask&selectedMask)&t.mask)==t.mask &&
                    (t.cost()==1 || selectedMask==t.mask);
        }
    }
    public record Snapshot(Phase phase,Route pledge,Route activeExit,Guard guard,Technique recent,
                           Mark dodge,Mark decoy,Mark opening,Mark objective,Mark checkpoint,
                           int focus,int seals,int misses,int recoveryCount,int exitIndex,long clockRemaining,
                           long phaseRemaining,long cooldownRemaining,int shelterRemaining,
                           boolean echoBank,boolean echoLinked,boolean reading,boolean techniqueUsed,
                           boolean paradoxReturn,boolean ruptureCommitted,boolean insightBank,boolean collapseBank,boolean anchorBank,Notice notice) {}
    private final Loadout loadout;
    private final long start;
    private final boolean assisted;
    private Phase phase=Phase.PACT;
    private Route pledge,activeExit;
    private Guard guard;
    private Technique recent;
    private long last,deadline,nextPowerAt,lastAction=Long.MIN_VALUE;
    private Frame actor;
    private Mark dodge,decoy,opening,checkpoint=Mark.ENTRY;
    private int focus=FOCUS_BUDGET,seals,misses,recoveryCount,exitIndex,dodgeHold,readHold,pledgeHold,exitHold,shelterRemaining;
    private Mark lastPledgePad;
    private boolean reading,techniqueUsed,echoBank,echoLinked,paradoxReturn,paradoxCrossed,ruptureCommitted,recovering;
    private boolean insightBank,collapseBank,anchorBank,proofIssued;
    private final ArrayDeque<Frame> echoTrail=new ArrayDeque<>(9);
    private Frame echo;
    private Notice notice=Notice.PACT;
    private AscensionEncounter(Loadout selected,long now,boolean assisted) {
        this.assisted=assisted;
        this.loadout=Objects.requireNonNull(selected);
        if(now<0||now>Long.MAX_VALUE-HARD_TICKS-512)throw new IllegalArgumentException("clock");
        this.start=now;this.last=now-1;this.deadline=now+900;this.nextPowerAt=now;
    }
    public static AscensionEncounter begin(Loadout serverLoadout,long now){return new AscensionEncounter(serverLoadout,now,false);}
    public static AscensionEncounter begin(Loadout serverLoadout,long now,boolean assisted){return new AscensionEncounter(serverLoadout,now,assisted);}
    private boolean terminal(){return phase==Phase.COMPLETE||phase==Phase.FAILED||phase==Phase.CANCELLED;}
    private static boolean near(Frame f,Mark m){return f!=null&&m!=null&&Math.hypot(f.x-m.x,f.z-m.z)<=.78;}
    private boolean at(Mark m){return actor!=null&&actor.ground&&near(actor,m);}
    /** Same half-open 13x13 floor envelope as GuardianArena.inArena, relative to (.5,-53.5).
     * Server adapter still samples real bounds, support and collisions on authoritative world state. */
    public static boolean withinFloor(double x,double z){
        return Double.isFinite(x)&&Double.isFinite(z)&&x>=-6.5&&x<6.5&&z>=-5.5&&z<7.5;
    }
    private static boolean valid(Frame f){return f!=null&&withinFloor(f.x,f.z);}
    private static Mark pactPad(Route p){return switch(p){case BREACH->Mark.SE;case ANCHOR->Mark.SW;case RELAY->Mark.N;};}
    private static int pledgeTicks(Route p){return p==Route.BREACH?4:p==Route.ANCHOR?24:12;}
    private Mark[] path(){
        // One short exposed diagonal vs supported outer route vs escort of a trailing echo.
        return switch(activeExit){
            case BREACH -> collapseBank?new Mark[]{Mark.W,Mark.ENTRY}:new Mark[]{Mark.NE,Mark.W,Mark.ENTRY};
            case ANCHOR -> collapseBank?new Mark[]{Mark.W,Mark.SW,Mark.ENTRY}:new Mark[]{Mark.NW,Mark.W,Mark.SW,Mark.ENTRY};
            case RELAY -> collapseBank?new Mark[]{Mark.E,Mark.SE,Mark.ENTRY}:new Mark[]{Mark.N,Mark.E,Mark.SE,Mark.ENTRY};
        };
    }
    private int pressurePeriod(){return (assisted?50:0)+(anchorBank?28:0)+switch(activeExit){case BREACH->80;case ANCHOR->150;case RELAY->112;};}
    private Mark objective(){
        if(phase==Phase.OPEN&&paradoxReturn&&paradoxCrossed)return dodge;
        if(phase==Phase.OPEN)return reading?opening:decoy;
        if(phase==Phase.TELEGRAPH)return dodge;
        if(phase==Phase.ESCAPE)return recovering?checkpoint:path()[exitIndex];
        return null;
    }
    private Result failure(){phase=Phase.FAILED;notice=Notice.FAILED;echoTrail.clear();return Result.FAILED;}
    public void cancel(){if(!terminal()){phase=Phase.CANCELLED;notice=Notice.CANCELLED;echoTrail.clear();}}
    /** One monotonic sample per actual server tick. Continuous holds never count skipped ticks. */
    public Result tick(long now, Frame f) {
        if(terminal()||now<=last)return Result.REJECTED;
        if(now<start||now-start>=HARD_TICKS)return failure();
        boolean contiguous=now==last+1;
        if(!valid(f)||actor==null&&!near(f,Mark.ENTRY)||actor!=null&&
                (!contiguous||Math.hypot(f.x-actor.x,f.z-actor.z)>1.5))return failure();
        last=now;actor=f;
        switch(phase) {
            case PACT -> {
                if(now>=deadline)return failure();
                Mark mark=at(Mark.SE)?Mark.SE:at(Mark.SW)?Mark.SW:at(Mark.N)?Mark.N:null;
                if(mark==null||lastPledgePad!=mark)pledgeHold=0;
                lastPledgePad=mark;
                if(mark!=null)pledgeHold=Math.min(30,pledgeHold+1);
            }
            case TELEGRAPH -> {
                dodgeHold=at(dodge)?Math.min(12,dodgeHold+1):0;
                if(now>=deadline) {
                    if(dodgeHold<8)return miss(now);
                    phase=Phase.OPEN;deadline=now+WINDOW_TICKS+(assisted?80:0);notice=Notice.READ_FEINT;
                    if(insightBank){reading=true;insightBank=false;notice=Notice.OPEN;}
                }
            }
            case OPEN -> {
                if(now>=deadline)return miss(now);
                // An ordinary counter must inspect the false opening with six grounded samples.
                // It then crosses to the actual exposed flank and clicks the real guardian.
                if(!reading) {
                    readHold=at(decoy)&&f.looking?Math.min(12,readHold+1):0;
                    if(readHold>=6){reading=true;notice=Notice.OPEN;}
                }
                if(paradoxReturn&&at(opening))paradoxCrossed=true;
            }
            case ESCAPE -> {
                // Echo stays on observed trail, never travels through a wall or jumps into a new target.
                if(f.ground){
                    echoTrail.addLast(f);
                    int lag=echoLinked?2:8;
                    while(echoTrail.size()>lag)echo=echoTrail.removeFirst();
                }
                Mark required=objective();
                boolean joined=activeExit!=Route.RELAY||near(echo,required);
                exitHold=at(required)&&joined?Math.min(24,exitHold+1):0;
                if(exitHold>=8) {
                    exitHold=0;
                    if(recovering){recovering=false;shelterRemaining=pressurePeriod();}
                    else {
                        checkpoint=required;exitIndex++;shelterRemaining=pressurePeriod();
                        if(exitIndex==path().length){phase=Phase.COMPLETE;notice=Notice.COMPLETE;echoTrail.clear();return Result.COMPLETE;}
                    }
                }
                shelterRemaining--;
                if(shelterRemaining==40)notice=Notice.WARNING;
                if(shelterRemaining<=0){
                    shelterRemaining=pressurePeriod();
                    if(!at(checkpoint)&&!at(objective())) {
                        if(echoBank){echoBank=false;notice=Notice.PLEDGED;}
                        else {
                            recoveryCount++;
                            if(recoveryCount>MAX_MISSES)return failure();
                            recovering=true;exitHold=0;notice=Notice.RECOVER;
                        }
                    }
                }
            }
            default -> {}
        }
        return Result.ACCEPTED;
    }
    private Result miss(long now){
        if(++misses>MAX_MISSES)return failure();
        insightBank=false; // A failed response loses predictive read, never restores spent focus.
        // A miss never refills focus, cancels cooldown or erases previous successful choices.
        nextGuard(now,guard);return Result.ACCEPTED;
    }
    private boolean canAct(){return !terminal()&&actor!=null&&actor.ground&&last>=start&&lastAction!=last;}
    private Result accept(){lastAction=last;return Result.ACCEPTED;}
    /** Runtime authenticates station/mark selection from the actual floor/raycast. */
    public Result choose(Route requested) {
        if(!canAct()||phase!=Phase.PACT||requested==null||!at(pactPad(requested))
                ||pledgeHold<pledgeTicks(requested))return Result.REJECTED;
        pledge=activeExit=requested;
        nextGuard(last,switch(pledge){case BREACH->Guard.BULWARK;case ANCHOR->Guard.LOCK;case RELAY->Guard.MIRROR;});
        notice=Notice.CHOSEN;return accept();
    }
    private void nextGuard(long now,Guard behavior) {
        guard=behavior;phase=Phase.TELEGRAPH;deadline=now+TELEGRAPH_TICKS+(assisted?70:0);
        // Marks use different physical lanes; counter channel visible throughout telegraph.
        boolean flip=(seals+misses)%2!=0;
        dodge=switch(guard){
            case BULWARK -> flip?Mark.SE:Mark.SW; case LOCK ->flip?Mark.W:Mark.E;
            case MIRROR ->flip?Mark.NE:Mark.NW;case HUNT->flip?Mark.SW:Mark.SE;
            case TRACK -> flip?Mark.NW:Mark.NE;
        };
        decoy=switch(dodge){case SW,SE -> Mark.S;case W,E -> Mark.N;default -> Mark.N;};
        opening=dodge.across();
        dodgeHold=readHold=0;reading=techniqueUsed=paradoxReturn=paradoxCrossed=false;
        notice=Notice.TELEGRAPH;
    }
    /** Cast is an optional local technique imitation. No InfinityService mining call or cooldown write. */
    public Result cast(Technique t) {
        if(!canAct()||phase!=Phase.OPEN||techniqueUsed||!loadout.allows(t)||t.cost()>focus
                ||last<nextPowerAt||t.response==guard)return Result.REJECTED;
        // All techniques require a physical position; no teleport or arbitrary block address in request.
        switch(t) {
            case POWER_CUT -> {
                if(!at(dodge)||!actor.looking)return Result.REJECTED;
                reading=true; opening=dodge;
            }
            case SPACE_FOLD -> {
                if(!at(opening)||!actor.looking)return Result.REJECTED;
                reading=true; // fold from opposite flank, avoiding decoy trip; position must be real.
            }
            case REALITY_MIRROR -> {
                if(!at(decoy)||!actor.looking)return Result.REJECTED;
                // Advance aperture to a nearer marked surface. No changes to collision or terrain.
                reading=true;opening=decoy;
            }
            case SOUL_ECHO -> {
                if(!at(dodge)||echoBank)return Result.REJECTED;
                // Reserve one future missed pressure pulse. Bank only after actual seal.
            }
            case TIME_SUSTAIN -> {
                if(!at(dodge)&&!at(decoy)&&!at(opening))return Result.REJECTED;
                deadline=Math.min(start+HARD_TICKS,deadline+80);
            }
            case MIND_FOCUS -> {
                if(!at(decoy)||!actor.looking||(!reading&&readHold<3)||seals>=2)return Result.REJECTED;
                reading=true; // Future true opening banked only after an actual seal.
            }
            case COLLAPSE -> {
                if(!reading||!at(decoy)||!actor.looking)return Result.REJECTED;
                opening=decoy; // Fuse later exit shortcut only when sealed.
            }
            case PARADOX -> {
                if(!at(dodge)||!actor.looking)return Result.REJECTED;
                reading=true;paradoxReturn=true;deadline=Math.min(start+HARD_TICKS,deadline+60);
                // Must cross to opening and return to recorded actual dodge; no teleport/rewind.
            }
            case LEGION -> {
                if(!reading||!at(decoy)||echoLinked||activeExit!=Route.RELAY)return Result.REJECTED;
                // Echo bank/link will commit only after an actual seal.
            }
            case RUPTURE -> {
                if(!reading||!at(opening)||!actor.looking||activeExit==Route.BREACH)return Result.REJECTED;
                // Crossed chosen lane: exit route commits to exposed breach, irreversibly.
                // Prospective commitment; becomes irreversible only when actual seal accepted.
            }
        }
        focus-=t.cost();nextPowerAt=last+t.cooldown();recent=t;techniqueUsed=true;notice=Notice.PLEDGED;
        return accept();
    }
    /** Only the real guardian entity, ray/range validated by runtime, may invoke this. */
    public Result seal() {
        if(!canAct()||phase!=Phase.OPEN||!actor.looking||!reading||!at(objective())||paradoxReturn&&!paradoxCrossed)
            return Result.REJECTED;
        if(techniqueUsed)switch(recent) {
            case PARADOX -> {if(paradoxCrossed)anchorBank=true;}
            case MIND_FOCUS -> insightBank=true;
            case COLLAPSE -> collapseBank=true;
            case SOUL_ECHO -> echoBank=true;
            case LEGION -> {echoLinked=true;echoBank=true;}
            case RUPTURE -> {activeExit=Route.BREACH;ruptureCommitted=true;echoBank=false;echoLinked=false;}
            default -> {}
        }
        seals++;
        Guard next=techniqueUsed?recent.response:Guard.TRACK;
        if(seals<3)nextGuard(last,next);
        else {
            phase=Phase.ESCAPE;notice=Notice.SEALED;checkpoint=objectiveAtSeal();exitIndex=0;
            echoTrail.clear();echo=actor;shelterRemaining=pressurePeriod();exitHold=0;recovering=false;
        }
        return accept();
    }
    private Mark objectiveAtSeal(){return paradoxReturn&&paradoxCrossed?dodge:opening;}
    /** Completion recognition only, consumed once; caller still checks live ownership/entitlement.
     * A separate save codec may OR the route bit. No economy or old proof modification. */
    public Optional<Route> takeProof(){
        if(phase!=Phase.COMPLETE||proofIssued)return Optional.empty();
        proofIssued=true;return Optional.of(activeExit);
    }
    /** Guardian physical rail target; runtime must move gradually and verify settling/raycast.
     * Midpoint leaves the exposed mark within about 2.2 blocks, unlike a center-fixed entity.
     * No world coordinates, no position writes. */
    public double guardianTargetX(){Mark m=phase==Phase.OPEN?objective():phase==Phase.TELEGRAPH?decoy:null;return m==null?0:m.x*.5;}
    public double guardianTargetZ(){Mark m=phase==Phase.OPEN?objective():phase==Phase.TELEGRAPH?decoy:null;return m==null?0:m.z*.5;}
    /** Read-only observed echo pose for owner rendering; only relay/escape needs it. */
    public Optional<Frame> echoFrame(){return phase==Phase.ESCAPE&&activeExit==Route.RELAY?Optional.ofNullable(echo):Optional.empty();}
    public Snapshot view(){
        return new Snapshot(phase,pledge,activeExit,guard,recent,dodge,decoy,opening,objective(),checkpoint,
                focus,seals,misses,recoveryCount,exitIndex,terminal()?0:Math.max(0,start+HARD_TICKS-Math.max(start,last)),
                terminal()||phase==Phase.ESCAPE?0:Math.max(0,deadline-Math.max(start,last)),Math.max(0,nextPowerAt-Math.max(start,last)),shelterRemaining,
                echoBank,echoLinked,reading,techniqueUsed,paradoxReturn,ruptureCommitted,insightBank,collapseBank,anchorBank,notice);
    }
}
