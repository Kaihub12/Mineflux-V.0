package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.*;
import br.com.mineflux.net.Curator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

public final class CardScreen extends Screen {
    private static final int W=310,H=216;
    private static final int[] RARITY_COLORS={0xFFB7C9CF,0xFF6DE9A4,0xFF65BBFF,0xFFBE8AF8,0xFFFFD473,0xFFFF83AD,0xFF93F8F9};
    private Curator.View view;
    private int rarity=-1,kind=-1,ability=-1,index,left,top,ticks;
    private boolean summary;
    private final Set<String> backs=new HashSet<>();
    private final Map<String,Long> turns=new HashMap<>();
    private List<String> revealed=List.of();
    private static final List<String> ABILITIES=Arrays.stream(FluxCard.values()).map(c->c.ability).distinct().toList();
    private CardScreen(Curator.View v) { super(Component.literal("Flux Cards")); view=v; }
    public static void receive(Curator.View v) {
        var mc=Minecraft.getInstance();
        if(v.open()) mc.setScreen(new CardScreen(v));
        else if(mc.screen instanceof CardScreen s) {
            s.view=v;
            if(!v.reveal().isEmpty()) {
                s.revealed=v.reveal();s.ticks=0;s.backs.clear();s.turns.clear();
                if (mc.player != null) mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.2F);
            }
            s.rebuildWidgets();
        }
    }
    private List<FluxCard> filtered() {
        return Arrays.stream(FluxCard.values()).filter(c->(rarity<0 || c.rarity==rarity)
                && (kind<0 || c.kind.ordinal()==kind) && (ability<0 || c.ability.equals(ABILITIES.get(ability)))).toList();
    }
    private FluxCard selected() {
        var list=filtered();return list.isEmpty()?null:list.get(Math.floorMod(index,list.size()));
    }
    private void btn(int x,int y,int w,String title,Runnable click,boolean enabled) {
        var button=new FluxButton(left+x,top+y,w,17,Component.literal(title),b->click.run());
        button.active=enabled;addRenderableWidget(button);
    }
    private void request(CardAlbum.Action a) {
        var card=selected();
        PacketDistributor.sendToServer(new Curator.Request(a.ordinal(),card==null?0:card.ordinal(),view.album().revision()));
    }
    private void action(int x,int y,int w,String title,CardAlbum.Action a,boolean enabled) {
        btn(x,y,w,title,()->request(a),enabled);
    }
    @Override protected void init() {
        left=(width-W)/2;top=(height-H)/2;
        if(!revealed.isEmpty()) {
            btn(99,182,112,"Guardar cartas",()->{revealed=List.of();rebuildWidgets();},ticks>=36);
            return;
        }
        btn(7,24,94,rarity<0?"Raridade":FluxCard.RARITIES[rarity],()->{rarity=(rarity+2)%8-1;index=0;rebuildWidgets();},true);
        btn(105,24,94,kind<0?"Tipo":kindLabel(FluxCard.Kind.values()[kind]),()->{kind=(kind+2)%5-1;index=0;rebuildWidgets();},true);
        btn(203,24,100,ability<0?"Habilidade":ABILITIES.get(ability),()->{ability=(ability+2)%(ABILITIES.size()+1)-1;index=0;rebuildWidgets();},true);
        var c=selected();var album=view.album();
        btn(8,139,30,"‹",()->{index--;rebuildWidgets();},filtered().size()>1);
        btn(42,139,30,"›",()->{index++;rebuildWidgets();},filtered().size()>1);
        btn(80,139,103,summary?"Ver carta":"Ver sinergias",()->{summary=!summary;rebuildWidgets();},true);
        action(187,139,115,album.slots()>=view.maxSlots()?"Espaços liberados":"Espaço $"+500*album.slots(),
                CardAlbum.Action.SLOT,album.slots()<view.maxSlots() && view.coins()>=500L*album.slots());
        if(c!=null) {
            boolean rarityLocked=c.rarity>view.maxRarity();
            action(8,161,74,rarityLocked?"Nível "+(1+c.rarity*4):"$"+c.price()+" Comprar",CardAlbum.Action.BUY,!rarityLocked&&view.coins()>=c.price());
            action(85,161,60,"Equipar",CardAlbum.Action.EQUIP,album.equipped(c)<album.owned(c)&&album.deck().size()<album.slots());
            action(148,161,53,"Retirar",CardAlbum.Action.REMOVE,album.equipped(c)>0);
            long cost=album.cost(CardAlbum.Action.EVOLVE,c);
            boolean maxRank=album.level(c)>=CardAlbum.MAX_LEVEL;
            action(204,161,98,maxRank?"Nível máximo":"Evoluir $"+cost,CardAlbum.Action.EVOLVE,!maxRank&&album.owned(c)>Math.max(1,album.equipped(c))&&view.coins()>=cost);
        }
        action(8,188,104,"Pacote $225",CardAlbum.Action.PACK,view.coins()>=225);
        action(116,188,112,"Abrir pacote ("+album.packs()+")",CardAlbum.Action.OPEN,album.packs()>0);
        btn(232,188,70,"Fechar",this::onClose,true);
    }
    public void tick(){if(!revealed.isEmpty() && ++ticks==36) rebuildWidgets();}
    private static String packKey(int slot) { return "pack/"+slot; }

    @Override
    public boolean mouseClicked(double mx,double my,int button) {
        if(button==1) {
            if(revealed.isEmpty()) {
                FluxCard card=selected();
                if(card!=null && over(mx,my,8,46)) return turn(card.id());
            } else {
                for(int n=0;n<revealed.size();n++) {
                    if(ticks >= (n+1)*12 && over(mx,my,22+94*n,55)) return turn(packKey(n));
                }
            }
        }
        return super.mouseClicked(mx,my,button);
    }

    private boolean over(double mx,double my,int x,int y) {
        return mx>=left+x && mx<left+x+64 && my>=top+y && my<top+y+88;
    }

    private boolean turn(String key) {
        long now=net.minecraft.Util.getMillis();
        if(now-turns.getOrDefault(key,-1000L)>=240) {
            if(!backs.add(key)) backs.remove(key);
            turns.put(key,now);
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.45F, 1.35F);
            }
        }
        return true;
    }

    private void art(GuiGraphics g,FluxCard card,String key,int x,int y) {
        int tint=RARITY_COLORS[card.rarity];
        float time=Math.min(1,(net.minecraft.Util.getMillis()-turns.getOrDefault(key,-1000L))/240f);
        boolean back=backs.contains(key) ^ (time<0.5f);
        float scale=(float)Math.abs(Math.cos(Math.PI*time));
        g.pose().pushPose();
        g.pose().translate(left+x+32,top+y,0);
        g.pose().scale(scale,1,1);
        g.renderOutline(-33,-1,66,90,tint);
        g.blit(MineFlux.id("textures/gui/cards/"+card.id()+".png"),-32,0,0,0,64,88,64,88);
        if(back) {
            g.fill(-28,4,28,78,0xff142335);
            g.renderOutline(-28,4,56,74,tint);
            g.pose().scale(.75f,.75f,1);
            g.drawCenteredString(font,"Efeito",0,12,tint);
            g.drawWordWrap(font,Component.literal(description(card,view.album().level(card))),-33,29,66,0xffe4f0fd);
        }
        g.pose().popPose();
    }
    private void line(GuiGraphics g,int x,int y,String s,int color){g.drawString(font,s,left+x,top+y,color);}
    private static String fmt(double v){return v>=1000||!Double.isFinite(v)?Economy.abbreviated(v):String.format(Locale.ROOT,"%.2f",v);}
    public void renderBackground(GuiGraphics g,int mx,int my,float dt) {
        g.fill(0,0,width,height,0xaa08121a);g.fill(left,top,left+W,top+H,0xff122030);
        g.renderOutline(left,top,W,H,0xff658aa0);g.fill(left+7,top+20,left+303,top+21,0xff62e5c5);
    }
    public void render(GuiGraphics g,int mx,int my,float dt) {
        super.render(g,mx,my,dt);
        var a=view.album();
        line(g,9,7,"FLUX CARDS",0xff75f0d7);line(g,100,7,"Deck "+a.deck().size()+"/"+a.slots()+" (máx. "+view.maxSlots()+")    $"+Economy.abbreviated(view.coins()),0xffffdf9c);
        if(!revealed.isEmpty()) {
            for(int n=0;n<revealed.size();n++){
                int time=Math.max(0,Math.min(12,ticks-n*12));
                if(time>0) {
                    int x=22+94*n;
                    FluxCard card=FluxCard.byId(revealed.get(n));
                    if (card == null) continue;
                    g.pose().pushPose();g.pose().translate(left+x+32,0,0);g.pose().scale(time/12f,1,1);
                    g.pose().translate(-left-x-32,0,0);art(g,card,packKey(n),x,55);g.pose().popPose();
                    if(time==12) line(g,x-4,150,card.title,RARITY_COLORS[card.rarity]);
                }
            }
            line(g,66,166,"Botão direito na carta para virar",0xffa7bac9);
            return;
        }
        var c=selected();
        if(c==null){line(g,12,68,"Nenhuma carta nestes filtros.",0xffc6dbe9);return;}
        art(g,c,c.id(),8,46);
        line(g,81,47,c.title+" · "+FluxCard.RARITIES[c.rarity],RARITY_COLORS[c.rarity]);
        if(summary) {
            line(g,81,62,"Deck · venda ×"+fmt(a.sale()),0xffffd181);
            int y=75;
            if (a.deck().isEmpty()) {
                line(g,81,y,"Nenhuma carta equipada no deck.",0xff9cb4c5);
            } else {
                for(var entry:FluxCard.values()) if(a.equipped(entry)>0) {
                    line(g,81,y,a.equipped(entry)+" × "+entry.title+"  →  ×"+fmt(a.factor(entry)),RARITY_COLORS[entry.rarity]);y+=10;
                }
            }
        } else {
            line(g,81,62,"Coleção "+a.owned(c)+" · Equipadas "+a.equipped(c)+" · Nv. "+a.level(c),0xffadcbdb);
            g.drawWordWrap(font,Component.literal(description(c,a.level(c))),left+81,top+77,218,0xffe2e8eb);
            line(g,81,107,"Venda do deck ×"+fmt(a.sale()),0xffffd181);
            line(g,81,121,"Botão direito na carta para virar.",0xffa7bac9);
        }
    }
    private static String description(FluxCard c,int rank) {
        double f=c.factor(rank);
        return switch(c) {
            case FORTUNE,ECHO,ALCHEMY,UNSTABLE -> switch(c) {
                case FORTUNE -> "+1 recurso"; case ECHO -> "Repete a coleta";
                case ALCHEMY -> "Converte minério comum em diamante"; default -> "Detona blocos do poço";
            }+" · "+fmt(100*(1-1/f))+"% por tentativa.";
            case FRACTURE -> "Amplia o plano de corte. Fator ×"+fmt(f);
            case DOMINO -> "Encadeia minérios iguais. Fator ×"+fmt(f);
            case SINGULARITY -> "Atrai minérios próximos do poço. Fator ×"+fmt(f);
            default -> c.ability+" ×"+fmt(f)+" por cópia equipada.";
        };
    }
    private static String kindLabel(FluxCard.Kind k) {
        return switch (k) {
            case VENDA -> "Venda";
            case COLETA -> "Coleta";
            case CORTE -> "Corte";
            case SUPORTE -> "Suporte";
        };
    }

    public boolean isPauseScreen(){return false;}
}
