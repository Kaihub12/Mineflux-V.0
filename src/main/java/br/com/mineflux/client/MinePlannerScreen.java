package br.com.mineflux.client;

import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Terminal do Operador. Planejar é consultar; desbloquear nunca abre uma rodada. */
final class MinePlannerScreen extends Screen {
    private static final int READY=0xFF9FE9D5, TEXT=0xFFE2E8F0, MUTED=0xFF9FB2C2, GOLD=0xFFFFD080;
    private final EnumMap<Mine,FluxButton> selectors=new EnumMap<>(Mine.class);
    private int sendCooldown;
    private Mine selected=Mine.IRON;
    private boolean initialSelectionDone;
    private MinePlannerLayout layout;
    private NumberFormat numbers;
    private FluxButton done,receipt,sample,primary,cancel,confirm;
    private enum Control { MINE, DONE, RECEIPT, SAMPLE, PRIMARY, CANCEL, CONFIRM }
    private enum Intent { NONE, ENTER, UNLOCK }
    private Intent primaryIntent=Intent.NONE;
    private record FocusKey(Control control,Mine mine) {}
    private FocusKey resizeFocus;

    private record Snapshot(Network.MineState mineState,int level,int unlocked,long coins){
        static Snapshot latest(){
            return new Snapshot(ClientHandlers.mining,ClientHandlers.level,ClientHandlers.unlocked,ClientHandlers.coins);
        }
        MineAccessPlan plan(){
            return mineState==null?null:MineAccessPlan.of(level,unlocked,coins,mineState.round(),mineState.unlockCosts());
        }
    }
    /** A meta só descreve a progressão do recibo mostrado; nunca representa uma autorização. */
    private record Goal(Mine next, Mine previous, boolean pending) {
        static Goal from(MineAccessPlan plan, MiningRound round){
            if(plan==null||round==null||round.active())return null;
            var next=plan.next().orElse(null);
            if(next==null)return null;
            if(!round.exists())return new Goal(next.mine(),null,false);
            if(round.id().isBlank()||round.mine()<0||round.mine()>=Mine.values().length)return null;
            return new Goal(next.mine(),Mine.byId(round.mine()),round.pending());
        }
        Component label(){
            var name=shortName(next);
            if(previous==null)return t("first_goal",name);
            if(pending)return t("goal_after_sale",name);
            return t("next_goal",name,shortName(previous));
        }
    }

    /** Cotação exibida, revalidada ao clicar; não altera carteira ou seleção local. */
    private record Quote(Mine mine,long cost,String roundId){}
    private Snapshot shown;
    private MineAccessPlan plan;
    private Goal goal;
    private Quote quote;

    MinePlannerScreen() { super(t("title")); }

    private static Component t(String key,Object... args){
        return Component.translatable("gui.mineflux.mineplan."+key,args);
    }
    private static String mineKey(Mine mine){
        return "mine.mineflux."+mine.name().toLowerCase(Locale.ROOT);
    }
    private static Component mineName(Mine mine) {return Component.translatable(mineKey(mine));}
    private static Component shortName(Mine mine) {return Component.translatable(mineKey(mine)+".short");}
    private String amount(long n) {return numbers.format(n);}
    private boolean inHub(){return minecraft.level!=null&&minecraft.level.dimension().equals(HubManager.HUB);}

    @Override public void resize(Minecraft client,int width,int height){
        resizeFocus=focusKey();
        super.resize(client,width,height);
    }

    @Override protected void init(){
        layout=MinePlannerLayout.at(width,height);
        var language=minecraft.getLanguageManager().getSelected();
        numbers=NumberFormat.getIntegerInstance(Locale.forLanguageTag(language.replace('_','-')));
        selectors.clear();
        for(Mine mine:Mine.values()){
            Component label=layout.compact()?shortName(mine):t("select");
            var b=button(layout.selector(mine.ordinal()),label,()->select(mine));
            b.setTooltip(Tooltip.create(mineName(mine).copy().append(" · ").append(Component.translatable(mineKey(mine)+".info"))));
            selectors.put(mine,b);
        }
        done=button(layout.button(0),Component.translatable("gui.done"),this::onClose);
        receipt=button(layout.button(1),t(layout.compact()?"receipt_short":"receipt"),this::openReceipt);
        sample=button(layout.button(2),t(layout.compact()?"sample_short":"sample_action"),this::startSample);
        sample.setTooltip(Tooltip.create(Component.translatable("contract.mineflux.strata.details")));
        primary=button(layout.button(3),t("details"),()->request(selected));
        cancel=button(layout.button(4),t("cancel"),this::cancelQuote);
        confirm=button(layout.button(5),t("confirm"),this::confirmUnlock);
        sync(true);
        focus(resizeFocus);
        resizeFocus=null;
    }

    private FluxButton button(MinePlannerLayout.Box box,Component label,Runnable action){
        return addRenderableWidget(new FluxButton(layout.left()+layout.px(box.x()),layout.top()+layout.px(box.y()),
                Math.max(1,layout.px(box.width())),Math.max(1,layout.px(box.height())),label,b->action.run()));
    }

    private void select(Mine mine){
        if(quote!=null)return;
        initialSelectionDone=true;
        selected=mine;
        updateControls(true);
    }

    private FocusKey focusKey(){
        var current=getFocused();
        if(current==null)return null;
        for(var entry:selectors.entrySet())if(current==entry.getValue())return new FocusKey(Control.MINE,entry.getKey());
        if(current==done)return new FocusKey(Control.DONE,null);
        if(current==receipt)return new FocusKey(Control.RECEIPT,null);
        if(current==sample)return new FocusKey(Control.SAMPLE,null);
        if(current==primary)return new FocusKey(Control.PRIMARY,selected);
        if(current==cancel)return new FocusKey(Control.CANCEL,null);
        if(current==confirm)return new FocusKey(Control.CONFIRM,null);
        return null;
    }

    private void focus(FocusKey key){
        FluxButton preferred=key==null?null:switch(key.control()){
            case MINE -> selectors.get(key.mine());
            case DONE -> done;
            case RECEIPT -> receipt;
            case SAMPLE -> sample;
            case PRIMARY -> key.mine()==selected?primary:null;
            case CANCEL -> cancel;
            case CONFIRM -> confirm;
        };
        if(preferred==null||!preferred.visible||!preferred.active)
            preferred=quote==null?selectors.get(selected):cancel;
        setInitialFocus(preferred);
    }

    private void sync(boolean force){
        var now=Snapshot.latest();
        boolean changed=force||!now.equals(shown);
        boolean moveProvisionalFocus=false;
        if(changed){
            shown=now;
            plan=shown.plan();
            goal=plan==null?null:Goal.from(plan,shown.mineState().round());
            // Resolve a aba inicial uma vez. Um pacote posterior altera somente o
            // destaque/explicação da meta; até uma escolha prévia ao sync permanece.
            if(!initialSelectionDone&&plan!=null){
                initialSelectionDone=true;
                if(goal!=null&&goal.next()!=selected){
                    moveProvisionalFocus=getFocused()==selectors.get(selected);
                    selected=goal.next();
                }
            }
        }
        updateControls(changed);
        if(moveProvisionalFocus)focus(new FocusKey(Control.MINE,selected));
    }

    private void updateControls(boolean changed){
        boolean normal=quote==null;
        boolean allow=normal&&sendCooldown==0&&inHub(), active=activeRound();
        for(var e:selectors.entrySet()){
            var b=e.getValue();
            b.active=normal;
            if(!layout.compact()&&changed)b.setMessage(t(e.getKey()==selected?"selected":"select"));
        }
        var row=plan==null?null:plan.at(selected);
        var intent=row==null?Intent.NONE:row.unlocked()?Intent.ENTER:Intent.UNLOCK;
        var current=getFocused();
        boolean targetChanged=current==primary&&primaryIntent!=intent;
        if(changed){
            primaryIntent=intent;
            primary.setMessage(t(switch(intent){
                case NONE -> "details";
                case ENTER -> layout.compact()?"enter_short":"enter";
                case UNLOCK -> "unlock";
            }));
            primary.setTooltip(Tooltip.create(mineName(selected)));
        }
        primary.visible=normal;
        primary.active=allow&&!active&&row!=null&&(row.readyToEnter()||row.canUnlock());
        done.visible=sample.visible=receipt.visible=normal;
        done.active=normal;
        receipt.active=normal&&pendingSale();
        sample.active=allow&&!active&&plan!=null&&plan.at(Mine.IRON).readyToEnter();
        cancel.visible=confirm.visible=!normal;
        cancel.active=!normal;
        confirm.active=!normal&&sendCooldown==0&&inHub()&&validQuote(plan,shown,quote)&&!active;
        // Se a ação muda de nome, entra em espera ou deixa de ser permitida, a tecla
        // mantida não compra nem passa de Desbloquear a Entrar. Selecionar não envia nada.
        // O mouse Vanilla pode focar o widget clicado DEPOIS do seu callback.
        // No tick seguinte retira também esse foco tardio de controles que ficaram ocultos.
        if(targetChanged||current instanceof FluxButton b&&(!b.active||!b.visible))
            focus(null);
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
        focus(new FocusKey(Control.MINE,selected));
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
        FluxUi.frame(g,0,0,layout.width(),layout.height(),0xFF55E8E4);
        for(Mine mine:Mine.values()){
            var box=layout.tile(mine.ordinal());
            int color=br.com.mineflux.core.MineTheme.of(mine).color;
            if(!layout.compact())FluxUi.tile(g,box.x(),box.y(),box.width(),box.height(),color);
            // A sugestão não muda a seleção escolhida pelo jogador.
            if(goal!=null&&goal.next()==mine)
                g.renderOutline(box.x()-1,box.y()-1,box.width()+2,box.height()+2,GOLD);
        }
        g.pose().popPose();
    }

    private void push(GuiGraphics g){
        g.pose().pushPose();
        g.pose().translate(layout.left(),layout.top(),0);
        g.pose().scale(layout.scale(),layout.scale(),1);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        super.render(g,mx,my,dt);
        push(g);
        var box=layout.tile(selected.ordinal());
        g.renderOutline(box.x(),box.y(),box.width(),box.height(),READY);
        g.drawCenteredString(font,title,layout.width()/2,layout.compact()?5:8,READY);
        int w=layout.width()-28;
        int header=layout.compact()?16:25;
        if(plan==null){
            line(g,t("syncing"),14,header,w,MUTED);
        }else{
            line(g,t("profile",shown.level(),amount(shown.coins())),14,header,w,TEXT);
            if(goal!=null)line(g,goal.label(),14,header+11,w,GOLD);
        }
        if(layout.compact()){
            var row=plan==null?null:plan.at(selected);
            line(g,t("selection",mineName(selected)),14,77,w,READY);
            if(row!=null){
                line(g,requirement(row),14,89,w,TEXT);
                line(g,status(row),14,100,w,row.readyToEnter()?READY:MUTED);
            }
        }else{
            for(Mine mine:Mine.values())tile(g,mine,plan==null?null:plan.at(mine));
            if(quote==null)line(g,t("selection",mineName(selected)),14,265,w,READY);
        }
        int footer=layout.compact()?112:265;
        if(quote!=null){
            line(g,t("quote",mineName(quote.mine()),amount(quote.cost())),14,footer,w,GOLD);
            line(g,t(validQuote(plan,shown,quote)?"quote_note_short":"quote_changed_short"),14,footer+11,w,MUTED);
        }else{
            line(g,footer(),14,footer+11,w,pendingSale()?GOLD:MUTED);
        }
        g.pose().popPose();
    }

    private void tile(GuiGraphics g,Mine mine,MineAccessPlan.Entry row){
        var box=layout.tile(mine.ordinal());
        int x=box.x()+8,y=box.y();
        line(g,mineName(mine),x,y+6,101,br.com.mineflux.core.MineTheme.of(mine).color);
        if(row==null){
            line(g,Component.translatable(mineKey(mine)+".info"),x,y+23,193,MUTED);
            return;
        }
        line(g,requirement(row),x,y+23,194,TEXT);
        line(g,status(row),x,y+34,194,row.readyToEnter()?READY:row.canUnlock()?TEXT:MUTED);
    }

    private Component requirement(MineAccessPlan.Entry row){
        return row.unlocked()?t("requirements_open_short",row.requiredLevel())
                :t("requirements_short",row.requiredLevel(),amount(row.unlockCost()));
    }

    private Component status(MineAccessPlan.Entry row){
        return switch(row.eligibility()){
            case READY -> t("already_open");
            case CAN_UNLOCK -> t("can_unlock");
            case NEED_LEVEL -> t("need_level",row.levelsMissing());
            case NEED_COINS -> t("need_coins",amount(row.coinsMissing()));
            case NEED_BOTH -> t("need_both",row.levelsMissing(),amount(row.coinsMissing()));
            case PENDING_SALE -> t("pending");
        };
    }

    private Component footer(){
        if(plan==null)return t(layout.compact()?"sync_note_short":"sync_note");
        if(sendCooldown>0)return t("sent");
        if(activeRound())return t("active");
        if(pendingSale())return t(layout.compact()?"pending_short":"pending");
        return t(layout.compact()?"help_short":"help");
    }

    /** Nenhum zoom adicional nas linhas; em modo compacto todo requisito cabe em duas linhas. */
    private void line(GuiGraphics g,Component text,int x,int y,int maxWidth,int color){
        int end=layout.footerY();
        for(var part:font.split(text,maxWidth)){
            if(y+font.lineHeight>end)return;
            g.drawString(font,part,x,y,color);
            y+=font.lineHeight;
        }
    }

    @Override public boolean isPauseScreen(){return false;}
}
