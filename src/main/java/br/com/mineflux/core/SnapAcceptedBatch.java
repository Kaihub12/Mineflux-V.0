package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A transient observer of ONE synchronous Estalo mining call. Pure core, not a replacement
 * for eligibility, block events or collection. Runtime creates a scope from the actual server
 * actor, mine level instance, round, and cast serial; never use values from a client request.
 * A positive derived MiningResultEvent AND a successful destroyBlock return are necessary.
 */
public final class SnapAcceptedBatch {
    public static final int MAX_CANDIDATES=6; // matches existing InfinityService.advance
    public record Scope(UUID actor, String round, Object levelIdentity, long castSerial) {
        public Scope {
            Objects.requireNonNull(actor,"actor");
            Objects.requireNonNull(round,"round");
            Objects.requireNonNull(levelIdentity,"levelIdentity");
            if(round.isEmpty() || round.length()>36 || castSerial<0)throw new IllegalArgumentException("scope");
        }
        public boolean matches(Scope other) {
            return other!=null && actor.equals(other.actor) && round.equals(other.round)
                    && levelIdentity==other.levelIdentity && castSerial==other.castSerial;
        }
    }
    private final Scope scope;
    private final long[] candidates;
    private int collected, destroyed;
    private boolean sealed;

    /** Invalid/duplicate batch should disable its cosmetic observer, not change gameplay. */
    public SnapAcceptedBatch(Scope scope, List<Long> positions) {
        this.scope=Objects.requireNonNull(scope);
        Objects.requireNonNull(positions);
        if(positions.size()>MAX_CANDIDATES || new HashSet<>(positions).size()!=positions.size())
            throw new IllegalArgumentException("batch");
        candidates=new long[positions.size()];
        for(int i=0;i<candidates.length;i++)candidates[i]=positions.get(i);
    }
    private int bit(Scope receipt,long pos) {
        if(sealed || !scope.matches(receipt))return 0;
        for(int i=0;i<candidates.length;i++)if(candidates[i]==pos)return 1<<i;
        return 0;
    }
    /** Feed only the synchronous event posted inside MineEvents' accepted>0 branch. */
    public void collection(Scope receipt,long pos,boolean derived,int accepted) {
        if(derived && accepted>0)collected|=bit(receipt,pos);
    }
    /** Invoke only from GearMining.breakActive's confirmed consumer (destroyBlock==true). */
    public void removal(Scope receipt,long pos) { destroyed|=bit(receipt,pos); }
    /** Abort loses VISUALS only. No rollback, resource restoration or compensating payout. */
    public void abort(){sealed=true;collected=destroyed=0;}
    /** Call once after synchronous call returns; later callbacks cannot produce extra receipts. */
    public List<Long> seal(Scope receipt) {
        if(sealed)return List.of();
        if(!scope.matches(receipt)){abort();return List.of();}
        sealed=true;
        var result=new ArrayList<Long>(candidates.length);
        int proven=collected & destroyed;
        for(int i=0;i<candidates.length;i++)if((proven&(1<<i))!=0)result.add(candidates[i]);
        collected=destroyed=0;
        return List.copyOf(result);
    }
}
