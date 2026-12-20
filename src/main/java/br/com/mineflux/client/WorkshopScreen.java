package br.com.mineflux.client;

import br.com.mineflux.core.BuildComparison;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ToolModule;
import br.com.mineflux.core.WorkshopComparisonLayout;
import br.com.mineflux.core.WorkshopComparisonLayout.Control;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.Workshop;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class WorkshopScreen extends Screen {
    private static final int W = 356, H = 280;
    private static final int COMPARE_W = WorkshopComparisonLayout.REGULAR_WIDTH;
    private static final int MODULE_W = 430, MODULE_H = 286;
    private static final int TEXT = 0xFFE4EDF3;
    private static final int SUBTLE = 0xFF9FB2C2;
    private static final int ACCENT = 0xFFFFBD68;
    private final Map<Gear, ItemStack> icons = new EnumMap<>(Gear.class);
    private Network.WorkshopState state;
    private Gear viewed;
    private boolean moduleMode, compareMode, compareNext;
    private WorkshopPreview preview;
    private WorkshopComparisonLayout compareLayout;
    private int comparePage;
    private boolean focusComparisonEntry;
    private Control requestedFocus=Control.BACK;
    private final Map<Control,FluxButton> compareButtons=new EnumMap<>(Control.class);
    private List<FormattedCharSequence> compactDetails=List.of();
    private int left, top;
    private float uiScale = 1.0f;
    private int sx(int value) { return Math.round(value * uiScale); }

    WorkshopScreen(Network.WorkshopState state) {
        super(t("title"));
        this.state = state;
        viewed = state.loadout().active() == null ? Gear.INDUSTRIAL : state.loadout().active();
    }

    void focus(br.com.mineflux.core.NexusStations.Station station){
        compareMode = false;
        compareNext = false;
        if(station.kind()==br.com.mineflux.core.NexusStations.Kind.GEAR){
            viewed=Gear.values()[station.index()];moduleMode=false;
        }else if(station.index()==1){
            if(state.loadout().level(viewed)==0){
                for(Gear gear:Gear.values())if(state.loadout().level(gear)>0){viewed=gear;break;}
            }
            moduleMode=state.loadout().level(viewed)>0;
        }else moduleMode=false;
        rebuildWidgets();
    }
    void update(Network.WorkshopState next) {
        preserveCompareFocus();
        state = next;
        rebuildWidgets();
    }

    @Override
    public void resize(Minecraft minecraft,int width,int height){
        preserveCompareFocus();
        super.resize(minecraft,width,height);
    }

    private void preserveCompareFocus(){
        if(compareMode) for(var entry:compareButtons.entrySet()){
            if(entry.getValue()==getFocused()) requestedFocus=entry.getKey();
        }
    }

    @Override
    protected void init() {
        if(compareMode)compareLayout=WorkshopComparisonLayout.fit(width,height);
        uiScale = Math.max(0.1f, Math.min(1.0f, Math.min((width - 12) / (float) panelWidth(), (height - 12) / (float) panelHeight())));
        left = (width - sx(panelWidth())) / 2;
        top = (height - sx(panelHeight())) / 2;
        int rank = state.loadout().level(viewed);
        preview = WorkshopPreview.of(state.loadout(), viewed, compareMode && compareNext,
                (state.eligible() & (1 << viewed.ordinal())) != 0, state.coins(), state.masteryBlocks());
        if (compareMode) {
            initComparison();
            return;
        }
        icons.clear();
        for (Gear gear : Gear.values()) {
            int iconRank = state.loadout().level(gear);
            icons.put(gear, EvolvingTool.display(gear, Math.max(1, iconRank)));
            button(8, row(gear), 100, t(gear.id + ".short"), () -> {
                viewed = gear;
                rebuildWidgets();
            }, gear != viewed);
        }

        if (moduleMode) {
            initModules(rank);
            super.init();
            return;
        }
        button(8, 167, 106, t("modules"), () -> {
            moduleMode = true;
            rebuildWidgets();
        }, rank > 0);
        var comparisonEntry=button(8, 189, 106, t("compare.open"), () -> {
            compareMode = true;
            compareNext = false;
            comparePage=0;
            requestedFocus=Control.BACK;
            rebuildWidgets();
        }, true);
        if(focusComparisonEntry){
            focusComparisonEntry=false;
            setInitialFocus(comparisonEntry);
        }
        if (rank == 0) {
            boolean eligible = (state.eligible() & (1 << viewed.ordinal())) != 0;
            button(140, 202, W - 150, t("buy", HudNumber.shortValue(viewed.price)), () -> request(Workshop.BUY, 0),
                    eligible && state.coins() >= viewed.price);
        } else {
            button(140, 202, W - 150, t("equip"), () -> request(Workshop.SELECT, rank), viewed != state.loadout().active());
            button(140, 225, W - 150, rank == Gear.MAX_LEVEL ? t("max") : t("evolve", HudNumber.shortValue(viewed.upgradeCost(rank))),
                    () -> request(Workshop.EVOLVE, rank), rank < Gear.MAX_LEVEL && state.coins() >= viewed.upgradeCost(rank));
        }
        int next = rank + 1;
        boolean masteryReady = rank > 0 && rank < Gear.MAX_LEVEL
                && state.masteryBlocks().getOrDefault(viewed.id, 0L) >= GearMastery.blocksFor(next)
                && state.masteryOres().getOrDefault(viewed.id, 0L) >= GearMastery.oresFor(next)
                && state.masteryFlux().getOrDefault(viewed.id, 0L) >= GearMastery.fluxFor(next);
        if(rank>0&&rank<Gear.MAX_LEVEL)button(140, 248, W - 150, t("mastery_confirm"), () -> request(Workshop.CONFIRM_MASTERY, rank), masteryReady);
        button(8, 211, 106, t("service"), () -> request(Workshop.SERVICE, 0), state.loadout().active() != null);
        button(8, 233, 106, Component.translatable("gui.mineflux.done"), this::onClose, true);
    }

    private Component compareLevelLabel(){
        return t(preview.quote().offer() == WorkshopPreview.Offer.EVOLVE
                ? "compare.current_level" : "compare.next_level");
    }

    private void toggleCompareLevel(){
        requestedFocus=Control.LEVEL;
        compareNext=!compareNext;
        rebuildWidgets();
    }

    private void initComparison() {
        compareButtons.clear();
        if(compareLayout.compact()){
            var lines=new ArrayList<FormattedCharSequence>();
            int lineWidth=compareLayout.width()-22;
            lines.addAll(font.split(t("compare.ability",EvolvingTool.ability(viewed,preview.shownLevel())),lineWidth));
            var requirements=compareRequirements();
            if(requirements!=null)lines.addAll(font.split(requirements,lineWidth));
            compactDetails=List.copyOf(lines);
            int count=comparePages();
            comparePage=Math.clamp(comparePage,0,count-1);
            compactControl(Control.BACK,t("compare.compact.back"),this::onClose,true);
            compactControl(Control.PREVIOUS,t("compare.compact.previous"),()->changePage(-1),comparePage>0);
            compactControl(Control.NEXT,t("compare.compact.next"),()->changePage(1),comparePage+1<count);
            var level=compactControl(Control.LEVEL,t(preview.quote().offer()==WorkshopPreview.Offer.EVOLVE
                    ? "compare.compact.current" : "compare.compact.level"),this::toggleCompareLevel,preview.canPreviewNext());
            level.setTooltip(Tooltip.create(compareLevelLabel()));
        }else{
            compactDetails=List.of();
            compareButtons.put(Control.BACK,button(12,254,176,t("compare.back"),this::onClose,true));
            compareButtons.put(Control.LEVEL,button(213,254,COMPARE_W-225,compareLevelLabel(),
                    this::toggleCompareLevel,preview.canPreviewNext()));
        }
        var focus=WorkshopComparisonLayout.focus(requestedFocus,controlActive(Control.PREVIOUS),
                controlActive(Control.NEXT),controlActive(Control.LEVEL));
        requestedFocus=focus;
        setInitialFocus(compareButtons.get(focus));
    }

    private boolean controlActive(Control control){
        var button=compareButtons.get(control);
        return button!=null && button.active;
    }

    private FluxButton compactControl(Control control, Component name, Runnable action, boolean enabled){
        var cell=compareLayout.compactButton(control);
        var result=button(cell.x(),cell.y(),cell.width(),name,action,enabled);
        compareButtons.put(control,result);
        return result;
    }

    private int comparePages(){
        return compareLayout.metricPages(preview.changes().size())+compareLayout.detailPages(compactDetails.size());
    }

    private void changePage(int direction){
        requestedFocus=direction<0?Control.PREVIOUS:Control.NEXT;
        comparePage=Math.clamp(comparePage+direction,0,comparePages()-1);
        rebuildWidgets();
    }

    private void initModules(int rank) {
        for (ToolModule.Slot slot : ToolModule.Slot.values()) {
            ToolModule[] options = java.util.Arrays.stream(ToolModule.values())
                    .filter(module -> module.slot == slot).toArray(ToolModule[]::new);
            int y = moduleRow(slot);
            for (int i = 0; i < options.length; i++) {
                ToolModule module = options[i];
                boolean owned = state.loadout().arsenal().owns(module);
                boolean installed = state.loadout().arsenal().module(viewed, slot) == module;
                boolean ready = module != ToolModule.WIDE_HEAD || GearMastery.wideHeadReady(viewed, state.masteryBlocks());
                Component status;
                if (installed) status = t(ready ? "module.equipped" : "module.wide_inactive");
                else if (owned) status = t(ready ? "module.owned" : "module.wide_locked");
                else status = t("module.price", HudNumber.shortValue(module.price));
                Component label = t("module.option", Component.translatable(module.nameKey()), status);
                button(i == 0 ? 139 : 279, y, 133, label,
                        () -> requestModule(module, owned ? installed ? Workshop.REMOVE_MODULE
                                : Workshop.INSTALL_MODULE : Workshop.BUY_MODULE),
                        rank > 0 && (installed || ready && (owned || state.coins() >= module.price)));
            }
        }
        button(139, 256, 133, t("module.back"), () -> {
            moduleMode = false;
            rebuildWidgets();
        }, true);
        button(279, 256, 133, Component.translatable("gui.mineflux.done"), this::onClose, true);
    }

    private void requestModule(ToolModule module, int action) {
        PacketDistributor.sendToServer(new Network.ModuleAction(action, viewed.id, module.id,
                state.loadout().level(viewed)));
    }

    private FluxButton button(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left + sx(x), top + sx(y), sx(w), Math.max(1, sx(18)), name, b -> action.run());
        button.active = enabled;
        return addRenderableWidget(button);
    }

    private void request(int action, int rank) {
        PacketDistributor.sendToServer(new Network.WorkshopAction(action, viewed.id, rank));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        FluxUi.frame(g,left,top,panelWidth(),panelHeight(),ACCENT);
        if (compareMode) {
            g.fillGradient(left + 8, top + 28, left + panelWidth() - 8, top + panelHeight() - 35, 0xFF253348, 0xFF101C2C);
        } else {
            g.fillGradient(left+129,top+29,left+panelWidth()-6,top+panelHeight()-7,0xFF253348,0xFF101C2C);
            g.fill(left + 7, top + row(viewed) - 1, left + 129, top + row(viewed) + 19, 0xFF635137);
        }
        g.fill(left + 7, top + 24, left + panelWidth() - 7, top + 25, ACCENT);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        if (compareMode) {
            renderComparison(g);
            g.pose().popPose();
            return;
        }
        if (moduleMode) {
            renderModules(g);
            g.pose().popPose();
            return;
        }
        g.drawString(font, title, left + 10, top + 8, ACCENT);
        Component balance = t("balance", HudNumber.shortValue(state.coins()));
        g.drawString(font, balance, left + W - font.width(balance) - 9, top + 8, TEXT);
        for (Gear gear : Gear.values()) {
            int y = top + row(gear);
            g.renderItem(icons.get(gear), left + 112, y + 1);
            if (state.loadout().active() == gear) g.fill(left + 8, y + 3, left + 10, y + 15, ACCENT);
        }
        renderDetails(g);
        g.pose().popPose();
    }

    private void renderModules(GuiGraphics g) {
        Component heading = t("module.title", Component.translatable("item.mineflux." + viewed.id).getString());
        g.drawString(font, heading, left + 139, top + 8, ACCENT);
        line(g, 28, t("module.subtitle", state.loadout().level(viewed)), SUBTLE);
        for (ToolModule.Slot slot : ToolModule.Slot.values()) {
            int y = moduleRow(slot);
            ToolModule[] options = java.util.Arrays.stream(ToolModule.values())
                    .filter(module -> module.slot == slot).toArray(ToolModule[]::new);
            line(g, y - 12, t("module.slot." + slot.name().toLowerCase(java.util.Locale.ROOT)), TEXT);
            for (int i = 0; i < options.length; i++) {
                g.drawWordWrap(font, Component.translatable(options[i].descKey()),
                        left + (i == 0 ? 139 : 279), top + y + 22, 132, SUBTLE);
            }
        }
        long goal = GearMastery.blocksFor(2);
        long earned = Math.min(goal, state.masteryBlocks().getOrDefault(viewed.id, 0L));
        mastery(g, 218, t("module.wide_progress", earned, goal), earned, goal);
        line(g, 230, t("module.wide_rule"), SUBTLE);
        line(g, 242, t("module.hint"), ACCENT);
    }

    private static int moduleRow(ToolModule.Slot slot) {
        return switch (slot) {
            case HEAD -> 48;
            case CORE -> 108;
            case SOCKET -> 168;
        };
    }

    private int panelWidth() { return compareMode ? compareLayout.width() : moduleMode ? MODULE_W : W; }
    private int panelHeight() { return compareMode ? compareLayout.height() : moduleMode ? MODULE_H : H; }

    private void renderComparison(GuiGraphics g) {
        if(compareLayout.compact()){
            renderCompactComparison(g);
            return;
        }
        g.drawString(font, t("compare.title"), left + 12, top + 8, ACCENT);
        g.drawString(font, t("compare.scope"), left + 12, top + 32, SUBTLE);
        g.drawString(font, equippedName(preview), left + 12, top + 47, TEXT);
        g.drawString(font, t("compare.target", t(viewed.id + ".short"), preview.shownLevel()),
                left + 218, top + 47, ACCENT);
        g.drawString(font, t("compare.stat"), left + 12, top + 65, SUBTLE);
        g.drawString(font, t("compare.before"), left + 167, top + 65, SUBTLE);
        g.drawString(font, t("compare.after"), left + 248, top + 65, SUBTLE);
        g.drawString(font, t("compare.delta"), left + 339, top + 65, SUBTLE);
        int row = 0;
        for (var change : preview.changes()) {
            int y = top + 80 + row++ * 11;
            if (row % 2 != 0) g.fill(left + 10, y - 1, left + COMPARE_W - 10, y + 9, 0x60202B3B);
            var metric = change.metric();
            int color = switch (change.direction()) {
                case INCREASE -> 0xFF86EFAC;
                case DECREASE -> 0xFFFDA4AF;
                case SAME -> SUBTLE;
            };
            g.drawString(font, t("compare.metric." + metric.name().toLowerCase(Locale.ROOT)), left + 12, y, TEXT);
            g.drawString(font, amount(metric, change.before()), left + 167, y, SUBTLE);
            g.drawString(font, amount(metric, change.after()), left + 248, y, TEXT);
            g.drawString(font, delta(change), left + 339, y, color);
        }

        // O atributo de Fortuna não descreve efeito adicional ou fórmula de duplicação.
        // Preserve a identidade delas abaixo da tabela, sem somar sua chance à chance de crítico.
        g.drawWordWrap(font, t("compare.ability", EvolvingTool.ability(viewed, preview.shownLevel())),
                left + 12, top + 194, COMPARE_W - 24, ACCENT);
        var quote = preview.quote();
        g.drawString(font,comparePrice(),left+12,top+218,TEXT);
        g.drawString(font,compareBalance(),left+283,top+218,quote.missingCoins()>0?0xFFFDA4AF:SUBTLE);
        Component requirements=compareRequirements();
        if(requirements!=null)g.drawString(font,requirements,left+12,top+231,
                quote.meetsRequirements()?SUBTLE:0xFFFDA4AF);
    }

    private Component comparePrice(){
        var quote=preview.quote();
        return switch(quote.offer()){
            case OWNED -> t("compare.owned");
            case BUY -> t("compare.buy",preview.shownLevel(),quote.cost());
            case EVOLVE -> t("compare.evolve",preview.shownLevel(),quote.cost());
        };
    }

    private Component compareBalance(){
        long missing=preview.quote().missingCoins();
        return missing>0?t("compare.shortfall",missing):t("compare.balance",state.coins());
    }

    private Component compareRequirements(){
        var quote=preview.quote();
        if(quote.offer()!=WorkshopPreview.Offer.BUY)return null;
        int level=Math.max(ProgressionCatalog.requiredLevelGear(viewed.id),
                ProgressionCatalog.requiredLevelMine(viewed.requiredMine.ordinal()));
        Component mine=Component.translatable("mine.mineflux."+viewed.requiredMine.name().toLowerCase(Locale.ROOT));
        return t(quote.meetsRequirements()?"compare.requirements_met":"compare.requirements_missing",
                level,viewed.requiredBagTier,mine);
    }

    private void compactLine(GuiGraphics g,Component component,int y,int color){
        int max=compareLayout.width()-22;
        String text=component.getString();
        if(font.width(text)>max)text=font.plainSubstrByWidth(text,max-font.width("…"))+"…";
        g.drawString(font,text,left+11,top+y,color);
    }

    private void renderCompactComparison(GuiGraphics g){
        int pages=comparePages();
        int metrics=compareLayout.metricPages(preview.changes().size());
        String page=(comparePage+1)+" / "+pages;
        g.drawString(font,page,left+compareLayout.width()-11-font.width(page),top+8,ACCENT);
        g.drawString(font,t("compare.compact.title"),left+11,top+8,ACCENT);
        compactLine(g,t("compare.compact.scope"),26,SUBTLE);
        compactLine(g,equippedName(preview),38,TEXT);
        compactLine(g,t("compare.target",t(viewed.id+".short"),preview.shownLevel()),50,ACCENT);
        if(comparePage<metrics){
            var changes=preview.changes();
            int count=compareLayout.metricRows(), offset=count*comparePage;
            for(int i=offset;i<Math.min(offset+count,changes.size());i++){
                var change=changes.get(i);
                var metric=change.metric();
                int y=WorkshopComparisonLayout.BODY_TOP+(i-offset)*WorkshopComparisonLayout.METRIC_ROW;
                compactLine(g,t("compare.metric."+metric.name().toLowerCase(Locale.ROOT)),y,TEXT);
                int color=switch(change.direction()){
                    case INCREASE -> 0xFF86EFAC;
                    case DECREASE -> 0xFFFDA4AF;
                    case SAME -> SUBTLE;
                };
                var values=amount(metric,change.before()).copy().append(" → ")
                        .append(amount(metric,change.after())).append(" · ").append(delta(change));
                compactLine(g,values,y+9,color);
            }
        }else{
            int count=compareLayout.detailRows(), offset=(comparePage-metrics)*count;
            for(int i=offset;i<Math.min(offset+count,compactDetails.size());i++)
                g.drawString(font,compactDetails.get(i),left+11,top+WorkshopComparisonLayout.BODY_TOP
                        +(i-offset)*WorkshopComparisonLayout.LINE,TEXT);
        }
        compactLine(g,comparePrice(),compareLayout.quoteTop(),TEXT);
        compactLine(g,compareBalance(),compareLayout.quoteTop()+11,preview.quote().missingCoins()>0?0xFFFDA4AF:SUBTLE);
    }

    private static Component equippedName(WorkshopPreview preview) {
        return preview.equipped() == null ? t("compare.service")
                : t("compare.equipped", t(preview.equipped().id + ".short"), preview.equippedLevel());
    }

    private static boolean percent(BuildComparison.Metric metric) {
        return switch (metric) {
            case CRITICAL_CHANCE, FORTUNE_BONUS, RARE_CHANCE, COOLDOWN_REDUCTION -> true;
            default -> false;
        };
    }

    private static Component amount(BuildComparison.Metric metric, double v) {
        return switch (metric) {
            case SPEED, SALE_MULTIPLIER -> Component.literal("×" + precise(v));
            case AREA_TARGETS -> v == 1 ? t("compare.area_single") : t(v == 3 ? "compare.area_line" : "compare.area_plane", (int) v);
            default -> Component.literal(percent(metric) ? precise(v * 100) + "%" : precise(v));
        };
    }

    private static Component delta(BuildComparison.Change change) {
        if (change.direction() == BuildComparison.Direction.SAME) return t("compare.same");
        double amount = percent(change.metric()) ? change.delta() * 100 : change.delta();
        String number = (amount > 0 ? "+" : "−") + precise(Math.abs(amount));
        return percent(change.metric()) ? t("compare.points", number) : Component.literal(number);
    }

    private static String precise(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private void renderDetails(GuiGraphics g) {
        int rank = state.loadout().level(viewed);
        int statsRank = Math.max(1, rank);
        g.drawString(font, icons.get(viewed).getHoverName(), left + 139, top + 36, viewed.rarity.color);
        line(g, 49, rank == 0 ? t("compare.unowned", Component.translatable(viewed.rarity.key()))
                : t("overview", Component.translatable(viewed.rarity.key()), rank, Gear.MAX_LEVEL), SUBTLE);
        line(g, 62, equippedName(preview), TEXT);
        var speed = BuildComparison.Metric.SPEED;
        var sale = BuildComparison.Metric.SALE_MULTIPLIER;
        line(g, 75, t("speed_vs", precise(preview.value(speed, true)), precise(preview.value(speed, false))), TEXT);
        line(g, 87, t("payout_vs", precise(preview.value(sale, true)), precise(preview.value(sale, false))), TEXT);
        g.drawWordWrap(font, EvolvingTool.ability(viewed, statsRank), left + 139, top + 101, W - 150, ACCENT);
        if (rank == 0) {
            g.drawWordWrap(font, EvolvingTool.requirement(viewed), left + 139, top + 125, W - 150, SUBTLE);
            line(g, 146, t("bag", state.bagTier()), TEXT);
            line(g, 156, t("progression", ProgressionCatalog.requiredLevelGear(viewed.id)), SUBTLE);
        } else if (rank < Gear.MAX_LEVEL) {
            line(g, 125, t("compare.preview_hint", rank + 1), SUBTLE);
        } else {
            line(g, 125, t("max"), SUBTLE);
        }
        // Maestria só é uma decisão quando há uma ferramenta comprada e uma evolução seguinte.
        if(rank<=0||rank>=Gear.MAX_LEVEL)return;
        int nextRank = rank + 1;
        line(g,146,t("mastery_heading"),ACCENT);
        long blocks=state.masteryBlocks().getOrDefault(viewed.id,0L);
        long ores=state.masteryOres().getOrDefault(viewed.id,0L);
        long flux=state.masteryFlux().getOrDefault(viewed.id,0L);
        mastery(g,161,t("mastery_blocks",blocks,GearMastery.blocksFor(nextRank)),blocks,GearMastery.blocksFor(nextRank));
        mastery(g,175,t("mastery_ores",ores,GearMastery.oresFor(nextRank)),ores,GearMastery.oresFor(nextRank));
        mastery(g,189,t("mastery_flux",HudNumber.shortValue(flux),HudNumber.shortValue(GearMastery.fluxFor(nextRank))),flux,GearMastery.fluxFor(nextRank));
    }

    private void mastery(GuiGraphics g,int y,Component label,long earned,long goal){
        int x=left+139,end=left+panelWidth()-11,available=end-x;
        String line=font.plainSubstrByWidth(label.getString(),available);
        g.drawString(font,line,x,top+y,earned>=goal?TEXT:SUBTLE);
        int bar=Math.min(38,available-font.width(line)-7);
        if(bar<10)return;
        g.fill(end-bar,top+y+3,end,top+y+6,0xFF344353);
        int fill=br.com.mineflux.core.ProgressStrip.fill(earned,goal,bar);
        if(fill>0)g.fill(end-bar,top+y+3,end-bar+fill,top+y+6,earned>=goal?0xFF8CD8CE:ACCENT);
    }

    private void line(GuiGraphics g, int y, Component line, int color) {
        g.drawString(font, line, left + 139, top + y, color);
    }

    private static int row(Gear gear) { return 31 + 22 * gear.ordinal(); }
    private static Component t(String key, Object... args) {
        return Component.translatable("workshop.mineflux." + key, args);
    }

    @Override
    public void onClose() {
        if (compareMode) {
            compareMode = false;
            compareNext = false;
            focusComparisonEntry=true;
            rebuildWidgets();
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
