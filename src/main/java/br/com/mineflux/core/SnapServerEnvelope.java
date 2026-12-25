package br.com.mineflux.core;
import java.util.List;
import java.util.Objects;
import static br.com.mineflux.core.SnapWire.*;
/** One cosmetics-only envelope after existing server authorization. A callback must provide ONLY
 * synchronous double-proof accepted positions. Never retries mining, grants inventory or mutates gameplay. */
public final class SnapServerEnvelope {
 private final Start specification;
 private final boolean[] seen=new boolean[1331];
 private boolean started,finished;
 private int age=CONTACT-1,count;
 public SnapServerEnvelope(Start s){specification=Objects.requireNonNull(s);}
 public Start begin(){if(started||finished)return null;started=true;return specification;}
 public Batch accept(int tickAge,List<Point> confirmed){
  if(!started||finished||tickAge<=age||tickAge<CONTACT||tickAge>LAST_AGE||confirmed==null||confirmed.isEmpty()||confirmed.size()>MAX_BATCH||count+confirmed.size()>MAX_HITS)return null;
  var packed=new int[confirmed.size()];
  try{
   for(int i=0;i<packed.length;i++){
    var p=confirmed.get(i);if(p==null)return null;var start=specification.origin();
    packed[i]=offset(p.x()-start.x(),p.y()-start.y(),p.z()-start.z());
    if(seen[cell(packed[i])])return null;
    for(int k=0;k<i;k++)if(packed[k]==packed[i])return null;
   }
   var b=new Batch(specification.key(),tickAge,packed);for(int p:packed)seen[cell(p)]=true;
   age=tickAge;count+=packed.length;return b;
  }catch(IllegalArgumentException e){return null;}
 }
 public End finish(int tickAge,boolean cancelled){
  if(finished||!started)return null;int when=Math.clamp(tickAge,0,END_AGE);
  if(!cancelled&&(when<CONTACT||when<age))cancelled=true;
  finished=true;return new End(specification.key(),when,cancelled);
 }
 public int count(){return count;}
}
