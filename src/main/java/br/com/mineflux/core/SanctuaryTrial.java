package br.com.mineflux.core;

import java.util.*;

/** Servidor: exercícios locais em maquetes, sem emissão de itens, blocos ou moedas. */
public final class SanctuaryTrial {
    public enum Gem { POWER, SPACE, REALITY, SOUL, TIME, MIND;
        public int bit(){return 1<<ordinal();}
    }
    public enum Style {
        IMPACT(Gem.POWER), FRACTURE(Gem.POWER), LEAP(Gem.SPACE), ROUTE(Gem.SPACE),
        VEIL(Gem.REALITY), STRUCTURE(Gem.REALITY), RESCUE(Gem.SOUL), CHOIR(Gem.SOUL),
        SUSTAIN(Gem.TIME), REWIND(Gem.TIME), FOCUS(Gem.MIND), SENSE(Gem.MIND);
        public final Gem gem;
        Style(Gem gem){this.gem=gem;}
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static Style parse(String id){
            for(var s:values())if(s.id().equals(id))return s;return null;
        }
    }
    public enum Case {
        PLUG(Style.IMPACT,1), SEAM(Style.FRACTURE,3), SPAN(Style.LEAP,1), RELAY(Style.ROUTE,3),
        BARRIER(Style.VEIL,1), FLOOR(Style.STRUCTURE,1), LOST(Style.RESCUE,1), CHOIR(Style.CHOIR,3),
        STRAIN(Style.SUSTAIN,1), RUIN(Style.REWIND,1), APERTURE(Style.FOCUS,1), DARK(Style.SENSE,3);
        public final Style solution;public final int count;
        Case(Style solution,int count){this.solution=solution;this.count=count;}
        public Gem gem(){return solution.gem;}
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static Case parse(String id){for(var c:values())if(c.id().equals(id))return c;return null;}
    }
    // x: mechanistic state; for SEAM and DARK bit mask, for RELAY delivered cargo,
    // TIME 0=cracking, 1=fallen, 2=restored, others binary/partial. No block mutations.
    public record Arena(Case challenge,int x,boolean prepared,boolean done,int phase,String feedback,Style attempted){
        public static Arena begin(Case c){
            return new Arena(c,c==Case.RUIN?1:0,false,false,0,"scenario",null);
        }
        Arena step(int x,boolean prepared,boolean done,int phase,String msg){return new Arena(challenge,x,prepared,done,phase,msg,attempted);}
        public Arena cast(Style s){
            if(s==null||s.gem!=challenge.gem()||done||(attempted!=null&&attempted!=s))return this;
            if(attempted==null)return new Arena(challenge,x,prepared,done,phase,feedback,s).cast(s);
            return switch(challenge){
                case PLUG -> s==Style.IMPACT?step(1,true,false,1,"plug_broken"):step(x,false,false,3,"plug_absorbed");
                case SEAM -> s==Style.FRACTURE?step(7,true,false,1,"locks_shattered"):step(x|2,false,false,3,"middle_broken");
                case SPAN -> s==Style.LEAP?step(x,true,false,1,"anchor_pair"):step(x,false,false,3,"too_distant");
                case RELAY -> s==Style.ROUTE?step(x,true,false,1,"continuous"):
                     x==0?step(x,true,false,3,"single_relay"):step(x,false,false,3,"receiver_away");
                case BARRIER -> s==Style.VEIL?step(1,true,false,1,"wall_veil"):step(0,false,false,3,"wall_solid");
                case FLOOR -> s==Style.STRUCTURE?step(1,true,false,1,"stable_floor"):step(0,false,false,3,"no_support");
                case LOST -> s==Style.RESCUE?step(1,true,false,1,"echo_recovered"):step(0,false,false,3,"echo_absent");
                case CHOIR -> s==Style.CHOIR?step(7,true,false,1,"echo_harmony"):step(0,false,false,3,"no_individual_lost");
                case STRAIN,RUIN -> {
                    if(s==Style.SUSTAIN)yield x==0?step(0,true,false,1,"holding"):step(x,false,false,3,"nothing_to_hold");
                    if(x!=1)yield step(x,false,false,3,"not_fallen");
                    yield challenge==Case.STRAIN?step(0,false,false,3,"arena_rewound"):step(2,true,false,1,"arena_rewound");
                }
                case APERTURE -> s==Style.FOCUS?step(2,true,false,1,"precise_signal"):step(7,false,false,3,"iris_overload");
                case DARK -> s==Style.SENSE?step(7,true,false,1,"all_signals"):step(2,false,false,3,"one_signal");
            };
        }
        public Arena advance(Style s){
            if(s==null||s.gem!=challenge.gem()||done||attempted!=s)return this;
            return switch(challenge){
                case RELAY -> {
                    if(!prepared)yield step(x,false,false,3,"gap_closed");
                    if(x+1==3)yield step(3,false,true,2,"exercise_passed");
                    yield step(x+1,s==Style.ROUTE,false,s==Style.ROUTE?1:3,"cargo_moved");
                }
                case STRAIN,RUIN -> {
                    if(prepared&&(x==0||x==2))yield step(3,false,true,2,"passed");
                    if(x==0)yield step(1,false,false,3,"fell");
                    yield step(x,false,false,3,"no_crossing");
                }
                default -> {
                    if(prepared)yield step(x,false,true,2,challenge==Case.BARRIER?"wall_restored":"exercise_passed");
                    yield step(x,false,false,3,switch(challenge){
                        case PLUG,SEAM -> "locks_remaining";
                        case SPAN -> "gap_closed";
                        case BARRIER -> "blocked_wall";
                        case FLOOR -> "weak_floor";
                        case LOST -> "echo_missing";
                        case CHOIR -> "echo_scattered";
                        case APERTURE -> "iris_locked";
                        case DARK -> "unknown_route";
                        default -> throw new AssertionError();
                    });
                }
            };
        }
    }

    /** Um estado por gema por visita. Entrar/visitar não é prova. */
    public record Station(Gem gem,int x,int y,int z,boolean done,String feedback){
        public static Station begin(Gem gem){return new Station(gem,gem==Gem.TIME?2:0,0,0,false,"in_room");}
        Station s(int a,int b,int c,boolean d,String msg){return new Station(gem,a,b,c,d,msg);}
        public Station use(String key){
            if(done)return s(x,y,z,true,"already_witnessed");
            return switch(gem){
                case POWER -> switch(key){
                    case "brace" -> s(1,0,0,false,"brace");
                    case "release" -> x==1?s(1,0,0,true,"fracture"):s(x,y,z,false,"unsupported");
                    default -> this; };
                case SPACE -> switch(key){
                    case "a1" -> s(1,y,0,false,"anchor");
                    case "a2" -> s(2,y,0,false,"anchor");
                    case "b1" -> s(x,1,0,false,"anchor");
                    case "b2" -> s(x,2,0,false,"anchor");
                    case "link" -> x==0||y==0?s(x,y,z,false,"two_banks"):
                        x==2&&y==1?s(x,y,1,true,"linked"):s(x,y,z,false,"off_axis");
                    default -> this; };
                case REALITY -> switch(key){
                    case "phase" -> s(1,y,z,false,"veil");
                    case "cross" -> x==1?s(1,1,0,false,"crossed"):s(x,y,z,false,"solid");
                    case "restore" -> s(0,y,0,y==1,y==1?"restored":"reset");
                    default -> this; };
                case SOUL -> switch(key){
                    case "listen" -> s(1,0,0,false,"signature");
                    case "oath","ash" -> s(x,y,z,false,x==1?"different_echo":"listen_first");
                    case "well" -> x==1?s(1,0,0,true,"home"):s(x,y,z,false,"listen_first");
                    default -> this; };
                case TIME -> switch(key){
                    case "back" -> s(Math.max(0,x-1),0,0,false,"frame"+Math.max(0,x-1));
                    case "next" -> s(Math.min(2,x+1),0,0,false,"frame"+Math.min(2,x+1));
                    case "hold" -> x==0?s(0,0,0,true,"reassembled"):s(x,y,z,false,"unstable");
                    default -> this; };
                case MIND -> switch(key){
                    case "left" -> s(1,0,0,false,"focus_left");
                    case "front" -> s(2,0,0,false,"focus_front");
                    case "right" -> s(3,0,0,false,"focus_right");
                    case "project" -> x==3?s(3,0,0,true,"aligned"):s(x,y,z,false,"scattered");
                    default -> this; };
            };
        }
    }

    public record Progress(int witnessed,int recorded,Map<Gem,Style> equipped) {
        public static final Progress EMPTY=new Progress(0,0,Map.of());
        public Progress {
            if(witnessed<0||witnessed>63)witnessed=0;
            if(recorded<0||recorded>63)recorded=0;
            recorded&=witnessed;
            final int m=recorded;
            var sane=new EnumMap<Gem,Style>(Gem.class);
            if(equipped!=null)equipped.forEach((g,s)->{if(g!=null&&s!=null&&g==s.gem&&(m&g.bit())!=0)sane.put(g,s);});
            equipped=Map.copyOf(sane);
        }
        public Progress witness(Station station,int unlocks){
            if(station==null||!station.done()||(unlocks&station.gem().bit())==0)return this;
            return new Progress(witnessed|station.gem().bit(),recorded,equipped);
        }
        public Progress record(Gem gem,int unlocks){
            if(gem==null||(unlocks&witnessed&gem.bit())==0)return this;
            return new Progress(witnessed,recorded|gem.bit(),equipped);
        }
        public boolean eligible(Style s,int mastered){return s!=null&&(recorded&mastered&s.gem.bit())!=0;}
        public Progress equip(Style s,Arena proof,int mastered){
            if(!eligible(s,mastered)||proof==null||!proof.done()||proof.challenge().solution!=s||proof.attempted()!=s)return this;
            var next=new EnumMap<Gem,Style>(Gem.class);next.putAll(equipped);next.put(s.gem,s);
            return new Progress(witnessed,recorded,next);
        }
        public Style active(Gem gem,int mastered){
            var style=equipped.get(gem);
            return eligible(style,mastered)?style:null;
        }
    }
    private SanctuaryTrial(){}
}
