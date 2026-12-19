package br.com.mineflux.client;

import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.StrataSample;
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
import org.lwjgl.glfw.GLFW;

/** Terminal do Operador. Planejar é consultar; desbloquear nunca abre uma rodada. */
final class MinePlannerScreen extends Screen {
    private static final int READY=0xFF9FE9D5, TEXT=0xFFE2E8F0, MUTED=0xFF9FB2C2, GOLD=0xFFFFD080;
    private final EnumMap<Mine,FluxButton> selectors=new EnumMap<>(Mine.class);
    private int sendCooldown;
    private Mine selected=Mine.IRON;
    private boolean initialSelectionDone;
    private MinePlannerLayout layout;
    private NumberFormat numbers;
    private FluxButton done,receipt,briefButton,primary,cancel,confirm,normalMode,sampleMode;
    private enum Control { MINE, DONE, RECEIPT, BRIEFING, PRIMARY, CANCEL, CONFIRM, NORMAL_MODE, SAMPLE_MODE }
    private enum Intent { NONE, ENTER, UNLOCK }
    private Intent primaryIntent=Intent.NONE;
    private record FocusKey(Control control,Mine mine) {}
    private FocusKey resizeFocus,returnFocus;
    private final MinePlannerInput input=new MinePlannerInput();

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
    private enum BriefMode { NORMAL, SAMPLE }
    private record Briefing(String roundId,BriefMode mode){}
    private Snapshot shown;
    private MineAccessPlan plan;
    private Goal goal;
    private Quote quote;
    private Briefing briefing;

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
        var current=getFocused();
        resizeFocus=returnFocus!=null&&current instanceof FluxButton b&&(!b.active||!b.visible)?returnFocus:focusKey();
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
        briefButton=button(layout.button(2),t(layout.compact()?"brief.open_short":"brief.open"),this::openBriefing);
        briefButton.setTooltip(Tooltip.create(t("brief.tip")));
        primary=button(layout.button(3),t("details"),()->request(selected));
        normalMode=button(layout.button(6),t("brief.normal"),()->chooseMode(BriefMode.NORMAL));
        sampleMode=button(layout.button(7),t("brief.sample"),()->chooseMode(BriefMode.SAMPLE));
        cancel=button(layout.button(4),t("cancel"),this::cancelModal);
        confirm=button(layout.button(5),t("confirm"),this::confirmModal);
        sync(true);
        focus(resizeFocus);
        resizeFocus=null;
    }

    private FluxButton button(MinePlannerLayout.Box box,Component label,Runnable action){
        return addRenderableWidget(new FluxButton(layout.left()+layout.px(box.x()),layout.top()+layout.px(box.y()),
                Math.max(1,layout.px(box.width())),Math.max(1,layout.px(box.height())),label,b->action.run()));
    }

    private void select(Mine mine){
        if(modalOpen())return;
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
        if(current==briefButton)return new FocusKey(Control.BRIEFING,null);
        if(current==normalMode)return new FocusKey(Control.NORMAL_MODE,null);
        if(current==sampleMode)return new FocusKey(Control.SAMPLE_MODE,null);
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
            case BRIEFING -> briefButton;
            case NORMAL_MODE -> normalMode;
            case SAMPLE_MODE -> sampleMode;
            case PRIMARY -> key.mine()==selected?primary:null;
            case CANCEL -> cancel;
            case CONFIRM -> confirm;
        };
        if(preferred==null||!preferred.visible||!preferred.active)
            preferred=modalOpen()?cancel:selectors.get(selected);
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
            if(briefing!=null&&briefing.roundId()==null&&shown.mineState()!=null)
                briefing=new Briefing(shown.mineState().round().id(),briefing.mode());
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

    private boolean modalOpen(){return quote!=null||briefing!=null;}

    private void updateControls(boolean changed){
        boolean briefingOpen=briefing!=null;
        boolean normal=!modalOpen();
        boolean allow=normal&&sendCooldown==0&&inHub(), active=activeRound();
        for(var e:selectors.entrySet()){
            var b=e.getValue();
            b.active=normal;
            b.visible=!briefingOpen;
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
        done.visible=briefButton.visible=receipt.visible=normal;
        done.active=normal;
        receipt.active=normal&&pendingSale();
        briefButton.active=normal&&inHub();
        normalMode.visible=sampleMode.visible=normalMode.active=sampleMode.active=briefingOpen;
        cancel.visible=confirm.visible=!normal;
        cancel.active=!normal;
        confirm.active=!normal&&sendCooldown==0&&inHub()&&!active
                &&(briefingOpen?canStartBriefing(plan,shown,briefing):validQuote(plan,shown,quote));
        if(changed){
            var mode=briefingOpen?briefing.mode():null;
            normalMode.setMessage(t(mode==BriefMode.NORMAL?"brief.normal_selected":"brief.normal"));
            sampleMode.setMessage(t(mode==BriefMode.SAMPLE?"brief.sample_selected":"brief.sample"));
            cancel.setMessage(t(briefingOpen?"brief.back":"cancel"));
            confirm.setMessage(t(!briefingOpen?"confirm":mode==null?"brief.confirm_entry"
                    :mode==BriefMode.SAMPLE?"brief.start_sample":"brief.start_normal"));
        }
        // Se a ação muda de nome, entra em espera ou deixa de ser permitida, a tecla
        // mantida não compra nem passa de Desbloquear a Entrar. Selecionar não envia nada.
        // O mouse Vanilla pode focar o widget clicado DEPOIS do seu callback.
        // No tick seguinte retira também esse foco tardio de controles que ficaram ocultos.
        if(targetChanged||current instanceof FluxButton b&&(!b.active||!b.visible))
            focus(returnFocus);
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
        if(modalOpen()||sendCooldown>0||plan==null||!inHub())return;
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
            updateControls(true);
            setInitialFocus(cancel);
        }
    }

    private void cancelModal(){
        closeModal(briefing!=null?new FocusKey(Control.BRIEFING,null):new FocusKey(Control.MINE,selected));
    }

    private void closeModal(FocusKey destination){
        quote=null;
        briefing=null;
        // O mouse pode deixar foco tardio no botão ocultado até o próximo tick.
        returnFocus=destination;
        sync(true);
        focus(destination);
    }

    private void confirmModal(){
        if(briefing!=null){
            confirmBriefing();
            return;
        }
        confirmUnlock();
    }

    private void confirmUnlock(){
        var latest=Snapshot.latest();
        if(sendCooldown>0||!inHub()||!validQuote(latest.plan(),latest,quote)||latest.mineState().round().active()){
            sync(true);
            return;
        }
        int action=ServerActions.UNLOCK_MINE+quote.mine().ordinal();
        sendCooldown=12;
        closeModal(new FocusKey(Control.MINE,selected));
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    private void openReceipt(){
        var state=ClientHandlers.mining;
        if(inHub()&&state!=null&&state.round().pending())
            PacketDistributor.sendToServer(new Network.Action(ServerActions.SHOW_ROUND));
    }

    private void openBriefing(){
        if(modalOpen()||!inHub())return;
        initialSelectionDone=true;
        returnFocus=null;
        var current=Snapshot.latest().mineState();
        briefing=new Briefing(current==null?null:current.round().id(),null);
        sync(true);
        setInitialFocus(cancel);
    }

    private void chooseMode(BriefMode mode){
        if(briefing==null)return;
        briefing=new Briefing(briefing.roundId(),mode);
        updateControls(true);
    }

    private static boolean canStartBriefing(MineAccessPlan fresh,Snapshot snapshot,Briefing b){
        return b!=null&&b.mode()!=null&&b.roundId()!=null&&fresh!=null&&snapshot!=null
                &&snapshot.mineState()!=null&&fresh.at(Mine.IRON).readyToEnter()
                &&StrataSample.permitsOptIn(snapshot.mineState().round(),b.roundId());
    }

    private void confirmBriefing(){
        var latest=Snapshot.latest();
        var proposal=briefing;
        if(sendCooldown>0||!inHub()||!canStartBriefing(latest.plan(),latest,proposal)){
            sync(true);
            return;
        }
        sendCooldown=12;
        closeModal(new FocusKey(Control.MINE,selected));
        if(proposal.mode()==BriefMode.SAMPLE){
            PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.ENTER_IRON_SAMPLE,proposal.roundId(),0));
        }else{
            PacketDistributor.sendToServer(new Network.Action(ServerActions.ENTER_MINE+Mine.IRON.ordinal()));
        }
    }

    private static MinePlannerInput.Key actionKey(int key){
        return switch(key){
            case GLFW.GLFW_KEY_ESCAPE -> MinePlannerInput.Key.ESCAPE;
            case GLFW.GLFW_KEY_ENTER -> MinePlannerInput.Key.ENTER;
            case GLFW.GLFW_KEY_KP_ENTER -> MinePlannerInput.Key.NUMPAD_ENTER;
            case GLFW.GLFW_KEY_SPACE -> MinePlannerInput.Key.SPACE;
            default -> null;
        };
    }

    @Override public boolean keyPressed(int key,int scan,int mods){
        var action=actionKey(key);
        if(action!=null&&!input.firstPress(action))return true;
        return super.keyPressed(key,scan,mods);
    }

    @Override public boolean keyReleased(int key,int scan,int mods){
        var action=actionKey(key);
        if(action!=null)input.release(action);
        return super.keyReleased(key,scan,mods);
    }

    @Override public void tick(){
        super.tick();
        if(!inHub()){super.onClose();return;}
        if(sendCooldown>0)sendCooldown--;
        sync(false);
        returnFocus=null;
    }

    @Override public void onClose(){
        if(modalOpen()){cancelModal();return;}
        super.onClose();
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
        FluxUi.backdrop(g,width,height);
        push(g);
        FluxUi.frame(g,0,0,layout.width(),layout.height(),0xFF55E8E4);
        if(briefing==null)for(Mine mine:Mine.values()){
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
        if(briefing!=null){
            renderBriefing(g);
            g.pose().popPose();
            return;
        }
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

    private void renderBriefing(GuiGraphics g){
        int w=layout.width()-28,y=layout.briefingTextY(),step=layout.briefingStep();
        g.drawCenteredString(font,t("brief.title"),layout.width()/2,7,READY);
        line(g,t("brief.note"),14,19,w,MUTED);
        line(g,t("brief.normal_summary"),14,y,w,READY);
        line(g,t("brief.vein_shared"),14,y+step,w,TEXT);
        line(g,t("brief.vein_condition"),14,y+2*step,w,TEXT);
        line(g,t("brief.sample_summary"),14,y+3*step,w,READY);
        line(g,t("brief.strata"),14,y+4*step,w,TEXT);
        line(g,t("brief.seal"),14,y+5*step,w,TEXT);
        Component hint;
        if(plan==null)hint=t("syncing");
        else if(!shown.mineState().round().id().equals(briefing.roundId()))hint=t("brief.changed");
        else if(pendingSale())hint=t("pending_short");
        else if(activeRound())hint=t("active");
        else if(!plan.at(Mine.IRON).readyToEnter())hint=status(plan.at(Mine.IRON));
        else if(briefing.mode()==null)hint=t("brief.choose");
        else if(sendCooldown>0)hint=t("sent");
        else hint=t(briefing.mode()==BriefMode.SAMPLE?"brief.selected_sample":"brief.selected_normal");
        line(g,hint,14,layout.briefingStatusY(),w,GOLD);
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
        if(selected==Mine.IRON)return t("brief.discover");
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
