package br.com.mineflux.core;

/** Classifica somente a aquisição que o próximo álbum do servidor confirma. */
public record ArcanaRevealOutcome(Placement placement,int equippedCopies,int shadowPosition) {
    public enum Placement { EQUIPPED, COLLECTION }

    public static ArcanaRevealOutcome confirm(CardAlbum before,CardAlbum after,FluxCard card){
        if(before==null||after==null||card==null||before.revision()==Long.MAX_VALUE
                ||after.revision()!=before.revision()+1||after.owned(card)!=before.owned(card)+1)return null;
        boolean purchase=before.pending().equals(after.pending());
        boolean pedestal=before.pending().contains(card.id())&&after.pending().isEmpty();
        if(!purchase&&!pedestal)return null;
        int equipped=after.equipped(card), added=equipped-before.equipped(card);
        if(added<0||added>1||(purchase&&added>0))return null;
        return new ArcanaRevealOutcome(added==1?Placement.EQUIPPED:Placement.COLLECTION,
                equipped,after.shadows().indexOf(card.id())+1);
    }
}
