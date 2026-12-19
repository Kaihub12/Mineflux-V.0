package br.com.mineflux.client;

import br.com.mineflux.core.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Sessão inteiramente local. Nenhuma ação envia pacote ao servidor. */
final class TrainingScreen extends Screen {
    private final Screen parent;
    private Gear gear=Gear.INDUSTRIAL;
    private int rank=1,selected=17,step=0;
    private final int[] cards={-1,-1,-1};
    private TrainingSession session=new TrainingSession(gear,rank,List.of(),42);
    private int left,top,w,h,tile,gridX,gridY;
    private FluxButton mine,tool,card;
    TrainingScreen(Screen parent){super(t("title"));this.parent=parent;}
    private static Component t(String key,Object... args){return Component.translatable("training.mineflux."+key,args);}
    private void reset(){
        var deck=new ArrayList<FluxCard>();for(int i:cards)if(i>=0)deck.add(TrainingSession.CARDS.get(i));
        session=new TrainingSession(gear,rank,deck,42);selected=17;rebuildWidgets();
    }
    private FluxButton button(int x,int y,int w,Component label,Runnable run){
        var b=new FluxButton(x,y,w,18,label,v->run.run());addRenderableWidget(b);return b;
    }
    @Override protected void init(){
        w=Math.min(400,width-12);h=Math.min(246,height-12);left=(width-w)/2;top=(height-h)/2;
        int half=(w-24)/2;
        button(left+10,top+28,half,Component.translatable("item.mineflux."+gear.id),()->{gear=Gear.values()[(gear.ordinal()+1)%Gear.values().length];reset();});
        button(left+14+half,top+28,half,t("rank",rank),()->{rank=rank%Gear.MAX_LEVEL+1;reset();});
        int cw=(w-28)/3;
        for(int i=0;i<3;i++){int slot=i;int c=cards[i];var card=c<0?null:TrainingSession.CARDS.get(c);
            Component label=card==null?t("empty",i+1):Component.literal(card.numeral+" ").append(ArcanaText.name(card));
            button(left+10+i*(cw+4),top+50,cw,label,()->{cards[slot]=(cards[slot]+2)%(TrainingSession.CARDS.size()+1)-1;reset();});}
        tile=Math.max(9,Math.min(21,(h-151)/5));gridX=left+10;gridY=top+74;
        int right=gridX+tile*7+8,rw=left+w-10-right;
        mine=button(right,gridY,rw,t("mine"),()->{if(session.mine(selected)>0&&step==1)step=2;});
        tool=button(right,gridY+20,rw,t("tool"),()->activate(ActivePowers.Slot.TOOL));
        card=button(right,gridY+40,rw,t("card"),()->activate(ActivePowers.Slot.CARD));
        button(right,gridY+60,rw,t("cycle"),()->session.cycleCard());
        button(right,gridY+80,rw,t("refill"),()->session.refill());
        int footer=top+h-23,third=(w-28)/3;
        button(left+10,footer,third,t("next"),()->{if(step==0||step==3||step==4)step=(step+1)%6;else if(step==5)step=0;});
        button(left+14+third,footer,third,t("reset"),()->{step=0;reset();});
        button(left+18+2*third,footer,third,Component.translatable("gui.mineflux.done"),this::onClose);
    }
    private void activate(ActivePowers.Slot slot){if(session.activate(slot,selected)>0&&step==2)step=3;}
    @Override public void tick(){
        session.advance();
        if(minecraft.level==null||minecraft.level.dimension()!=br.com.mineflux.hub.HubManager.HUB){onClose();return;}
        if(mine!=null)mine.active=session.ore(selected)!=null;
        if(tool!=null)tool.active=session.readiness(ActivePowers.Slot.TOOL)==ActivePowers.Readiness.READY&&session.ore(selected)!=null;
        if(card!=null)card.active=session.readiness(ActivePowers.Slot.CARD)==ActivePowers.Readiness.READY;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0&&x>=gridX&&x<gridX+tile*7&&y>=gridY&&y<gridY+tile*5){
            selected=(int)((y-gridY)/tile)*7+(int)((x-gridX)/tile);return true;
        }return super.mouseClicked(x,y,button);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
        g.fill(0,0,width,height,0xB008101A);g.fill(left,top,left+w,top+h,0xFA111C2B);g.renderOutline(left,top,w,h,0xFF496A83);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        super.render(g,mx,my,dt);
        g.drawCenteredString(font,title,left+w/2,top+7,0xFF7DEDE8);
        g.drawCenteredString(font,t("safe"),left+w/2,top+17,0xFF94A3B8);
        int[] colors={0xFFB8A79E,0xFFC87548,0xFFE0B83B,0xFFAA78D7};
        String[] symbols={"Fe","Cu","Au","Am"};
        for(int i=0;i<TrainingSession.COUNT;i++){
            int x=gridX+(i%7)*tile,y=gridY+(i/7)*tile;var ore=session.ore(i);
            g.fill(x+1,y+1,x+tile-1,y+tile-1,ore==null?0xFF253243:colors[ore.ordinal()]);
            if(ore!=null)g.drawCenteredString(font,symbols[ore.ordinal()],x+tile/2,y+(tile-8)/2,0xFF121A24);
            if(i==selected)g.renderOutline(x,y,tile,tile,0xFFFFFFFF);
        }
        int yy=gridY+Math.max(tile*5,98)+3;
        g.drawString(font,t("stats",session.mined(),session.energy(),HudNumber.shortValue(session.estimate())),left+10,yy,0xFFFAD67B);
        g.drawString(font,t("powers",Component.translatable(session.power(ActivePowers.Slot.TOOL).nameKey()),session.cost(ActivePowers.Slot.TOOL),Component.translatable(session.power(ActivePowers.Slot.CARD).nameKey()),session.cost(ActivePowers.Slot.CARD)),left+10,yy+11,0xFFBFD4E6);
        Component lesson=t("step."+step);
        if(session.cosmicPhase()!=CosmicSacrifice.Phase.READY||session.bonusSeconds()>0)
            lesson=t("cosmic_status",Component.translatable("training.mineflux.phase."+session.cosmicPhase().name().toLowerCase(Locale.ROOT)),session.bonusSeconds());
        g.drawWordWrap(font,lesson,left+10,yy+23,w-20,0xFFE0F0FF);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
