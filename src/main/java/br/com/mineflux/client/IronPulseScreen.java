package br.com.mineflux.client;

import br.com.mineflux.core.IronPulse;
import br.com.mineflux.core.HubLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.hub.HubManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** O testemunho é a apresentação de um recibo, nunca uma segunda recompensa. */
final class IronPulseScreen extends Screen {
    private static final int WIDTH = 244, HEIGHT = 157;
    private final Screen parent;
    private final MiningRound shown;
    private final long opened = System.nanoTime();
    private boolean skipped;
    private FluxButton action;
    private float scale;
    private int left, top;

    static Component text(String key, Object... args) {
        return Component.translatable("pulse.mineflux." + key, args);
    }

    IronPulseScreen(Screen parent, MiningRound shown) {
        super(text("title"));
        this.parent = parent;
        this.shown = shown;
    }

    private long elapsed() { return (System.nanoTime() - opened) / 1_000_000L; }
    private boolean reduced() {
        return !ImpactEffects.nexusMotion() || minecraft.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL;
    }
    private IronPulse.Beat beat() { return IronPulse.beat(elapsed(), reduced(), skipped); }
    private Component buttonLabel() { return text(beat() == IronPulse.Beat.RESULT ? "back" : "skip"); }
    static boolean atDock(Minecraft mc) {
        var dock=HubLayout.Role.MERCHANT.pos;
        return mc.player != null && mc.level != null && HubManager.HUB.equals(mc.level.dimension())
                && mc.player.position().closerThan(new Vec3(dock.x()+.5,dock.y(),dock.z()+.5),10);
    }
    private boolean valid() {
        var current = ClientHandlers.mining;
        return atDock(minecraft) && current != null && IronPulse.sameTestimony(shown,current.round());
    }

    @Override protected void init() {
        scale = Math.min(1F, Math.min(Math.max(1, width-10)/(float)WIDTH, Math.max(1, height-10)/(float)HEIGHT));
        left=(width-Math.round(WIDTH*scale))/2;top=(height-Math.round(HEIGHT*scale))/2;
        action=addRenderableWidget(new FluxButton(left+Math.round(43*scale),top+Math.round(128*scale),
                Math.max(1,Math.round(158*scale)),Math.max(1,Math.round(20*scale)),buttonLabel(),b->{
            if (!valid() || beat() == IronPulse.Beat.RESULT) onClose();
            else { skipped=true; action.setMessage(buttonLabel()); }
        }));
        setInitialFocus(action);
    }

    @Override public void tick() {
        if (!valid()) { minecraft.setScreen(null); return; }
        var label=buttonLabel();
        if (!label.equals(action.getMessage())) action.setMessage(label);
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta) {
        FluxUi.backdrop(g,width,height);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        // Draw the backdrop and actual hit target first, then frame content outside the button.
        super.render(g,mx,my,delta);
        if (!valid()) return;
        var phase=beat();
        int cx=WIDTH/2;
        g.pose().pushPose();
        g.pose().translate(left,top,0);
        g.pose().scale(scale,scale,1);
        FluxUi.frame(g,0,0,WIDTH,125,0xFF79F6DD);
        g.drawCenteredString(font,title,cx,9,0xFFDEF9FF);

        float t=Math.clamp(elapsed()/850F,0F,1F);
        int cy= phase == IronPulse.Beat.RISE ? 71-Math.round(15F*t*(2F-t)) : 56;
        boolean gem = phase == IronPulse.Beat.GEM || phase == IronPulse.Beat.RESULT;
        int size= gem ? 26 : 19;
        int hue= gem ? 0xFF54D9C3 : 0xFF636976;
        g.fill(cx-34,83,cx+34,86,0xFF283B51);
        if (gem) {
            g.fill(cx-39,cy-5,cx+39,cy+6,0x182EE5C4);
            g.fill(cx-30,cy-29,cx+31,cy+29,0x132EE5C4);
        }
        for (int dy=-size;dy<=size;dy++) {
            int half=Math.max(2, size-Math.abs(dy)*(gem?3:2)/4);
            if (gem && Math.abs(dy)>size/2) half=Math.max(2,(size-Math.abs(dy))*2);
            int y=cy+dy;
            g.fill(cx-half,y,cx+half,y+1,hue);
            g.fill(cx-half,y,cx,y+1,gem?0xFF269385:0xFF454B57);
            if (gem) g.fill(cx+1,y,cx+Math.max(2,half/2),y+1,0xFFB8F9DE);
            else if (phase == IronPulse.Beat.CRACK) {
                int x=cx+dy/4+((dy/5)%2)*3;
                g.fill(x,y,x+2,y+1,0xFFC6FFDB);
            }
        }
        if (phase == IronPulse.Beat.RESULT) {
            g.drawCenteredString(font,text("prismatic"),cx,94,0xFFB8F9DE);
            g.drawCenteredString(font,text("receipt_bonus",IronPulse.testimony(shown)),cx,108,0xFFF9D675);
        } else {
            g.drawCenteredString(font,text("examining"),cx,98,0xFFCBD5E1);
        }
        g.pose().popPose();
    }

    @Override public void onClose() { minecraft.setScreen(valid()?parent:null); }
    @Override public boolean isPauseScreen() { return false; }
}
