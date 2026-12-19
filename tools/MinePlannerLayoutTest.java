import br.com.mineflux.client.MinePlannerLayout;
import br.com.mineflux.client.MinePlannerLayout.Box;
import java.util.ArrayList;
import java.util.List;

public final class MinePlannerLayoutTest {
    private static int assertions;
    public static void main(String[] args) {
        layout(320,180,true);
        layout(320,240,true);
        layout(400,210,true);
        layout(452,322,true);
        layout(464,334,false);
        layout(640,360,false);
        layout(854,480,false);
        check(MinePlannerLayout.at(320,180).tile(7).y()+16<=74,"last compact tab clears details");
        check(MinePlannerLayout.at(320,180).footerY()>=142,"footer clears all compact details");
        System.out.println("Planejador: "+assertions+" verificações de geometria, escala nativa e ações sem sobreposição.");
    }
    private static void layout(int width,int height,boolean compact) {
        var l=MinePlannerLayout.at(width,height);
        check(l.compact()==compact,"unexpected layout mode");
        check(l.scale()==1f,"native text size at "+width+"x"+height);
        check(l.left()>=6&&l.top()>=6,"panel fits viewport");
        check(l.left()+l.width()<=width-6&&l.top()+l.height()<=height-6,"panel stays inside viewport");
        var selectors=new ArrayList<Box>();
        for(int i=0;i<8;i++){
            Box b=l.selector(i);
            check(b.width()>=52&&b.height()>=16,"click target remains large");
            selectors.add(b);
        }
        var normal=new ArrayList<>(selectors);
        for(int i=0;i<4;i++)normal.add(l.button(i));
        overlap(normal,l);
        overlap(List.of(l.button(4),l.button(5),l.button(6),l.button(7)),l);
        check(l.briefingModeY()+l.button(6).height()+2<=l.briefingTextY(),"modes clear briefing text");
        check(l.briefingTextY()+5*l.briefingStep()+9<l.briefingStatusY(),"both plans fit before status");
        check(l.briefingStatusY()+9<l.footerY(),"status clears confirmation buttons");
    }
    private static void overlap(List<Box> boxes,MinePlannerLayout l){
        for(int i=0;i<boxes.size();i++){
            Box a=boxes.get(i);
            check(a.x()>=0&&a.y()>=0&&a.x()+a.width()<=l.width()&&a.y()+a.height()<=l.height(),"control outside panel");
            for(int j=i+1;j<boxes.size();j++)check(!a.overlaps(boxes.get(j)),"interactive controls overlap");
        }
    }
    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
        assertions++;
    }
}
