package br.com.mineflux.core;

import br.com.mineflux.core.SanctuaryTrial.Style;
import br.com.mineflux.core.guardian.GuardianChoreography;
import br.com.mineflux.core.guardian.GuardianChoreography.Mark;
import br.com.mineflux.core.guardian.GuardianChoreography.Pose;
import java.util.Objects;
import java.util.Optional;

/**
 * Authoritative one-actor duel. Frame is sampled by the server, never deserialized from a player.
 * The presentation may read the pose/cue but cannot advance the duel. No inventory, SavedData,
 * real-world block mutation or mining cooldown appears here. Distances are in arena-local blocks.
 */
public final class GuardianEncounter {
    public record Frame(double x,double z,float yaw,boolean looking,boolean crouching,boolean interacted) {}
    public record Transit(double x,double z) {}
    public static final int ENTRANCE=0,TELEGRAPH=1,RESPONSE=2,RECOVER=3,WON=4,LOST=5;
    private static final double RAD=.92;
    private final Style style;
    private final boolean assisted;
    private int phase=ENTRANCE,stage=1,beat,misses,mask,units,output,seen,stable;
    private long start,end,last,readyAt=Long.MIN_VALUE,unassistedReady=Long.MIN_VALUE;
    private boolean selfCharge,echoCharge,tracked,transitTaken,transitAccepted;
    private double anchorX,anchorZ;
    private long blockedUntil=Long.MIN_VALUE;
    private Transit transit;
    private GuardianEncounter(Style style,long now,boolean assisted){
        this.style=Objects.requireNonNull(style);this.assisted=assisted;
        if(now<0||now>Long.MAX_VALUE-4096)throw new IllegalArgumentException("invalid world clock");
        last=now-1;enter(ENTRANCE,now,20);
    }
    public static GuardianEncounter begin(Style style,long now){return begin(style,now,false);}
    public static GuardianEncounter begin(Style style,long now,boolean assisted){return new GuardianEncounter(style,now,assisted);}
    public int gemOrdinal(){return style.gem.ordinal();}
    public int phase(){return phase;}
    public int stage(){return stage;}
    public int beat(){return beat;}
    public long phaseStarted(){return start;}
    public long phaseEnds(){return end;}
    public boolean won(){return phase==WON;}
    public boolean finished(){return phase==WON||phase==LOST;}
    private Pose pose(){return GuardianChoreography.pose(style,beat,mask,stage);}
    public double targetX(){return pose().body().x();}
    public double targetZ(){return pose().body().z();}
    public double cueX(){return rewindHome()?anchorX:pose().cue().x();}
    public double cueZ(){return rewindHome()?anchorZ:pose().cue().z();}
    private boolean rewindHome(){return phase==RESPONSE&&style==Style.REWIND&&(beat==2||beat==3);}
    public int tell(){return switch(phase){case ENTRANCE->0;case TELEGRAPH->1;case RESPONSE->style==Style.SUSTAIN&&beat==2&&last<readyAt?4:pose().tell();case RECOVER,WON->6;default->7;};}
    /** Suffix for guardian.mineflux.feedback.*; reading a cue never grants a reward. */
    public String feedback(){return switch(phase){
        case ENTRANCE->"enter";case TELEGRAPH->misses>0?"retry":stage==1?"read_opening":"read_flank";
        case RECOVER->"stagger";case WON->"victory";case LOST->"withdraw";
        default->blockedUntil>last?"blocked_path":style==Style.SUSTAIN&&beat==2?(last<readyAt?"clock_charging":"catch_pendulum"):pose().instruction();};}

    /** Consume exactly one requested traversal. The runtime rechecks the actual destination,
     * support, body, other players, loaded region, distance and sightline before acknowledging.
     * A successful acknowledgement alone is NOT proof of arrival (tick observes real position). */
    public Optional<Transit> takeTransitRequest(){
        if(phase!=RESPONSE||transit==null||transitTaken)return Optional.empty();
        transitTaken=true;return Optional.of(transit);
    }
    public void ackTransit(boolean success){
        if(phase!=RESPONSE||transit==null||!transitTaken||transitAccepted)return;
        if(success)transitAccepted=true;
        else{clearTransit();blockedUntil=last+32;setBeat(style==Style.REWIND?1:0);}
    }
    private void clearTransit(){transit=null;transitTaken=false;transitAccepted=false;}
    private void request(double x,double z){
        if(!Double.isFinite(x)||!Double.isFinite(z)||Math.abs(x)>5||Math.abs(z)>5)return;
        transit=new Transit(x,z);transitTaken=false;transitAccepted=false;setBeat(beat+1);
    }
    private boolean arrived(Frame f){
        if(transit==null||!transitTaken||!transitAccepted||!near(f,transit.x,transit.z,.72))return false;
        clearTransit();return true;
    }
    private void enter(int phase,long now,int duration){
        this.phase=phase;start=now;end=now>Long.MAX_VALUE-duration?Long.MAX_VALUE:now+duration;
    }
    private void setBeat(int value){beat=value;stable=0;seen=0;}
    private void clearAttempt(){
        setBeat(0);mask=0;units=0;output=0;selfCharge=false;echoCharge=false;tracked=false;
        readyAt=unassistedReady=blockedUntil=Long.MIN_VALUE;anchorX=anchorZ=0;clearTransit();
    }
    private void miss(long now){clearAttempt();if(++misses>=3)enter(LOST,now,0);else enter(TELEGRAPH,now,assisted?88:44);}
    private void pass(long now){clearTransit();enter(RECOVER,now,assisted?52:26);}
    private static boolean near(Frame f,double x,double z,double radius){
        double dx=f.x-x,dz=f.z-z;return dx*dx+dz*dz<=radius*radius;
    }
    private boolean at(Frame f){return near(f,cueX(),cueZ(),RAD);}
    private boolean use(Frame f){return at(f)&&f.looking&&f.interacted;}
    private boolean hold(boolean condition,int ticks){stable=condition?stable+1:0;return stable>=ticks;}
    private Mark local(int x,int z){return new Mark(x,z).rotated(stage);}
    private boolean by(Frame f,int x,int z){var p=local(x,z);return near(f,p.x(),p.z(),RAD);}
    private int sample(Frame f){return by(f,-3,2)?1:by(f,0,-3)?2:by(f,3,2)?4:0;}
    private void takeOreSample(int marker){
        if((mask&marker)!=0)return;
        mask|=marker;units++;
    }
    private boolean valid(Frame f){return f!=null&&Double.isFinite(f.x)&&Double.isFinite(f.z)&&Float.isFinite(f.yaw)&&Math.abs(f.x)<=8&&Math.abs(f.z)<=8;}
    /** Duplicate ticks are ignored. Missed ticks never count as a continuous hold or a swing. */
    public void tick(long now,Frame f){
        if(finished()||now<=last)return;
        if(now!=last+1){stable=0;seen=0;}
        last=now;
        if(phase==ENTRANCE){if(now>=end)enter(TELEGRAPH,now,assisted?88:44);return;}
        if(phase==TELEGRAPH){if(now>=end){clearAttempt();enter(RESPONSE,now,assisted?800:400);}return;}
        if(phase==RECOVER){
            if(now>=end){if(stage==2)enter(WON,now,0);else{stage=2;misses=0;clearAttempt();enter(TELEGRAPH,now,assisted?88:44);}}return;
        }
        if(now>=end){miss(now);return;}
        if(!valid(f)){stable=seen=0;return;}
        switch(style.gem){
            case POWER->power(now,f);case SPACE->space(now,f);case REALITY->reality(now,f);
            case SOUL->soul(now,f);case TIME->time(now,f);case MIND->mind(now,f);
        }
    }
    private void power(long now,Frame f){
        // Stand outside the charge/sweep for several ticks, then approach the exposed face.
        if(beat==0){if(hold(at(f),6))setBeat(1);return;}
        if(beat==2){if(use(f))pass(now);return;} // The shoulder turns; a new physical seal is exposed.
        if(!f.interacted||!f.looking)return;
        if(style==Style.IMPACT){
            if(!at(f))return;
            // The visible slit narrows towards its back. Project the player's real yaw onto
            // four slices of a spine, instead of accepting any click on the outer armour.
            double angle=Math.toRadians(f.yaw),ux=-Math.sin(angle),uz=Math.cos(angle);
            double dx=targetX()-f.x,dz=targetZ()-f.z,front=dx*ux+dz*uz;
            if(front<=0)return;
            double error=Math.abs(dx*uz-dz*ux);
            var hit=SanctuaryVariants.fault(style,2,(lane,d)->lane==0&&d<4&&error*(1+.18*d/front)<.44);
            if(hit.size()!=4)return;
        }else{
            // Three physical viewpoints expose three different shallow joints. A second
            // click from the first mark cannot open the second or third clasp.
            int id=by(f,-2,-2)?1:by(f,0,-3)?2:by(f,2,-2)?4:0;
            if(!f.crouching||id==0||(mask&id)!=0)return;
            int joint=id==1?1:id==2?4:7;
            if(SanctuaryVariants.fault(style,2,(l,d)->l==joint&&d==0).isEmpty())return;
            mask|=id;if(mask!=7)return;
        }
        if(stage==1)pass(now);else setBeat(2);
    }
    private void space(long now,Frame f){
        if(beat==0&&use(f)){
            // The short alternate pad is adjacent to the obstructed axis; an exact far leap
            // would not reach it with the same stance/range. Both require a safe-world ACK.
            Mark dst=style==Style.LEAP?local(3,0):local(1,1);
            double dx=dst.x()-f.x,dz=dst.z()-f.z;
            if(dx*dx+dz*dz<=Math.pow(SanctuaryVariants.stepRange(style,2),2))request(dst.x(),dst.z());
        }else if(beat==1&&arrived(f))setBeat(2);
        else if(beat==2&&stage==2){if(hold(at(f),8))setBeat(3);} // A late sweep closes the direct lane; leave it on foot.
        else if((beat==2||beat==3)&&use(f))pass(now);
    }
    private void reality(long now,Frame f){
        boolean pair=style==Style.STRUCTURE;
        if(beat==0){if(hold(at(f),5)){takeOreSample(1);setBeat(1);}return;}
        if(pair&&beat==1){if(hold(at(f),5)){takeOreSample(2);setBeat(2);}return;}
        if(beat==(pair?2:1)){
            int required=pair?2:1;
            if(units==required&&use(f)){units-=required;output=1;setBeat(beat+1);}return;
        }
        if(beat==(pair?3:2)){
            if(output==1&&hold(at(f)&&f.crouching,10)){
                if(stage==1){output=0;pass(now);}
                else{if(!pair)output=0;setBeat(beat+1);}
            }return;
        }
        if(beat==(pair?4:3)){
            // VEIL needs one more independently accepted layer; STRUCTURE retains its
            // compact wedge and can now take the core in the single slot it freed.
            if(hold(at(f),5)&&(!pair||output==1)){takeOreSample(4);setBeat(beat+1);}return;
        }
        if(units==1&&use(f)&&(!pair||output==1)){units=output=0;pass(now);}
    }
    private void soul(long now,Frame f){
        if(beat==0){if(hold(at(f),5)){takeOreSample(1);setBeat(1);}return;}
        if(beat==1){
            if(units==1&&use(f)){
                units--;selfCharge=style==Style.RESCUE;echoCharge=style==Style.CHOIR;setBeat(2);
            }return;
        }
        // CHOIR's receiver is ONLY a floor glyph in this optional solo rehearsal; no player is targeted.
        if(beat==2){
            if(selfCharge&&hold(at(f),6)){selfCharge=false;if(stage==1)pass(now);else{units=1;setBeat(3);}}
            else if(echoCharge&&use(f)){echoCharge=false;if(stage==1)pass(now);else{tracked=true;setBeat(3);}}
            return;
        }
        // On the march back, place the rescued pulse into the broken link or catch the
        // echo's responding signal rather than receiving its charge as one's own.
        if(style==Style.RESCUE&&units==1&&use(f)){units=0;pass(now);}
        else if(style==Style.CHOIR&&tracked&&hold(at(f)&&f.looking,8)){tracked=false;pass(now);}
    }
    private void time(long now,Frame f){
        if(style==Style.REWIND){
            if(beat==0){if(hold(at(f)&&f.crouching,10)){anchorX=f.x;anchorZ=f.z;setBeat(1);}return;}
            if(beat==1){if(use(f)&&!near(f,anchorX,anchorZ,2))request(anchorX,anchorZ);return;}
            if(beat==2){if(arrived(f))setBeat(3);return;}
            if(beat==3){if(use(f)){if(stage==1)pass(now);else setBeat(4);}return;}
            if(hold(at(f),12))pass(now);return;
        }
        if(beat==0){if(use(f)){readyAt=unassistedReady=now+120;setBeat(1);}return;}
        if(beat==1){
            if(use(f)){
                long shortened=SanctuaryVariants.sustainedReady(now,readyAt,2);
                if(shortened<readyAt&&shortened>=now+20){readyAt=shortened;setBeat(2);}
                else if(readyAt-now<=20){setBeat(0);readyAt=unassistedReady=Long.MIN_VALUE;}
            }return;
        }
        if(beat==2){
            if(readyAt<unassistedReady&&now>=readyAt&&use(f)){if(stage==1)pass(now);else setBeat(3);}return;
        }
        if(hold(at(f),12))pass(now);
    }
    private void mind(long now,Frame f){
        if(style==Style.FOCUS){
            if(beat==0){if(hold(at(f)&&f.looking,12)){tracked=true;setBeat(1);}return;}
            if(beat==1){
                if(tracked&&use(f)){if(stage==1)pass(now);else{tracked=false;setBeat(2);}}return;
            }
            if(beat==2){if(hold(at(f)&&f.looking,10)){tracked=true;setBeat(3);}return;}
            if(tracked&&use(f))pass(now);return;
        }
        if(beat==0){
            int id=sample(f);
            if(id==0||!f.looking||(mask&id)!=0){seen=0;stable=0;return;}
            if(seen!=id){seen=id;stable=0;}
            if(hold(true,6)){mask|=id;stable=seen=0;if(mask==7)setBeat(1);}
        }else if(beat==1){
            if(mask==7&&use(f)){if(stage==1)pass(now);else{mask&=~2;setBeat(2);}} // old facet no longer matches
        }else if(beat==2){
            if(hold(at(f)&&f.looking,6)){mask|=2;setBeat(3);}
        }else if(mask==7&&use(f))pass(now);
    }
}

