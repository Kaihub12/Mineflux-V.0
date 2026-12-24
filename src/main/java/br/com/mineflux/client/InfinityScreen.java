package br.com.mineflux.client;

import br.com.mineflux.core.Infinity;
import br.com.mineflux.core.GauntletReadout;
import br.com.mineflux.core.GemMastery;
import br.com.mineflux.core.SynergyEncounter;
import br.com.mineflux.core.GauntletGallery;
import org.lwjgl.glfw.GLFW;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import java.lang.ref.WeakReference;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.GauntletAppearance;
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
    private static long ready,transformed;
    private static int stage,prepared;
    private static int hudStamp=-1;
    private static Component hudLabel;
    // Do not keep the previous dimension (and its loaded chunks) alive through a cosmetic gesture.
    private static WeakReference<ClientLevel> castLevel=new WeakReference<>(null);
    private static int gesture;
    private static long castTick;
    private int lastFocus=-1;
    private long preview;
    private final Button[] stones=new Button[6];
    private Button technique;
    private int focus;
    private float yaw;
    private static Component text(String key,Object... a){return Component.translatable("infinity.mineflux."+key,a);}
    private InfinityScreen(){super(text("title"));
        focus=Integer.bitCount(prepared)==1?Integer.numberOfTrailingZeros(prepared):Math.min(5,Infinity.stage(state.counts()));
    }
    public static void reset(){state=null;gesture=0;stage=0;prepared=0;ready=0;transformed=0;castLevel.clear();hudStamp=-1;hudLabel=null;}
    public static void receive(InfinityNet.View value){
        var mc=Minecraft.getInstance();
        int oldPrepared=prepared,oldStage=stage;
        boolean hadState=state!=null;
        state=value;
        stage=Infinity.stage(value.counts());
        GemTrace.confirmed(hadState,oldStage,stage,value.pulse(),value.gesture());
        prepared=GauntletReadout.preparedMask(stage,value.mask());
        hudStamp=-1;
        long now=Util.getMillis();
        ready=now+1000L*Math.clamp(value.waitSeconds(),0,180);
        if(value.gesture()!=0 && mc.level!=null){
            gesture=value.gesture();
            castLevel=new WeakReference<>(mc.level);
            castTick=mc.level.getGameTime();
            if(gesture==Infinity.ALL)transformed=now+6500;
        }
        if(mc.screen instanceof InfinityScreen s){
            // Do not play a confirmation on click. Only the returned, changed loadout clicks into place.
            if(value.open() && hadState && oldPrepared!=prepared && ImpactEffects.sounds() && mc.level!=null && mc.player!=null){
                float pitch=Integer.bitCount(prepared)>Integer.bitCount(oldPrepared)?1.42f:.87f;
                mc.level.playLocalSound(mc.player.getX(),mc.player.getY(),mc.player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.PLAYERS,.30f,pitch,false);
            }
            int hovered=-1;
            for(int i=0;i<6;i++)if(s.getFocused()==s.stones[i])hovered=i;
            s.rebuildWidgets();
            if(hovered>=0)s.setFocused(s.stones[hovered]);
        }else if(value.open() && mc.screen==null)mc.setScreen(new InfinityScreen());
    }
    /** Included in the existing mine status rail only when it still has room. */
    static boolean ascensionSelectionAllowed(){return state==null||Integer.bitCount(state.mask()&63)<=3;}
    static Component hudStatus(){
        if(state==null||stage==0)return null;
        int wait=GauntletReadout.remainingSeconds(ready,Util.getMillis());
        if(hudStamp!=wait){
            // No prediction of valid targets, spent stones or permission to cast.
            hudLabel=wait>0?text("hud_cooling",wait):text("hud_prepared",Integer.bitCount(prepared));
            hudStamp=wait;
        }
        return hudLabel;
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
        long age=mc.level.getGameTime()-castTick;
        boolean busy=MindProjection.active() || (ImpactEffects.nexusMotion()&&GloveEnergy.seating()) || (mc.level==castLevel.get() && (Util.getMillis()<transformed
                || (gesture!=0 && age>=0 && age<ArsenalMotion.LENGTH)));
        return GauntletAppearance.shouldWear(stage,prepared!=0,busy,
                ImpactEffects.twoHandView() && TwoHandView.advanced(p.getMainHandItem()));
    }
    static void hand(RenderHandEvent e){
        if(e.getHand()!=InteractionHand.OFF_HAND || !showHand())return;
        var mc=Minecraft.getInstance();
        var pose=e.getPoseStack();
        float side=mc.player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?-1:1;
        boolean motion=ImpactEffects.nexusMotion();
        double tick=mc.level.getGameTime()+e.getPartialTick();
        double age=mc.level==castLevel.get()?tick-castTick:-1;
        boolean commanding=MindProjection.active();
        double lift=motion && gesture!=0 && age>=0 && age<32?Math.min(1,Math.min(age,32-age)/5):0;
        pose.pushPose();
        try{
            pose.translate(side*.38,commanding?-.23:-.33+.10*lift,-.8);
            pose.mulPose(Axis.YP.rotationDegrees(-side*21));
            pose.mulPose(Axis.XP.rotationDegrees(-20));
            pose.mulPose(Axis.ZP.rotationDegrees(side*12));
            // Model was authored on the left arm: the right off-hand needs an actual mirrored thumb.
            boolean mirror=side>0;
            pose.scale(mirror?-.32f:.32f,.32f,.32f);
            var rig=GloveEnergy.handRig(pose,e.getMultiBufferSource(),e.getPackedLight(),mirror,e.getPartialTick());
            ArsenalMotion.glove(rig,stage,prepared,gesture,age,tick,commanding,motion,SnapCastView.confirmedEffects(mc));
        }finally{pose.popPose();}
    }
    private GauntletGallery layout;
    private int lastMx=Integer.MIN_VALUE,lastMy=Integer.MIN_VALUE,lastKeyboard=-1,scroll,maxScroll;
    // Small engraved icons are controls for the actual 3D object, not substitutes for its model.
    private static final String[] NUMERAL={"I","II","III","IV","V","VI"};
    private static final int[][] SIGILS={
        {4,12,27,14,6,12,8},     // fracture
        {14,17,21,21,17,14,0},    // gateway
        {2,7,12,6,3,14,8},        // displaced facet
        {4,14,14,31,17,14,4},     // ember
        {31,17,10,4,10,17,31},    // hourglass
        {0,4,14,21,14,4,0}        // focal eye
    };

    @Override protected void init(){
        dossier=null;
        layout=GauntletGallery.at(width,height);
        int sz=layout.nodeSize();
        for(int i=0;i<6;i++){
            final int gem=i;
            var status=GauntletReadout.socket(i,stage,prepared);
            var label=Component.empty().append(text("gem"+i)).append(": ").append(text(switch(status){
                case PREPARED -> "status_prepared";case UNLOCKED -> "status_unlocked";case EMPTY -> "status_empty";
            }));
            stones[i]=addRenderableWidget(new SocketButton(gem,layout.nodeX(i)-sz/2,layout.nodeY(i)-sz/2,sz,label,b->{
                focus=gem;
                if(gem<stage&&((prepared&(1<<gem))!=0||Integer.bitCount(prepared)<3))request(gem+1);
            }));
        }
        boolean prestige=state.prestige()>0;
        int by=layout.buttonY(),bw=layout.buttonW(prestige);
        addRenderableWidget(new FluxButton(layout.buttonX(0,prestige),by,bw,17,text("trial"),b->{onClose();request(9);})).active=stage==6;
        technique=addRenderableWidget(new FluxButton(layout.buttonX(1,prestige),by,bw,17,text(SynergyEncounter.Art.from(prepared).isPresent()?"synergy.button":"tech_use"),b->{
            if(!canUseTechnique())return;
            onClose();request(11); // No client prediction of success, motion or rewards.
        }));
        technique.active=canUseTechnique();
        if(state.prestige()>0){
            var m=ClientHandlers.mining;
            addRenderableWidget(new FluxButton(layout.buttonX(2,prestige),by,bw,17,text("path"+state.path()),b->request(10)))
                    .active=m==null||!m.round().active();
        }
        addRenderableWidget(new FluxButton(layout.buttonX(layout.footerSlots(prestige)-1,prestige),by,bw,17,Component.translatable("gui.done"),b->onClose()));
    }
    private boolean canUseTechnique(){
        var m=ClientHandlers.mining;
        if(state==null || m==null || !m.round().active())return false;
        var art=SynergyEncounter.Art.from(prepared);
        if(art.isPresent())return SynergyEncounter.prepared(art.get(),prepared,0,state.counts()); // second decision may occur during CD
        return focus<stage && prepared==(1<<focus)
                && GemMastery.eligible(prepared,state.counts()) && GauntletReadout.remainingSeconds(ready,Util.getMillis())==0;
    }
    private final class SocketButton extends Button{
        private final int gem;
        SocketButton(int gem,int x,int y,int size,Component label,OnPress action){
            super(x,y,size,size,label,action,DEFAULT_NARRATION);this.gem=gem;
        }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager sounds){
            // Selecting only affirms after the server confirms the changed loadout.
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int bx=getX(),by=getY(),sz=getWidth(),cx=bx+sz/2,cy=by+sz/2;
            var st=GauntletReadout.socket(gem,stage,prepared);
            int hue=st==GauntletReadout.Socket.EMPTY?0xff73808d:0xff000000|COLORS[gem];
            boolean inspected=focus==gem;
            bezel(g,bx,by,sz,inspected?0xffffdfa2:st==GauntletReadout.Socket.EMPTY?0xff445166:hue);
            bezel(g,bx+1,by+1,sz-2,0xff151c2b);
            if(inspected)bezel(g,bx+2,by+2,sz-4,mix(0xff151b26,hue,.17));
            int px=sz>=27?2:1;
            for(int row=0;row<7;row++)for(int col=0;col<5;col++)if((SIGILS[gem][row]&(16>>col))!=0){
                int sx=cx-5*px/2+col*px,sy=cy-7*px/2+row*px;
                g.fill(sx,sy,sx+px,sy+px,st==GauntletReadout.Socket.EMPTY?hue:mix(hue,0xffffffff,.17));
            }
            if(st==GauntletReadout.Socket.PREPARED){
                // Two projecting clamps; earned but unprepared has a closed bezel only.
                for(int k=-1;k<=1;k+=2){
                    int xx=k<0?bx:bx+sz-3;
                    g.fill(xx,cy-3,xx+3,cy+3,0xffffe8ab);
                }
            }else if(st==GauntletReadout.Socket.EMPTY){
                g.fill(cx-2,by,cx+2,by+2,0xff101726);
                g.fill(cx-2,by+sz-2,cx+2,by+sz,0xff101726);
            }
            if(inspected){
                g.fill(bx-2,cy-2,bx,cy+2,0xfffff1ce);
                g.fill(bx+sz,cy-2,bx+sz+2,cy+2,0xfffff1ce);
            }
            if(isFocused())g.renderOutline(bx-1,by-1,sz+2,sz+2,0xfffff6dc);
        }
    }
    private static void bezel(GuiGraphics g,int x,int y,int size,int color){
        int k=size>=20?3:2;
        g.fill(x+k,y,x+size-k,y+size,color);
        g.fill(x+1,y+2,x+size-1,y+size-2,color);
        g.fill(x,y+k,x+size,y+size-k,color);
    }
    private static int mix(int a,int b,double t){
        int r=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int gr=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        int bl=(int)((a&255)*(1-t)+(b&255)*t);
        return 0xff000000|(r<<16)|(gr<<8)|bl;
    }
    private static void wire(GuiGraphics g,int x1,int y1,int x2,int y2,int color){
        if(x1==x2&&y1==y2)return;
        var p=g.pose();p.pushPose();
        try{
            p.translate(x1,y1,0);
            p.mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(Math.atan2(y2-y1,x2-x1))));
            g.fill(0,0,(int)Math.ceil(Math.hypot(x2-x1,y2-y1)),1,color);
        }finally{p.popPose();}
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0 && x>=layout.fieldX()&&x<layout.detailX()-5 && y>=layout.fieldY()&&y<layout.footerY()-3){
            for(var b:stones)if(b!=null&&b.isMouseOver(x,y))return super.mouseDragged(x,y,button,dx,dy);
            yaw=(yaw+(float)dx*1.4f)%360;return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical!=0&&x>=layout.detailX()&&x<layout.detailX()+layout.detailW()&&y>=layout.fieldY()&&y<layout.footerY()){
            scroll=Math.clamp(scroll+(vertical<0?1:-1),0,maxScroll);return true;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_PAGE_UP || key==GLFW.GLFW_KEY_PAGE_DOWN){
            scroll=Math.clamp(scroll+(key==GLFW.GLFW_KEY_PAGE_UP?-1:1),0,maxScroll);return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        if(state==null){onClose();return;}
        int keyboard=-1;
        for(int i=0;i<6;i++)if(stones[i].isFocused()){keyboard=i;break;}
        if(keyboard!=lastKeyboard){
            if(keyboard>=0)focus=keyboard;
            lastKeyboard=keyboard;
        }
        if(mx!=lastMx||my!=lastMy){
            lastMx=mx;lastMy=my;
            for(int i=0;i<6;i++)if(stones[i].isMouseOver(mx,my)){focus=i;break;}
        }
        long now=Util.getMillis();
        if(lastFocus!=focus){lastFocus=focus;preview=now;scroll=0;}
        int x=layout.x(),y=layout.y(),w=layout.w(),h=layout.h();
        FluxUi.backdrop(g,width,height);
        FluxUi.frame(g,x,y,w,h,0xffc99e5c);
        g.fill(x+1,y+1,x+w-1,y+21,0xff171b27);
        g.fill(x+7,y+7,x+9,y+16,0xfff3ce84);
        Hud.drawFitted(g,font,title,x+14,y+7,w-123,0xffffe7b0);
        int currentX=x+w-50;
        Hud.drawFitted(g,font,text("sockets",stage),currentX-53,y+7,52,0xffd8dce4);
        for(int i=0;i<6;i++)g.fill(currentX+i*7,y+9,currentX+i*7+5,y+13,
                i<stage?0xff000000|COLORS[i]:0xff3c4654);
        showcase(g,now);
        readout(g);
        g.fill(x+7,layout.footerY(),x+w-7,layout.footerY()+1,0xff615642);
        int wait=GauntletReadout.remainingSeconds(ready,now),n=Integer.bitCount(prepared);
        boolean narrow=w<390;
        var summary=wait>0?text(narrow?"brief_wait":"footer_wait",n,wait):text(narrow?"brief_idle":"footer_loadout",n);
        if(state.prestige()>0)summary=Component.empty().append(summary).append(text("prestige_count",state.prestige()));
        int split=w*53/100;
        fitLine(g,summary,x+7,layout.footerY()+4,split-11,0xfff7de9f);
        var keys=!ClientSetup.infinityCastBound()?text(narrow?"brief_unbound":"keys_unbound"):stage==6?
                text(narrow?"brief_snap":"keys_snap",ClientSetup.infinityKey()):text(narrow?"brief_keys":"keys_normal",ClientSetup.infinityKey());
        fitLine(g,keys,x+split+1,layout.footerY()+4,w-split-8,0xffbdc9d9);
        technique.active=canUseTechnique();
        super.render(g,mx,my,partial);
    }
    // Prefer compact translations first; fit the occasional unusually long custom key name
    // rather than cutting the final cooldown, prestige or control off the status rail.
    private void fitLine(GuiGraphics g,Component content,int x,int y,int width,int color){
        int advance=font.width(content);if(width<=0)return;
        if(advance<=width){g.drawString(font,content,x,y,color,false);return;}
        float size=width/(float)advance;
        var pose=g.pose();pose.pushPose();
        try{pose.translate(x,y+(1-size)*4f,0);pose.scale(size,size,1);g.drawString(font,content,0,0,color,false);}
        finally{pose.popPose();}
    }
    private void showcase(GuiGraphics g,long now){
        int vx=layout.fieldX(),vy=layout.fieldY(),vw=layout.fieldW(),vh=layout.fieldH();
        int cx=layout.middleX(),cy=layout.middleY(),color=0xff000000|COLORS[focus];
        g.fillGradient(vx,vy,vx+vw,vy+vh,0xff172132,0xff090e19);
        // Engraved six-sided astrolabe: the outer wire describes progress, the inset wire lies under the hand.
        for(int i=0;i<6;i++){
            int j=(i+1)%6,ax=layout.nodeX(i),ay=layout.nodeY(i),bx=layout.nodeX(j),by=layout.nodeY(j);
            wire(g,ax,ay,bx,by,i<stage&&j<stage?0xff786341:0xff334051);
            wire(g,(3*ax+cx)/4,(3*ay+cy)/4,(3*bx+cx)/4,(3*by+cy)/4,0xff293343);
            if(i==focus)wire(g,ax,ay,(2*ax+cx)/3,(2*ay+cy)/3,mix(0xff374253,color,.64));
        }
        boolean motion=ImpactEffects.nexusMotion();
        double elapsed=Math.max(0,(now-preview)/50.);
        double tilt=motion?Math.sin(Math.min(Math.PI,elapsed/24*Math.PI))*2.5:0;
        g.enableScissor(vx+1,vy+1,vx+vw-1,vy+vh-1);
        var pose=g.pose();
        g.flush();pose.pushPose();
        try{
            float scale=Math.min(vh*.67f,vw*.50f);
            if(layout.nodeSize()<20)scale*=.93f;
            pose.translate(cx,cy+vh*.025f,130);
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.YP.rotationDegrees(yaw+13+(float)tilt));
            pose.mulPose(Axis.XP.rotationDegrees(-7));
            var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
            var rig=new Articulated(pose,buffers,0xF000F0);
            // A single, clearly labelled studio demonstration per inspection, not a cast confirmation.
            double age=elapsed-5;
            int demo=motion&&focus<stage&&age>=0&&age<ArsenalMotion.LENGTH?1<<focus:0;
            ArsenalMotion.glove(rig,stage,prepared,demo,age,motion?elapsed:0,false,motion);
            buffers.endBatch();
        }finally{pose.popPose();g.disableScissor();}
        // These short marks belong to the instrument itself; no fullscreen pulses or fake particles.
        g.fill(vx+3,vy+3,vx+12,vy+4,0xff89724e);
        g.fill(vx+3,vy+3,vx+4,vy+10,0xff89724e);
        g.fill(vx+vw-12,vy+vh-4,vx+vw-3,vy+vh-3,0xff89724e);
        g.fill(vx+vw-4,vy+vh-10,vx+vw-3,vy+vh-3,0xff89724e);
        int stampRoom=layout.nodeX(4)-layout.nodeSize()/2-(vx+8)-4;
        var stamp=text("studio");
        g.drawString(font,font.width(stamp)<=stampRoom?stamp:Component.literal("3D"),vx+8,vy+vh-10,0xffaab7c6,false);
    }
    private record DetailLine(net.minecraft.util.FormattedCharSequence body,int ink) {}
    private record Dossier(InfinityNet.View view,int gem,int width,int gate,java.util.List<DetailLine> lines) {}
    private Dossier dossier;
    private void paragraph(java.util.List<DetailLine> lines,Component text,int w,int ink){
        for(var line:font.split(text,w))lines.add(new DetailLine(line,ink));
    }
    private java.util.List<DetailLine> dossier(int w,int color,int rank,int n){
        int gate=focus>=stage?0:rank<GemMastery.MIN_RANK?1:prepared!=(1<<focus)?2:
                ClientHandlers.mining==null || !ClientHandlers.mining.round().active()?3:
                GauntletReadout.remainingSeconds(ready,Util.getMillis())>0?4:ClientSetup.infinityTechBound()?5:6;
        // Font wrapping and language lookup only once per selection, geometry, new server state or readiness.
        if(dossier!=null && dossier.view==state && dossier.gem==focus && dossier.width==w && dossier.gate==gate)return dossier.lines;
        var mine=Component.translatable("mine.mineflux."+MineLayout.Mine.values()[focus+2].name().toLowerCase(java.util.Locale.ROOT)+".short");
        Component progress=rank==5?text("mastered",mine):text("progress",mine,n,Infinity.goal(rank));
        if(n==39)progress=text("seal",Component.translatable("block.minecraft."+Infinity.seal(focus)));
        if(focus>stage)progress=text("prior",text("gem"+(focus-1)));
        Component reason=switch(gate){
            case 0,1 -> text("tech_locked",Infinity.goal(GemMastery.MIN_RANK-1));
            case 2 -> text("tech_single"); case 3 -> text("tech_round"); case 4 -> text("tech_wait");
            case 5 -> text("tech_key",ClientSetup.infinityTechKey()); default -> text("tech_button");
        };
        var lines=new java.util.ArrayList<DetailLine>();
        var composition=SynergyEncounter.Art.from(prepared);
        if(composition.isPresent()){
            var art=composition.get();String id=art.name().toLowerCase(java.util.Locale.ROOT);
            paragraph(lines,text("synergy.name."+id),w,0xffffdfa8);
            paragraph(lines,text("synergy.hint."+id),w,0xffe6edf2);
            paragraph(lines,text(SynergyEncounter.prepared(art,prepared,0,state.counts())?"synergy.cost":"synergy.requirements",art.cooldown()),w,0xffc6baac);
            dossier=new Dossier(state,focus,w,gate,lines);return lines;
        }
        if(gate==0)paragraph(lines,progress,w,0xffe0d9c7); // still give new players the next concrete unlock first.
        paragraph(lines,text("tech_title",text("tech"+focus)),w,mix(color,0xffffffff,.47));
        paragraph(lines,reason,w,0xfff3d7a3);
        paragraph(lines,text("tech"+focus+"_desc"),w,0xffd5e0ed);
        if(gate!=0)paragraph(lines,progress,w,0xffe0d9c7);
        paragraph(lines,text("desc"+focus),w,0xffb7c6d8);
        dossier=new Dossier(state,focus,w,gate,lines);
        return lines;
    }
    private void readout(GuiGraphics g){
        int x=layout.detailX(),y=layout.fieldY(),w=layout.detailW(),h=layout.fieldH(),pad=w<125?5:8;
        int color=0xff000000|COLORS[focus],left=x+pad,avail=w-2*pad;
        g.fillGradient(x,y,x+w,y+h,0xff202634,0xff121825);
        g.fill(x,y,x+w,y+1,mix(0xff475062,color,.55));
        Hud.drawFitted(g,font,text("socket_plate",NUMERAL[focus]),left,y+5,avail,0xffd9bb83);
        int headingY=y+(h>=145?23:17);
        float size=h>=165?1.55f:h>=140?1.28f:1f;
        var name=text("gem"+focus);
        var p=g.pose();p.pushPose();
        try{p.translate(left,headingY,0);p.scale(size,size,1);Hud.drawFitted(g,font,name,0,0,(int)(avail/size),0xfffcf1ce);}
        finally{p.popPose();}
        int statusY=headingY+(h>=165?20:13);
        var st=GauntletReadout.socket(focus,stage,prepared);
        var status=text(switch(st){case PREPARED->"status_prepared";case EMPTY->"status_empty";
            case UNLOCKED->Integer.bitCount(prepared)>=3?"status_full":"status_unlocked";});
        g.fill(left,statusY+2,left+3,statusY+7,st==GauntletReadout.Socket.EMPTY?0xff606c7c:color);
        fitLine(g,status,left+6,statusY,avail-6,0xffd6dde6);
        int n=state.counts()[focus],rank=Infinity.rank(n),levelY=statusY+(h>=155?19:13);
        Hud.drawFitted(g,font,text("rank",rank),left,levelY,avail,0xffd3dae4);
        int barY=levelY+10,space=2,seg=(avail-4*space)/5;
        for(int i=0;i<5;i++){
            int sx=left+i*(seg+space);
            g.fill(sx,barY,sx+seg,barY+3,0xff3d4756);
            int min=i==0?0:Infinity.goal(i-1),max=Infinity.goal(i);
            int progress=(int)(seg*Math.clamp((n-min)/(double)(max-min),0,1));
            if(progress>0)g.fill(sx,barY,sx+progress,barY+3,i<rank?color:mix(0xff58616e,color,.55));
        }
        int bodyY=barY+7;
        var lines=dossier(Math.max(10,avail-5),color,rank,n);
        int total=lines.size();
        int capacity=Math.max(1,(y+h-bodyY-2)/10);
        maxScroll=Math.max(0,total-capacity);
        scroll=Math.clamp(scroll,0,maxScroll);
        g.enableScissor(x,bodyY,x+w,y+h);
        for(int i=0;i<Math.min(capacity,total-scroll);i++){
            var line=lines.get(i+scroll);
            g.drawString(font,line.body,left,bodyY+i*10,line.ink,false);
        }
        g.disableScissor();
        if(maxScroll>0){
            int track=Math.max(2,y+h-bodyY-2),thumb=Math.min(track,Math.max(3,track*capacity/total));
            int pos=bodyY+(track-thumb)*scroll/maxScroll;
            g.fill(x+w-3,bodyY,x+w-2,bodyY+track,0xff424f5f);
            g.fill(x+w-4,pos,x+w-2,pos+thumb,0xffd6b67e);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
}
