package br.com.mineflux.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Client-side presets, accessible without server commands. */
final class PerformanceScreen extends Screen {
    private final Screen parent;
    private PerformanceProfiles.Hardware hw;
    private Component status=Component.translatable("performance.mineflux.ready");
    PerformanceScreen(Screen parent) {
        super(Component.translatable("performance.mineflux.title"));
        this.parent=parent;
    }
    @Override protected void init() {
        hw=PerformanceProfiles.Hardware.detect();
        int w=Math.min(180,(width-24)/2), x=width/2-w-3, y=height/2-18;
        var profiles=PerformanceProfiles.Profile.values();
        for(int i=0;i<profiles.length;i++){
            var p=profiles[i];
            addRenderableWidget(new FluxButton(x+(i%2)*(w+6),y+(i/2)*23,w,20,
                Component.translatable("performance.mineflux."+p.name().toLowerCase(java.util.Locale.ROOT)),b->apply(p)));
        }
        addRenderableWidget(new FluxButton(x,y+48,w,20,Component.translatable("performance.mineflux.restore"),b->restore()));
        addRenderableWidget(new FluxButton(x+w+6,y+48,w,20,Component.translatable("gui.mineflux.done"),b->onClose()));
    }
    private void apply(PerformanceProfiles.Profile profile) {
        try {
            PerformanceProfiles.apply(minecraft,profile,hw);
            status=Component.translatable("performance.mineflux.applied");
        } catch(Exception e) { status=Component.translatable("performance.mineflux.error",e.getClass().getSimpleName()); }
    }
    private void restore() {
        if(!PerformanceProfiles.canRestore(minecraft)) { status=Component.translatable("performance.mineflux.no_backup"); return; }
        try {
            PerformanceProfiles.restore(minecraft);
            status=Component.translatable("performance.mineflux.restored");
        } catch(Exception e) { status=Component.translatable("performance.mineflux.error",e.getClass().getSimpleName()); }
    }
    private void line(GuiGraphics g,String text,int y,int color) {
        int max=Math.max(10,width-20);
        String shown=font.plainSubstrByWidth(text,max);
        g.drawCenteredString(font,shown,width/2,y,color);
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        FluxUi.backdrop(g,width,height);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        super.render(g,mouseX,mouseY,partialTick);
        int y=height/2-78;
        line(g,title.getString(),y,0xFF55E8E4);
        line(g,hw.os()+" | "+hw.cpu()+" ("+hw.threads()+")",y+12,0xFFE2E8F0);
        line(g,hw.gpu(),y+24,0xFFE2E8F0);
        line(g,"OpenGL / driver: "+hw.gl(),y+36,0xFFE2E8F0);
        line(g,"RAM: "+(hw.ramMiB()<0?"?":hw.ramMiB()+" MiB")+" | Xmx: "+Runtime.getRuntime().maxMemory()/1048576+" MiB",y+48,0xFFE2E8F0);
        line(g,Component.translatable("performance.mineflux.recommended",
            Component.translatable("performance.mineflux."+hw.recommend().name().toLowerCase(java.util.Locale.ROOT))).getString(),y+60-8,0xFF55E8E4);
        line(g,status.getString(),height/2+55,0xFFE2E8F0);
        line(g,Component.translatable("performance.mineflux.prelaunch").getString(),height/2+67,0xFFAAB6C8);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
