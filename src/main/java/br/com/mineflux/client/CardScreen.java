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
    private float uiScale=1.0f;
    private int sx(int value){return Math.round(value*uiScale);}
    private double logicalX(double x){return left+(x-left)/uiScale;}
    private double logicalY(double y){return top+(y-top)/uiScale;}
    private static final int PAGE_SIZE=10;
    private int page;
    private String draggedCard="";
    private FluxButton buyButton,evolveButton;
    private EditBox search;
    private static final List<String> ABILITIES=Arrays.stream(FluxCard.values()).map(c->c.ability).distinct().toList();
    private CardScreen(Curator.View view){super(ArcanaText.t("title"));this.view=view;}
    public static void receive(Curator.View view){
        CardWall.receive(view);var mc=Minecraft.getInstance();
        if(view.open())mc.setScreen(new CardScreen(view));
        else if(mc.screen instanceof CardScreen screen){screen.saveSearch();screen.view=view;screen.rebuildWidgets();}
    }
    void focus(FluxCard card){
        buildMode=false;rarity=-1;effect=-1;rank=-1;searchValue="";
        if(search!=null)search.setValue("");
        selected=card.arcanaNumber();page=selected/PAGE_SIZE;
        rebuildWidgets();
    }
    private List<FluxCard> filtered(){
        String query=search==null?"":search.getValue().trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(FluxCard.values()).sorted(java.util.Comparator.comparingInt(FluxCard::arcanaNumber))
                .filter(c->rarity<0||c.rarity==rarity).filter(c->effect<0||c.ability.equals(ABILITIES.get(effect)))
                .filter(c->rank<0||view.album().level(c)==rank+1)
                .filter(c->query.isEmpty()||c.title.toLowerCase(Locale.ROOT).contains(query)||c.ability.toLowerCase(Locale.ROOT).contains(query)||ArcanaText.name(c).getString().toLowerCase(Locale.ROOT).contains(query)||ArcanaText.ability(c).getString().toLowerCase(Locale.ROOT).contains(query)||c.id().contains(query))
                .toList();
    }
    private FluxCard selected(){var list=filtered();if(list.isEmpty())return null;selected=Math.clamp(selected,0,list.size()-1);return list.get(selected);}
    private void send(int operation,int source,int target,String card){
        if(!view.editable())return;
        PacketDistributor.sendToServer(new Curator.Move(operation,source,target,card==null?"":card,view.album().revision()));
    }
    private void filterButton(int x,int w,String text,Runnable action){
        var b=new FluxButton(left+sx(x),top+sx(84),sx(w),Math.max(12,sx(18)),Component.literal(text),button->{action.run();rebuildWidgets();});addRenderableWidget(b);
    }
    @Override protected void init(){
        uiScale=Math.max(0.1f,Math.min(1.0f,Math.min((width-12)/(float)W,(height-12)/(float)H)));
        left=(width-sx(W))/2;top=(height-sx(H))/2;
        if(buildMode){
            for(int i=0;i<FluxBuilds.SLOT_COUNT;i++){
                final int slot=i;
                var build=view.album().builds().at(i);
                var button=new FluxButton(left+sx(8+i*112),top+sx(84),sx(104),Math.max(12,sx(24)),
                        Component.translatable("gui.mineflux.build.slot",i+1,
                                Component.translatable(build.saved()?"gui.mineflux.build.saved":"gui.mineflux.build.empty")),
                        b->{selectedBuildSlot=slot;rebuildWidgets();});
                button.active=i!=selectedBuildSlot;
                addRenderableWidget(button);
            }
            var save=new FluxButton(left+sx(8),top+sx(305),sx(112),Math.max(12,sx(17)),
                    Component.translatable("gui.mineflux.build.save"),b->sendBuild(0));
            save.active=view.editable()&&view.canShop();
            addRenderableWidget(save);
            var apply=new FluxButton(left+sx(124),top+sx(305),sx(112),Math.max(12,sx(17)),
                    Component.translatable("gui.mineflux.build.apply"),b->sendBuild(1));
            apply.active=view.editable()&&view.canShop()&&view.album().builds().at(selectedBuildSlot).saved();
            addRenderableWidget(apply);
            var delete=new FluxButton(left+sx(240),top+sx(305),sx(112),Math.max(12,sx(17)),
                    Component.translatable("gui.mineflux.build.delete"),b->sendBuild(2));
            delete.active=view.editable()&&view.canShop()&&view.album().builds().at(selectedBuildSlot).saved();
            addRenderableWidget(delete);
            addRenderableWidget(new FluxButton(left+sx(418),top+sx(305),sx(42),Math.max(12,sx(17)),
                    Component.translatable("gui.done"),b->onClose()));
            addRenderableWidget(new FluxButton(left+sx(357),top+sx(305),sx(57),Math.max(12,sx(17)),
                    Component.translatable("gui.mineflux.build.back"),b->{buildMode=false;rebuildWidgets();}));
            super.init();
            return;
        }
        search=new EditBox(font,left+sx(8),top+sx(84),sx(105),Math.max(12,sx(18)),ArcanaText.t("search"));search.setMaxLength(32);search.setValue(searchValue);
        search.setResponder(value->{searchValue=value;page=0;selected=0;});
        addRenderableWidget(search);
        filterButton(118,72,ArcanaText.t("rarity_filter",rarity<0?ArcanaText.t("all"):ArcanaText.rarity(rarity)).getString(),()->{saveSearch();page=0;selected=0;rarity=(rarity+2)%(FluxCard.RARITIES.length+1)-1;});
        filterButton(193,74,ArcanaText.t("effect_filter",effect<0?ArcanaText.t("all"):ArcanaText.ability(Arrays.stream(FluxCard.values()).filter(c->c.ability.equals(ABILITIES.get(effect))).findFirst().orElseThrow())).getString(),()->{saveSearch();page=0;selected=0;effect=(effect+2)%(ABILITIES.size()+1)-1;});
        filterButton(270,67,ArcanaText.t("level_filter",rank<0?ArcanaText.t("all"):Component.literal(""+(rank+1))).getString(),()->{saveSearch();page=0;selected=0;rank=(rank+2)%6-1;});
        var clear=new FluxButton(left+sx(340),top+sx(84),sx(120),Math.max(12,sx(18)),ArcanaText.t("clear"),b->send(3,0,0,""));
        clear.active=view.editable()&&!view.album().deck().isEmpty();addRenderableWidget(clear);
        addRenderableWidget(new FluxButton(left+sx(8),top+sx(264),sx(32),Math.max(12,sx(16)),Component.literal("<"),b->turnPage(-1)));
        addRenderableWidget(new FluxButton(left+sx(207),top+sx(264),sx(32),Math.max(12,sx(16)),Component.literal(">"),b->turnPage(1)));
        var close=new FluxButton(left+sx(418),top+sx(305),sx(42),Math.max(12,sx(17)),Component.translatable("gui.done"),b->onClose());addRenderableWidget(close);
        var buy=buyButton=new FluxButton(left+sx(8),top+sx(305),sx(70),Math.max(12,sx(17)),ArcanaText.t("buy"),b->request(CardAlbum.Action.BUY));
        buy.active=view.editable()&&view.canShop()&&selected()!=null&&selected().rarity<=view.maxRarity()
                &&view.coins()>=selected().price();addRenderableWidget(buy);
        var evolve=evolveButton=new FluxButton(left+sx(82),top+sx(305),sx(76),Math.max(12,sx(17)),ArcanaText.t("evolve"),b->request(CardAlbum.Action.EVOLVE));
        evolve.active=view.editable()&&view.canShop()&&selected()!=null&&view.album().level(selected())<CardAlbum.MAX_LEVEL
                &&view.album().owned(selected())>Math.max(1,view.album().equipped(selected()))
                &&view.coins()>=view.album().cost(CardAlbum.Action.EVOLVE,selected());addRenderableWidget(evolve);
        var slot=new FluxButton(left+sx(162),top+sx(305),sx(105),Math.max(12,sx(17)),ArcanaText.t("slot",500*view.album().slots()),b->request(CardAlbum.Action.SLOT));
        slot.active=view.editable()&&view.canShop()&&view.album().slots()<view.maxSlots()&&view.coins()>=500L*view.album().slots();addRenderableWidget(slot);
        var builds=new FluxButton(left+sx(271),top+sx(305),sx(140),Math.max(12,sx(17)),Component.translatable("gui.mineflux.build.open"),
                b->{buildMode=true;rebuildWidgets();});addRenderableWidget(builds);
        super.init();
    }
    private int pageCount(){return Math.max(1,(filtered().size()+PAGE_SIZE-1)/PAGE_SIZE);}
    private void turnPage(int delta){saveSearch();page=Math.clamp(page+delta,0,pageCount()-1);selected=page*PAGE_SIZE;rebuildWidgets();}
    private String searchValue="";
    @Override public void resize(Minecraft mc,int w,int h){if(search!=null)searchValue=search.getValue();super.resize(mc,w,h);}
    private void request(CardAlbum.Action action){
        FluxCard c=selected();if(c==null||!view.editable()||!view.canShop())return;
        var album=view.album();
        if(action==CardAlbum.Action.BUY&&(c.rarity>view.maxRarity()||view.coins()<c.price()||album.owned(c)>=100000))return;
        if(action==CardAlbum.Action.EVOLVE&&(album.level(c)>=CardAlbum.MAX_LEVEL||album.owned(c)<=Math.max(1,album.equipped(c))||view.coins()<album.cost(action,c)))return;
        PacketDistributor.sendToServer(new Curator.Request(action.ordinal(),c.ordinal(),view.album().revision()));
    }
    private void sendBuild(int action){
        if(!view.editable()||!view.canShop())return;
        PacketDistributor.sendToServer(new Curator.BuildRequest(action,selectedBuildSlot,view.album().builds().revision()));
    }
    private int deckSlot(double x,double y){
        if(x<left+12||x>=left+12+12*STEP||y<top+31||y>top+75)return -1;
        int slot=(int)((x-left-12)/STEP);return slot>=0&&slot<12?slot:-1;
    }
    private int cardCell(double x,double y){
        if(x<left+8||x>=left+243||y<top+120||y>=top+260)return -1;
        int col=(int)((x-left-8)/47),row=(int)((y-top-120)/70);
        if(col<0||col>=5||row<0||row>=2)return -1;
        if((x-left-8)%47>=44||(y-top-120)%70>=68)return -1;
        int i=page*PAGE_SIZE+row*5+col;return i<filtered().size()?i:-1;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(super.mouseClicked(mx,my,button))return true;
        mx=logicalX(mx);my=logicalY(my);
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
            else if(button==0){saveSearch();dragSource=0;dragIndex=cell;draggedCard=c.id();rebuildWidgets();}
            return true;
        }
        return false;
    }
    private void saveSearch(){if(search!=null)searchValue=search.getValue();}
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(buildMode||button!=0||dragSource<0)return super.mouseReleased(mx,my,button);
        mx=logicalX(mx);my=logicalY(my);
        int target=deckSlot(mx,my);int cell=cardCell(mx,my);
        if(dragSource==0&&target>=0&&!draggedCard.isEmpty())send(0,0,target,draggedCard);
        else if(dragSource==1&&target>=0)send(1,dragIndex,target,"");
        else if(dragSource==1&&(cell>=0||(mx>=left+8&&mx<left+243&&my>=top+111&&my<top+278)))send(1,dragIndex,-1,"");
        dragSource=-1;dragIndex=-1;draggedCard="";return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(search!=null&&search.isFocused())return super.keyPressed(key,scan,mods);
        return super.keyPressed(key,scan,mods);
    }
    private static String fmt(double v){return v>=1000||!Double.isFinite(v)?Economy.abbreviated(v):String.format(Locale.ROOT,"%.2f",v);}
    private static Component kindLabel(int k){return ArcanaText.t("kind."+FluxCard.Kind.values()[k].name().toLowerCase(Locale.ROOT));}
    private void cardTooltip(GuiGraphics g,FluxCard c){
        var a=view.album();int available=a.owned(c)-a.equipped(c);
        List<Component> lines=List.of(ArcanaText.name(c).copy().append(" · ").append(ArcanaText.rarity(c.rarity)),
                ArcanaText.t("level",a.level(c),kindLabel(c.kind.ordinal())),
                ArcanaText.t("copies",available,a.equipped(c)),
                ArcanaText.t("factor",fmt(c.factor(a.level(c)))),
                ArcanaText.t("effect",ArcanaText.ability(c)),ArcanaText.description(c,a.level(c)),
                ArcanaText.t("acquisition"),
                ArcanaText.shadow(c).copy().withColor(0xE879F9),
                c.rarity>=3?ArcanaText.t("active",ClientSetup.CARD_POWER_KEY.getTranslatedKeyMessage()):ArcanaText.t("passive"),
                a.shadows().contains(c.id())?ArcanaText.t("shadow_pending"):Component.empty());
        g.renderTooltip(font,lines,Optional.empty(),net.minecraft.util.Mth.clamp((int)g.pose().last().pose().m30(),0,width),0);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
        FluxUi.backdrop(g,width,height);
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1.0f);
        FluxUi.frame(g,left,top,W,H,0xFFE0BB73);
        if(buildMode){
            g.fill(left+8,top+76,left+W-8,top+77,0xFF344553);
            g.fill(left+8,top+290,left+W-8,top+291,0xFF344553);
            g.pose().popPose();
            return;
        }
        g.fill(left+8,top+29,left+W-8,top+30,0xFF425564);g.fill(left+8,top+77,left+W-8,top+78,0xFF344553);
        g.fill(left+247,top+108,left+248,top+294,0xFF344553);g.fill(left+8,top+295,left+W-8,top+296,0xFF344553);
        g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        // Search changes selection without rebuilding the screen: keep controls consistent with it.
        if(!buildMode && buyButton!=null && evolveButton!=null){
            var c=selected(); var album=view.album();
            buyButton.active=view.editable()&&view.canShop()&&c!=null&&c.rarity<=view.maxRarity()
                    &&album.owned(c)<100000&&view.coins()>=c.price();
            evolveButton.active=view.editable()&&view.canShop()&&c!=null&&album.level(c)<CardAlbum.MAX_LEVEL
                    &&album.owned(c)>Math.max(1,album.equipped(c))&&view.coins()>=album.cost(CardAlbum.Action.EVOLVE,c);
        }
        super.render(g,mx,my,dt);
        mx=(int)logicalX(mx);my=(int)logicalY(my);
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1.0f);
        var a=view.album();
        if(buildMode){renderBuilds(g);g.pose().popPose();return;}
        g.drawString(font,ArcanaText.t("title"),left+10,top+9,0xFF75F0D7);
        g.drawString(font,ArcanaText.t("deck",a.deck().size(),Math.min(a.slots(),view.maxSlots()),fmt(a.sale()),Economy.abbreviated(view.coins())),left+10,top+19,0xFFFFD773);
        for(int i=0;i<12;i++){
            int x=left+12+i*STEP,y=top+34;boolean unlocked=i<Math.min(a.slots(),view.maxSlots());
            FluxCard equipped=i<a.deck().size()?FluxCard.byId(a.deck().get(i)):null;
            int color=unlocked?(equipped!=null?COLORS[equipped.rarity]:0xFF597185):0xFF4A4F58;
            FluxUi.tile(g,x,y,CELL,38,color);
            if(!unlocked){g.renderOutline(x+13,y+13,9,12,0xFF9AA4B2);g.fill(x+11,y+21,x+24,y+30,0xFF727D89);g.fill(x+16,y+23,x+19,y+27,0xFF17212C);}
            else if(i<a.deck().size()){
                FluxCard c=equipped;if(c!=null){g.blit(MineFlux.id("textures/gui/cards/"+c.id()+".png"),x+4,y+1,26,36,0,0,128,176,128,176);
                    g.fill(x+1,y+32,x+34,y+37,0xCC10151D);g.drawCenteredString(font,"×"+a.equipped(c),x+17,y+30,COLORS[c.rarity]);}
            }else g.drawCenteredString(font,"+",x+17,y+13,0xFF90A0B2);
        }
        g.drawString(font,ArcanaText.t("collection",Arrays.stream(FluxCard.values()).filter(c->a.owned(c)>0).count()),left+8,top+108,0xFFE4C983);
        var cards=filtered();FluxCard hover=null;
        if(cards.isEmpty())g.drawString(font,ArcanaText.t("empty"),left+14,top+130,0xFFB8C7D2);
        page=Math.clamp(page,0,pageCount()-1);
        for(int i=page*PAGE_SIZE;i<Math.min(cards.size(),(page+1)*PAGE_SIZE);i++){
            int local=i-page*PAGE_SIZE,col=local%5,row=local/5,x=left+8+col*47,y=top+120+row*70;FluxCard c=cards.get(i);
            int border=COLORS[c.rarity];g.fill(x,y,x+44,y+68,0xFF211A31);g.renderOutline(x,y,44,68,border);
            if(i==selected)g.renderOutline(x-1,y-1,46,70,0xFFFFE68A);
            g.blit(MineFlux.id("textures/gui/cards/"+c.id()+".png"),x+2,y+2,40,55,0,0,128,176,128,176);
            if(a.owned(c)==0)g.fill(x+2,y+2,x+42,y+57,0xAA15101F);
            g.drawCenteredString(font,a.owned(c)==0?"?":(a.owned(c)-a.equipped(c))+"/"+a.equipped(c),x+22,y+58,border);
            if(mx>=x&&mx<x+44&&my>=y&&my<y+68)hover=c;
        }
        g.drawCenteredString(font,(page+1)+" / "+pageCount(),left+124,top+268,0xFFE4C983);
        FluxCard c=selected();
        if(c!=null){
            int x=left+258;
            g.blit(MineFlux.id("textures/gui/cards/"+c.id()+".png"),x,top+116,80,110,0,0,128,176,128,176);
            g.renderOutline(x-1,top+115,82,112,a.shadows().contains(c.id())?0xFFE879F9:COLORS[c.rarity]);
            if(a.shadows().contains(c.id()))g.drawCenteredString(font,ArcanaText.t("shadow"),x+40,top+215,0xFFE879F9);
            int d=x+87;
            g.drawWordWrap(font,Component.literal(c.numeral+" · ").append(ArcanaText.name(c)),d,top+116,113,COLORS[c.rarity]);
            g.drawString(font,ArcanaText.t("rarity_level",ArcanaText.rarity(c.rarity),a.level(c)),d,top+144,0xFFE4D7F1);
            g.drawString(font,ArcanaText.t("owned",a.owned(c)),d,top+157,0xFFB9CEDD);
            g.drawString(font,ArcanaText.t("equipped",a.equipped(c)),d,top+168,0xFFB9CEDD);
            g.drawString(font,ArcanaText.t("pack",fmt(100*a.offerChance(c,view.maxRarity()))),d,top+181,0xFFE4C983);
            g.drawString(font,ArcanaText.t("price",c.price()),d,top+194,0xFFFFD773);
            var synergy=ProgressionCatalog.synergy(view.activeSynergy());
            if(synergy!=null)g.drawString(font,ArcanaText.t("synergy"),d,top+207,0xFF67E8F9);
            g.drawWordWrap(font,ArcanaText.description(c,a.level(c)),x,top+232,198,0xFFE0E9EF);
            g.drawString(font,ArcanaText.t("equipped_factor",fmt(a.factor(c))),x,top+270,0xFFFFD773);
        }
        if(!view.editable())g.drawCenteredString(font,ArcanaText.t("locked"),left+W/2,top+282,0xFFFFC46B);
        else g.drawString(font,ArcanaText.t("hint",ClientSetup.CARD_INVENTORY_KEY.getTranslatedKeyMessage()),left+8,top+284,0xFF91A7B6);
        if(hover!=null)g.renderTooltip(font,tooltip(hover),Optional.empty(),mx,my);
        else if(mx>=left+345&&mx<left+460&&my>=top+205&&my<top+226&&!view.activeSynergy().isEmpty()){
            var synergy=ProgressionCatalog.synergy(view.activeSynergy());
            if(synergy!=null)g.renderTooltip(font,List.of(Component.translatable(synergy.nameKey()),Component.translatable(synergy.descKey())),Optional.empty(),mx,my);
        }
        ArcanaReveal.render(g);
        g.pose().popPose();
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
            var modules=build.modules().isEmpty()?null:build.modules().get().validated();
            if(build.modules().isEmpty()){
                g.drawString(font,Component.translatable("gui.mineflux.build.modules.legacy"),left+16,top+200,0xFFB8C7D2);
            }else if(modules==null){
                g.drawString(font,Component.translatable("gui.mineflux.build.modules.invalid"),left+16,top+200,0xFFFFC46B);
            }else if(gear!=null){
                int y=200;
                for(var slot:ToolModule.Slot.values()){
                    ToolModule module=ToolModule.byId(modules.id(slot));
                    Component name=Component.translatable(module==null?"gui.mineflux.build.modules.none":module.nameKey());
                    String key=switch(slot){
                        case HEAD -> "gui.mineflux.build.modules.head";
                        case CORE -> "gui.mineflux.build.modules.core";
                        case SOCKET -> "gui.mineflux.build.modules.socket";
                    };
                    g.drawString(font,Component.translatable(key,name),left+16,top+y,0xFFB8C7D2);
                    y+=17;
                }
            }
        }
        if(!view.editable()||!view.canShop())g.drawCenteredString(font,Component.translatable("gui.mineflux.build.locked"),
                width/2,top+277,0xFFFFC46B);
        else g.drawCenteredString(font,Component.translatable("gui.mineflux.build.hint"),
                width/2,top+277,0xFF91A7B6);
    }
    private List<Component> tooltip(FluxCard c){
        var a=view.album();
        var details=new ArrayList<Component>(List.of(ArcanaText.name(c).copy().append(" · ").append(ArcanaText.rarity(c.rarity)),
            ArcanaText.t("level",a.level(c),kindLabel(c.kind.ordinal())),
            ArcanaText.t("copies",a.owned(c)-a.equipped(c),a.equipped(c)),
            ArcanaText.t("factor",fmt(c.factor(a.level(c)))),ArcanaText.ability(c),ArcanaText.description(c,a.level(c)),
            ArcanaText.t("acquisition"),ArcanaText.shadow(c).copy().withColor(0xE879F9)));
        if(c.kind==FluxCard.Kind.VENDA)details.add(ArcanaText.t("sale_curve",fmt(CardAlbum.SALE_FULL_PRODUCT)));
        return List.copyOf(details);
    }
    @Override public boolean isPauseScreen(){return false;}
}
