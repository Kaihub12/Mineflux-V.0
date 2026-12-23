package br.com.mineflux.client;

import br.com.mineflux.core.AtlasLayout;
import br.com.mineflux.core.GuideLayout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.hub.HubManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Read-only pocket atlas. No map item, active HUD, teleport, transmission or chunk access required. */
final class NexusAtlasScreen extends Screen {
    private static final HubLayout.Sector[] SECTORS=HubLayout.Sector.values();
    private final Screen parent;
    private GuideLayout.Help layout;
    private AtlasLayout fit;
    private int page;
    private List<NexusNavigation.Ink> ink=List.of();
    private final List<FormattedCharSequence> legend=new ArrayList<>();
    private FluxButton previous,next;

    NexusAtlasScreen(Screen parent) {
        super(Component.translatable("guide.mineflux.atlas.title"));this.parent=parent;
    }

    private Component sector(HubLayout.Sector s) {
        return Component.translatable("sector.mineflux."+s.name().toLowerCase(Locale.ROOT));
    }
    private boolean inHub(){
        return minecraft.player!=null&&minecraft.level!=null&&minecraft.level.dimension()==HubManager.HUB;
    }
    @Override protected void init(){
        layout=GuideLayout.help(width,height,false,false);
        int bodyH=layout.footer().done().y()-layout.textY()-3;
        fit=AtlasLayout.fit(layout.textWidth(),bodyH);
        // The map may be read outside the hub, but neither route nor player marker then applies.
        var target=inHub()?Hud.nexusAtlasTarget(minecraft,ClientHandlers.mining):null;
        var portal=target==NexusNavigation.Target.TERMINAL?GuideScreen.markedGallery(ClientHandlers.mining):null;
        ink=fit.chartSize()>0?NexusNavigation.chart(fit.chartSize(),target,portal==null?null:portal.mine()):List.of();
        legend.clear();
        line(Component.translatable("guide.mineflux.atlas.legend").withColor(0x67E8F9));
        for(var s:SECTORS)line(Component.literal((s.ordinal()+1)+". ").append(sector(s)));
        line(inHub()?Component.translatable("guide.mineflux.atlas.here",sector(HubLayout.Sector.at(
                minecraft.player.getX(),minecraft.player.getZ()))):Component.translatable("guide.mineflux.atlas.outside"));
        if(target!=null)line(Component.translatable("guide.mineflux.atlas.route",portal==null?Hud.objectiveName(target):GuideScreen.galleryName(portal.mine(),false)));
        var footer=layout.footer();
        previous=button(footer.previous(),Component.literal("<"),()->move(-1));
        next=button(footer.next(),Component.literal(">"),()->move(1));
        var done=button(footer.done(),Component.translatable("gui.mineflux.done"),this::onClose);
        move(0);
        setInitialFocus(done);
    }
    private FluxButton button(GuideLayout.Rect box,Component label,Runnable click){
        return addRenderableWidget(new FluxButton(box.x(),box.y(),box.width(),box.height(),label,b->click.run()));
    }
    private void line(Component message){legend.addAll(font.split(message,Math.max(1,layout.textWidth()-fit.textOffset())));}
    private void move(int delta){
        page=GuideLayout.page(page+delta,legend.size(),fit.pageSize());
        previous.active=page>0;next.active=page+1<GuideLayout.pages(legend.size(),fit.pageSize());
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float p){
        FluxUi.backdrop(g,width,height);
        var f=layout.frame();
        FluxUi.frame(g,f.x(),f.y(),f.width(),f.height(),0xFF55E8E4);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float p){
        super.render(g,mx,my,p);
        int x=layout.textX(),y=layout.textY(),size=fit.chartSize();
        g.drawString(font,title,x,layout.frame().y()+9,0xFFEDF6FF);
        if(size>0){
            int cx=x+size/2,cz=y+size/2;
            g.fill(x,y,x+size+1,y+size+1,0xFF172331);
            for(var a:ink)g.fill(cx+a.x(),cz+a.z(),cx+a.x()+a.w(),cz+a.z()+a.h(),a.argb());
            for(var s:SECTORS){
                int px=cx+NexusNavigation.project(s.pos.x(),size),pz=cz+NexusNavigation.project(s.pos.z(),size);
                g.drawString(font,Integer.toString(s.ordinal()+1),px+2,pz-7,0xFFFFFFFF,true);
            }
            if(inHub()){
                int px=NexusNavigation.project(minecraft.player.getX(),size),pz=NexusNavigation.project(minecraft.player.getZ(),size);
                if(Math.abs(px)<size/2-3&&Math.abs(pz)<size/2-3)
                    g.renderOutline(cx+px-2,cz+pz-2,5,5,0xFFFFFFFF);
            }
        }
        int start=page*fit.pageSize();
        for(int i=0;i<fit.pageSize()&&i+start<legend.size();i++)
            g.drawString(font,legend.get(start+i),x+fit.textOffset(),y+i*GuideLayout.LINE_HEIGHT,0xFFE2E8F0);
        var footer=layout.footer();
        g.drawString(font,(page+1)+"/"+GuideLayout.pages(legend.size(),fit.pageSize()),footer.counterX(),footer.counterY(),0xFFCBD5E1);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
}
