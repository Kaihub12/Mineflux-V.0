package br.com.mineflux.hub;
import java.util.function.BooleanSupplier;

/** Process-local linearization point. No persistent state, reset, expiry or auto-resume. */
final class MaintenanceLatch<S> {
    // One dedicated process, ever. No server/actor map or retained credentials.
    private volatile boolean admitted;
    private volatile S frozen;
    private int writers;
    boolean admit(S server){
        if(frozen==server)return false;
        if(admitted)return frozen!=server; // re-read owner if another instance admitted after a freeze
        synchronized(this){
            if(frozen==server)return false;
            admitted=true;return true;
        }
    }
    boolean allows(S server){return frozen!=server;}
    boolean mayEverArm(){return !admitted&&frozen==null;}
    synchronized boolean beginWrite(S server){
        if(frozen==server)return false;
        writers++;return true;
    }
    synchronized void endWrite(){
        if(writers<=0)throw new IllegalStateException("unbalanced maintenance write");
        writers--;
    }
    synchronized boolean freeze(S server,BooleanSupplier idle){
        if(server==null||frozen!=null||admitted||writers!=0||!idle.getAsBoolean())return false;
        // An idle callback is expected to be pure. Do not accept reentrant admission either.
        if(admitted||frozen!=null||writers!=0)return false;
        frozen=server;return true;
    }
}
