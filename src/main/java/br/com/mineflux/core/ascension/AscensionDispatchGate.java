package br.com.mineflux.core.ascension;

/** Game-thread context generation; network thread may only capture the immutable ticket. */
public final class AscensionDispatchGate {
    public record Ticket(Object connection,Object level,Object player) {}
    private volatile Ticket current;
    public void publish(Object c,Object l,Object p,boolean eligible) {
        if(!eligible||c==null||l==null||p==null){current=null;return;}
        Ticket t=current;
        if(t==null||t.connection()!=c||t.level()!=l||t.player()!=p)current=new Ticket(c,l,p);
    }
    public Ticket capture(Object listener){Ticket t=current;return t!=null&&t.connection()==listener?t:null;}
    public boolean isCurrent(Ticket t){return t!=null&&t==current;}
    public void clear(){current=null;}
}
