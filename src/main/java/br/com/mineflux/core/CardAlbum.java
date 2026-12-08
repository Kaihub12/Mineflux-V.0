package br.com.mineflux.core;

import java.util.*;

public record CardAlbum(Map<String,Integer> copies, Map<String,Integer> levels, List<String> deck,
                        int slots, int packs, long revision) {
    public static final int PACK_COST=225, MAX_SLOTS=12, MAX_LEVEL=5;
    public static final CardAlbum EMPTY=new CardAlbum(Map.of(),Map.of(),List.of(),3,1,0);
    public enum Action { BUY, PACK, OPEN, EQUIP, REMOVE, EVOLVE, SLOT }
    public record Change(CardAlbum album,long cost,List<String> revealed) {}
    public CardAlbum {
        copies=Map.copyOf(copies); levels=Map.copyOf(levels); deck=List.copyOf(deck);
    }
    public int owned(FluxCard c) { return copies.getOrDefault(c.id(),0); }
    public int level(FluxCard c) { return levels.getOrDefault(c.id(),1); }
    public int equipped(FluxCard c) { return Collections.frequency(deck,c.id()); }
    public double factor(FluxCard c) {
        double total=1;
        for(int i=0;i<equipped(c);i++) total=Economy.totalMultiplier(total,c.factor(level(c)));
        return total;
    }
    public double sale() {
        double total=1;
        for(var c:FluxCard.values()) if(c.kind==FluxCard.Kind.VENDA) total=Economy.totalMultiplier(total,factor(c));
        return total;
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
        long cost=cost(action,c);
        if(expected!=revision || cost>coins || revision==Long.MAX_VALUE) return unchanged;
        var inventory=new HashMap<>(copies);
        var ranks=new HashMap<>(levels);
        var equipped=new ArrayList<>(deck);
        var reveals=new ArrayList<String>();
        int space=slots, packages=packs;
        switch(action) {
            case BUY -> { if(c.rarity>maxRarity||owned(c)>=100000) return unchanged; inventory.merge(c.id(),1,Integer::sum); }
            case PACK -> { if(packs>=1000) return unchanged; packages++; }
            case OPEN -> {
                if(packs==0) return unchanged;
                packages--;
                for(int i=0;i<3;i++) {
                    String id=draw(random,maxRarity).id();
                    if(inventory.getOrDefault(id,0)>=100000) return unchanged;
                    inventory.merge(id,1,Integer::sum); reveals.add(id);
                }
            }
            case EQUIP -> { if(deck.size()>=Math.min(slots,availableSlots) || equipped(c)>=owned(c)) return unchanged; equipped.add(c.id()); }
            case REMOVE -> { if(!equipped.remove(c.id())) return unchanged; }
            case SLOT -> { if(slots>=Math.min(MAX_SLOTS,availableSlots)) return unchanged; space++; }
            case EVOLVE -> {
                if(level(c)>=MAX_LEVEL || owned(c)<=Math.max(1,equipped(c))) return unchanged;
                inventory.put(c.id(),owned(c)-1); ranks.put(c.id(),level(c)+1);
            }
        }
        return new Change(new CardAlbum(inventory,ranks,equipped,space,packages,revision+1),cost,reveals);
    }

    private static FluxCard draw(java.util.function.IntUnaryOperator random,int maxRarity) {
        FluxCard[] available=Arrays.stream(FluxCard.values()).filter(card->card.rarity<=maxRarity).toArray(FluxCard[]::new);
        int weight=Arrays.stream(available).mapToInt(FluxCard::weight).sum();
        if(weight<=0)throw new IllegalStateException("Nenhuma raridade de carta liberada");
        int roll=random.applyAsInt(weight);
        for(var c:available) if((roll-=c.weight())<0) return c;
        throw new IllegalArgumentException("Sorteio fora do intervalo");
    }

    public boolean proc(FluxCard c,double roll) { return roll < 1-1/factor(c); }

    public void applyDrops(Map<String,Integer> drops,java.util.function.DoubleSupplier random) {
        if(drops.isEmpty()) return;
        boolean echo=proc(FluxCard.ECHO,random.getAsDouble());
        Map<String,Integer> result=new LinkedHashMap<>();
        drops.forEach((id,count)->{
            if(!Economy.PRICES.containsKey(id)) return;
            long quantity=Math.min(Integer.MAX_VALUE,((long)Math.max(0,count)+(proc(FluxCard.FORTUNE,random.getAsDouble())?1L:0L))*(echo?2L:1L));
            String target=Economy.PRICES.get(id)<=6 && proc(FluxCard.ALCHEMY,random.getAsDouble())?"minecraft:diamond":id;
            result.merge(target,(int)quantity,(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
        });
        drops.clear(); drops.putAll(result);
    }
}
