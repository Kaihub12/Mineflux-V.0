package br.com.mineflux.core;

import java.util.*;

/** Laboratório transitório: não usa Profile, inventário, mundo, recibos reais nem rede.
 * Atributos/recarga são os do núcleo; a face 2D aproxima os alvos de mineração 3D. */
public final class TrainingSession {
    public static final int WIDTH=7,HEIGHT=5,COUNT=WIDTH*HEIGHT;
    public static final List<FluxCard> CARDS=Arrays.stream(FluxCard.values()).sorted(Comparator.comparingInt(FluxCard::arcanaNumber)).toList();
    public enum Ore {
        IRON("minecraft:raw_iron"), COPPER("minecraft:raw_copper"), GOLD("minecraft:raw_gold"), AMETHYST("minecraft:amethyst_shard");
        public final String id;Ore(String id){this.id=id;}
    }
    private final Gear gear;
    private final MiningAttributes attributes;
    private final ActivePowers powers;
    private final Ore[] board=new Ore[COUNT];
    private final Random random;
    private long tick,base;
    private int mined,activations,bonusSeconds;
    private final Map<String,Integer> drops=new LinkedHashMap<>();
    public TrainingSession(Gear gear,int level,List<FluxCard> cards,long seed){
        this.gear=Objects.requireNonNull(gear);
        if(cards.size()>3)throw new IllegalArgumentException("Até três cartas");
        var copies=new HashMap<String,Integer>();var levels=new HashMap<String,Integer>();var deck=new ArrayList<String>();
        for(var c:cards){copies.merge(c.id(),1,Integer::sum);levels.put(c.id(),1);deck.add(c.id());}
        var album=new CardAlbum(copies,levels,deck,3,0,0);
        attributes=new MiningAttributes(gear,Math.clamp(level,1,Gear.MAX_LEVEL),ProgressionData.EMPTY,album,null);
        powers=new ActivePowers(attributes);
        random=new Random(seed);
        refill();
    }
    public MiningAttributes attributes(){return attributes;}
    public Ore ore(int i){return i>=0&&i<COUNT?board[i]:null;}
    public int mined(){return mined;}
    public int activations(){return activations;}
    public int energy(){return powers.energy();}
    public long base(){return base;}
    public Map<String,Integer> drops(){return Map.copyOf(drops);}
    public long estimate(){return Economy.payout(base,Economy.totalMultiplier(gear.stats(attributes.gearLevel()).payout(),attributes.deck().sale()));}
    public ActivePower power(ActivePowers.Slot slot){return powers.power(slot);}
    public ActivePowers.Readiness readiness(ActivePowers.Slot slot){return powers.readiness(slot,tick,tick*50);}
    public int cost(ActivePowers.Slot slot){return powers.cost(power(slot),tick*50);}
    public long cooldown(ActivePowers.Slot slot){return Math.max(0,(powers.readyAt(slot)-tick+19)/20);}
    public int bonusSeconds(){return bonusSeconds;}
    public CosmicSacrifice.Phase cosmicPhase(){return powers.cosmic.phase();}
    public boolean blocked(){return powers.cosmic.blocked(tick*50);}
    public void advance(){if(tick<Long.MAX_VALUE/100){tick++;bonusSeconds+=(int)(powers.cosmic.advance(tick*50)/1000);}}
    public boolean cycleCard(){return powers.cycleCard();}
    public void refill(){
        for(int i=0;i<COUNT;i++)board[i]=Ore.values()[random.nextInt(Ore.values().length)];
    }
    private boolean eligible(int i){return ore(i)!=null;}
    private int index(MiningPattern.Point p){return p.x()<0||p.x()>=WIDTH||p.y()<0||p.y()>=HEIGHT||p.z()!=0?-1:p.y()*WIDTH+p.x();}
    private MiningPattern.Point point(int i){return new MiningPattern.Point(i%WIDTH,i/WIDTH,0);}
    private int remove(Collection<Integer> indices){
        int n=0;for(int i:indices){if(!eligible(i))continue;var ore=board[i];board[i]=null;n++;mined++;
            int count=gear.bonusCount(1,attributes.gearLevel(),random.nextDouble());
            count=CosmicSacrifice.scale(Math.max(1,(int)Math.round(count*powers.boon.yield(tick*50))),powers.cosmic.yieldFactor(tick*50),random.nextDouble());
            var sample=new LinkedHashMap<String,Integer>();sample.put(ore.id,count);
            powers.boon.applyDrops(sample,tick*50,random::nextDouble);
            for(var e:sample.entrySet()){drops.merge(e.getKey(),e.getValue(),Integer::sum);base=Economy.saturatedAdd(base,Economy.saturatedMultiply(Economy.PRICES.getOrDefault(e.getKey(),0L),e.getValue()));}
            powers.recharge(tick*50);
        }return n;
    }
    public int mine(int i){
        if(blocked()||!eligible(i))return 0;
        var set=new LinkedHashSet<Integer>();set.add(i);var center=point(i);
        if(attributes.area()>0)MiningPattern.toolArea(center,MiningPattern.Axis.Z,MiningPattern.Axis.X,attributes.area(),
                attributes.wideOnly(),p->eligible(index(p))).forEach(p->set.add(index(p)));
        if(attributes.chain()>0)MiningPattern.chain(center,attributes.chain(),p->eligible(index(p))&&ore(index(p))==ore(i)).forEach(p->set.add(index(p)));
        return remove(set);
    }
    public int activate(ActivePowers.Slot slot,int i){
        var p=power(slot);long now=tick*50;
        if(blocked()||readiness(slot)!=ActivePowers.Readiness.READY)return 0;
        if(ArcanaBoon.supports(p)){
            if(!powers.boon.canStart(p,now)||!powers.spend(slot,tick,now))return 0;
            powers.boon.start(p,now);if(p==ActivePower.AWAKENING)bonusSeconds+=25;activations++;return 1;
        }
        if(p==ActivePower.COSMIC_SACRIFICE){if(powers.boon.active(now)||powers.cosmic.phase()!=CosmicSacrifice.Phase.READY||!powers.spend(slot,tick,now))return 0;powers.cosmic.start(now,random.nextDouble());activations++;return 1;}
        if(!eligible(i))return 0;
        var set=new LinkedHashSet<Integer>();set.add(i);var center=point(i);
        switch(p){
            case STRIKE,PLASMA_BORE -> {int depth=p==ActivePower.STRIKE?2:4;for(int d=1;d<depth;d++){int j=index(new MiningPattern.Point(center.x(),center.y()+d,0));if(!eligible(j))break;set.add(j);}}
            case VOLCANIC_WAVE,FRACTURE -> MiningPattern.area(center,MiningPattern.Axis.Z,p==ActivePower.FRACTURE?2:gear.stats(attributes.gearLevel()).radius(),v->eligible(index(v))).forEach(v->set.add(index(v)));
            case ABYSSAL_CHAIN,DOMINO -> MiningPattern.chain(center,p==ActivePower.DOMINO?4:gear.stats(attributes.gearLevel()).chainLimit(),v->eligible(index(v))&&ore(index(v))==ore(i)).forEach(v->set.add(index(v)));
            case GEODE_BURST,UNSTABLE,QUANTUM_PULSE,SINGULARITY -> {int radius=p==ActivePower.GEODE_BURST||p==ActivePower.UNSTABLE?1:2,limit=p==ActivePower.GEODE_BURST?4:p==ActivePower.QUANTUM_PULSE?8:p==ActivePower.SINGULARITY?6:5;
                java.util.stream.IntStream.range(0,COUNT).filter(j->eligible(j)&&Math.abs(j%WIDTH-center.x())+Math.abs(j/WIDTH-center.y())<=radius).boxed().sorted(Comparator.comparingInt(j->Math.abs(j%WIDTH-center.x())+Math.abs(j/WIDTH-center.y()))).limit(limit).forEach(set::add);}
            default -> {return 0;}
        }
        if(!powers.spend(slot,tick,now))return 0;
        activations++;return remove(set);
    }
}
