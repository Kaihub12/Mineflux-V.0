package br.com.mineflux.client;

import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Terminal do Operador. Planejar é consultar; desbloquear nunca abre uma rodada. */
final class MinePlannerScreen extends Screen {
    private static final int W=452, H=322, READY=0xFF9FE9D5, TEXT=0xFFE2E8F0, MUTED=0xFF9FB2C2, GOLD=0xFFFFD080;
    private final EnumMap<Mine,FluxButton> actions=new EnumMap<>(Mine.class);
    private int left,top,sendCooldown;
    private float scale=1;
    private NumberFormat numbers;
    private FluxButton done,receipt,sample,cancel,confirm;

    private record Snapshot(Network.MineState mineState,int level,int unlocked,long coins){
        static Snapshot latest(){
            return new Snapshot(ClientHandlers.mining,ClientHandlers.level,ClientHandlers.unlocked,ClientHandlers.coins);
        }
        MineAccessPlan plan(){
            return mineState==null?null:MineAccessPlan.of(level,unlocked,coins,mineState.round(),mineState.unlockCosts());
        }
    }
    /** Cotação exibida, revalidada ao clicar; não altera carteira ou seleção local. */
    private record Quote(Mine mine,long cost,String roundId){}
    private Snapshot shown;
    private MineAccessPlan plan;
    private Quote quote;

    MinePlannerScreen() { super(t("title")); }

    private static Component t(String key,Object... args){
        return Component.translatable("gui.mineflux.mineplan."+key,args);
    }
    private static String mineKey(Mine mine){
        return "mine.mineflux."+mine.name().toLowerCase(Locale.ROOT);
    }
    private static Component mineName(Mine mine) {return Component.translatable(mineKey(mine));}
    private int s(int n){return Math.round(n*scale);}
    private static int tileX(Mine mine) { return 12+216*(mine.ordinal()%2); }
    private static int tileY(Mine mine) { return 49+53*(mine.ordinal()/2); }
    private String amount(long n) {return numbers.format(n);}
    private boolean inHub(){return minecraft.level!=null&&minecraft.level.dimension().equals(HubManager.HUB);}

    @Override protected void init(){
        scale=Math.max(.1F,Math.min(1F,Math.min((width-12F)/W,(height-12F)/H)));
        left=(width-s(W))/2;
        top=(height-s(H))/2;
        var language=minecraft.getLanguageManager().getSelected();
        numbers=NumberFormat.getIntegerInstance(Locale.forLanguageTag(language.replace('_','-')));
        actions.clear();
        for(Mine mine:Mine.values()){
            var button=button(tileX(mine)+110,tileY(mine)+4,93,16,t("details"),()->request(mine));
            button.setTooltip(Tooltip.create(Component.translatable(mineKey(mine)+".info")));
            actions.put(mine,button);
        }
        done=button(12,296,104,18,Component.translatable("gui.done"),this::onClose);
        receipt=button(124,296,104,18,t("receipt"),this::openReceipt);
        sample=button(236,296,204,18,Component.translatable("contract.mineflux.strata.enter"),this::startSample);
        sample.setTooltip(Tooltip.create(Component.translatable("contract.mineflux.strata.details")));
        cancel=button(12,296,153,18,t("cancel"),this::cancelQuote);
        confirm=button(218,296,222,18,t("confirm"),this::confirmUnlock);
        sync(true);
        setInitialFocus(quote==null?done:cancel);
    }

    private FluxButton button(int x,int y,int w,int h,Component label,Runnable action){
        return addRenderableWidget(new FluxButton(left+s(x),top+s(y),Math.max(1,s(w)),Math.max(1,s(h)),label,b->action.run()));
    }

    private void sync(boolean force){
        var now=Snapshot.latest();
        boolean changed=force||!now.equals(shown);
        if(changed){
            shown=now;
            plan=shown.plan();
        }
        if(changed||sendCooldown==0) updateControls(changed);
    }

    private void updateControls(boolean changed){
        boolean normal=quote==null;
        boolean allow=normal&&sendCooldown==0&&inHub(), active=activeRound();
        for(Mine mine:Mine.values()){
            var button=actions.get(mine);
            var row=plan==null?null:plan.at(mine);
            if(changed)button.setMessage(t(row==null?"details":row.unlocked()?"enter":"unlock"));
            button.active=allow&&!active&&row!=null&&(row.readyToEnter()||row.canUnlock());
        }
        done.visible=sample.visible=receipt.visible=normal;
        done.active=normal;
        receipt.active=normal&&pendingSale();
        sample.active=allow&&!active&&plan!=null&&plan.at(Mine.IRON).readyToEnter();
        cancel.visible=confirm.visible=!normal;
        cancel.active=!normal;
        confirm.active=!normal&&sendCooldown==0&&inHub()&&validQuote(plan,shown,quote)&&!active;
    }

    private static boolean validQuote(MineAccessPlan fresh,Snapshot snapshot,Quote q){
        if(fresh==null||snapshot==null||snapshot.mineState()==null||q==null)return false;
        var row=fresh.at(q.mine());
        return snapshot.mineState().round().id().equals(q.roundId())
                &&row.canUnlock()&&row.unlockCost()==q.cost();
    }

    private boolean activeRound(){return shown!=null&&shown.mineState()!=null&&shown.mineState().round().active();}
    private boolean pendingSale(){return shown!=null&&shown.mineState()!=null&&shown.mineState().round().pending();}

    private void request(Mine mine){
        if(quote!=null||sendCooldown>0||plan==null||!inHub())return;
        var was=plan.at(mine);
        var latest=Snapshot.latest();
        var fresh=latest.plan();
        if(fresh==null||latest.mineState().round().active())return;
        var row=fresh.at(mine);
        // A ação continua a que o jogador leu. Nunca converte um clique de entrada em gasto.
        if(was.unlocked()!=row.unlocked()||was.unlockCost()!=row.unlockCost()){
            sync(true);
            return;
        }
        if(row.readyToEnter()){
            sendCooldown=12;
            updateControls(false);
            PacketDistributor.sendToServer(new Network.Action(ServerActions.ENTER_MINE+mine.ordinal()));
        }else if(row.canUnlock()){
            quote=new Quote(mine,row.unlockCost(),latest.mineState().round().id());
            updateControls(false);
            setInitialFocus(cancel);
        }
    }

    private void cancelQuote(){
        quote=null;
        sync(true);
        setInitialFocus(done);
    }

    private void confirmUnlock(){
        var latest=Snapshot.latest();
        if(sendCooldown>0||!inHub()||!validQuote(latest.plan(),latest,quote)||latest.mineState().round().active()){
            sync(true);
            return;
        }
        int action=ServerActions.UNLOCK_MINE+quote.mine().ordinal();
        sendCooldown=12;
        cancelQuote();
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    private void openReceipt(){
        var state=ClientHandlers.mining;
        if(inHub()&&state!=null&&state.round().pending())
            PacketDistributor.sendToServer(new Network.Action(ServerActions.SHOW_ROUND));
    }

    private void startSample(){
        var latest=Snapshot.latest();
        var fresh=latest.plan();
        if(sendCooldown>0||quote!=null||!inHub()||fresh==null||latest.mineState().round().active()
                ||!fresh.at(Mine.IRON).readyToEnter())return;
        sendCooldown=12;
        updateControls(false);
        PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.ENTER_IRON_SAMPLE,latest.mineState().round().id(),0));
    }

    @Override public void tick(){
        super.tick();
        if(!inHub()){super.onClose();return;}
        if(sendCooldown>0)sendCooldown--;
        sync(false);
    }

    @Override public void onClose(){
        if(quote!=null){cancelQuote();return;}
        super.onClose();
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
        FluxUi.backdrop(g,width,height);
        push(g);
        FluxUi.frame(g,left,top,W,H,0xFF55E8E4);
        for(Mine mine:Mine.values()){
            int x=left+tileX(mine), y=top+tileY(mine);
            FluxUi.tile(g,x,y,211,47,br.com.mineflux.core.MineTheme.of(mine).color);
            if(plan!=null&&plan.next().filter(row->row.mine()==mine).isPresent())
                g.renderOutline(x,y,211,47,GOLD);
        }
        g.pose().popPose();
    }

    private void push(GuiGraphics g){
        g.pose().pushPose();
        g.pose().translate(left*(1-scale),top*(1-scale),0);
        g.pose().scale(scale,scale,1);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        super.render(g,mx,my,dt);
        push(g);
        g.drawCenteredString(font,title,left+W/2,top+8,READY);
        if(plan==null){
            line(g,t("syncing"),14,26,W-28,MUTED);
        }else{
            line(g,t("profile",shown.level(),amount(shown.coins())),14,26,W-28,TEXT);
            if(plan.next().isPresent())
                line(g,t(pendingSale()?"suggestion_after_sale":"suggestion",
                        mineName(plan.next().orElseThrow().mine())),14,37,W-28,GOLD);
            else if(!pendingSale()&&!activeRound())line(g,t("free_choice"),14,37,W-28,MUTED);
        }
        for(Mine mine:Mine.values())tile(g,mine,plan==null?null:plan.at(mine));
        if(quote!=null){
            line(g,t("quote",mineName(quote.mine()),amount(quote.cost())),14,268,W-28,GOLD);
            line(g,t(validQuote(plan,shown,quote)?"quote_note":"quote_changed"),14,280,W-28,MUTED);
        }else{
            line(g,footer(),14,269,W-28,pendingSale()?GOLD:MUTED);
        }
        g.pose().popPose();
    }

    private void tile(GuiGraphics g,Mine mine,MineAccessPlan.Entry row){
        int x=tileX(mine)+8,y=tileY(mine);
        line(g,mineName(mine),x,y+6,101,br.com.mineflux.core.MineTheme.of(mine).color);
        if(row==null){
            line(g,Component.translatable(mineKey(mine)+".info"),x,y+23,193,MUTED);
            return;
        }
        var requirement=row.unlocked()?t("requirements_open",row.requiredLevel())
                :t("requirements",row.requiredLevel(),amount(row.unlockCost()));
        line(g,requirement,x,y+23,194,TEXT);
        Component status=switch(row.eligibility()){
            case READY -> t("already_open");
            case CAN_UNLOCK -> t("can_unlock");
            case NEED_LEVEL -> t("need_level",row.levelsMissing());
            case NEED_COINS -> t("need_coins",amount(row.coinsMissing()));
            case NEED_BOTH -> t("need_both",row.levelsMissing(),amount(row.coinsMissing()));
            case PENDING_SALE -> t("pending");
        };
        line(g,status,x,y+34,194,row.readyToEnter()?READY:row.canUnlock()?TEXT:MUTED);
    }

    private Component footer(){
        if(plan==null)return t("sync_note");
        if(sendCooldown>0)return t("sent");
        if(activeRound())return t("active");
        if(pendingSale())return t("pending");
        return t("help");
    }

    /** Mantém nomes/extremos numericamente inteiros sem ocupar o botão vizinho. */
    private void line(GuiGraphics g,Component text,int x,int y,int maxWidth,int color){
        int measured=font.width(text);
        if(measured<=maxWidth){g.drawString(font,text,left+x,top+y,color);return;}
        float shrink=(float)maxWidth/measured;
        g.pose().pushPose();
        g.pose().translate(left+x,top+y,0);
        g.pose().scale(shrink,shrink,1);
        g.drawString(font,text,0,0,color);
        g.pose().popPose();
    }

    @Override public boolean isPauseScreen(){return false;}
}
