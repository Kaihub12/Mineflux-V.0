package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.*;
import br.com.mineflux.net.Curator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Álbum virtual: cartas permanecem no CardAlbum e nunca viram itens do inventário vanilla. */
public final class CardScreen extends Screen {
    private static final int W=470,H=330, CELL=35, STEP=37;
    private static final int[] COLORS={0xFFB7C9CF,0xFF6DE9A4,0xFF65BBFF,0xFFBE8AF8,0xFFFFD473,0xFFFF83AD,0xFF93F8F9};
    private Curator.View view;
    private int left,top,rarity=-1,effect=-1,rank=-1,selected=-1,dragSource=-1,dragIndex=-1,selectedBuildSlot;
    private boolean buildMode;
    private EditBox search;
    private static final List<String> ABILITIES=Arrays.stream(FluxCard.values()).map(c->c.ability).distinct().toList();
    private CardScreen(Curator.View view){super(Component.literal("MineFlux · Álbum dos Arcanos"));this.view=view;}
    public static void receive(Curator.View view){
        CardWall.receive(view);var mc=Minecraft.getInstance();
        if(view.open())mc.setScreen(new CardScreen(view));
        else if(mc.screen instanceof CardScreen screen){screen.view=view;screen.rebuildWidgets();}
    }
    private List<FluxCard> filtered(){
        String query=search==null?"":search.getValue().trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(FluxCard.values()).sorted(java.util.Comparator.comparingInt(FluxCard::arcanaNumber))
                .filter(c->rarity<0||c.rarity==rarity).filter(c->effect<0||c.ability.equals(ABILITIES.get(effect)))
                .filter(c->rank<0||view.album().level(c)==rank+1)
                .filter(c->query.isEmpty()||c.title.toLowerCase(Locale.ROOT).contains(query)||c.ability.toLowerCase(Locale.ROOT).contains(query)||c.id().contains(query))
                .toList();
    }
    private FluxCard selected(){var list=filtered();if(list.isEmpty())return null;selected=Math.clamp(selected,0,list.size()-1);return list.get(selected);}
    private void send(int operation,int source,int target,String card){
        if(!view.editable())return;
        PacketDistributor.sendToServer(new Curator.Move(operation,source,target,card==null?"":card,view.album().revision()));
    }
    private void filterButton(int x,int w,String text,Runnable action){
        var b=new FluxButton(left+x,top+84,w,18,Component.literal(text),button->{action.run();rebuildWidgets();});addRenderableWidget(b);
    }
    @Override protected void init(){
        left=(width-W)/2;top=(height-H)/2;
        if(buildMode){
            for(int i=0;i<FluxBuilds.SLOT_COUNT;i++){
                final int slot=i;
                var build=view.album().builds().at(i);
                var button=new FluxButton(left+8+i*112,top+84,104,24,
                        Component.translatable("gui.mineflux.build.slot",i+1,
                                Component.translatable(build.saved()?"gui.mineflux.build.saved":"gui.mineflux.build.empty")),
                        b->{selectedBuildSlot=slot;rebuildWidgets();});
                button.active=i!=selectedBuildSlot;
                addRenderableWidget(button);
            }
            var save=new FluxButton(left+8,top+305,112,17,
                    Component.translatable("gui.mineflux.build.save"),b->sendBuild(0));
            save.active=view.editable()&&view.canShop();
            addRenderableWidget(save);
            var apply=new FluxButton(left+124,top+305,112,17,
                    Component.translatable("gui.mineflux.build.apply"),b->sendBuild(1));
            apply.active=view.editable()&&view.canShop()&&view.album().builds().at(selectedBuildSlot).saved();
            addRenderableWidget(apply);
            var delete=new FluxButton(left+240,top+305,112,17,
                    Component.translatable("gui.mineflux.build.delete"),b->sendBuild(2));
            delete.active=view.editable()&&view.canShop()&&view.album().builds().at(selectedBuildSlot).saved();
            addRenderableWidget(delete);
            addRenderableWidget(new FluxButton(left+418,top+305,42,17,
                    Component.translatable("gui.done"),b->onClose()));
            addRenderableWidget(new FluxButton(left+357,top+305,57,17,
                    Component.translatable("gui.mineflux.build.back"),b->{buildMode=false;rebuildWidgets();}));
            super.init();
            return;
        }
        search=new EditBox(font,left+8,top+84,105,18,Component.literal("Pesquisar cartas"));search.setMaxLength(32);search.setValue(searchValue);
        addRenderableWidget(search);
        filterButton(118,72,"Rar.: "+(rarity<0?"Todas":rarityLabel(rarity)),()->{saveSearch();rarity=(rarity+2)%(FluxCard.RARITIES.length+1)-1;});
        filterButton(193,74,"Efeito: "+(effect<0?"Todos":shortEffect(ABILITIES.get(effect))),()->{saveSearch();effect=(effect+2)%(ABILITIES.size()+1)-1;});
        filterButton(270,67,"Nv.: "+(rank<0?"Todos":""+(rank+1)),()->{saveSearch();rank=(rank+2)%6-1;});
        var clear=new FluxButton(left+340,top+84,120,18,Component.literal("Desequipar tudo"),b->send(3,0,0,""));
        clear.active=view.editable()&&!view.album().deck().isEmpty();addRenderableWidget(clear);
        var close=new FluxButton(left+418,top+305,42,17,Component.translatable("gui.done"),b->onClose());addRenderableWidget(close);
        var buy=new FluxButton(left+8,top+305,70,17,Component.literal("Comprar"),b->request(CardAlbum.Action.BUY));
        buy.active=view.editable()&&view.canShop()&&selected()!=null&&selected().rarity<=view.maxRarity()
                &&view.coins()>=selected().price();addRenderableWidget(buy);
        var evolve=new FluxButton(left+82,top+305,76,17,Component.literal("Evoluir"),b->request(CardAlbum.Action.EVOLVE));
        evolve.active=view.editable()&&view.canShop()&&selected()!=null&&view.album().level(selected())<CardAlbum.MAX_LEVEL
                &&view.album().owned(selected())>Math.max(1,view.album().equipped(selected()))
                &&view.coins()>=view.album().cost(CardAlbum.Action.EVOLVE,selected());addRenderableWidget(evolve);
        var slot=new FluxButton(left+162,top+305,105,17,Component.literal("Espaço · "+(500*view.album().slots())),b->request(CardAlbum.Action.SLOT));
        slot.active=view.editable()&&view.canShop()&&view.album().slots()<view.maxSlots()&&view.coins()>=500L*view.album().slots();addRenderableWidget(slot);
        var builds=new FluxButton(left+271,top+305,140,17,Component.translatable("gui.mineflux.build.open"),
                b->{buildMode=true;rebuildWidgets();});addRenderableWidget(builds);
        super.init();
    }
    private String searchValue="";
    @Override public void resize(Minecraft mc,int w,int h){if(search!=null)searchValue=search.getValue();super.resize(mc,w,h);}
    private void request(CardAlbum.Action action){
        FluxCard c=selected();if(c==null)return;
        PacketDistributor.sendToServer(new Curator.Request(action.ordinal(),c.ordinal(),view.album().revision()));
    }
    private void sendBuild(int action){
        if(!view.editable()||!view.canShop())return;
        PacketDistributor.sendToServer(new Curator.BuildRequest(action,selectedBuildSlot,view.album().builds().revision()));
    }
    private int deckSlot(double x,double y){
        if(y<top+31||y>top+75)return -1;
        int slot=(int)((x-left-12)/STEP);return slot>=0&&slot<12?slot:-1;
    }
    private int cardCell(double x,double y){
        if(x<left+8||x>=left+243||y<top+114||y>=top+278)return -1;
        int col=(int)((x-left-8)/33),row=(int)((y-top-114)/41);
        if(col<0||col>=7||row<0||row>=4)return -1;
        int i=row*7+col;return i<filtered().size()?i:-1;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(super.mouseClicked(mx,my,button))return true;
        if(buildMode)return false;
        int d=deckSlot(mx,my);
        if(button==0&&d>=0){
            if(hasShiftDown())send(1,d,-1,"");
            else if(d<view.album().deck().size()){dragSource=1;dragIndex=d;}
            else if(selected()!=null&&view.editable())send(0,0,d,selected().id());
            return true;
        }
        int cell=cardCell(mx,my);
        if(cell>=0){
            var cards=filtered();var c=cards.get(cell);selected=cell;
            if(button==0&&hasShiftDown())send(2,0,0,c.id());
            else if(button==0){saveSearch();dragSource=0;dragIndex=cell;rebuildWidgets();}
            return true;
        }
        return false;
    }
    private void saveSearch(){if(search!=null)searchValue=search.getValue();}
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(super.mouseReleased(mx,my,button))return true;
        if(buildMode)return false;
        if(button!=0||dragSource<0)return false;
        int target=deckSlot(mx,my);int cell=cardCell(mx,my);
        if(dragSource==0&&target>=0&&dragIndex<filtered().size())send(0,0,target,filtered().get(dragIndex).id());
        else if(dragSource==1&&target>=0)send(1,dragIndex,target,"");
        else if(dragSource==1&&(cell>=0||(mx>=left+8&&mx<left+243&&my>=top+111&&my<top+278)))send(1,dragIndex,-1,"");
        dragSource=-1;dragIndex=-1;return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(search!=null&&search.isFocused())return super.keyPressed(key,scan,mods);
        return super.keyPressed(key,scan,mods);
    }
    private static String fmt(double v){return v>=1000||!Double.isFinite(v)?Economy.abbreviated(v):String.format(Locale.ROOT,"%.2f",v);}
    private static String kindLabel(int k){return switch(FluxCard.Kind.values()[k]){case VENDA->"Venda";case COLETA->"Coleta";case CORTE->"Corte";case SUPORTE->"Suporte";};}
    private static String rarityLabel(int r){return switch(r){case 0->"Comum";case 1->"Incom.";case 2->"Rara";case 3->"Épica";case 4->"Lend.";case 5->"Mítica";default->"Cósm.";};}
    private static String shortEffect(String value){return switch(value){case "Conversão"->"Conver.";case "Velocidade"->"Veloc.";case "Repetição"->"Repet.";case "Mochila"->"Moch.";default->value;};}
    private static String description(FluxCard c,int level){
        double factor=c.factor(level);
        return switch(c){case FORTUNE->"Chance de acrescentar 1 unidade coletada.";case ECHO->"Chance de duplicar o resultado aceito.";
            case ALCHEMY->"Chance de converter minério comum em diamante.";case UNSTABLE->"Chance de detonar blocos do poço.";
            case FRACTURE->"Amplia o corte da ferramenta. Fator ×"+fmt(factor)+".";
            case DOMINO->"Encadeia minérios iguais. Fator ×"+fmt(factor)+".";
            case SINGULARITY->"Atrai minérios próximos. Fator ×"+fmt(factor)+".";
            case FOOL->"Chance por coleta de +1 unidade aleatória (teto 30%).";
            case HIEROPHANT->"XP adicional, até +50%.";
            case JUSTICE->"Chance crítica adicional, até +20 pontos percentuais.";
            case HERMIT->"Energia por golpe aceito, até +100%.";
            case DEATH->"Chance de trocar 1 recurso comum por ouro (teto 25%).";
            case STAR->"Janela de combo ampliada, até +50%.";
            case JUDGEMENT->"Reduz custo de poderes em até 3 pontos de energia.";
            default->c.ability+" ×"+fmt(factor)+" por cópia equipada.";};
    }
    private void cardTooltip(GuiGraphics g,FluxCard c){
        var a=view.album();int available=a.owned(c)-a.equipped(c);
        List<Component> lines=List.of(Component.literal(c.title+" · "+FluxCard.RARITIES[c.rarity]),
                Component.literal("Nível "+a.level(c)+" · "+kindLabel(c.kind.ordinal())),
                Component.literal("Cópias disponíveis: "+available+" · Equipadas: "+a.equipped(c)),
                Component.literal("Fator por cópia: ×"+fmt(c.factor(a.level(c)))),
                Component.literal("Efeito: "+c.ability),Component.literal(description(c,a.level(c))));
        g.renderTooltip(font,lines,Optional.empty(),net.minecraft.util.Mth.clamp((int)g.pose().last().pose().m30(),0,width),0);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
        g.fill(0,0,width,height,0xB8081018);g.fill(left,top,left+W,top+H,0xFF111B28);
        g.fill(left+1,top+1,left+W-1,top+2,0xFFDE91FF);g.renderOutline(left,top,W,H,0xFF79539A);
        if(buildMode){
            g.fill(left+8,top+76,left+W-8,top+77,0xFF344553);
            g.fill(left+8,top+290,left+W-8,top+291,0xFF344553);
            return;
        }
        g.fill(left+8,top+29,left+W-8,top+30,0xFF425564);g.fill(left+8,top+77,left+W-8,top+78,0xFF344553);
        g.fill(left+247,top+108,left+248,top+294,0xFF344553);g.fill(left+8,top+295,left+W-8,top+296,0xFF344553);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        super.render(g,mx,my,dt);var a=view.album();
        if(buildMode){renderBuilds(g);return;}
        g.drawString(font,"MINEFLUX · ARCANOS MAIORES",left+10,top+9,0xFF75F0D7);
        g.drawString(font,"Deck "+a.deck().size()+"/"+Math.min(a.slots(),view.maxSlots())+"   Venda ×"+fmt(a.sale())+"   Fluxcoins "+Economy.abbreviated(view.coins()),left+10,top+19,0xFFFFD773);
        for(int i=0;i<12;i++){
            int x=left+12+i*STEP,y=top+34;boolean unlocked=i<Math.min(a.slots(),view.maxSlots());
            FluxCard equipped=i<a.deck().size()?FluxCard.byId(a.deck().get(i)):null;
            int color=unlocked?(equipped!=null?COLORS[equipped.rarity]:0xFF597185):0xFF4A4F58;
            g.fill(x,y,x+CELL,y+38,0xFF172330);g.renderOutline(x,y,CELL,38,color);
            if(!unlocked){g.renderOutline(x+13,y+13,9,12,0xFF9AA4B2);g.fill(x+11,y+21,x+24,y+30,0xFF727D89);g.fill(x+16,y+23,x+19,y+27,0xFF17212C);}
            else if(i<a.deck().size()){
                FluxCard c=equipped;if(c!=null){g.blit(MineFlux.id("textures/gui/cards/"+c.id()+".png"),x+4,y+1,26,36,0,0,128,176,128,176);
                    g.fill(x+1,y+32,x+34,y+37,0xCC10151D);g.drawCenteredString(font,"×"+a.equipped(c),x+17,y+30,COLORS[c.rarity]);}
            }else g.drawCenteredString(font,"+",x+17,y+13,0xFF90A0B2);
        }
        g.drawString(font,"COLEÇÃO · clique seleciona, Shift+clique equipa/retira, arraste para o deck",left+8,top+108,0xFF9BB8C8);
        var cards=filtered();FluxCard hover=null;
        if(cards.isEmpty())g.drawString(font,"Nenhuma carta corresponde à pesquisa.",left+14,top+130,0xFFB8C7D2);
        for(int i=0;i<cards.size();i++){
            int col=i%7,row=i/7,x=left+8+col*33,y=top+114+row*41;FluxCard c=cards.get(i);
            int border=COLORS[c.rarity];g.fill(x,y,x+31,y+39,0xFF172330);g.renderOutline(x,y,43,48,border);
            if(c.rarity>=3){int alpha=(int)(28+18*Math.sin(net.minecraft.Util.getMillis()/280.0+i));g.renderOutline(x-1,y-1,33,41,(alpha<<24)|(border&0xFFFFFF));}
            if(i==selected)g.renderOutline(x-1,y-1,33,41,0xFFFFE68A);
            g.blit(MineFlux.id("textures/gui/cards/"+c.id()+".png"),x+5,y+1,21,29,0,0,128,176,128,176);
            if(a.owned(c)==0)g.fill(x+5,y+1,x+26,y+30,0xAA15101F);
            g.fill(x+1,y+30,x+30,y+38,0xD810141D);
            g.drawString(font,a.owned(c)==0?"?":(a.owned(c)-a.equipped(c))+"/"+a.equipped(c),x+2,y+30,border);
            if(mx>=x&&mx<x+31&&my>=y&&my<y+39)hover=c;
        }
        FluxCard c=selected();
        if(c!=null){
            int x=left+258;g.drawString(font,c.numeral+" · "+c.title,x,top+114,COLORS[c.rarity]);
            g.drawString(font,FluxCard.RARITIES[c.rarity]+" · Nv."+a.level(c),x,top+127,0xFFE4D7F1);
            g.drawString(font,"Cópias: "+a.owned(c)+" · disponíveis: "+(a.owned(c)-a.equipped(c))+" · equipadas: "+a.equipped(c),x,top+140,0xFFB9CEDD);
            g.drawString(font,"Efeito: "+c.ability,x,top+153,0xFF78E4D3);
            g.drawWordWrap(font,Component.literal(description(c,a.level(c))),x,top+166,198,0xFFE0E9EF);
            g.drawString(font,"Fator no deck: ×"+fmt(a.factor(c)),x,top+204,0xFFFFD773);
            g.drawString(font,"1ª oferta: "+fmt(100*a.firstOfferChance(c,view.maxRarity()))+"%",x,top+217,0xFFFFD773);
            if(!view.activeSynergy().isEmpty()){
                var synergy=ProgressionCatalog.synergy(view.activeSynergy());
                if(synergy!=null){g.drawString(font,"Sinergia: "+Component.translatable(synergy.nameKey()).getString(),x,top+232,0xFF67E8F9);
                    g.drawWordWrap(font,Component.translatable(synergy.descKey()),x,top+244,198,0xFFB8D8E8);}
            }else g.drawWordWrap(font,Component.literal("Teste combinações de cartas e ferramenta na Mentora de Fluxo para ativar sinergias."),x,top+232,198,0xFF9FB2C2);
        }
        if(!view.editable())g.drawCenteredString(font,"EXPEDIÇÃO ATIVA · coleção em consulta; build congelada",width/2,top+282,0xFFFFC46B);
        else g.drawString(font,"Atalho: " + ClientSetup.CARD_INVENTORY_KEY.getTranslatedKeyMessage()+" · arraste carta equipada à coleção para retirar",left+8,top+284,0xFF91A7B6);
        if(hover!=null)g.renderTooltip(font,tooltip(hover),Optional.empty(),mx,my);
    }
    private void renderBuilds(GuiGraphics g){
        g.drawString(font,Component.translatable("gui.mineflux.build.title"),left+10,top+9,0xFF75F0D7);
        g.drawString(font,Component.translatable("gui.mineflux.build.subtitle"),left+10,top+28,0xFFFFD773);
        var build=view.album().builds().at(selectedBuildSlot);
        if(!build.saved()){
            g.drawCenteredString(font,Component.translatable("gui.mineflux.build.empty.detail"),
                    left+W/2,top+139,0xFFB8C7D2);
        }else{
            Gear gear=Gear.byId(build.gearId());
            String gearName=gear==null?Component.translatable("gui.mineflux.build.service").getString()
                    :Component.translatable("item.mineflux."+gear.id).getString();
            g.drawString(font,Component.translatable("gui.mineflux.build.tool",gearName),left+16,top+124,0xFF9FE9D5);
            g.drawString(font,Component.translatable("gui.mineflux.build.deck",build.deck().size()),left+16,top+146,0xFFFFD773);
            String deckNames=build.deck().stream().map(FluxCard::byId).filter(Objects::nonNull)
                    .map(card->card.title).reduce((a,b)->a+", "+b).orElse(Component.translatable("gui.mineflux.build.no_cards").getString());
            g.drawWordWrap(font,Component.literal(deckNames),left+16,top+160,W-32,0xFFD8E5EC);
        }
        if(!view.editable()||!view.canShop())g.drawCenteredString(font,Component.translatable("gui.mineflux.build.locked"),
                width/2,top+277,0xFFFFC46B);
        else g.drawCenteredString(font,Component.translatable("gui.mineflux.build.hint"),
                width/2,top+277,0xFF91A7B6);
    }
    private List<Component> tooltip(FluxCard c){var a=view.album();return List.of(Component.literal(c.title+" · "+FluxCard.RARITIES[c.rarity]),
            Component.literal("Nível "+a.level(c)+" · "+kindLabel(c.kind.ordinal())),
            Component.literal("Disponíveis "+(a.owned(c)-a.equipped(c))+" · equipadas "+a.equipped(c)),
            Component.literal("Atributo: ×"+fmt(c.factor(a.level(c)))),Component.literal(c.ability),Component.literal(description(c,a.level(c))));}
    @Override public boolean isPauseScreen(){return false;}
}
