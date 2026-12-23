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
        var layout=PerformanceLayout.fit(width,height);
        int w=layout.buttonWidth(), x=layout.buttonX();
        var profiles=PerformanceProfiles.Profile.values();
        for(int i=0;i<profiles.length;i++){
            var p=profiles[i];
            addRenderableWidget(new FluxButton(x+(i%2)*(w+6),layout.buttonY(i/2),w,PerformanceLayout.BUTTON_HEIGHT,
                Component.translatable("performance.mineflux."+p.name().toLowerCase(java.util.Locale.ROOT)),b->apply(p)));
        }
        addRenderableWidget(new FluxButton(x,layout.buttonY(2),w,PerformanceLayout.BUTTON_HEIGHT,Component.translatable("performance.mineflux.restore"),b->restore()));
        addRenderableWidget(new FluxButton(x+w+6,layout.buttonY(2),w,PerformanceLayout.BUTTON_HEIGHT,Component.translatable("gui.mineflux.done"),b->onClose()));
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
        var layout=PerformanceLayout.fit(width,height);
        line(g,title.getString(),layout.textY(0),0xFF55E8E4);
        line(g,hw.os()+" | "+hw.cpu()+" ("+hw.threads()+")",layout.textY(1),0xFFE2E8F0);
        line(g,hw.gpu(),layout.textY(2),0xFFE2E8F0);
        line(g,"OpenGL / driver: "+hw.gl(),layout.textY(3),0xFFE2E8F0);
        line(g,"RAM: "+(hw.ramMiB()<0?"?":hw.ramMiB()+" MiB")+" | Xmx: "+Runtime.getRuntime().maxMemory()/1048576+" MiB",layout.textY(4),0xFFE2E8F0);
        line(g,Component.translatable("performance.mineflux.recommended",
            Component.translatable("performance.mineflux."+hw.recommend().name().toLowerCase(java.util.Locale.ROOT))).getString(),layout.textY(5),0xFF55E8E4);
        line(g,status.getString(),layout.statusY(),0xFFE2E8F0);
        line(g,Component.translatable("performance.mineflux.prelaunch").getString(),layout.statusY()+12,0xFFAAB6C8);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
