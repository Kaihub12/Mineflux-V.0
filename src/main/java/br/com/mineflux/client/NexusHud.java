package br.com.mineflux.client;

import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusHudSpace;
import br.com.mineflux.core.NexusLore;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.NexusNavigation.GalleryRoute;
import br.com.mineflux.core.NexusNavigation.Target;
import br.com.mineflux.core.NexusStations;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.net.Network;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Navegação fora da mina, somente leitura. O alvo/traçado continua vindo da planta do Nexus. */
final class NexusHud {
    private static final int TEXT=0xFFF1F5F9, MUTED=0xFFC2CBDA, MINT=0xFF93DDD0, GOLD=0xFFFFD493;
    private record Row(Component label,Component shortLabel,int color) {
        Row(Component label,int color){this(label,label,color);}
    }
    private record Focus(Component title,Component detail) {}
    private static int chartSize;
    private static Target chartTarget;
    private static GalleryRoute chartPortal;
    private static List<NexusNavigation.Ink> chart=List.of();

    static void render(GuiGraphics g,Minecraft mc,Network.MineState state,int sidebarLeft){
        if(mc.screen!=null||!mc.player.isAlive()||mc.player.isSpectator())return;
        int width=g.guiWidth(),height=g.guiHeight();
        var font=mc.font;
        var tip=Hud.tutorialTip(g,mc,state,sidebarLeft);
        var focus=focus(mc);
        var map=ImpactEffects.minimap();
        boolean help=ImpactEffects.tutorial()&&!mc.player.isCreative();
        var target=(map||help)?Hud.nexusTarget(mc,state):null;
        var portal=target==Target.TERMINAL?GuideScreen.markedGallery(state):null;
        var action=HudActionHint.pending(help,help,state==null?null:state.round(),ClientSetup.receiptKeyBound());
        boolean pending=state!=null&&state.round().pending();
        boolean plan=help&&target==null&&state!=null&&ExpeditionGuide.mayPrepare(ExpeditionGuide.Place.HUB,state.round());
        var sector=Component.translatable("sector.mineflux."+HubLayout.Sector.at(mc.player.getX(),mc.player.getZ()).name().toLowerCase(Locale.ROOT));
        var balance=Component.translatable("hud.mineflux.coins",HudNumber.shortValue(ClientHandlers.coins));
        var rows=new ArrayList<Row>(4);
        // The first two rows must stand alone in a small window (next stop and unbanked receipt).
        if(target!=null){
            var destination=portal==null?Hud.objectiveName(target):GuideScreen.galleryName(portal.mine(),true);
            rows.add(new Row(Component.translatable("hud.mineflux.nexus.destination",destination),
                    portal==null?destination:GuideScreen.galleryNumber(portal),TEXT));
        }else if(plan){
            rows.add(new Row(Component.translatable("hud.mineflux.resume.plan"),TEXT));
        }
        if(pending)rows.add(new Row(Component.translatable(HudActionHint.receiptAmountKey(action),
                HudNumber.shortValue(state.round().payout())),GOLD));
        if(action==HudActionHint.Action.DOCK)
            rows.add(new Row(Component.translatable("hud.mineflux.resume.buyer"),MINT));
        else if(action==HudActionHint.Action.RECEIPT)
            rows.add(new Row(Component.translatable("hud.mineflux.resume.receipt",ClientSetup.roundKey()),MINT));
        if(rows.isEmpty())rows.add(new Row(sector,TEXT));
        else rows.add(new Row(sector,MUTED));
        if(action==HudActionHint.Action.NONE&&(plan||(!map&&target!=null&&help))&&ClientSetup.menuKeyBound())
            rows.add(new Row(Component.translatable("hud.mineflux.resume.guide",ClientSetup.menuKey()),MINT));
        else if(!pending)
            rows.add(new Row(balance,GOLD));

        var fit=NexusHudSpace.fit(width,height,sidebarLeft,tip==null?height:tip.top(),rows.size(),map);
        // Don't let the temporary tutorial swallow a critical route or a pending sale.
        if(tip!=null&&(pending||target!=null)&&fit.rows()<Math.min(2,rows.size())){
            tip=null; fit=NexusHudSpace.fit(width,height,sidebarLeft,height,rows.size(),map);
        }
        if(fit.width()>0){
            int x=NexusHudSpace.X,y=NexusHudSpace.Y,r=x+fit.width(),accent=target==null?MINT:target.color();
            g.fill(x,y,r,y+fit.height(),0xCA101923);
            g.fill(x,y,x+2,y+fit.height(),accent);
            for(int i=0;i<fit.rows();i++){
                var row=rows.get(i);
                Hud.drawFitted(g,font,font.width(row.label())<=fit.textWidth()?row.label():row.shortLabel(),x+7,y+4+i*NexusHudSpace.LINE,fit.textWidth(),row.color());
            }
            if(fit.mapSize()>0)drawMap(g,mc,r-3-fit.mapSize(),y+3,fit.mapSize(),target,portal);
            if(fit.progress())
                ProgressHud.draw(g,font,x+2,y+fit.height()-NexusHudSpace.PROGRESS_HEIGHT,fit.width()-2);
        }
        int focusBottom=focus==null?0:drawFocus(g,font,focus,sidebarLeft);
        if(tip!=null&&(focusBottom==0||focusBottom+3<=tip.top()))
            Hud.renderTutorial(g,font,tip);
        // The cinematic owns the foreground during the brief reveal.
        ArcanaReveal.render(g);
    }

    private static void drawMap(GuiGraphics g,Minecraft mc,int x,int y,int size,Target target,GalleryRoute portal){
        if(size!=chartSize||target!=chartTarget||portal!=chartPortal){
            chartSize=size;chartTarget=target;chartPortal=portal;
            chart=NexusNavigation.chart(size,target,portal==null?null:portal.mine());
        }
        g.fill(x,y,x+size,y+size,0xFF172331);
        int cx=x+size/2,cz=y+size/2;
        for(var ink:chart)
            g.fill(cx+ink.x(),cz+ink.z(),cx+ink.x()+ink.w(),cz+ink.z()+ink.h(),ink.argb());
        g.drawString(mc.font,"N",x+1,y,0xFFD2DFEB,false);
        int bound=size/2-4;
        int px=cx+Math.clamp(NexusNavigation.project(mc.player.getX(),size),-bound,bound);
        int pz=cz+Math.clamp(NexusNavigation.project(mc.player.getZ(),size),-bound,bound);
        double yaw=Math.toRadians(mc.player.getYRot());
        int dx=px-(int)Math.round(4*Math.sin(yaw)), dz=pz+(int)Math.round(4*Math.cos(yaw));
        g.renderOutline(px-2,pz-2,5,5,0xFFFFFFFF);
        g.fill(px,pz,px+1,pz+1,0xFFFFFFFF);g.fill(dx,dz,dx+1,dz+1,0xFFFFFFFF);
    }

    private static Focus focus(Minecraft mc){
        var key=mc.options.keyUse.getTranslatedKeyMessage();
        if(mc.hitResult instanceof EntityHitResult hit){
            if(hit.getEntity() instanceof HubNpc npc)
                return new Focus(Component.translatable("station.mineflux.hint",key,npc.getDisplayName()),
                        Component.translatable("npc.mineflux.function."+npc.role().name().toLowerCase(Locale.ROOT)));
            if(hit.getEntity() instanceof ItemFrame frame&&frame.getTags().contains("mineflux_nexus_gear_display"))
                return new Focus(Component.translatable("station.mineflux.hint",key,Component.translatable("station.mineflux.gear")),null);
        }
        if(!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return null;
        var p=hit.getBlockPos();
        int slot=HubLayout.cardStandSlot(p.getX(),p.getY(),p.getZ());
        if(slot>=0){
            var hint=CardWall.hint(slot,mc);
            if(hint!=null)return new Focus(hint,null);
        }
        var station=NexusStations.at(p.getX(),p.getY(),p.getZ());
        if(station!=null){
            var name=switch(station.kind()){
                case ARCANA -> ArcanaText.name(FluxCard.values()[station.index()]);
                case GEAR -> Component.translatable("item.mineflux."+Gear.values()[station.index()].id);
                default -> Component.translatable(station.key());
            };
            return new Focus(Component.translatable("station.mineflux.hint",key,name),null);
        }
        var site=NexusLore.at(p.getX(),p.getY(),p.getZ());
        return site==null || !br.com.mineflux.registry.ModContent.isSeal(site,mc.level.getBlockState(p).getBlock())?null:
                new Focus(Component.translatable("lore.mineflux.hint",key),null);
    }

    private static int drawFocus(GuiGraphics g,Font font,Focus focus,int sidebarLeft){
        int cx=g.guiWidth()/2,y=g.guiHeight()/2+11;
        int maxWidth=Math.min(274,2*Math.min(cx-6,sidebarLeft-cx-6));
        int maxLines=Math.max(0,(g.guiHeight()-48-y)/(font.lineHeight+1));
        if(maxWidth<44||maxLines<1)return 0;
        var rows=font.split(focus.title(),maxWidth-10);
        for(int i=0;i<Math.min(rows.size(),maxLines);i++){
            var line=rows.get(i);int w=font.width(line);
            g.fill(cx-w/2-3,y-1,cx+(w+1)/2+3,y+font.lineHeight,0xD016202B);
            g.drawCenteredString(font,line,cx,y,TEXT);y+=font.lineHeight+1;
        }
        if(focus.detail()!=null&&rows.size()<maxLines){
            var rest=font.split(focus.detail(),maxWidth-10);
            for(int i=0;i<Math.min(rest.size(),maxLines-rows.size());i++){
                var line=rest.get(i);int w=font.width(line);
                g.fill(cx-w/2-3,y-1,cx+(w+1)/2+3,y+font.lineHeight,0xD016202B);
                g.drawCenteredString(font,line,cx,y,MUTED);y+=font.lineHeight+1;
            }
        }
        return y;
    }
    private NexusHud(){}
}
