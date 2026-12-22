package br.com.mineflux.client;

import br.com.mineflux.core.Infinity;
import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.net.InfinityNet;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class InfinityScreen extends Screen {
    private static final int[] COLORS={0xB879FF,0x449AFF,0xFF5375,0xFF9738,0x39D995,0xFFDD48};
    private static InfinityNet.View state;
    private static long ready,flash,transformed;
    private static int gesture;
    private static long castTick;
    private int lastFocus=-1;
    private long preview;
    private final Button[] stones=new Button[6];
    private int focus;
    private float yaw;
    private static Component text(String key,Object... a){return Component.translatable("infinity.mineflux."+key,a);}
    private InfinityScreen(){super(text("title"));focus=Math.min(5,Infinity.stage(state.counts()));}
    public static void reset(){state=null;gesture=0;flash=0;transformed=0;}
    public static void receive(InfinityNet.View value){
        state=value;
        ready=System.currentTimeMillis()+1000L*value.waitSeconds();
        if(value.pulse())flash=System.currentTimeMillis()+850;
        if(value.gesture()!=0 && Minecraft.getInstance().level!=null){
            gesture=value.gesture();
            castTick=Minecraft.getInstance().level.getGameTime();
            if(gesture==Infinity.ALL)transformed=System.currentTimeMillis()+6500;
        }
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof InfinityScreen s)s.rebuildWidgets();
        else if(value.open() && mc.screen==null)mc.setScreen(new InfinityScreen());
    }
    static void request(int action){
        var m=ClientHandlers.mining;
        PacketDistributor.sendToServer(new InfinityNet.Request(action,m==null?"":m.round().id()));
    }
    static boolean showHand(){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(state==null || p==null || mc.level==null || p.isInvisible() || p.isSpectator()
                || !p.getOffhandItem().isEmpty() || p.isUsingItem())return false;
        boolean blank=Infinity.stage(state.counts())==0 && mc.level.dimension()==MineManager.MINES;
        boolean busy=MindProjection.active() || System.currentTimeMillis()<transformed
                || (gesture!=0 && mc.level.getGameTime()-castTick<ArsenalMotion.LENGTH);
        return busy || ((blank||state.mask()!=0) && !(ImpactEffects.twoHandView()&&TwoHandView.advanced(p.getMainHandItem())));
    }
    static void hand(RenderHandEvent e){
        if(e.getHand()!=InteractionHand.OFF_HAND || !showHand())return;
        var mc=Minecraft.getInstance();
        var pose=e.getPoseStack();
        float side=mc.player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?-1:1;
        boolean motion=ImpactEffects.nexusMotion();
        double tick=mc.level.getGameTime()+e.getPartialTick();
        double age=tick-castTick;
        boolean commanding=MindProjection.active();
        double lift=motion && gesture!=0 && age>=0 && age<32?Math.min(1,Math.min(age,32-age)/5):0;
        pose.pushPose();
        try{
            pose.translate(side*.38,commanding?-.23:-.33+.10*lift,-.8);
            pose.mulPose(Axis.YP.rotationDegrees(-side*21));
            pose.mulPose(Axis.XP.rotationDegrees(-20));
            pose.mulPose(Axis.ZP.rotationDegrees(side*12));
            boolean radiant=System.currentTimeMillis()<transformed || System.currentTimeMillis()<flash;
            pose.scale(.32f,.32f,.32f);
            var rig=new Articulated(pose,e.getMultiBufferSource(),radiant?0xF000F0:e.getPackedLight());
            ArsenalMotion.glove(rig,Infinity.stage(state.counts()),motion?gesture:0,age,motion?tick:0,commanding);
        }finally{pose.popPose();}
    }
    @Override protected void init(){
        int left=width/2-155,top=height/2-111;
        for(int i=0;i<6;i++){
            int gem=i;
            boolean selected=(state.mask()&(1<<i))!=0;
            int rank=Infinity.rank(state.counts()[i]);
            var label=Component.literal(selected?"[x] ":"").append(text("gem"+i)).append(" "+rank+"/5");
            stones[i]=addRenderableWidget(Button.builder(label,b->{focus=gem;request(gem+1);})
                    .bounds(left+(i<3?5:212),top+36+(i%3)*30,93,21).build());
            stones[i].active=rank>0 && (selected||Integer.bitCount(state.mask())<3);
        }
        if(state.prestige()>0){
            var m=ClientHandlers.mining;
            addRenderableWidget(Button.builder(text("path"+state.path()),b->request(10))
                    .bounds(left+150,top+185,155,12).build()).active=m==null||!m.round().active();
        }
        addRenderableWidget(Button.builder(text("trial"),b->{onClose();request(9);})
                .bounds(left+6,top+197,105,19).build()).active=Infinity.stage(state.counts())==6;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose())
                .bounds(left+235,top+197,69,19).build());
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0 && Math.abs(x-width/2)<57){yaw+=dx*1.8f;return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        if(state==null){onClose();return;}
        int x=width/2-155,y=height/2-111,c=width/2;
        g.fill(0,0,width,height,0x88091f31);
        g.fill(x,y,x+310,y+222,0xff19314b);
        g.fill(x+1,y+1,x+309,y+221,0xffe7f6fa);
        g.fill(x+1,y+1,x+309,y+24,0xff1d4360);
        g.drawCenteredString(font,title,c,y+8,0xffffdf88);
        g.fill(x+5,y+128,x+305,y+172,0xffcee5ed);
        super.render(g,mx,my,partial);
        for(int i=0;i<6;i++)if(stones[i].isFocused())focus=i;
        for(int i=0;i<6;i++){
            var b=stones[i];
            if(b.isHovered())focus=i;
            g.fill(b.getX(),b.getY()+20,b.getX()+93,b.getY()+22,0xff000000|COLORS[i]);
        }
        long now=System.currentTimeMillis();
        if(lastFocus!=focus){lastFocus=focus;preview=now;}
        boolean motion=ImpactEffects.nexusMotion();
        int stage=Infinity.stage(state.counts());
        double t=motion?((now-preview)%2400)/50.0:0;
        var pose=g.pose();
        g.flush();
        pose.pushPose();
        try{
            pose.translate(c,y+76,160);
            pose.scale(57,-57,57);
            pose.mulPose(Axis.YP.rotationDegrees(yaw+16));
            var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
            var rig=new Articulated(pose,buffers,0xF000F0);
            ArsenalMotion.glove(rig,stage,motion&&focus<stage?1<<focus:0,t,t,false);
            buffers.endBatch();
        }finally{pose.popPose();}
        int n=state.counts()[focus],rank=Infinity.rank(n);
        var mine=Component.translatable("mine.mineflux."+MineLayout.Mine.values()[focus+2].name().toLowerCase(java.util.Locale.ROOT)+".short");
        var line=text("progress",mine,n,Infinity.goal(rank));
        if(n==39)line=text("seal",Component.translatable("block.minecraft."+Infinity.seal(focus)));
        if(focus>Infinity.stage(state.counts()))line=text("prior",text("gem"+(focus-1)));
        g.drawString(font,line,x+10,y+134,0xff133657,false);
        g.drawWordWrap(font,text("desc"+focus),x+10,y+147,289,0xff194364);
        g.drawString(font,text("keys",ClientSetup.infinityKey(),Integer.bitCount(state.mask())),x+7,y+178,0xff204462,false);
        if(state.prestige()==0)g.drawString(font,text("rule"),x+7,y+188,0xff204462,false);
        int wait=(int)Math.max(0,(ready-System.currentTimeMillis()+999)/1000);
        g.drawString(font,text("stats",state.prestige(),wait),x+115,y+203,0xff134166,false);
    }
    @Override public boolean isPauseScreen(){return false;}
}
