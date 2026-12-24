package br.com.mineflux.core.guardian;

import br.com.mineflux.core.SanctuaryTrial.Style;

/**
 * Local set dressing for a single sentinel, in blocks relative to the fixed arena center.
 * A cue locates the player; a body locates the guardian. They are never interchangeable.
 * All offsets rotate as a group for the flank in stage two. No world reads or writes here.
 */
public final class GuardianChoreography {
    public record Mark(int x,int z) {
        public Mark rotated(int stage){return stage==2 ? new Mark(-z,x):this;}
    }
    public record Pose(Mark cue,Mark body,String instruction,int tell) {}
    public static Mark mark(int x,int z){return new Mark(x,z);}
    private static Pose p(int x,int z,int bx,int bz,String key,int tell){
        return new Pose(mark(x,z),mark(bx,bz),key,tell);
    }
    public static Pose pose(Style style,int beat,int samples,int stage){
        Pose v=switch(style){
            case IMPACT -> beat==0?p(3,2,0,0,"escape_charge",2):p(0,-3,0,0,"strike_spine",5);
            case FRACTURE -> beat==0?p(-3,2,0,0,"escape_sweep",2):((samples&1)==0?p(-2,-2,0,0,"open_joints",3):(samples&2)==0?p(0,-3,0,0,"open_joints",4):p(2,-2,0,0,"open_joints",5));
            case LEAP -> beat==0?p(-3,0,-1,0,"open_far_gate",3):beat==1?p(3,0,3,-2,"land_far",5):p(3,0,3,-2,"seal_flank",5);
            case ROUTE -> beat==0?p(-2,1,0,0,"open_side_gate",3):beat==1?p(1,1,2,-1,"land_side",5):p(1,1,2,-1,"seal_flank",5);
            case VEIL -> beat==0?p(-2,2,-1,-1,"collect_one",2):beat==1?p(-2,0,0,0,"forge_film",4):p(-2,-2,-1,0,"brace_film",5);
            case STRUCTURE -> beat==0?p(-2,2,-1,-1,"collect_pair_a",2):beat==1?p(2,2,1,-1,"collect_pair_b",3):beat==2?p(2,0,0,0,"forge_wedge",4):p(2,-2,1,0,"brace_wedge",5);
            case RESCUE -> beat==0?p(-2,2,0,0,"take_pulse",2):beat==1?p(-2,0,0,0,"bind_self",3):p(2,-1,2,1,"release_chain",5);
            case CHOIR -> beat==0?p(2,2,0,0,"take_pulse",2):beat==1?p(2,0,0,0,"bind_echo",3):p(3,-2,1,-2,"conduct_echo",5);
            case SUSTAIN -> beat==0?p(-2,1,0,0,"wind_clock",2):beat==1?p(0,2,0,0,"advance_cooldown",4):p(2,0,0,0,"catch_pendulum",5);
            case REWIND -> beat==0?p(-3,0,-1,0,"record_anchor",2):beat==1?p(2,1,1,-1,"return_anchor",4):p(-3,0,-2,-2,beat==2?"land_anchor":"seal_flank",5);
            case FOCUS -> beat==0?p(-2,1,0,0,"trace_mark",2):p(2,1,2,-1,"confirm_mark",5);
            case SENSE -> beat==0? ((samples&1)==0?p(-3,2,0,0,"survey_west",2):(samples&2)==0?p(0,-3,0,0,"survey_north",3):p(3,2,0,0,"survey_east",4)):p(0,2,0,0,"read_pattern",5);
        };
        // Stage two changes the objective as well as the direction.
        if(stage==2){
            Pose twist=switch(style){
                case IMPACT,FRACTURE -> beat==2?p(-2,-1,-3,1,"close_shoulder",5):null;
                case LEAP -> beat==2?p(3,2,1,0,"clear_crossing",3):beat==3?p(1,2,0,1,"seal_flank",5):null;
                case ROUTE -> beat==2?p(1,3,-1,1,"clear_crossing",3):beat==3?p(-1,2,-2,0,"seal_flank",5):null;
                case VEIL -> beat==3?p(2,2,0,1,"gather_second_layer",2):beat==4?p(2,0,0,0,"redirect_press",5):null;
                case STRUCTURE -> beat==4?p(-2,2,0,1,"carry_kernel",2):beat==5?p(-1,0,1,0,"fit_kernel",5):null;
                case RESCUE -> beat==3?p(2,2,1,0,"return_pulse",5):null;
                case CHOIR -> beat==3?p(0,-1,-2,-1,"answer_echo",5):null;
                case SUSTAIN -> beat==3?p(0,-2,0,0,"hold_backswing",5):null;
                case REWIND -> beat==4?p(-1,-3,0,-2,"hold_backswing",5):null;
                case FOCUS -> beat==2?p(0,-2,0,0,"track_new_facet",4):beat==3?p(-2,-1,0,0,"confirm_mark",5):null;
                case SENSE -> beat==2?p(-1,-2,0,0,"rescan_echo",4):beat==3?p(-2,1,0,0,"read_pattern",5):null;
            };
            if(twist!=null)v=twist;
        }
        return new Pose(v.cue.rotated(stage),v.body.rotated(stage),v.instruction,v.tell);
    }
    private GuardianChoreography(){}
}

