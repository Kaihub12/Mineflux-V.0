package br.com.mineflux.client;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.IronPulse;
import br.com.mineflux.core.NexusStations.Kind;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Locale;

/** Dedicated market services. All transactions reuse existing server validation. */
final class MarketServiceScreen extends Screen {
    private final Kind service;
    private int left,top;
    private RoundScreen.SaleView saleAtInit;
    private float uiScale=1F;
    private int sx(int n){return Math.round(n*uiScale);}
    private static final int W=326,H=190;
    private int panelHeight;
    private boolean testimonyAtInit;
    MarketServiceScreen(Kind service){super(Component.translatable("station.mineflux."+service.name().toLowerCase(Locale.ROOT)));this.service=service;}
    private FluxButton button(int y,Component label,Runnable task,boolean active){
        var b=new FluxButton(left+sx(16),top+sx(y),Math.max(1,sx(W-32)),Math.max(1,sx(20)),label,v->task.run());
        b.active=active;
        return addRenderableWidget(b);
    }
    @Override protected void init(){
        var s=ClientHandlers.mining;
        testimonyAtInit=canShowTestimony(s);
        panelHeight=H+(testimonyAtInit?24:0);
        uiScale=Math.min(1F,Math.min(Math.max(1,width-12F)/W,Math.max(1,height-12F)/panelHeight));
        left=(width-sx(W))/2;top=(height-sx(panelHeight))/2;
        saleAtInit = RoundScreen.saleView(s);
        if(s==null){setInitialFocus(button(160,RoundScreen.text("close"),this::onClose,true));return;}
        var r=s.round();
        if(service==Kind.SELL){
            if(r.sold())button(112,Component.translatable("station.mineflux.plan_next"),()->planNext(r.id()),true);
            else button(112,RoundScreen.saleLabel(s),()->RoundScreen.sellShown(s),
                    saleAtInit==RoundScreen.SaleView.PENDING || saleAtInit==RoundScreen.SaleView.RETRY);
        }
        if(service==Kind.BAG)button(112,s.tier()>=MiningConfig.MAX_TIER?RoundScreen.text("max_tier"):RoundScreen.text("upgrade",Economy.abbreviated(s.upgradeCost())),
            ()->upgradeShown(s),!r.active()&&s.tier()<MiningConfig.MAX_TIER&&ClientHandlers.coins>=s.upgradeCost());
        if(service==Kind.RECEIPT||service==Kind.SELL) {
            Component label=Component.translatable("station.mineflux.full_receipt");
            button(136,label,()->openReceipt(s),r.exists()&&!r.active());
        }
        if(testimonyAtInit) button(160,IronPulseScreen.text("open"),()->openTestimony(s),true);
        setInitialFocus(button(testimonyAtInit?184:160,RoundScreen.text("close"),this::onClose,true));
    }
    private boolean canShowTestimony(Network.MineState state) {
        return service==Kind.SELL && state!=null && IronPulseScreen.atDock(minecraft) && IronPulse.testimony(state.round())>0;
    }
    private void openTestimony(Network.MineState shown) {
        var current=ClientHandlers.mining;
        if(canShowTestimony(current) && IronPulse.sameTestimony(shown.round(), current.round()))
            minecraft.setScreen(new IronPulseScreen(this,current.round()));
    }
    private void openReceipt(Network.MineState shown) {
        var current = ClientHandlers.mining;
        if (current != null && ReceiptJourney.navigationMatches(shown.round(), current.round(), inHub()))
            minecraft.setScreen(new RoundScreen(this, shown.round().id()));
    }
    private boolean inHub(){
        return minecraft.level!=null && minecraft.level.dimension().equals(HubManager.HUB);
    }
    private void planNext(String shownRound){
        var current=ClientHandlers.mining;
        if(inHub() && current!=null && current.round().sold() && current.round().id().equals(shownRound)) {
            minecraft.setScreen(new GuideScreen(this,true));
        }
    }
    private void upgradeShown(Network.MineState shown){
        var current=ClientHandlers.mining;
        if(inHub() && current!=null && !current.round().active() && current.tier()==shown.tier()
                && current.tier()<MiningConfig.MAX_TIER && current.upgradeCost()==shown.upgradeCost()
                && ClientHandlers.coins>=shown.upgradeCost()) {
            PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.UPGRADE,shown.round().id(),shown.tier()));
        }
    }
    void refresh(){rebuildWidgets();}
    @Override public void tick() {
        super.tick();
        if (service == Kind.SELL && (saleAtInit != RoundScreen.saleView(ClientHandlers.mining)
                || testimonyAtInit != canShowTestimony(ClientHandlers.mining))) refresh();
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        FluxUi.backdrop(g,width,height);
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1);
        FluxUi.frame(g,left,top,W,panelHeight,0xFF55E8E4);
        g.fill(left,top+27,left+W,top+29,0xFF32CBD8);g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        super.render(g,mx,my,delta);
        var s=ClientHandlers.mining;if(s==null)return;var r=s.round();
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1);
        g.drawCenteredString(font,title,left+W/2,top+9,0xFF76F1E9);
        g.drawString(font,Component.translatable("station.mineflux.balance.detail",Economy.abbreviated(ClientHandlers.coins),ClientHandlers.level),left+16,top+39,0xFFFFD773);
        if(service==Kind.BAG){
            g.drawString(font,Component.translatable("station.mineflux.bag.tier",s.tier(),MiningConfig.MAX_TIER),left+16,top+57,0xFFE2E8F0);
            if(s.tier()<MiningConfig.MAX_TIER){
                long missing=Math.max(0,s.upgradeCost()-ClientHandlers.coins);
                var comparison=missing>0
                        ?RoundScreen.text("next.bag_compare_short",s.nextBag(),s.upgradedBag(),missing)
                        :RoundScreen.text("next.bag_compare",s.nextBag(),s.upgradedBag(),s.upgradeCost());
                g.drawWordWrap(font,comparison,left+16,top+73,W-32,0xFFE2E8F0);
            }
        }else if(service==Kind.BALANCE){
            g.drawString(font,Component.translatable("station.mineflux.balance.points",ClientHandlers.skillPoints),left+16,top+57,0xFFE2E8F0);
        }else if(r.exists()){
            var name=Component.translatable("mine.mineflux."+Mine.byId(r.mine()).name().toLowerCase(Locale.ROOT));
            g.drawString(font,RoundScreen.text("duration",name,RoundScreen.clock(r.duration())),left+16,top+57,0xFFE2E8F0);
            g.drawString(font,RoundScreen.saleValue(s),left+16,top+73,0xFFFFD773);
            g.drawString(font,RoundScreen.saleStatus(saleAtInit),left+16,top+89,r.sold()?0xFF4ADE80:r.pending()?0xFFFACC15:0xFF94A3B8);
        }else g.drawString(font,RoundScreen.text("empty"),left+16,top+57,0xFF94A3B8);
        g.pose().popPose();
    }
    @Override public boolean isPauseScreen(){return false;}
}
