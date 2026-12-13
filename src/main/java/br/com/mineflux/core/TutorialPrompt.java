package br.com.mineflux.core;
import java.util.EnumSet;
/** Stable lessons, once per login, with a finite display window. */
public final class TutorialPrompt {
    public static final int SETTLE=6,DURATION=160;
    private final EnumSet<TutorialGuide.Step> shown=EnumSet.noneOf(TutorialGuide.Step.class);
    private TutorialGuide.Step pending=TutorialGuide.Step.COMPLETE,visible=TutorialGuide.Step.COMPLETE;
    private int stable,remaining;
    public void tick(TutorialGuide.Step step,boolean canShow){
        if(step==null)step=TutorialGuide.Step.COMPLETE;
        if(step!=pending){pending=step;stable=0;visible=TutorialGuide.Step.COMPLETE;remaining=0;}
        else if(stable<SETTLE)stable++;
        if(remaining>0&&--remaining==0)visible=TutorialGuide.Step.COMPLETE;
        if(!canShow||stable<SETTLE||step==TutorialGuide.Step.COMPLETE||shown.contains(step))return;
        shown.add(step);visible=step;remaining=DURATION;
    }
    public TutorialGuide.Step visible(){return visible;}
    public int remaining(){return remaining;}
    public void reset(){shown.clear();pending=visible=TutorialGuide.Step.COMPLETE;stable=remaining=0;}
}
