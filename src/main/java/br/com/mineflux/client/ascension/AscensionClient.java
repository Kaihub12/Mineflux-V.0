package br.com.mineflux.client.ascension;

import br.com.mineflux.ascension.AscensionGate;
import br.com.mineflux.core.ascension.AscensionDispatchGate;
import br.com.mineflux.client.guardian.AscensionPactGlyph;
import br.com.mineflux.core.ascension.AscensionEncounter.*;
import br.com.mineflux.net.AscensionNet;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

/** Private static cues and compact HUD, never extrapolates deadlines or affects world state. */
public final class AscensionClient {
    private static final ResourceLocation DIM=ResourceLocation.fromNamespaceAndPath("mineflux","sanctuary");
    private static MultiBufferSource.BufferSource buffers;
    private static final int GOLD=0xffe4b867, MINT=0xff83d2b4, SOFT=0xffdbe0e3, PURPLE=0xffb6a2ea;
    private static final AscensionDispatchGate dispatch=new AscensionDispatchGate();
    private static ClientLevel level;
    private static LocalPlayer owner;
    private static ClientPacketListener connection;
    private static final java.util.LinkedHashSet<String> retired=new java.util.LinkedHashSet<>();
    private static AscensionNet.View active;
    private static long watermark=-1,tick,received,sequence;
    private static String token="";
    private static boolean present(Minecraft mc){
        return mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator()&&!mc.player.isCreative()&&mc.level!=null&&mc.player.level()==mc.level&&DIM.equals(mc.level.dimension().location());
    }
    private static void retire(String previous){
        if(!previous.isEmpty()){retired.add(previous);while(retired.size()>16)retired.removeFirst();}
    }
    private static void bind(Minecraft mc){
        if(connection!=mc.getConnection()){
            active=null;token="";retired.clear();watermark=-1;sequence=0;
            connection=mc.getConnection();owner=mc.player;level=mc.level;
        }else if(level!=mc.level||owner!=mc.player){
            retire(token);token="";active=null;owner=mc.player;level=mc.level;sequence=0;
        }
        boolean eligible=present(mc)&&connection!=null;
        if(!eligible){retire(token);token="";active=null;sequence=0;}
        dispatch.publish(connection,level,owner,eligible);
    }
    public static void reset(){dispatch.clear();active=null;level=null;owner=null;connection=null;retired.clear();token="";watermark=-1;tick=received=sequence=0;}
    public static void tick(Minecraft mc){tick++;bind(mc);if(!present(mc)||tick-received>40)active=null;}
    /** Netty entry: listener identity only; never call IPayloadContext.player(). */
    public static void enqueue(AscensionNet.View v,Object listener,java.util.function.Consumer<Runnable> queue){
        var ticket=dispatch.capture(listener);
        if(ticket!=null)queue.accept(()->receive(v,ticket));
    }
    private static void receive(AscensionNet.View v,AscensionDispatchGate.Ticket ticket){
        var mc=Minecraft.getInstance();
        bind(mc);
        if(!present(mc)||!dispatch.isCurrent(ticket))return;
        if(v==null||!v.valid()||v.revision()<=watermark||retired.contains(v.token()))return;
        watermark=v.revision();
        if(!v.active()||!present(mc)){retire(v.token());active=null;return;}
        if(!v.token().equals(token)){retire(token);token=v.token();sequence=0;}
        active=v;received=tick;
    }
    public static AscensionNet.View view(Minecraft mc){return present(mc)&&level==mc.level&&owner==mc.player&&connection==mc.getConnection()&&tick-received<=40?active:null;}
    /** Call from remappable dedicated next-technique key before ordinary mining hotkey, only while active. */
    public static boolean cycle(){
        var v=view(Minecraft.getInstance());if(v==null||v.phase()<0)return false;
        int next=v.selection()+1,n=Technique.values().length;
        while(next<n&&(v.allowed()&(1<<next))==0)next++;
        if(next>=n)next=-1;
        if(sequence<1_000_000)PacketDistributor.sendToServer(new AscensionNet.Request(v.token(),v.revision(),++sequence,false,next));
        return true;
    }
    /** Call from remappable exit key or explicit confirmation button; no irreversible costs. */
    public static boolean cancel(){
        var v=view(Minecraft.getInstance());if(v==null)return false;
        if(sequence<1_000_000)PacketDistributor.sendToServer(new AscensionNet.Request(v.token(),v.revision(),++sequence,true,-1));
        return true;
    }
    private static String key(String base,Enum<?> e){return "ascension.mineflux."+base+"."+e.name().toLowerCase(Locale.ROOT);}
    private static Mark mark(int ordinal){return ordinal>=0&&ordinal<Mark.values().length?Mark.values()[ordinal]:null;}
    private static Mark castMark(AscensionNet.View v){
        if(v.selection()<0||v.castUsed()||v.cooldownTicks()>0)return null;
        Technique t=Technique.values()[v.selection()];
        if(t.cost()>v.focus()||t.response.ordinal()==v.guard())return null;
        if(t==Technique.LEGION&&v.exitRoute()!=Route.RELAY.ordinal()
                ||t==Technique.RUPTURE&&v.exitRoute()==Route.BREACH.ordinal()
                ||t==Technique.SOUL_ECHO&&v.echoBank()||t==Technique.MIND_FOCUS&&v.seals()>=2)return null;
        return switch(t){
            case POWER_CUT,SOUL_ECHO,TIME_SUSTAIN,PARADOX->mark(v.dodge());
            case SPACE_FOLD,RUPTURE->mark(v.opening());
            case REALITY_MIRROR,MIND_FOCUS,COLLAPSE,LEGION->mark(v.decoy());
        };
    }
    private static Phase phase(AscensionNet.View v){return v.phase()<0?null:Phase.values()[v.phase()];}
    private static Component goal(AscensionNet.View v,Minecraft mc){
        Phase p=phase(v);
        if(p==null)return Component.translatable("ascension.mineflux.hud.arming");
        if(p==Phase.PACT){
            Route near=null;
            for(Mark m:new Mark[]{Mark.SE,Mark.SW,Mark.N})
                if(AscensionGate.standing(m,mc.player.getX(),mc.player.getZ()))near=AscensionGate.pact(m);
            if(near!=null)return Component.translatable(key("pact",near));
        }
        if(p==Phase.OPEN)return Component.translatable(v.reading()?"ascension.mineflux.hud.open":"ascension.mineflux.hud.feint");
        return Component.translatable(key("hud",p));
    }
    public static void hud(GuiGraphics g,Minecraft mc,int sidebarLeft){
        var v=view(mc);
        if(v==null||mc.screen!=null||mc.options.hideGui||mc.getDebugOverlay().showDebugScreen())return;
        int w=Math.min(184,Math.min(g.guiWidth()/2-4,sidebarLeft-12));
        if(w<100||g.guiHeight()<110)return;
        var f=mc.font;int x=8,y=8,pad=5;var lines=f.split(goal(v,mc),w-2*pad);
        int max=Math.min(5,Math.max(1,(g.guiHeight()/2-26)/9));
        if(lines.size()>max)lines=lines.subList(0,max);
        java.util.ArrayList<net.minecraft.util.FormattedCharSequence> rows=new java.util.ArrayList<>(lines);
        if(v.guard()>=0){
            var cue=f.split(Component.translatable(key("guard",Guard.values()[v.guard()])),w-2*pad);
            if(rows.size()+cue.size()<=max)rows.addAll(cue);
        }
        if(v.selection()>=0){
            var t=Technique.values()[v.selection()];
            var cue=f.split(Component.translatable("ascension.mineflux.hud.selected",Component.translatable(key("tech",t)),t.cost()),w-2*pad);
            if(rows.size()+cue.size()<=max)rows.addAll(cue);
        }
        if(v.shelterTicks()>0&&rows.size()<max)
            rows.addAll(f.split(Component.translatable("ascension.mineflux.hud.pressure",(v.shelterTicks()+19)/20),w-2*pad).stream().limit(max-rows.size()).toList());
        Component title=Component.translatable("ascension.mineflux.hud.title");
        Component score=Component.translatable("ascension.mineflux.hud.count",v.seals(),v.focus());
        int width=w-2*pad;
        if(f.width(score)>width)score=Component.translatable("ascension.mineflux.hud.compact",v.seals(),v.focus());
        boolean separate=f.width(title)+f.width(score)+5>width;
        int header=separate?32:23;
        int h=header+9*rows.size();
        g.fill(x,y,x+w,y+h,0xed16212a);g.fill(x,y,x+2,y+h,GOLD);
        g.drawString(f,title,x+pad,y+4,GOLD);
        if(separate)g.drawString(f,f.plainSubstrByWidth(score.getString(),width),x+pad,y+14,SOFT);
        else g.drawString(f,score,x+w-pad-f.width(score),y+4,SOFT);
        int by=y+header-8;
        for(int i=0;i<3;i++)g.fill(x+pad+i*width/3,by,x+pad+(i+1)*width/3-1,by+2,i<v.seals()?MINT:0xff45505a);
        for(int i=0;i<rows.size();i++)g.drawString(f,rows.get(i),x+pad,y+header-2+9*i,SOFT);
    }
    private static void vertex(VertexConsumer out,Matrix4f m,double x,double y,double z,int c){out.addVertex(m,(float)x,(float)y,(float)z).setColor(c);}
    private static void quad(VertexConsumer out,Matrix4f m,Vec3 eye,double xa,double za,double xb,double zb,int c){
        double y=65.045-eye.y;xa-=eye.x;xb-=eye.x;za-=eye.z;zb-=eye.z;
        vertex(out,m,xa,y,za,c);vertex(out,m,xa,y,zb,c);vertex(out,m,xb,y,zb,c);vertex(out,m,xb,y,za,c);
        vertex(out,m,xb,y,za,c);vertex(out,m,xb,y,zb,c);vertex(out,m,xa,y,zb,c);vertex(out,m,xa,y,za,c);
    }
    private static void cue(VertexConsumer out,Matrix4f m,Vec3 eye,double x,double z,int kind,int color){
        double r=.52,d=.045;
        // Outline: all active marks remain readable without color or animation.
        quad(out,m,eye,x-r,z-r,x+r,z-r+d,color);quad(out,m,eye,x-r,z+r-d,x+r,z+r,color);
        quad(out,m,eye,x-r,z-r,x-r+d,z+r,color);quad(out,m,eye,x+r-d,z-r,x+r,z+r,color);
        if(kind>=4&&kind<=6){
            // Shape is identical on an offered pact and its later escape objective; choose from
            // active exit, not the originally chosen pledge (Rupture can commit a Breach).
            Route glyphRoute=switch(kind){case 4->Route.BREACH;case 5->Route.ANCHOR;default->Route.RELAY;};
            for(int i=0;i<AscensionPactGlyph.count(glyphRoute);i++){
                var b=AscensionPactGlyph.band(glyphRoute,i);
                quad(out,m,eye,x+.025*b.x0(),z+.025*b.z0(),x+.025*b.x1(),z+.025*b.z1(),color);
            }
        }else if(kind==1){ // cross of refuge
            quad(out,m,eye,x-.27,z-.05,x+.27,z+.05,color);quad(out,m,eye,x-.05,z-.27,x+.05,z+.27,color);
        }else if(kind==2){ // two bars of observation
            quad(out,m,eye,x-.26,z-.17,x+.26,z-.11,color);quad(out,m,eye,x-.26,z+.11,x+.26,z+.17,color);
        }else if(kind==3){ // living echo, center square
            quad(out,m,eye,x-.13,z-.13,x+.13,z+.13,color);
        }else { // commitment/exit three bars
            for(int i=-1;i<=1;i++)quad(out,m,eye,x+i*.19-.026,z-.28,x+i*.19+.026,z+.28,color);
        }
    }
    private static void marker(VertexConsumer out,Matrix4f m,Vec3 eye,Minecraft mc,Mark mark,int kind,int c){
        if(mark==null)return;
        double x=AscensionGate.CX+mark.x,z=AscensionGate.CZ+mark.z;
        if(mc.level.hasChunk(((int)Math.floor(x))>>4,((int)Math.floor(z))>>4))
            cue(out,m,eye,x,z,kind,c);
    }
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();var v=view(mc);if(v==null)return;
        var eye=event.getCamera().getPosition();
        if(!Double.isFinite(eye.x)||!Double.isFinite(eye.y)||!Double.isFinite(eye.z)
                ||eye.distanceToSqr(AscensionGate.CX,65,AscensionGate.CZ)>30*30)return;
        if(buffers==null)buffers=MultiBufferSource.immediate(new ByteBufferBuilder(24*1024));
        var type=RenderType.debugQuads();var out=buffers.getBuffer(type);Matrix4f m=event.getPoseStack().last().pose();
        try{
            Phase p=phase(v);
            if(p==null)marker(out,m,eye,mc,Mark.ENTRY,0,GOLD);
            else if(p==Phase.PACT){
                marker(out,m,eye,mc,Mark.SE,4,GOLD);marker(out,m,eye,mc,Mark.SW,5,MINT);marker(out,m,eye,mc,Mark.N,6,PURPLE);
            }else if(p==Phase.TELEGRAPH)marker(out,m,eye,mc,mark(v.dodge()),1,MINT);
            else if(p==Phase.OPEN){
                Mark special=castMark(v);
                if(special!=mark(v.objective()))marker(out,m,eye,mc,special,3,PURPLE);
                marker(out,m,eye,mc,mark(v.objective()),v.reading()?0:2,GOLD);
            }
            else if(p==Phase.ESCAPE){
                if(v.checkpoint()!=v.objective())marker(out,m,eye,mc,mark(v.checkpoint()),1,MINT);
                // Show route identity, not an inferred recovery/success state.
                int kind=v.exitRoute()==Route.BREACH.ordinal()?4:v.exitRoute()==Route.ANCHOR.ordinal()?5:
                        v.exitRoute()==Route.RELAY.ordinal()?6:0;
                marker(out,m,eye,mc,mark(v.objective()),kind,v.shelterTicks()<=40?0xffff9c61:GOLD);
                if(v.echoPresent()){
                    double x=AscensionGate.CX+v.echoX(),z=AscensionGate.CZ+v.echoZ();
                    if(mc.level.hasChunk(((int)Math.floor(x))>>4,((int)Math.floor(z))>>4))cue(out,m,eye,x,z,3,PURPLE);
                }
            }
        }finally{buffers.endBatch(type);}
    }
    private AscensionClient(){}
}
