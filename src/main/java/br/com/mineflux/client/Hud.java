package br.com.mineflux.client;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.FluxCard;
import net.minecraft.client.KeyMapping;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class Hud {
    private record Line(Component text, int color) {}
    private record TutorialTip(List<FormattedCharSequence> rows,int width,int height,int top) {}

    private static void addPower(List<Line> lines, ActivePower power, KeyMapping key, int energy, int cost, int charges, long remainingTicks) {
        if (power == ActivePower.NONE) return;
        boolean affordable = energy >= cost;
        Component status = (power == ActivePower.COSMIC_SACRIFICE || power==ActivePower.AWAKENING) && remainingTicks > 1_000_000
                ? Component.translatable("msg.mineflux.cosmic_spent") : remainingTicks > 0
                ? Component.translatable("hud.mineflux.power_cooldown", (remainingTicks + 19) / 20)
                : Component.translatable("hud.mineflux.power_cost", cost);
        int color = remainingTicks > 0 ? 0xFF94A3B8 : affordable ? 0xFFE6B6FF : 0xFFF87171;
        lines.add(new Line(Component.translatable("hud.mineflux.power", key.getTranslatedKeyMessage(),
                Component.translatable(power.nameKey()), status), color));
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || mc.getDebugOverlay().showDebugScreen()) return;
        boolean mining = mc.level.dimension() == MineManager.MINES;
        if (!mining && mc.level.dimension() != HubManager.HUB) return;

        var state = ClientHandlers.mining;
        var tip = tutorialTip(g,mc,state);
        List<Line> lines = new ArrayList<>();
        String place = mining
                ? "mine.mineflux." + MineLayout.Mine.byId(state == null ? 0 : state.round().mine()).name().toLowerCase(Locale.ROOT)
                : "sector.mineflux." + HubLayout.Sector.at(mc.player.getX(), mc.player.getZ()).name().toLowerCase(Locale.ROOT);
        var location = Component.translatable(place);
        var coords = Component.literal("X " + mc.player.getBlockX() + "   Y " + mc.player.getBlockY()
                + "   Z " + mc.player.getBlockZ());
        var coins = Component.translatable("hud.mineflux.coins", Economy.abbreviated(ClientHandlers.coins));

        if (mining && state != null && state.round().active()) {
            var round = state.round();
            var frenzy=ClientHandlers.frenzy;
            if(frenzy!=null&&frenzy.round().equals(round.id())){
                long tick=mc.level.getGameTime();
                String status=frenzy.activeUntil()>tick?Component.translatable("hud.mineflux.frenzy.active",
                        (frenzy.activeUntil()-tick+19)/20).getString():frenzy.readyAt()>tick?
                        Component.translatable("hud.mineflux.frenzy.cooldown",(frenzy.readyAt()-tick+19)/20).getString():
                        frenzy.charge()<br.com.mineflux.core.MiningFrenzy.MAX_CHARGE?
                                Component.translatable("hud.mineflux.frenzy.charging").getString():
                                Component.translatable("hud.mineflux.frenzy.ready").getString();
                lines.add(new Line(Component.translatable("hud.mineflux.frenzy",ClientSetup.FRENZY_KEY.getTranslatedKeyMessage(),
                        frenzy.charge(),status),frenzy.activeUntil()>tick?0xFF67E8F9:0xFFC084FC));
            }
            var combo = ClientHandlers.combo;
            if (combo != null && combo.round().equals(round.id())) {
                long left = Math.max(0, combo.expires() - mc.level.getGameTime());
                int count = left > 0 ? combo.count() : 0;
                if (count > 0 || combo.charges() > 0) {
                    lines.add(new Line(Component.translatable("hud.mineflux.combo", count, (left + 19) / 20,
                            combo.charges()), count > 0 && count % br.com.mineflux.core.MiningCombo.MILESTONE == 0
                            ? 0xFFFFD773 : 0xFFE6B6FF));
                }
            }
            var powers = ClientHandlers.powers;
            if (powers != null && powers.round().equals(round.id())
                    && (powers.tool() != ActivePower.NONE || powers.card() != ActivePower.NONE)) {
                lines.add(new Line(Component.translatable("hud.mineflux.energy", powers.energy(), ActivePowers.MAX_ENERGY), 0xFF67E8F9));
                long tick = mc.level.getGameTime();
                int charges = combo != null && combo.round().equals(round.id()) ? combo.charges() : 0;
                addPower(lines, powers.tool(), ClientSetup.TOOL_POWER_KEY, powers.energy(), powers.toolCost(), charges, powers.toolReadyAt() - tick);
                addPower(lines, powers.card(), ClientSetup.CARD_POWER_KEY, powers.energy(), powers.cardCost(), charges, powers.cardReadyAt() - tick);
            }
            int s = state.secondsLeft();
            lines.add(new Line(Component.translatable("hud.mineflux.round", RoundScreen.clock(s)),
                    s <= 10 ? 0xFFF87171 : 0xFF4ADE80));
            lines.add(new Line(RoundScreen.text("capacity", round.used(), round.capacity()),
                    round.used() >= round.capacity() ? 0xFFF87171 : 0xFFCBD5E1));
            lines.add(new Line(Component.translatable("hud.mineflux.reset", RoundScreen.clock(state.resetLeft())),
                    0xFF94A3B8));
            Line dynamic = dynamicLine(state);
            if (dynamic != null) lines.add(dynamic);
            lines.add(new Line(Component.translatable("hud.mineflux.multiplier",
                    RoundScreen.multiplier(round.totalMultiplier())), 0xFFA78BFA));
            if(!round.activeSynergy().isEmpty())lines.add(new Line(Component.translatable("hud.mineflux.synergy",
                    Component.translatable("synergy.mineflux."+round.activeSynergy()+".name")),0xFF67E8F9));
            Component bonus = formatDeckBonus(state.deckBonus());
            if (bonus != null) lines.add(new Line(bonus, state.deckBonus().startsWith("!")?0xFFE879F9:0xFFA6C8DC));
        } else if (!mining && state != null && state.round().pending()) {
            lines.add(new Line(Component.translatable("hud.mineflux.pending", state.round().payout()), 0xFF75F0D7));
        }

        var progress = Component.translatable("hud.mineflux.level", ClientHandlers.level,
                Economy.abbreviated(ClientHandlers.experience), Economy.abbreviated(ClientHandlers.nextExperience),
                ClientHandlers.skillPoints);
        var font = mc.font;
        int left = Math.max(font.width(location), Math.max(font.width(coords), font.width(progress))) + 16;
        int right = font.width(coins) + 18;
        for (Line line : lines) right = Math.max(right, font.width(line.text()) + 16);
        int badge = font.width("MINEFLUX") + 34;
        if(g.guiWidth()<80||g.guiHeight()<80)return;
        float scale = Math.min(0.76F, (float) (2.38 / mc.getWindow().getGuiScale()));
        scale = Math.min(scale, (g.guiWidth() - 12F) / (2 * Math.max(left, right) + badge + 12));
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        int width = (int) (g.guiWidth() / scale);
        int center = (width - badge) / 2;
        int rx = width - right - 6;
        int logicalHeight=(int)(g.guiHeight()/scale);

        panel(g, center, 5, badge, 19);
        crystal(g, center + 8, 8);
        g.drawString(font, "MINE", center + 21, 11, 0xFFFFF6FF);
        g.drawString(font, "FLUX", center + 21 + font.width("MINE"), 11, 0xFFF78BFF);
        panel(g, 6, 5, left, 30);
        int themeColor=mining&&state!=null?br.com.mineflux.core.MineTheme.of(MineLayout.Mine.byId(state.round().mine())).color:0xFFEFC4FF;
        g.fill(6,5,6+left,7,themeColor);
        g.drawString(font, location, 14, 10, themeColor);
        g.drawString(font, coords, 14, 22, 0xFFDFD6E9);
        panel(g, 6, 39, left, 23);
        g.drawString(font, progress, 14, 44, 0xFFF3EAF9);
        int track = left - 16;
        double fraction = Math.clamp(ClientHandlers.experience / (double) Math.max(1, ClientHandlers.nextExperience), 0, 1);
        g.fill(14, 55, 14 + track, 58, 0xFF48334E);
        g.fillGradient(14, 55, 14 + (int) (track * fraction), 58, 0xFFFFAAFF, 0xFFAA37E0);

        panel(g, rx, 5, right, 18);
        g.drawString(font, coins, rx + 8, 10, 0xFFFFD773);
        if (!lines.isEmpty()) {
            boolean map=mining&&state!=null&&state.round().active()&&state.dynamicZone()>=0&&logicalHeight>lines.size()*12+100;
            int extra=mining&&state!=null&&state.round().active()?(map?35:8):0;
            panel(g, rx, 27, right, 8 + lines.size() * 12 + extra);
            if(extra>0){
                int y=31+lines.size()*12;
                int bar=right-16;
                int fill=(int)(bar*Math.clamp(state.round().used()/(double)Math.max(1,state.round().capacity()),0,1));
                g.fill(rx+8,y,rx+8+bar,y+4,0xFF292B38);
                if(fill>0)g.fillGradient(rx+8,y,rx+8+fill,y+4,themeColor,0xFF7A54CA);
                if(map)zoneMap(g,rx+8,y+8,bar,state,themeColor);
            }
            for (int i = 0; i < lines.size(); i++) {
                Line line = lines.get(i);
                g.drawString(font, line.text(), rx + 8, 32 + i * 12, line.color());
            }
        }
        if(mining&&state!=null&&state.round().active()){
            int clearBottom=(int)((g.guiHeight()-56)/scale);
            if(tip!=null)clearBottom=Math.min(clearBottom,(int)(tip.top()/scale)-4);
            ExtractionHud.render(g,font,mc,state,6,66,rx,clearBottom);
        }
        // As duas ajudas ficam na coluna esquerda; preserve espaço em GUIs baixas.
        if(!mining&&ImpactEffects.minimap()&&left>=76){
            int bottom=tip==null?logicalHeight:(int)(tip.top()/scale)-4;
            int mapWidth=Math.min(68,bottom-66+4);
            if(mapWidth>=52)renderNexusMap(g,mc,6,66,mapWidth,bottom,nexusTarget(mc,state));
        }
        g.pose().popPose();
        if(mc.screen==null)ArcanaReveal.render(g);
        if(mining&&state!=null&&state.round().active()){
            var frenzy=ClientHandlers.frenzy;
            if(frenzy!=null&&frenzy.round().equals(state.round().id())){
                long tick=mc.level.getGameTime();int barWidth=Math.min(142,g.guiWidth()-20),x=(g.guiWidth()-barWidth)/2,y=g.guiHeight()-47;
                int fill=barWidth*frenzy.charge()/br.com.mineflux.core.MiningFrenzy.MAX_CHARGE;
                g.fill(x-3,y-8,x+barWidth+3,y+6,0xB9101420);g.renderOutline(x-3,y-8,barWidth+6,14,0xFF744A91);
                g.fill(x,y,x+barWidth,y+3,0xFF2A2435);
                boolean active=frenzy.activeUntil()>mc.level.getGameTime();
                g.fillGradient(x,y,x+fill,y+3,active?0xFF53F3E7:0xFFDE75F8,active?0xFF2689FF:0xFF7834D8);
                String status=active?Component.translatable("hud.mineflux.frenzy.active",(frenzy.activeUntil()-tick+19)/20).getString():
                        frenzy.readyAt()>tick?Component.translatable("hud.mineflux.frenzy.cooldown",(frenzy.readyAt()-tick+19)/20).getString():
                                frenzy.charge()>=br.com.mineflux.core.MiningFrenzy.MAX_CHARGE?
                                        Component.translatable("hud.mineflux.frenzy.ready").getString():
                                        Component.translatable("hud.mineflux.frenzy.charging").getString();
                Component label=Component.translatable("hud.mineflux.frenzy.compact",frenzy.charge(),status).append(active?"":" · ["+ClientSetup.FRENZY_KEY.getTranslatedKeyMessage().getString()+"]");
                if(font.width(label)<g.guiWidth()-12)g.drawCenteredString(font,label,g.guiWidth()/2,y-6,active?0xFF9AF8FF:0xFFE9C3FF);
            }
        }
        if(tip!=null)renderTutorial(g,font,tip);
        if(!mining&&mc.screen==null&&mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult stationHit){
            var pos=stationHit.getBlockPos();
            var station=br.com.mineflux.core.NexusStations.at(pos.getX(),pos.getY(),pos.getZ());
            var lore=br.com.mineflux.core.NexusLore.at(pos.getX(),pos.getY(),pos.getZ());
            if(station==null&&lore!=null)
                g.drawCenteredString(font,Component.translatable("lore.mineflux.hint",mc.options.keyUse.getTranslatedKeyMessage()),g.guiWidth()/2,g.guiHeight()/2+13,0xFFB9E9F1);
            if(station!=null){
                Component name=Component.translatable(station.key());
                if(station.kind()==br.com.mineflux.core.NexusStations.Kind.ARCANA)
                    name=Component.literal(br.com.mineflux.core.FluxCard.values()[station.index()].title);
                if(station.kind()==br.com.mineflux.core.NexusStations.Kind.GEAR)
                    name=Component.translatable("item.mineflux."+br.com.mineflux.core.Gear.values()[station.index()].id);
                g.drawCenteredString(mc.font,Component.translatable("station.mineflux.hint",mc.options.keyUse.getTranslatedKeyMessage(),name),g.guiWidth()/2,g.guiHeight()/2+13,0xFFF5E9D5);
            }
        }
        if(!mining&&mc.screen==null&&mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult frameHit
            &&frameHit.getEntity() instanceof net.minecraft.world.entity.decoration.ItemFrame frame&&frame.getTags().contains("mineflux_nexus_gear_display"))
            g.drawCenteredString(mc.font,Component.translatable("station.mineflux.hint",mc.options.keyUse.getTranslatedKeyMessage(),Component.translatable("station.mineflux.gear")),g.guiWidth()/2,g.guiHeight()/2+13,0xFFF5E9D5);
        if (mc.screen == null && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                && hit.getEntity() instanceof br.com.mineflux.entity.HubNpc npc) {
            g.drawCenteredString(mc.font,npc.getDisplayName(),g.guiWidth()/2,g.guiHeight()/2+4,0xFFB9F5F1);
            g.drawCenteredString(mc.font,Component.translatable("npc.mineflux.function."+npc.role().name().toLowerCase(Locale.ROOT)),g.guiWidth()/2,g.guiHeight()/2+15,0xFFE4EAF4);
            g.drawCenteredString(mc.font, Component.translatable("npc.mineflux.interact",
                    mc.options.keyUse.getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() / 2 + 26, 0xFFF5E9D5);
        } else if (mc.screen == null && mc.level.dimension()==HubManager.HUB
                && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) {
            var pos=hit.getBlockPos();
            var hint=CardWall.hint(HubLayout.cardStandSlot(pos.getX(),pos.getY(),pos.getZ()),mc);
            if(hint!=null){
                int y=g.guiHeight()/2+13;
                for(var line:font.split(hint,Math.min(280,Math.max(20,g.guiWidth()-16)))){
                    g.drawCenteredString(font,line,g.guiWidth()/2,y,0xFFF5E9D5);
                    y+=font.lineHeight+1;
                }
            }
        }
    }

    private static final br.com.mineflux.core.TutorialPrompt TUTORIAL=new br.com.mineflux.core.TutorialPrompt();
    static void resetTutorial(){TUTORIAL.reset();}
    static void tickTutorial(Minecraft mc){
        var state=ClientHandlers.mining;
        boolean inMine=mc.level!=null&&mc.level.dimension()==MineManager.MINES;
        boolean inHub=mc.level!=null&&mc.level.dimension()==HubManager.HUB;
        boolean preparing=inHub&&state!=null&&GuideScreen.preparationFor(state.round())!=null;
        // Uma parada escolhida substitui a sugestão genérica de repetir Ferro ou comprar mochila.
        var step=mc.player==null||(!inMine&&!inHub)||state==null||!ImpactEffects.tutorial()||preparing
            ?br.com.mineflux.core.TutorialGuide.Step.COMPLETE
            :br.com.mineflux.core.TutorialGuide.step(state.round(),inMine,ClientHandlers.level,state.tier(),
                    ClientHandlers.coins,state.upgradeCost());
        TUTORIAL.tick(step,mc.screen==null&&!mc.options.hideGui&&!mc.getDebugOverlay().showDebugScreen());
    }
    private static TutorialTip tutorialTip(GuiGraphics g,Minecraft mc,Network.MineState state){
        if(mc.screen!=null||!ImpactEffects.tutorial())return null;
        var lesson=TUTORIAL.visible();
        if(lesson==br.com.mineflux.core.TutorialGuide.Step.COMPLETE)return null;
        int width=Math.min(204,g.guiWidth()/2-8);
        if(width<80)return null;
        long missing=state==null?0:br.com.mineflux.core.TutorialGuide.shortfall(state.upgradeCost(),ClientHandlers.coins);
        var text=Component.translatable("training.mineflux.guide."+lesson.name().toLowerCase(Locale.ROOT),
                ClientSetup.menuKey(),ClientSetup.roundKey(),missing);
        var rows=mc.font.split(text,width-14);
        int height=rows.size()*10+23,top=g.guiHeight()-54-height;
        return top<8?null:new TutorialTip(rows,width,height,top);
    }

    private static void renderTutorial(GuiGraphics g,Font font,TutorialTip tip){
        int x=8,y=tip.top(),w=tip.width(),h=tip.height();
        g.fill(x,y,x+w,y+h,0xE0101725);g.fill(x,y,x+2,y+h,0xFF55E8E4);
        g.drawString(font,Component.translatable("hud.mineflux.tutorial"),x+7,y+5,0xFF55E8E4);
        for(int k=0;k<tip.rows().size();k++)g.drawString(font,tip.rows().get(k),x+7,y+17+k*10,0xFFE1EAF5);
        int rem=(w-2)*TUTORIAL.remaining()/br.com.mineflux.core.TutorialPrompt.DURATION;
        if(rem>0)g.fill(x+2,y+h-2,x+2+rem,y+h,0xFF55E8E4);
    }

    private static NexusNavigation.Target nexusTarget(Minecraft mc,Network.MineState state){
        if(mc.screen!=null||state==null||mc.player.isCreative()||mc.player.isSpectator())return null;
        var selected=GuideScreen.preparationFor(state.round());
        if(selected==null&&!ImpactEffects.tutorial())return null;
        return switch(ExpeditionGuide.destination(ExpeditionGuide.Place.HUB,state.round(),selected)){
            case IRON -> NexusNavigation.Target.FIRST_MINE;
            case MARKET -> NexusNavigation.Target.SELL;
            case WORKSHOP -> NexusNavigation.Target.WORKSHOP;
            case CURATOR -> NexusNavigation.Target.CURATOR;
            case TERMINAL -> NexusNavigation.Target.TERMINAL;
            default -> null;
        };
    }

    private static int chartWidth;
    private static List<NexusNavigation.Ink> chart=List.of();
    private static final EnumMap<NexusNavigation.Target,List<NexusNavigation.Ink>> ROUTE_CHARTS=
            new EnumMap<>(NexusNavigation.Target.class);
    private static final EnumMap<MineLayout.Mine,List<NexusNavigation.Ink>> PORTAL_CHARTS=
            new EnumMap<>(MineLayout.Mine.class);
    private static List<NexusNavigation.Ink> nexusChart(int size,NexusNavigation.Target target,NexusNavigation.GalleryRoute portal){
        if(size!=chartWidth){
            chart=NexusNavigation.chart(size);chartWidth=size;ROUTE_CHARTS.clear();PORTAL_CHARTS.clear();
        }
        if(portal!=null)return PORTAL_CHARTS.computeIfAbsent(portal.mine(),mine->NexusNavigation.chart(size,target,mine));
        return target==null?chart:ROUTE_CHARTS.computeIfAbsent(target,key->NexusNavigation.chart(size,key));
    }

    private static void renderNexusMap(GuiGraphics g,Minecraft mc,int x,int y,int width,int bottom,NexusNavigation.Target target){
        int size=width-12,cx=x+width/2,cy=y+size/2+4,baseHeight=size+8;
        var portal=target==NexusNavigation.Target.TERMINAL?GuideScreen.markedGallery(ClientHandlers.mining):null;
        Component caption=target==null||bottom-y<baseHeight+11?null:Component.translatable(switch(target){
            case FIRST_MINE -> "hud.mineflux.route.iron";
            case SELL -> "hud.mineflux.route.market";
            case WORKSHOP -> "guide.mineflux.prep.workshop";
            case CURATOR -> "guide.mineflux.prep.curator";
            case TERMINAL -> "guide.mineflux.prep.terminal";
        });
        if(portal!=null&&caption!=null){
            caption=GuideScreen.galleryName(portal.mine(),true);
            if(mc.font.width(caption)>width-20)caption=GuideScreen.galleryNumber(portal);
        }
        if(caption!=null&&mc.font.width(caption)>width-(portal==null?8:20))caption=null;
        panel(g,x,y,width,baseHeight+(caption==null?0:11));
        if(caption!=null){
            if(portal==null)g.drawCenteredString(mc.font,caption,cx,y+baseHeight,target.color());
            else {
                // Traço da mesma figura física da baia, em alto contraste e sem animação.
                int left=cx-(mc.font.width(caption)+11)/2;
                for(int row=0;row<portal.symbol().size();row++)for(int col=0;col<portal.symbol().get(row).length();col++){
                    if(portal.symbol().get(row).charAt(col)=='#')
                        g.fill(left+col,y+baseHeight+2+row,left+col+1,y+baseHeight+3+row,0xFFF1F5F9);
                }
                g.drawString(mc.font,caption,left+11,y+baseHeight,target.color());
            }
        }
        for(var ink:nexusChart(size,target,portal))g.fill(cx+ink.x(),cy+ink.z(),cx+ink.x()+ink.w(),cy+ink.z()+ink.h(),ink.argb());
        g.drawString(mc.font,"N",x+3,y+2,0xFFC9CDDC,false);
        int bound=size/2-4;
        int px=cx+Math.clamp(NexusNavigation.project(mc.player.getX(),size),-bound,bound);
        int pz=cy+Math.clamp(NexusNavigation.project(mc.player.getZ(),size),-bound,bound);
        double facing=Math.toRadians(mc.player.getYRot());
        int tipX=px-(int)Math.round(4*Math.sin(facing)),tipZ=pz+(int)Math.round(4*Math.cos(facing));
        g.renderOutline(px-2,pz-2,5,5,0xFFFFFFFF);
        g.fill(tipX,tipZ,tipX+1,tipZ+1,0xFFFFFFFF);
        g.fill(px,pz,px+1,pz+1,0xFFFFFFFF);
    }

    private static void zoneMap(GuiGraphics g,int x,int y,int width,Network.MineState state,int color){
        int cell=Math.min(10,(width-6)/4);if(cell<3)return;
        int start=x+(width-cell*2-2)/2;
        for(int zone=0;zone<4;zone++){
            int xx=start+(zone%2)*(cell+2),yy=y+(zone/2)*(cell+2);
            boolean selected=zone==state.dynamicZone();
            g.fill(xx,yy,xx+cell,yy+cell,selected?color:0xFF30384B);
            g.renderOutline(xx,yy,cell,cell,selected?0xFFE8F9FF:0xFF657089);
        }
    }
    private static void panel(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x,y,x+width,y+height,0xB4101622);
        g.fill(x,y,x+1,y+height,0xFF9678CE);
        g.fill(x+1,y+height-1,x+width,y+height,0x80556079);
    }

    private static void crystal(GuiGraphics g, int x, int y) {
        for (int row = 0; row < 11; row++) {
            int span = Math.min(4, Math.min(row, 10 - row));
            g.fill(x + 4 - span, y + row, x + 5, y + row + 1, 0xFFDB77FA);
            g.fill(x + 5, y + row, x + 5 + span, y + row + 1, 0xFF8A31C6);
        }
        g.fill(x + 3, y + 3, x + 5, y + 6, 0xFFFFDEFF);
    }

    private static Component formatDeckBonus(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        if(raw.startsWith("#"))return Component.translatable("hud.mineflux.cosmic."+raw.substring(1).toLowerCase(Locale.ROOT));
        int sep = raw.indexOf('|');
        if(raw.startsWith("@") && sep>1) {
            try {var power=ActivePower.valueOf(raw.substring(1,sep));
                return Component.translatable(power.nameKey()).append(" · "+raw.substring(sep+1)+"s");
            }catch(IllegalArgumentException ignored){}
        }
        if(raw.startsWith("!") && sep>1) {
            FluxCard card=FluxCard.byId(raw.substring(1,sep));
            if(card!=null)return Component.translatable("hud.mineflux.shadow",card.title,raw.substring(sep+1));
        }
        if (sep > 0) {
            FluxCard card = FluxCard.byId(raw.substring(0, sep));
            String factor = raw.substring(sep + 1);
            if (card != null) {
                return Component.translatable("card.mineflux.kind." + card.kind.name().toLowerCase(Locale.ROOT),
                        card.title, factor);
            }
        }
        return Component.literal(raw);
    }

    private static Line dynamicLine(Network.MineState state) {
        int zone = state.dynamicZone();
        if (zone < 0 || zone > 3) return null;
        var mine = MineLayout.Mine.byId(state.round().mine());
        var phase = MineDynamics.Phase.byId(state.dynamicPhase());
        var theme = br.com.mineflux.core.MineTheme.of(mine);
        String suffix = switch(phase){
            case WAITING -> "next";
            case WARNING -> "warning";
            case ACTIVE -> "active";
            default -> null;
        };
        if(suffix==null)return null;
        String key="hud.mineflux.dynamic."+theme.key+"."+suffix;
        int color=phase==MineDynamics.Phase.ACTIVE?theme.color:phase==MineDynamics.Phase.WARNING?0xFFFFD773:0xFFCBD5E1;
        return new Line(Component.translatable(key,
                Component.translatable(MineDynamics.zoneNameKey(zone)), state.dynamicSeconds()), color);
    }

    private Hud() {}
}
