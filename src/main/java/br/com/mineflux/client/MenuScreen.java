package br.com.mineflux.client;

import br.com.mineflux.core.GuideLayout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Menu dos NPCs. GUIDE também é o menu principal (tecla M). */
public class MenuScreen extends Screen {
    private static final int W = 440;
    private static final int H = 250;
    private final HubLayout.Role role;
    private record MenuItem(String id,Component title,Runnable action) {}
    private final Map<String,FluxButton> guideButtons=new LinkedHashMap<>();
    private GuideLayout.Menu guideLayout;
    private int guidePage,guidePages;
    private String guideFocus;
    private boolean guideRebuild;
    private int left;
    private int top;
    private float uiScale = 1.0f;
    private int sx(int value) { return Math.round(value * uiScale); }

    public MenuScreen(HubLayout.Role role) {
        super(Component.translatable("npc.mineflux." + role.name().toLowerCase(Locale.ROOT)));
        this.role = role;
    }

    @Override protected void init(){
        if(role==HubLayout.Role.GUIDE){initGuide();return;}
        uiScale=Math.max(.1F,Math.min(1F,Math.min((width-12F)/W,(height-12F)/H)));
        left=(width-sx(W))/2;
        top=(height-sx(H))/2;
        addRenderableWidget(new FluxButton(left+sx(80),top+sx(H-26),sx(100),Math.max(12,sx(18)),
                Component.translatable("gui.mineflux.done"),b->onClose()));
    }

    private void initGuide(){
        guideLayout=GuideLayout.menu(width,height);
        guideButtons.clear();
        var items=new ArrayList<MenuItem>();
        String resumeLabel=GuideScreen.RESUME_KEY+(guideLayout.frame().width()<235?"open_short":"open");
        items.add(item("route",resumeLabel,()->openGuideChild("route",new GuideScreen(this,true))));
        items.add(item("atlas","guide.mineflux.atlas.title",()->openGuideChild("atlas",new NexusAtlasScreen(this))));
        items.add(item("language",MineFluxLocale.optionKey(),this::switchLanguage));
        boolean inHub=minecraft.level!=null&&minecraft.level.dimension()==HubManager.HUB;
        if(minecraft.level!=null&&minecraft.level.dimension().equals(br.com.mineflux.trial.world.TrialWorld.DIMENSION)){
            items.clear();
            items.add(item("trial_leave","trial.mineflux.leave",()->{PacketDistributor.sendToServer(new br.com.mineflux.net.TrialNet.Exit());onClose();}));
            items.add(item("language",MineFluxLocale.optionKey(),this::switchLanguage));
        }else if(minecraft.level!=null&&minecraft.level.dimension().equals(br.com.mineflux.sanctuary.SanctuaryWorld.LEVEL)){
            items.add(item("sanctuary_leave","sanctuary.mineflux.leave_hint",()->{
                minecraft.player.displayClientMessage(Component.translatable("sanctuary.mineflux.leave_hint"),true);onClose();
            }));
        }else if(inHub){
            items.add(item("sanctuary","sanctuary.mineflux.enter",()->{
                PacketDistributor.sendToServer(new br.com.mineflux.net.SanctuaryNet.Request("enter","","",0));onClose();
            }));
            items.add(item("duo","duo.mineflux.title",()->openGuideChild("duo",new DuoScreen())));
            for(var sector:HubLayout.Sector.values()){
                String key=sector.name().toLowerCase(Locale.ROOT);
                items.add(item("sector."+key,"sector.mineflux."+key,()->action(sector.ordinal())));
            }
            items.add(item("progression","progression.mineflux.menu",()->
                    PacketDistributor.sendToServer(new Network.ProgressionAction(0,"",0))));
            items.add(item("leave","menu.mineflux.leave",()->action(ServerActions.LEAVE)));
        }else if(ExtractionScreen.inMines(minecraft)){
            items.add(new MenuItem("extract",ExtractionScreen.entryLabel(),()->ExtractionScreen.open(minecraft)));
        }else items.add(item("join","menu.mineflux.go_hub",()->action(HubLayout.Sector.PLAZA.ordinal())));
        if(minecraft.level==null||!minecraft.level.dimension().equals(br.com.mineflux.trial.world.TrialWorld.DIMENSION))
            items.add(item("round","round.mineflux.title",()->action(ServerActions.SHOW_ROUND)));
        items.add(item("performance","performance.mineflux.menu",()->openGuideChild("performance",new PerformanceScreen(this))));
        items.add(item("notes","guide.mineflux.patch_notes",()->openGuideChild("notes",new GuideScreen(this,false))));
        items.add(item("tests","qa.mineflux.ui.tab",()->openGuideChild("tests",new TestsScreen(this))));

        int slots=guideLayout.slots();
        for(int i=0;i<items.size();i++)if(items.get(i).id().equals(guideFocus))guidePage=i/slots;
        guidePages=GuideLayout.pages(items.size(),slots);
        guidePage=GuideLayout.page(guidePage,items.size(),slots);
        int start=guidePage*slots;
        for(int i=start;i<items.size()&&i<start+slots;i++){
            var entry=items.get(i);
            var widget=guideButton(entry.id(),guideLayout.item(i-start),entry.title(),entry.action(),true);
            if("route".equals(entry.id()))widget.setTooltip(Tooltip.create(Component.translatable(GuideScreen.RESUME_KEY+"open_hint")));
        }
        var footer=guideLayout.footer();
        guideButton("previous",footer.previous(),Component.literal("<"),()->moveGuide(-1),guidePage>0);
        guideButton("next",footer.next(),Component.literal(">"),()->moveGuide(1),guidePage+1<guidePages);
        guideButton("done",footer.done(),Component.translatable("gui.mineflux.done"),this::onClose,true);
        var keep=guideButtons.get(guideFocus);
        if(keep!=null&&!keep.active)keep=guideButtons.get("next".equals(guideFocus)?"previous":"next");
        if(keep==null||!keep.active)keep=guideButtons.get(items.get(start).id());
        guideFocus=null;
        setInitialFocus(keep);
    }

    private void switchLanguage(){
        if(!MineFluxLocale.toggle(minecraft)){
            if(minecraft.player!=null)minecraft.player.displayClientMessage(Component.translatable("gui.mineflux.locale.error"),true);
            return;
        }
        guideFocus="language";
        guideRebuild=true;
    }

    private void openGuideChild(String id,Screen child){
        guideFocus=id;
        minecraft.setScreen(child);
    }

    private static MenuItem item(String id,String key,Runnable action){
        return new MenuItem(id,Component.translatable(key),action);
    }

    private FluxButton guideButton(String id,GuideLayout.Rect box,Component label,Runnable action,boolean active){
        var button=new FluxButton(box.x(),box.y(),box.width(),box.height(),label,b->action.run());
        button.active=active;
        guideButtons.put(id,button);
        return addRenderableWidget(button);
    }

    private String focusedGuide(){
        var focused=getFocused();
        for(var entry:guideButtons.entrySet())if(entry.getValue()==focused)return entry.getKey();
        return null;
    }

    private void moveGuide(int direction){
        int next=Math.clamp(guidePage+direction,0,guidePages-1);
        if(guidePage==next)return;
        guidePage=next;
        guideFocus=direction>0?"next":"previous";
        guideRebuild=true;
    }

    private void afterGuideInput(){if(guideRebuild){guideRebuild=false;rebuildWidgets();}}

    @Override public boolean keyPressed(int key,int scan,int mods){
        if(role==HubLayout.Role.GUIDE&&(key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN)){
            moveGuide(key==GLFW.GLFW_KEY_PAGE_UP?-1:1);
            afterGuideInput();
            return true;
        }
        boolean handled=super.keyPressed(key,scan,mods);
        if(role==HubLayout.Role.GUIDE)afterGuideInput();
        return handled;
    }

    @Override public boolean mouseClicked(double mx,double my,int key){
        boolean handled=super.mouseClicked(mx,my,key);
        if(role==HubLayout.Role.GUIDE)afterGuideInput();
        return handled;
    }

    @Override public void resize(Minecraft mc,int w,int h){
        if(role==HubLayout.Role.GUIDE)guideFocus=focusedGuide();
        super.resize(mc,w,h);
    }

    private void action(int action) {
        PacketDistributor.sendToServer(new Network.Action(action));
        onClose();
    }

    /** Chamado quando o perfil muda com o menu aberto. */
    void refresh(){
        if(role==HubLayout.Role.GUIDE)guideFocus=focusedGuide();
        rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        if(role==HubLayout.Role.GUIDE){
            var frame=guideLayout.frame();
            FluxUi.frame(g,frame.x(),frame.y(),frame.width(),frame.height(),0xFF55E8E4);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        FluxUi.frame(g,left,top,W,H,0xFF55E8E4);
        g.fill(left, top + 22, left + W, top + 23, 0xFF22D3EE);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if(role==HubLayout.Role.GUIDE){renderGuide(g);return;}
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        g.drawCenteredString(font, title, left + W / 2, top + 7, 0xFF22D3EE);
        switch (role) {
            case CURATOR -> g.drawWordWrap(font,
                    Component.translatable("menu.mineflux.info." + role.name().toLowerCase(Locale.ROOT)),
                    left + 16, top + 40, W - 32, 0xFFCBD5E1);
            default -> {}
        }
        g.pose().popPose();
    }

    private void renderGuide(GuiGraphics g){
        var frame=guideLayout.frame();
        g.drawCenteredString(font,title,frame.centerX(),frame.y()+6,0xFF22D3EE);
        int left=frame.x()+8, y=guideLayout.routesY();
        int routesWidth=Math.max(1,frame.width()-30);
        var current=GuideScreen.currentGuidance(minecraft);
        var summary=GuideScreen.resumeText(current);
        float scale=Math.min(1F,(float)routesWidth/Math.max(1,font.width(summary)));
        g.pose().pushPose();
        g.pose().translate(left,y,0);
        g.pose().scale(scale,1F,1F);
        g.drawString(font,summary,0,0,0xFF67E8F9);
        g.pose().popPose();
        if(guideLayout.routesLines()>1){
            var detail=font.split(GuideScreen.detail(current),routesWidth);
            int second=y+GuideLayout.LINE_HEIGHT;
            if(!detail.isEmpty())g.drawString(font,detail.getFirst(),left,second,0xFFE2E8F0);
            if(detail.size()>1)g.drawString(font,"…",left+routesWidth+2,second,0xFFCBD5E1);
        }
        var footer=guideLayout.footer();
        String page=(guidePage+1)+"/"+guidePages;
        if(font.width(page)<footer.done().x()-footer.counterX()-2)
            g.drawString(font,page,footer.counterX(),footer.counterY(),0xFFCBD5E1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
