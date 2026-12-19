package br.com.mineflux.core;

import java.util.*;

public record CardAlbum(Map<String,Integer> copies, Map<String,Integer> levels, List<String> deck,
                        int slots, int packs, long revision, List<String> pending, FluxBuilds builds, List<String> shadows) {
    public static final int PACK_COST=225, MAX_SLOTS=12, MAX_LEVEL=5;
    public static final double SALE_CAP=24, SALE_FULL_PRODUCT=18, CAPACITY_CAP=3;
    public static final CardAlbum EMPTY=new CardAlbum(Map.of(),Map.of(),List.of(),3,1,0,List.of(),FluxBuilds.EMPTY);
    public enum Action { BUY, PACK, OPEN, EQUIP, REMOVE, EVOLVE, SLOT, CHOOSE }
    public record Change(CardAlbum album,long cost,List<String> revealed) {}
    public CardAlbum {
        copies=Map.copyOf(copies); levels=Map.copyOf(levels); deck=List.copyOf(deck);
        pending=List.copyOf(pending);
        builds=builds==null?FluxBuilds.EMPTY:builds;
        shadows=shadows==null?List.of():shadows.stream().filter(id->FluxCard.byId(id)!=null).distinct().limit(22).toList();
    }
    public CardAlbum(Map<String,Integer> copies, Map<String,Integer> levels, List<String> deck,
                     int slots, int packs, long revision, List<String> pending, FluxBuilds builds) {
        this(copies,levels,deck,slots,packs,revision,pending,builds,List.of());
    }
    public CardAlbum(Map<String,Integer> copies, Map<String,Integer> levels, List<String> deck,
                     int slots, int packs, long revision, List<String> pending) {
        this(copies,levels,deck,slots,packs,revision,pending,FluxBuilds.EMPTY);
    }
    public CardAlbum(Map<String,Integer> copies, Map<String,Integer> levels, List<String> deck,
                     int slots, int packs, long revision) {
        this(copies, levels, deck, slots, packs, revision, List.of(), FluxBuilds.EMPTY);
    }

    public int owned(FluxCard c) { return copies.getOrDefault(c.id(),0); }
    public int level(FluxCard c) { return levels.getOrDefault(c.id(),1); }
    public int equipped(FluxCard c) { return Collections.frequency(deck,c.id()); }
    /** Instala uma carta virtual em um espaço do deck sem criar ou consumir cópias. */
    public CardAlbum moveToDeck(String cardId,int target,int maxSlots,long expected) {
        if(expected!=revision||revision==Long.MAX_VALUE||target<0||target>=Math.min(slots,maxSlots))return this;
        FluxCard card=FluxCard.byId(cardId);
        if(card==null||owned(card)<=equipped(card)||deck.size()>Math.min(slots,maxSlots))return this;
        var next=new ArrayList<>(deck);
        if(target<next.size()) {
            if(next.get(target).equals(cardId))return this;
            next.set(target,cardId);
        } else next.add(cardId);
        return new CardAlbum(copies,levels,next,slots,packs,revision+1,pending,builds,shadows);
    }
    /** Troca dois espaços ou retira uma carta; espaços vazios são representados pela lista curta. */
    public CardAlbum moveDeck(int source,int target,long expected) {
        if(expected!=revision||revision==Long.MAX_VALUE||source<0||source>=deck.size()||target< -1)return this;
        var next=new ArrayList<>(deck);
        if(target==-1||target>=next.size()) next.remove(source);
        else if(source!=target) Collections.swap(next,source,target);
        else return this;
        return new CardAlbum(copies,levels,next,slots,packs,revision+1,pending,builds,shadows);
    }
    public CardAlbum quickToggle(String cardId,int maxSlots,long expected) {
        FluxCard card=FluxCard.byId(cardId);
        if(card==null||expected!=revision||revision==Long.MAX_VALUE)return this;
        if(equipped(card)>0)return moveDeck(deck.indexOf(cardId),Integer.MAX_VALUE,expected);
        return moveToDeck(cardId,deck.size(),maxSlots,expected);
    }
    public CardAlbum clearDeck(long expected) {
        if(expected!=revision||revision==Long.MAX_VALUE||deck.isEmpty())return this;
        return new CardAlbum(copies,levels,List.of(),slots,packs,revision+1,pending,builds,shadows);
    }
    public CardAlbum withBuilds(FluxBuilds next) {
        return next == builds ? this : new CardAlbum(copies,levels,deck,slots,packs,revision,pending,next,shadows);
    }
    /** Sorteio apenas após aquisição validada. Repetir compra não apaga Sombra pendente. */
    public CardAlbum reveal(FluxCard card, double roll) {
        if (card==null || roll<0 || roll>=ArcanaAspect.SHADOW_CHANCE || shadows.contains(card.id())) return this;
        var next=new ArrayList<>(shadows); next.add(card.id());
        return new CardAlbum(copies,levels,deck,slots,packs,revision,pending,builds,next);
    }
    public FluxCard nextShadow() { return shadows.isEmpty()?null:FluxCard.byId(shadows.getFirst()); }
    public CardAlbum consumeShadow() {
        if(shadows.isEmpty())return this;
        return new CardAlbum(copies,levels,deck,slots,packs,revision,pending,builds,shadows.subList(1,shadows.size()));
    }
    public CardAlbum withoutBonus(FluxCard card) {
        if(card==null || card==FluxCard.TIME)return this;
        return new CardAlbum(copies,levels,deck.stream().filter(id->!id.equals(card.id())).toList(),slots,packs,revision,pending,builds,shadows);
    }
    public double factor(FluxCard c) {
        double total=1;
        for(int i=0;i<equipped(c);i++) total=Economy.totalMultiplier(total,c.factor(level(c)));
        return total;
    }
    public double sale() {
        double total=1;
        for(var c:FluxCard.values()) if(c.kind==FluxCard.Kind.VENDA) total=Economy.totalMultiplier(total,factor(c));
        // Até 18×, o produto é exato. Depois, cada carta ainda contribui,
        // mas nenhum deck chega cedo demais a um teto idêntico.
        if(total<=SALE_FULL_PRODUCT)return total;
        double margin=SALE_CAP-SALE_FULL_PRODUCT, excess=total-SALE_FULL_PRODUCT;
        return SALE_CAP-margin*margin/(excess+margin);
    }
    public double capacityFactor() {
        return Math.min(CAPACITY_CAP, factor(FluxCard.EXPANSION) * (1 + boundedBonus(FluxCard.OVERLOAD, .15)));
    }
    public long cost(Action action,FluxCard c) {
        return switch(action) {
            case BUY -> c.price(); case PACK -> PACK_COST; case SLOT -> 500L*slots;
            case EVOLVE -> c.price()*level(c); default -> 0;
        };
    }
    public Change change(Action action,FluxCard c,long coins,long expected,java.util.function.IntUnaryOperator random) {
        return change(action,c,coins,expected,random,MAX_SLOTS,FluxCard.RARITIES.length-1);
    }
    public Change change(Action action,FluxCard c,long coins,long expected,java.util.function.IntUnaryOperator random,
                         int availableSlots,int maxRarity) {
        var unchanged=new Change(this,0,List.of());
        long cost = action == Action.OPEN && packs == 0 ? PACK_COST : cost(action,c);
        if(expected!=revision || cost>coins || revision==Long.MAX_VALUE) return unchanged;
        var inventory=new HashMap<>(copies);
        var ranks=new HashMap<>(levels);
        var equipped=new ArrayList<>(deck);
        List<String> choices = pending;
        int space=slots, packages=packs;
        switch(action) {
            case BUY -> { if(c.rarity>maxRarity||owned(c)>=100000) return unchanged; inventory.merge(c.id(),1,Integer::sum); }
            case PACK -> { if(packs>=1000) return unchanged; packages++; }
            case OPEN -> {
                if (!pending.isEmpty()) return unchanged;
                var pool = new ArrayList<>(Arrays.stream(FluxCard.values())
                        .filter(card -> card.rarity <= Math.max(1, maxRarity) && owned(card) < 100000).toList());
                if (pool.size() < 3) return unchanged;
                var drawn = new ArrayList<String>();
                for (int i = 0; i < 3; i++) {
                    FluxCard option = draw(random, pool);
                    drawn.add(option.id());
                    pool.remove(option);
                }
                choices = drawn;
                packages = Math.max(0, packs - 1);
            }
            case CHOOSE -> {
                if (!pending.contains(c.id()) || owned(c) >= 100000) return unchanged;
                inventory.merge(c.id(), 1, Integer::sum);
                if (equipped.size() < Math.min(slots, availableSlots)) equipped.add(c.id());
                choices = List.of();
            }
            case EQUIP -> { if(deck.size()>=Math.min(slots,availableSlots) || equipped(c)>=owned(c)) return unchanged; equipped.add(c.id()); }
            case REMOVE -> { if(!equipped.remove(c.id())) return unchanged; }
            case SLOT -> { if(slots>=Math.min(MAX_SLOTS,availableSlots)) return unchanged; space++; }
            case EVOLVE -> {
                if(level(c)>=MAX_LEVEL || owned(c)<=Math.max(1,equipped(c))) return unchanged;
                inventory.put(c.id(),owned(c)-1); ranks.put(c.id(),level(c)+1);
            }
        }
        return new Change(new CardAlbum(inventory,ranks,equipped,space,packages,revision+1,choices,builds,shadows),cost,choices);
    }

    public double firstOfferChance(FluxCard card, int maxRarity) {
        if (card.rarity > Math.max(1,maxRarity) || owned(card)>=100000) return 0;
        int total=Arrays.stream(FluxCard.values()).filter(c->c.rarity<=Math.max(1,maxRarity)&&owned(c)<100000).mapToInt(FluxCard::weight).sum();
        return total==0 ? 0 : (double)card.weight()/total;
    }
    /** Probability of appearing in any of the three distinct weighted offers.
     *  No pack can be opened if fewer than three eligible cards remain.
     */
    public double offerChance(FluxCard card, int maxRarity) {
        var pool=Arrays.stream(FluxCard.values())
                .filter(c->c.rarity<=Math.max(1,maxRarity)&&owned(c)<100000).toList();
        if(pool.size()<3 || !pool.contains(card)) return 0;
        int total=pool.stream().mapToInt(FluxCard::weight).sum();
        double chance=(double)card.weight()/total;
        for(var first:pool) {
            if(first==card) continue;
            int remaining=total-first.weight();
            double firstProbability=(double)first.weight()/total;
            chance+=firstProbability*card.weight()/remaining;
            for(var second:pool) {
                if(second==card || second==first) continue;
                chance+=firstProbability*((double)second.weight()/remaining)
                        *card.weight()/(remaining-second.weight());
            }
        }
        return Math.min(1,chance);
    }
    public double boundedBonus(FluxCard card, double cap) {
        return Math.min(cap, Math.max(0, factor(card)-1));
    }
    private static FluxCard draw(java.util.function.IntUnaryOperator random, List<FluxCard> available) {
        int weight = available.stream().mapToInt(FluxCard::weight).sum();
        if(weight<=0)throw new IllegalStateException("Nenhuma raridade de carta liberada");
        int roll=random.applyAsInt(weight);
        for(var c:available) if((roll-=c.weight())<0) return c;
        throw new IllegalArgumentException("Sorteio fora do intervalo");
    }

    public double procChance(FluxCard c) {
        double cap=switch(c){case ECHO->.5;case ALCHEMY->.25;case UNSTABLE->.35;default->1;};
        return Math.min(cap,1-1/factor(c));
    }

    public boolean proc(FluxCard c,double roll) { return roll < procChance(c); }

    public void applyDrops(Map<String,Integer> drops,java.util.function.DoubleSupplier random) {
        if(drops.isEmpty()) return;
        boolean echo=proc(FluxCard.ECHO,random.getAsDouble());
        Map<String,Integer> result=new LinkedHashMap<>();
        drops.forEach((id,count)->{
            if(!Economy.PRICES.containsKey(id)) return;
            long quantity=Math.min(Integer.MAX_VALUE,(long)Math.max(0,count)*(echo?2L:1L));
            String target=Economy.PRICES.get(id)<=6 && proc(FluxCard.ALCHEMY,random.getAsDouble())?"minecraft:diamond":id;
            result.merge(target,(int)quantity,(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
        });
        // New effects run once, after legacy collection. No recursive collection events.
        if(equipped(FluxCard.DEATH)>0 && random.getAsDouble()<boundedBonus(FluxCard.DEATH,.25)) {
            String source=result.keySet().stream().filter(id->Economy.PRICES.getOrDefault(id,0L)<12 && result.get(id)>0).findFirst().orElse(null);
            if(source!=null) {
                result.computeIfPresent(source,(id,n)->n==1?null:n-1);
                result.merge("minecraft:raw_gold",1,(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
            }
        }
        if(equipped(FluxCard.FOOL)>0 && random.getAsDouble()<boundedBonus(FluxCard.FOOL,.30)) {
            var options=new ArrayList<>(result.keySet());
            if(!options.isEmpty()) {
                String chosen=options.get(Math.min(options.size()-1,(int)(random.getAsDouble()*options.size())));
                result.computeIfPresent(chosen,(id,n)->n==Integer.MAX_VALUE?n:n+1);
            }
        }
        drops.clear(); drops.putAll(result);
    }
}
