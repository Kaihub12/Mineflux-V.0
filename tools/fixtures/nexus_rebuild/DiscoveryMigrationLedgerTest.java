import br.com.mineflux.core.world.DiscoveryMigrationLedger;
import static br.com.mineflux.core.world.DiscoveryMigrationLedger.*;
import java.io.*;
import java.util.*;
public final class DiscoveryMigrationLedgerTest {
    static int n;static void ok(boolean b){if(!b)throw new AssertionError("ledger "+n);n++;}
    static final UUID ACTOR=UUID.randomUUID(),OTHER=UUID.randomUUID();
    static final String OLD="f".repeat(64);
    static final class Store implements AtomicAccountStore {
        Account a;boolean conflict,crashBefore,crashAfter;int writes;
        Store(Account a){this.a=a;}
        public Account load(UUID player)throws IOException {if(!ACTOR.equals(player))throw new IOException("identity");return a;}
        public boolean compareAndSet(UUID p,Account old,Account next)throws IOException {
            if(!ACTOR.equals(p)||!old.equals(a)||conflict)return false;
            if(crashBefore)throw new IOException("simulated failure before commit");
            a=next;writes++;
            if(crashAfter)throw new IOException("simulated failure after durable commit");
            return true;
        }
    }
    public static void main(String[] args)throws Exception{
        for(int mask=0;mask<16;mask++){
            var src=legacy(OLD,Map.of(ACTOR,mask,OTHER,15));ok(src.ready());
            long expected=0;
            var q=new Store(new Account(ACTOR,32000,0,""));
            for(int id=0;id<4;id++){
                boolean old=(mask&(1<<id))!=0;
                long before=q.a.coins();var result=transact(src,ACTOR,id,q);
                ok((result.outcome()==Outcome.GRANTED)==!old);
                expected+=old?0:reward(id);
                ok(q.a.coins()==before+(old?0:reward(id)));
                ok(q.a.sourceDigest().equals(src.digest())&&(q.a.claimedMask()&(1<<id))!=0);
                int writes=q.writes;
                for(int replay=0;replay<3;replay++)ok(transact(src,ACTOR,id,q).outcome()==Outcome.ALREADY);
                ok(q.writes==writes&&q.a.coins()==before+(old?0:reward(id)));
            }
            ok(q.a.coins()==32000+expected&&q.a.claimedMask()==15);
            for(int existing=0;existing<16;existing++)for(int id=0;id<4;id++){
                var account=new Account(ACTOR,100,existing,src.digest());
                var result=preview(src,ACTOR,account,id);
                boolean known=((existing|mask)&(1<<id))!=0;
                ok(result.next().coins()==100+(known?0:reward(id)));
                ok(result.next().claimedMask()==(existing|mask|(1<<id)));
            }
        }
        var s=legacy(OLD,Map.of(ACTOR,1));
        ok(!legacy("bad",Map.of()).ready()&&!legacy(OLD,Map.of(ACTOR,16)).ready()&&!legacy(OLD,Map.of(ACTOR,-1)).ready());
        var q=new Store(new Account(ACTOR,5,0,""));
        ok(transact(hold(),ACTOR,2,q).outcome()==Outcome.HOLD&&q.writes==0);
        ok(transact(s,ACTOR,-1,q).outcome()==Outcome.INVALID&&q.writes==0);
        ok(preview(s,OTHER,q.a,2).outcome()==Outcome.INVALID);
        q.conflict=true;ok(transact(s,ACTOR,2,q).outcome()==Outcome.CONFLICT&&q.writes==0);
        q.conflict=false;q.crashBefore=true;
        try{transact(s,ACTOR,2,q);throw new AssertionError("no crash");}catch(IOException expected){}
        ok(q.a.coins()==5&&q.writes==0);
        q.crashBefore=false;q.crashAfter=true;
        try{transact(s,ACTOR,2,q);throw new AssertionError("no crash");}catch(IOException expected){}
        ok(q.a.coins()==5+reward(2)&&q.writes==1);
        q.crashAfter=false;ok(transact(s,ACTOR,2,q).outcome()==Outcome.ALREADY&&q.writes==1);
        ok(transact(fresh(),ACTOR,3,q).outcome()==Outcome.HOLD&&q.writes==1);
        ok(transact(legacy(OLD,Map.of()),ACTOR,3,q).outcome()==Outcome.HOLD&&q.writes==1);
        var max=new Store(new Account(ACTOR,Long.MAX_VALUE-1,0,""));
        var r=transact(fresh(),ACTOR,0,max);
        ok(r.outcome()==Outcome.GRANTED&&r.granted()==1&&max.a.coins()==Long.MAX_VALUE);
        ok(transact(fresh(),ACTOR,0,max).outcome()==Outcome.ALREADY&&max.a.coins()==Long.MAX_VALUE);
        var copy=new LinkedHashMap<UUID,Integer>();copy.put(ACTOR,1);copy.put(OTHER,2);
        var source=legacy(OLD,copy);copy.put(ACTOR,15);ok(source.masks().get(ACTOR)==1);
        ok(legacy(OLD,Map.of(OTHER,2,ACTOR,1)).digest().equals(source.digest()));
        ok(!legacy("e".repeat(64),source.masks()).digest().equals(source.digest()));
        System.out.println("DISCOVERY_LEDGER_PASS "+n+" claim/import/replay/atomic-crash checks");
    }
}
