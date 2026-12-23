package br.com.mineflux.core;

import java.util.*;
import static br.com.mineflux.core.Infinity.*;

/** 0.50 prototype: server-side, finite sessions. Never accepts a client position or loot packet.
 * A World adapter must consult live authority before performing any action. Returning false from
 * a transaction (unsafe destination, consumed source, bag full) does not grant its reward. */
public final class SynergyEncounter {
    public enum Art {
        COLLAPSE(POWER|SPACE,100), PARADOX(REALITY|TIME,140), LEGION(SOUL|MIND,160), RUPTURE(POWER|SPACE|REALITY,120);
        public final int mask,lifetime;
        Art(int mask,int lifetime){this.mask=mask;this.lifetime=lifetime;}
        public int once(){return mask&(SPACE|TIME);}
        public int cooldown(){return Infinity.cooldown(mask);}
        public static Optional<Art> from(int mask){return Arrays.stream(values()).filter(a->a.mask==mask).findFirst();}
    }
    public record P(int x,int y,int z){
        public double d2(P p){double a=(double)x-p.x,b=(double)y-p.y,c=(double)z-p.z;return a*a+b*b+c*c;}
        public P at(int dx,int dy,int dz){return new P(Math.addExact(x,dx),Math.addExact(y,dy),Math.addExact(z,dz));}
    }
    public record Owner(UUID player,String round,int roomX,int cycle){
        public Owner{Objects.requireNonNull(player);if(round==null||round.isBlank())throw new IllegalArgumentException("round");}
    }
    public enum Mark{SELECTED,DESTINATION,ANCHORED,READY,COMMITTED,CHARGED,ENDED}
    /** No write operates on a generic level; every operation receives the bound owner/round/cycle.
     * No opaque callback is allowed to recursively call the same session. resolve() consumes no drops. */
    public interface World{
        boolean live(Owner owner);
        boolean duo(Owner left,Owner right); // actual pair membership, both live in their individual rounds
        P feet(Owner owner);
        boolean landing(Owner owner,P feet);
        String exposedOre(Owner owner,P block); // null if not exposed or not an eligible native ore
        boolean ordinary(Owner owner,P block); // natural eligible non-ore, no source under a player
        boolean fracture(Owner owner,P block); // normal derived mining path; revalidate bag, owner and support
        boolean travel(Owner owner,P feet); // revalidate before teleport; never starts/closes a round
        boolean energy(Owner owner); // bounded recharge of real tool/card; no items or XP
        void signal(Owner owner,P position,Mark mark);
    }
    private final Art art;
    private final Owner owner,peer;
    private final long born,expires;
    private final P origin,first;
    private final Map<Owner,Long> sequences=new HashMap<>();
    private final ArrayDeque<P> seam=new ArrayDeque<>();
    private final Set<P> visited=new HashSet<>();
    private Owner miner;
    private P mark; private String lastOre="",wantedOre="";
    private int pulses=3,budget; private long nextTick,bonusUntil;
    private boolean crossed,committed,extracted,done;
    private SynergyEncounter(Art art,Owner owner,Owner peer,long tick,P origin,P first){
        this.art=art;this.owner=owner;this.peer=peer;born=tick;expires=Math.addExact(tick,art.lifetime);
        this.origin=origin;this.first=first;miner=peer;mark=first;
    }
    public static boolean prepared(Art art,int mask,int spent,int[] manual){
        if(art==null||manual==null||manual.length<6||art.mask!=mask||!Infinity.valid(mask,manual)||(art.once()&spent)!=0)return false;
        for(int i=0;i<6;i++)if((mask&(1<<i))!=0 && Infinity.rank(manual[i])<GemMastery.MIN_RANK)return false;
        return true;
    }
    /** `selection` and `spent` are read server-side. `target` is from a server raycast.
     * Caller owns shared cooldown & one-use flags: spend once, ONLY on nonempty result. Distance
     * is checked twice on teleports: here at selection, later immediately before travel. */
    public static Optional<SynergyEncounter> open(World w,Owner owner,Owner optionalPeer,int selection,
            int spent,int[] manual,long tick,P target,boolean cooldownReady){
        var a=Art.from(selection).orElse(null);
        if(!cooldownReady||!prepared(a,selection,spent,manual)||!w.live(owner))return Optional.empty();
        P origin=w.feet(owner);Owner peer=owner;
        switch(a){
            case PARADOX -> {if(!w.landing(owner,origin))return Optional.empty();}
            case RUPTURE -> {if(target==null||origin.d2(target)<4||origin.d2(target)>81
                    ||!w.landing(owner,origin)||!w.landing(owner,target))return Optional.empty();}
            case COLLAPSE,LEGION -> {if(target==null||origin.d2(target)>36||!GemMastery.ore(w.exposedOre(owner,target)))return Optional.empty();}
        }
        if(a==Art.LEGION && optionalPeer!=null && !optionalPeer.equals(owner)){
            if(!w.live(optionalPeer)||!w.duo(owner,optionalPeer)||optionalPeer.roomX!=owner.roomX
                    ||optionalPeer.cycle!=owner.cycle||origin.d2(w.feet(optionalPeer))>36)return Optional.empty();
            peer=optionalPeer;
        }
        var s=new SynergyEncounter(a,owner,peer,tick,origin,target);
        s.budget=a==Art.PARADOX?1:2;
        if(a==Art.LEGION)s.wantedOre=w.exposedOre(owner,target);
        P where=a==Art.PARADOX?origin:target;
        w.signal(owner,where,Mark.SELECTED);
        if(a==Art.LEGION&&!owner.equals(peer))w.signal(peer,where,Mark.SELECTED);
        return Optional.of(s);
    }
    public Art art(){return art;}
    public boolean ended(){return done;}
    public boolean openAt(World w,long now){
        if(done||now<born||now>=expires||!w.live(owner)){done=true;seam.clear();return false;}
        if(!peer.equals(owner)&&(!w.live(peer)||!w.duo(owner,peer)||w.feet(owner).d2(w.feet(peer))>64)){done=true;return false;}
        return true;
    }
    /** Call ONLY after an accepted, manual ore extraction. seq is issued by server, not by client. */
    public void accepted(World w,long now,Owner who,long seq,P mined,String ore,int accepted){
        if(!openAt(w,now)||(!who.equals(owner)&&!who.equals(peer))||accepted<=0||!GemMastery.ore(ore)
                ||w.feet(who).d2(mined)>64||seq<=sequences.getOrDefault(who,-1L))return;
        sequences.put(who,seq);
        switch(art){
            case COLLAPSE -> {
                if(committed||!who.equals(owner)||!GemMastery.ore(w.exposedOre(owner,first)))return;
                if(mined.y!=first.y)return;
                long ax=(long)mined.x-first.x,az=(long)mined.z-first.z;
                if((ax==0)==(az==0)||Math.abs(ax)+Math.abs(az)<2||Math.abs(ax)+Math.abs(az)>6)return;
                // Work inward from the confirmed manual hit. Stop at the first ore/void/protected cell.
                for(int i=1;i<Math.abs(ax)+Math.abs(az);i++){
                    var between=mined.at(-Long.signum(ax)*i,0,-Long.signum(az)*i);
                    if(!w.ordinary(owner,between))break;
                    seam.addLast(between);
                }
                if(!seam.isEmpty()){committed=true;nextTick=now;w.signal(owner,first,Mark.COMMITTED);}
            }
            case PARADOX -> {
                if(who.equals(owner)&&!extracted&&origin.d2(w.feet(owner))>=4&&origin.d2(w.feet(owner))<=144){
                    extracted=true;w.signal(owner,origin,Mark.READY);
                }
            }
            case LEGION -> {
                if(!who.equals(miner)||!mined.equals(mark)||!ore.equals(wantedOre)||!visited.add(mined))return;
                Owner receiver=miner.equals(owner)?peer:owner;
                if(w.energy(receiver))w.signal(receiver,mined,Mark.CHARGED);
                if(--pulses<=0){done=true;return;}
                miner=receiver;lastOre=ore;mark=null;
                // The new miner physically points at a different exposed ore; no full-chunk scanning.
                w.signal(miner,mined,Mark.READY);
            }
            case RUPTURE -> {
                if(crossed&&!committed&&who.equals(owner)&&first.d2(mined)<=25){
                    commitRift(w,now,mined);
                }
            }
        }
    }
    private void commitRift(World w,long now,P ore){
        if(committed)return;
        committed=true;nextTick=now;
        // A short fault opens away from the landing, but only after the irreversible choice to mine.
        // Solid natural gangue only. No tunnels through protected blocks or through pre-existing air.
        long dx=(long)ore.x-first.x,dz=(long)ore.z-first.z;
        int x=Math.abs(dx)>=Math.abs(dz)?Long.signum(dx):0;
        int z=Math.abs(dz)>Math.abs(dx)?Long.signum(dz):0;
        if(x!=0||z!=0)for(int i=1;i<=2;i++){
            var p=ore.at(x*i,0,z*i);
            if(!w.ordinary(owner,p))break;
            seam.addLast(p);
        }
        w.signal(owner,first,Mark.COMMITTED);
    }
    /** A second deliberate use, never triggered just by passing a location. */
    public boolean choose(World w,long now,Owner who,P target){
        if(!openAt(w,now))return false;
        switch(art){
            case COLLAPSE -> {return false;}
            case LEGION -> {
                if(target==null||!who.equals(miner)||visited.contains(target)||w.feet(who).d2(target)>25)return false;
                if(mark!=null && wantedOre.equals(w.exposedOre(who,mark)))return false;
                String ore=w.exposedOre(who,target);if(!GemMastery.ore(ore)||Objects.equals(ore,lastOre))return false;
                mark=target;wantedOre=ore;w.signal(miner,mark,Mark.SELECTED);return true;
            }
            case PARADOX -> {
                if(!who.equals(owner)||!extracted||crossed||origin.d2(w.feet(owner))<4
                        ||origin.d2(w.feet(owner))>144||!w.landing(owner,origin)||!w.travel(owner,origin))return false;
                crossed=true;bonusUntil=Math.min(expires,now+60);w.signal(owner,origin,Mark.ANCHORED);return true;
            }
            case RUPTURE -> {
                if(!who.equals(owner)||committed)return false;
                P to=crossed?origin:first;
                if(now-born>100||w.feet(owner).d2(to)>81||!w.landing(owner,to)||!w.travel(owner,to))return false;
                if(crossed){done=true;w.signal(owner,origin,Mark.ENDED);return true;}
                crossed=true;bonusUntil=expires;w.signal(owner,first,Mark.DESTINATION);return true;
            }
        }
        return false;
    }
    public void tick(World w,long now){
        if(!openAt(w,now)||(art!=Art.COLLAPSE&&art!=Art.RUPTURE)||!committed||now<nextTick||seam.isEmpty())return;
        P p=seam.pollFirst();
        if(w.feet(owner).d2(p)>81||!w.ordinary(owner,p)||!w.fracture(owner,p))seam.clear();
        nextTick=now+2;
        if(seam.isEmpty()&&(art==Art.COLLAPSE||budget==0))done=true;
    }
    /** One synchronous, fail-closed transaction. `ordinary` is the final post-modifier drop lot (fresh manual ore
     * only). Writer must accept the returned lot in full via normal MiningRound.collect or decline; on refusal
     * no charge is spent. It must not call back into the session. No access to old backpack contents is needed. */
    public boolean refine(World w,long now,Owner who,long seq,P pos,String sourceOre,Map<String,Integer> ordinary,
            int free,int mine,Map<String,Long> prices,java.util.function.Predicate<Map<String,Integer>> write){
        if(!openAt(w,now)||!who.equals(owner)||!crossed||now>=bonusUntil||budget==0||!GemMastery.ore(sourceOre)
                ||w.feet(owner).d2(pos)>36||seq<=sequences.getOrDefault(owner,-1L)
                ||(art!=Art.PARADOX&&art!=Art.RUPTURE))return false;
        if(art==Art.RUPTURE && (first.d2(pos)>25||visited.contains(pos)||sourceOre.equals(lastOre)))return false;
        var refined=GemMastery.refine(ordinary,free,GemMastery.product(mine),prices);
        if(refined==null||!write.test(Map.copyOf(refined)))return false;
        sequences.put(owner,seq);budget--;
        if(art==Art.RUPTURE){commitRift(w,now,pos);visited.add(pos);lastOre=sourceOre;}
        w.signal(owner,pos,Mark.COMMITTED);if(budget==0&&seam.isEmpty())done=true;
        return true;
    }
}
