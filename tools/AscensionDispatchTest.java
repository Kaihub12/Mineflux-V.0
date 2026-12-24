import br.com.mineflux.core.ascension.AscensionDispatchGate;
public final class AscensionDispatchTest {
 static int n;static void ok(boolean x){n++;if(!x)throw new AssertionError("dispatch "+n);}
 public static void main(String[] args){
  var g=new AscensionDispatchGate();Object c=new Object(),l=new Object(),p=new Object(),other=new Object();
  ok(g.capture(c)==null);g.publish(c,l,p,true);var t=g.capture(c);
  ok(t!=null&&g.isCurrent(t));ok(g.capture(other)==null);
  g.publish(c,l,p,true);ok(g.isCurrent(t));
  g.publish(c,l,other,true);ok(!g.isCurrent(t));var replacement=g.capture(c);ok(replacement!=null);
  g.publish(c,l,p,true);ok(!g.isCurrent(t)&&!g.isCurrent(replacement));var fresh=g.capture(c);
  g.publish(c,other,p,true);ok(!g.isCurrent(fresh));g.publish(c,l,p,true);ok(!g.isCurrent(fresh));
  var before=g.capture(c);g.publish(c,l,p,false);ok(g.capture(c)==null&&!g.isCurrent(before));
  g.publish(c,l,p,true);ok(!g.isCurrent(before));var valid=g.capture(c);ok(g.isCurrent(valid));
  g.publish(other,l,p,true);ok(!g.isCurrent(valid)&&g.capture(c)==null);g.clear();ok(g.capture(other)==null);
  System.out.println("ASCENSION_DISPATCH_OK "+n+" identity checks");
 }
}
