package br.com.mineflux.client;

import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.DuoNet;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DuoScreen extends Screen {
    private static DuoNet.Notice offer;
    private static long deadline;
    private int left,top,mine;
    private EditBox name;
    private static Component t(String key,Object...args){return Component.translatable("duo.mineflux."+key,args);}
    private static Component label(int i){return Component.translatable("mine.mineflux."+Mine.byId(i).name().toLowerCase(Locale.ROOT));}
    DuoScreen(){super(t("title"));}
    static void reset(){offer=null;}
    public static void receive(DuoNet.Notice v){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null)return;
        if(v.state()==0 || v.state()==3){
            if(offer!=null && offer.token().equals(v.token())){
                reset();
                if(mc.screen instanceof DuoScreen)mc.setScreen(null);
                if(v.state()==0)mc.player.displayClientMessage(t("closed"),true);
            }
            return;
        }
        offer=v;
        deadline=mc.level.getGameTime()+600;
        if(mc.screen instanceof DuoScreen)mc.setScreen(new DuoScreen());
        mc.player.displayClientMessage(t(v.state()==1?"sent":"received",v.other(),label(v.mine()),ClientSetup.duoKey()),false);
    }
    private void send(int op){
        if(op==0){
            if(name.getValue().isBlank())return;
            PacketDistributor.sendToServer(new DuoNet.Action(0,name.getValue().trim(),mine,DuoNet.EMPTY));
        }else if(offer!=null)PacketDistributor.sendToServer(new DuoNet.Action(op,"",offer.mine(),offer.token()));
        onClose();
    }
    @Override protected void init(){
        left=(width-254)/2;top=(height-158)/2;
        if(offer==null){
            String value=name==null?"":name.getValue();
            name=addRenderableWidget(new EditBox(font,left+15,top+47,224,19,t("name")));
            name.setMaxLength(16);name.setValue(value);setInitialFocus(name);
            addRenderableWidget(new FluxButton(left+12,top+75,230,20,label(mine),b->{
                mine=(mine+1)%Mine.values().length;
                b.setMessage(label(mine));
            }));
            addRenderableWidget(new FluxButton(left+12,top+126,230,20,t("invite"),b->send(0)));
        }else{
            if(offer.state()==2)addRenderableWidget(new FluxButton(left+12,top+126,112,20,t("accept"),b->send(1)));
            addRenderableWidget(new FluxButton(left+(offer.state()==2?130:12),top+126,offer.state()==2?112:230,20,
                    t(offer.state()==2?"decline":"cancel"),b->send(2)));
        }
    }
    @Override public void tick(){
        if(minecraft.level==null||minecraft.level.dimension()!=HubManager.HUB)onClose();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float dt){}
    @Override public void render(GuiGraphics g,int x,int y,float dt){
        g.fill(0,0,width,height,0x800d2442);
        g.fill(left,top,left+254,top+158,0xff153656);
        g.fill(left,top,left+254,top+3,0xff69f6df);
        g.drawString(font,title,left+12,top+13,0xff84fff1);
        if(offer==null){
            g.drawString(font,t("name"),left+13,top+33,0xfff4ffff);
            g.drawWordWrap(font,t("cycle"),left+14,top+101,226,0xffd6edff);
        }else{
            int seconds=(int)Math.clamp((deadline-minecraft.level.getGameTime()+19)/20,0,30);
            g.drawCenteredString(font,t(offer.state()==1?"waiting":"from",offer.other()),width/2,top+37,0xffffffff);
            g.drawCenteredString(font,label(offer.mine()),width/2,top+55,0xffffda68);
            g.drawCenteredString(font,t("time",seconds),width/2,top+73,0xff84fff1);
            g.fill(left+12,top+87,left+12+seconds*230/30,top+90,0xff5ce8d1);
            g.drawWordWrap(font,t("immediate"),left+14,top+99,226,0xffd6edff);
        }
        super.render(g,x,y,dt);
    }
}
