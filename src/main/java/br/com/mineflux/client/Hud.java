package br.com.mineflux.client;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.FluxCard;
import net.minecraft.client.KeyMapping;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class Hud {
    private record Line(Component text, int color) {}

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
        // Map of the actual six Nexus districts, not a decorative mock minimap.
        if(!mining&&ImpactEffects.minimap()&&logicalHeight>=130&&left>=76)renderNexusMap(g,mc,6,66,68);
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
        if(mc.screen==null && ImpactEffects.tutorial()){
            var lesson=TUTORIAL.visible();
            if(lesson!=br.com.mineflux.core.TutorialGuide.Step.COMPLETE){
                long missing=state==null?0:br.com.mineflux.core.TutorialGuide.shortfall(state.upgradeCost(),ClientHandlers.coins);
                var tip=Component.translatable("training.mineflux.guide."+lesson.name().toLowerCase(Locale.ROOT),
                        ClientSetup.menuKey(),ClientSetup.roundKey(),missing);
                int ww=Math.min(204,g.guiWidth()/2-8);
                if(ww>=80){
                    var wrapped=font.split(tip,ww-14);
                    int hh=wrapped.size()*10+23,xx=8,yy=g.guiHeight()-54-hh;
                    if(yy>=8){
                        g.fill(xx,yy,xx+ww,yy+hh,0xE0101725);g.fill(xx,yy,xx+2,yy+hh,0xFF55E8E4);
                        g.drawString(font,Component.translatable("hud.mineflux.tutorial"),xx+7,yy+5,0xFF55E8E4);
                        for(int k=0;k<wrapped.size();k++)g.drawString(font,wrapped.get(k),xx+7,yy+17+k*10,0xFFE1EAF5);
                        int rem=(ww-2)*TUTORIAL.remaining()/br.com.mineflux.core.TutorialPrompt.DURATION;
                        if(rem>0)g.fill(xx+2,yy+hh-2,xx+2+rem,yy+hh,0xFF55E8E4);
                    }
                }
            }
        }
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
        } else if (mc.screen == null && CardWall.choosing()
                && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) {
            var pos = hit.getBlockPos();
            if (HubLayout.cardWallSlot(pos.getX(), pos.getY(), pos.getZ()) >= 0) {
                g.drawCenteredString(mc.font, Component.translatable("wall.mineflux.choose",
                        mc.options.keyUse.getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() / 2 + 13, 0xFFF5E9D5);
            }
        }
    }

    private static final br.com.mineflux.core.TutorialPrompt TUTORIAL=new br.com.mineflux.core.TutorialPrompt();
    static void resetTutorial(){TUTORIAL.reset();}
    static void tickTutorial(Minecraft mc){
        var state=ClientHandlers.mining;
        boolean inMine=mc.level!=null&&mc.level.dimension()==MineManager.MINES;
        boolean inHub=mc.level!=null&&mc.level.dimension()==HubManager.HUB;
        var step=mc.player==null||(!inMine&&!inHub)||state==null||!ImpactEffects.tutorial()
            ?br.com.mineflux.core.TutorialGuide.Step.COMPLETE
            :br.com.mineflux.core.TutorialGuide.step(state.round(),inMine,ClientHandlers.level,state.tier(),
                    ClientHandlers.coins,state.upgradeCost());
        TUTORIAL.tick(step,mc.screen==null&&!mc.options.hideGui&&!mc.getDebugOverlay().showDebugScreen());
    }
    private static void renderNexusMap(GuiGraphics g,Minecraft mc,int x,int y,int width){
        int size=Math.min(56,width-12),cx=x+width/2,cy=y+size/2+4;
        if(size<40)return;
        panel(g,x,y,width,size+8);
        int[] xs={0,0,-88,-61,88,61},zs={0,93,0,-77,0,-77};
        int[] colors={0xFF67E8F9,0xFFFFC96A,0xFFFF9E5B,0xFFC5A1FF,0xFF6BCFF8,0xFF92E9AC};
        for(int i=1;i<xs.length;i++){
            int xx=cx+xs[i]*size/240,zz=cy+zs[i]*size/240;
            int steps=Math.max(Math.abs(xx-cx),Math.abs(zz-cy));
            for(int k=0;k<=steps;k++){
                int px=cx+(xx-cx)*k/Math.max(1,steps),pz=cy+(zz-cy)*k/Math.max(1,steps);
                g.fill(px,pz,px+1,pz+1,0xFF666581);
            }
        }
        for(int i=0;i<xs.length;i++){
            int xx=cx+xs[i]*size/240,zz=cy+zs[i]*size/240;
            g.fill(xx-3,zz-3,xx+4,zz+4,0xFF19152A);
            g.fill(xx-2,zz-2,xx+3,zz+3,colors[i]);
        }
        int px=cx+(int)Math.clamp(mc.player.getX()*size/240.,-size/2.+3,size/2.-3);
        int pz=cy+(int)Math.clamp(mc.player.getZ()*size/240.,-size/2.+3,size/2.-3);
        g.renderOutline(px-3,pz-3,7,7,0xFFFFFFFF);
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
