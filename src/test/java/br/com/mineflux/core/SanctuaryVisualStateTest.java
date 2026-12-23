package br.com.mineflux.core;

import java.util.HashSet;

/** Standalone JVM gate: no Minecraft client or network needed. */
public final class SanctuaryVisualStateTest {
    private static int checks;
    private static void check(boolean v,String what){checks++;if(!v)throw new AssertionError(what);}
    public static void main(String[] args){
        var state=new SanctuaryVisualState();
        long rev=1;
        var names=new HashSet<String>();
        for(String id:SanctuaryVisualState.CASES){
            for(int p=0;p<SanctuaryVisualState.PHASES;p++){
                var before=state.active().orElse(null);
                check(state.accept(id,p,rev),"accept");
                var view=state.active().orElseThrow();
                check(view.scenario().equals(id)&&view.phase()==p&&view.revision()==rev,"snapshot");
                check(names.add(view.modelPath()),"unique model");
                check(SanctuaryVisualState.cue(before,view)==(p==1||p==2),"phase cue");
                check(!state.accept(id,3,rev),"duplicate");
                check(!state.accept(id,3,rev-1),"stale");
                rev++;
            }
        }
        check(names.size()==48,"48 models");
        check(!state.accept("../bad",0,rev),"unknown path");
        check(!state.accept("plug",44,rev),"invalid phase");
        check(!state.accept(null,0,rev),"invalid close");
        check(state.accept(null,-1,rev),"confirmed close");
        check(state.active().isEmpty(),"cleared");
        check(!state.accept("plug",0,rev),"late stale packet");
        check(state.accept("plug",0,++rev),"new scenario");
        state.hide();
        check(state.active().isEmpty()&&!state.accept("plug",1,rev),"local close preserves watermark");
        state.reset();
        check(state.accept("plug",0,0),"new world reset");
        check(!state.accept("",-1,-1),"negative revision");
        System.out.println("SanctuaryVisualStateTest: "+checks+" checks");
    }
}
