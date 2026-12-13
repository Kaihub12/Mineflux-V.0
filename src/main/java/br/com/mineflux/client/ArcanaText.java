package br.com.mineflux.client;

import br.com.mineflux.core.FluxCard;
import net.minecraft.network.chat.Component;
import java.util.Locale;

final class ArcanaText {
    private static final String KEY="gui.mineflux.arcana.";
    static Component t(String key,Object... args){return Component.translatable(KEY+key,args);}
    static Component name(FluxCard c){return t("name."+c.id());}
    static Component ability(FluxCard c){return t("ability."+c.id());}
    static Component rarity(int r){return t("rarity."+r);}
    static Component shadow(FluxCard c){return t("shadow."+c.id());}
    static Component kind(FluxCard c){return Component.translatable("card.mineflux.kind."+c.kind.name().toLowerCase(Locale.ROOT),name(c),"");}
    static Component description(FluxCard c,int level){
        double f=c.factor(level);
        Object n=switch(c){
            case ECHO -> fmt(Math.min(50,100*(1-1/f)));
            case ALCHEMY -> fmt(Math.min(25,100*(1-1/f)));
            case FOOL -> fmt(Math.min(.30,f-1)*100);
            case HIEROPHANT,STAR -> fmt(Math.min(.50,f-1)*100);
            case JUSTICE -> fmt(Math.min(.20,f-1)*100);
            case HERMIT -> Math.round(5*Math.min(1,f-1));
            default -> fmt(f);
        };
        return t("description."+c.id(),n);
    }
    private static String fmt(double n){return n>=1000||!Double.isFinite(n)?br.com.mineflux.core.Economy.abbreviated(n):String.format(Locale.ROOT,"%.2f",n);}
    private ArcanaText(){}
}
