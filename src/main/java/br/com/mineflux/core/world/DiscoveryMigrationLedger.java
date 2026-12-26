package br.com.mineflux.core.world;

import br.com.mineflux.core.Economy;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/**
 * A verified copy of historical four-bit discovery ownership plus a pure per-account
 * transaction. The profile store adapter MUST persist coins + claimed mask + source
 * fingerprint in the same atomic profile write. Never call old HiddenNexusData.claim
 * together with this protocol; that is a separate, non-atomic write.
 */
public final class DiscoveryMigrationLedger {
    public static final int ALL=15, MAX_ACCOUNTS=100_000;
    private static final long[] REWARDS={2500,5000,7500,15000};
    public enum SourceKind { VERIFIED_FRESH,VERIFIED_LEGACY,HOLD }
    public enum Outcome { GRANTED,ALREADY,MIGRATED_ONLY,HOLD,CONFLICT,INVALID }
    public record Source(SourceKind kind,String oldFileHash,Map<UUID,Integer> masks,String digest){
        public Source{
            Objects.requireNonNull(kind);Objects.requireNonNull(oldFileHash);Objects.requireNonNull(masks);Objects.requireNonNull(digest);
            if(masks.size()>MAX_ACCOUNTS)throw new IllegalArgumentException("ledger budget");
            for(var e:masks.entrySet()){
                if(e.getKey()==null||e.getValue()==null||!mask(e.getValue()))throw new IllegalArgumentException("unknown claim flags");
            }
            masks=Map.copyOf(masks);
            if(kind==SourceKind.HOLD){
                if(!oldFileHash.isEmpty()||!masks.isEmpty()||!digest.isEmpty())throw new IllegalArgumentException("held source");
            }else{
                if(kind==SourceKind.VERIFIED_FRESH&&(!oldFileHash.isEmpty()||!masks.isEmpty())||
                   kind==SourceKind.VERIFIED_LEGACY&&!NexusWorldContract.digest(oldFileHash))
                    throw new IllegalArgumentException("source identity");
                if(!fingerprint(kind,oldFileHash,masks).equals(digest))throw new IllegalArgumentException("ledger fingerprint");
            }
        }
        public boolean ready(){return kind!=SourceKind.HOLD;}
    }
    public record Account(UUID owner,long coins,int claimedMask,String sourceDigest){
        public Account{
            if(owner==null||coins<0||!mask(claimedMask)||sourceDigest==null||(!sourceDigest.isEmpty()&&!NexusWorldContract.digest(sourceDigest))
                    ||sourceDigest.isEmpty()&&claimedMask!=0)throw new IllegalArgumentException("account claim state");
        }
    }
    public record Result(Outcome outcome,Account current,Account next,long granted){
        public Result{
            Objects.requireNonNull(outcome);Objects.requireNonNull(current);Objects.requireNonNull(next);
            if(!current.owner.equals(next.owner)||granted<0||outcome!=Outcome.GRANTED&&granted!=0
                    ||outcome==Outcome.GRANTED&&next.coins-current.coins!=granted
                    ||outcome!=Outcome.GRANTED&&next.coins!=current.coins)
                throw new IllegalArgumentException("grant result");
        }
        public boolean writes(){return !current.equals(next);}
    }
    /** Adapter contract: server thread/authoritative identity, no partial writes, no separate balance transaction.
     * CAS must compare the authoritative full account/profile snapshot to prevent overwriting other changes.
     * I/O error or unknown stored data must propagate; never synthesize an empty account.
     */
    public interface AtomicAccountStore {
        Account load(UUID player) throws java.io.IOException;
        boolean compareAndSet(UUID player,Account expected,Account replacement) throws java.io.IOException;
    }
    public static Source fresh(){
        return new Source(SourceKind.VERIFIED_FRESH,"",Map.of(),fingerprint(SourceKind.VERIFIED_FRESH,"",Map.of()));
    }
    /** oldFileHash is the hash of the independently verified historical ledger file/backup.
     * Old loader must reject absent ambiguous, malformed/oversized or unsupported fields.
     */
    public static Source legacy(String oldFileHash,Map<UUID,Integer> masks){
        if(!NexusWorldContract.digest(oldFileHash)||masks==null||masks.size()>MAX_ACCOUNTS)return hold();
        try{return new Source(SourceKind.VERIFIED_LEGACY,oldFileHash,masks,fingerprint(SourceKind.VERIFIED_LEGACY,oldFileHash,masks));}
        catch(IllegalArgumentException|NullPointerException e){return hold();}
    }
    public static Source hold(){return new Source(SourceKind.HOLD,"",Map.of(),"");}
    private static String fingerprint(SourceKind kind,String actual,Map<UUID,Integer> masks){
        try{
            var h=MessageDigest.getInstance("SHA-256");
            h.update(("mineflux-discovery-import-v1\n"+kind.name()+"\n"+actual+"\n").getBytes(StandardCharsets.US_ASCII));
            for(var e:new TreeMap<>(masks).entrySet()){
                if(!mask(e.getValue()))throw new IllegalArgumentException("claim flags");
                h.update((e.getKey().toString()+"="+e.getValue()+"\n").getBytes(StandardCharsets.US_ASCII));
            }
            return HexFormat.of().formatHex(h.digest());
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private static boolean mask(int m){return m>=0&&(m&~ALL)==0;}
    public static long reward(int id){if(id<0||id>=REWARDS.length)throw new IllegalArgumentException("discovery");return REWARDS[id];}
    public static Result preview(Source source,UUID actor,Account current,int discovery){
        if(source==null||actor==null||current==null)throw new IllegalArgumentException("missing trusted context");
        if(!actor.equals(current.owner)||discovery<0||discovery>=4)return unchanged(Outcome.INVALID,current);
        if(!source.ready()||!current.sourceDigest.isEmpty()&&!current.sourceDigest.equals(source.digest))
            return unchanged(Outcome.HOLD,current);
        int old=source.masks.getOrDefault(actor,0)|current.claimedMask;
        int bit=1<<discovery;
        if((old&bit)!=0){
            var merged=new Account(actor,current.coins,old,source.digest);
            return new Result(merged.equals(current)?Outcome.ALREADY:Outcome.MIGRATED_ONLY,current,merged,0);
        }
        // Atomic replacement has BOTH grant and claim marker; replay reads the set bit.
        long amount=reward(discovery),balance=Economy.saturatedAdd(current.coins,amount);
        var updated=new Account(actor,balance,old|bit,source.digest);
        return new Result(Outcome.GRANTED,current,updated,balance-current.coins);
    }
    private static Result unchanged(Outcome outcome,Account current){return new Result(outcome,current,current,0);}
    public static Result transact(Source source,UUID actor,int discovery,AtomicAccountStore store)throws java.io.IOException{
        Objects.requireNonNull(store);Objects.requireNonNull(actor);
        Account before=Objects.requireNonNull(store.load(actor));
        var candidate=preview(source,actor,before,discovery);
        if(!candidate.writes())return candidate;
        if(!store.compareAndSet(actor,before,candidate.next))return unchanged(Outcome.CONFLICT,before);
        // Only report a grant after successful durable same-profile replacement.
        return candidate;
    }
    private DiscoveryMigrationLedger(){}
}
