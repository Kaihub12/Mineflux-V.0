package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ProgressionPace;
import br.com.mineflux.core.ProgressionReadout;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionCatalog.Node;
import br.com.mineflux.core.ProgressionCatalog.Path;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import br.com.mineflux.core.ProgressionCatalog.Upgrade;
import br.com.mineflux.net.Network;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Árvore gráfica do jogador e central de melhorias permanentes. */
public final class ProgressionScreen extends Screen {
    private static final int W=560,H=346,TEXT=0xFFE2E8F0,MUTED=0xFF9FB2C2,CYAN=0xFF22D3EE;
    private static final int GRAPH_X=16,GRAPH_X_STEP=128,GRAPH_Y=96,GRAPH_Y_STEP=44;
    private static final Path[] BRANCH_ORDER={
            Path.SPEED,Path.DESTRUCTION,Path.TECHNOLOGY,Path.ECONOMY,Path.FORTUNE
    };
    private Network.ProgressionView state;
    private ProgressionData profile;
    private ProgressionPace.Report pace;
    private int left,top,tab,pathIndex,selectedNode,selectedUpgrade,selectedSynergy;
    private float uiScale=1.0f;
    private int sx(int value){return Math.round(value*uiScale);}

    public ProgressionScreen(Network.ProgressionView state) { super(t("title")); this.state=state; }
    void update(Network.ProgressionView next) { state=next;rebuildWidgets(); }

    @Override protected void init() {
        profile = new ProgressionData(state.level(), state.experience(), state.skillPoints(), state.skills(), state.upgrades());
        pace = ClientHandlers.pace.report(state.level(), state.experience());
        uiScale=Math.min(1.0f,Math.min((width-12)/(float)W,(height-12)/(float)H));
        uiScale=Math.max(0.1f,uiScale);
        left=(width-sx(W))/2;top=(height-sx(H))/2;
        addButton(8,28,92,t("tab.skills"),()->{tab=0;rebuildWidgets();},tab!=0);
        addButton(106,28,104,t("tab.upgrades"),()->{tab=1;rebuildWidgets();},tab!=1);
        addButton(216,28,104,t("tab.synergies"),()->{tab=2;rebuildWidgets();},tab!=2);
        addButton(326,28,104,t("tab.pace"),()->{tab=3;rebuildWidgets();},tab!=3);
        addButton(470,28,82,Component.translatable("gui.mineflux.done"),this::onClose,true);
        if(tab==0) {
            pathIndex=Math.clamp(pathIndex,0,BRANCH_ORDER.length-1);
            Path path=BRANCH_ORDER[pathIndex];
            List<Node> nodes=ProgressionCatalog.nodes(path);
            for(int i=0;i<BRANCH_ORDER.length;i++) {
                final int n=i;Path branch=BRANCH_ORDER[i];
                addButton(10+i*104,52,100,t("path."+branch.id()),
                        ()->{pathIndex=n;selectedNode=0;rebuildWidgets();},i!=pathIndex);
            }
            selectedNode=Math.clamp(selectedNode,0,nodes.size()-1);
            for(int i=0;i<nodes.size();i++) {
                final int n=i;Node node=nodes.get(i);
                int[] position=nodePosition(i);
                int rank=state.skills().getOrDefault(node.id(),0);
                boolean available=canBuy(node);
                String mark=rank>0?"✓":available?"○":"·";
                Component label=t("node_chip",mark,t("node."+node.id()+".name"));
                addButton(GRAPH_X+position[0]*GRAPH_X_STEP,GRAPH_Y+position[1]*GRAPH_Y_STEP,
                        116,32,label,()->{selectedNode=n;rebuildWidgets();},i!=selectedNode);
            }
            Node node=nodes.get(selectedNode);
            int rank=state.skills().getOrDefault(node.id(),0);
            boolean canBuy=canBuy(node);
            addButton(298,290,244,20,t("buy_skill",node.pointCost()),
                    ()->send(1,node.id(),0),canBuy);
            long resetCost=ProgressionCatalog.resetCost(profile);
            addButton(12,314,248,20,t("reset",HudNumber.shortValue(resetCost)),
                    ()->send(3,"",0),profile.learnedSkillCount()>0&&state.coins()>=resetCost);
        } else if(tab==1) {
            List<Upgrade> upgrades=ProgressionCatalog.upgrades();
            selectedUpgrade=Math.clamp(selectedUpgrade,0,upgrades.size()-1);
            for(int i=0;i<upgrades.size();i++) {
                final int n=i;Upgrade upgrade=upgrades.get(i);
                int rank=state.upgrades().getOrDefault(upgrade.id(),0);
                Component label=Component.literal(t("upgrade."+upgrade.id()+".name").getString()
                        +"  "+rank+"/"+upgrade.maxLevel());
                addButton(12,78+i*23,246,label,()->{selectedUpgrade=n;rebuildWidgets();},i!=selectedUpgrade);
            }
            Upgrade upgrade=upgrades.get(selectedUpgrade);int level=state.upgrades().getOrDefault(upgrade.id(),0);
            long cost=upgrade.costAt(level);
            addButton(298,290,244,20,level>=upgrade.maxLevel()?t("max"):t("buy_upgrade",HudNumber.shortValue(cost)),
                    ()->send(2,upgrade.id(),level),level<upgrade.maxLevel()&&state.coins()>=cost);
        } else if(tab==2) {
            Synergy[] synergies=Synergy.values();selectedSynergy=Math.clamp(selectedSynergy,0,synergies.length-1);
            for(int i=0;i<synergies.length;i++) {
                final int n=i;Synergy synergy=synergies[i];
                Component label=Component.literal(Component.translatable("synergy.mineflux."+synergy.id+".name").getString()
                        +(synergy.id.equals(state.activeSynergy())?"  ✓":""));
                addButton(12,82+i*38,246,label,()->{selectedSynergy=n;rebuildWidgets();},i!=selectedSynergy);
            }
        }
    }

    private void addButton(int x,int y,int w,Component label,Runnable action,boolean active) {
        addButton(x,y,w,20,label,action,active);
    }

    private void addButton(int x,int y,int w,int h,Component label,Runnable action,boolean active) {
        FluxButton button=new FluxButton(left+sx(x),top+sx(y),sx(w),Math.max(12,sx(h)),label,b->action.run());
        button.active=active;addRenderableWidget(button);
    }

    private boolean canBuy(Node node) {
        return MiningAttributes.canLearn(profile,node,Gear.byId(state.gearId()));
    }

    private static int[] nodePosition(int index) {
        int row=index/2;
        int column=row%2==0?index%2:1-index%2;
        return new int[]{column,row};
    }

    private static Component t(String key,Object... args){return Component.translatable("progression.mineflux."+key,args);}
    private void send(int action,String id,int level){PacketDistributor.sendToServer(new Network.ProgressionAction(action,id,level));}

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {
        FluxUi.backdrop(g,width,height);
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1.0f);
        FluxUi.frame(g,left,top,W,H,CYAN);
        g.fill(left+8,top+22,left+W-8,top+23,CYAN);
        g.fill(left+8,top+48,left+W-8,top+49,0xFF334155);
        g.fill(left+8,top+309,left+W-8,top+310,0xFF334155);
        g.fill(left+278,top+76,left+279,top+302,0xFF293746);
        if(tab==0)renderTree(g);
        g.pose().popPose();
    }

    private void renderTree(GuiGraphics g) {
        Path path=BRANCH_ORDER[pathIndex];
        List<Node> nodes=ProgressionCatalog.nodes(path);
        for(int i=0;i<nodes.size()-1;i++) {
            int[] from=nodePosition(i),to=nodePosition(i+1);
            int x1=left+GRAPH_X+from[0]*GRAPH_X_STEP+58;
            int y1=top+GRAPH_Y+from[1]*GRAPH_Y_STEP+16;
            int x2=left+GRAPH_X+to[0]*GRAPH_X_STEP+58;
            int y2=top+GRAPH_Y+to[1]*GRAPH_Y_STEP+16;
            int color=state.skills().getOrDefault(nodes.get(i).id(),0)>0?path.color:0xFF334155;
            g.fill(Math.min(x1,x2),Math.min(y1,y2),Math.max(x1,x2)+2,Math.max(y1,y2)+2,color);
        }
        int owned=(int)nodes.stream().filter(node->state.skills().getOrDefault(node.id(),0)>0).count();
        g.drawString(font,t("branch_progress",t("path."+path.id()),owned,nodes.size()),left+14,top+78,path.color);
        // Leitura por segmentos: um marco por talento do caminho, sem confundir com XP.
        for(int i=0;i<nodes.size();i++){
            int x=left+14+i*31;
            g.fill(x,top+280,x+28,top+283,state.skills().getOrDefault(nodes.get(i).id(),0)>0?path.color:0xFF334255);
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        super.render(g,mx,my,dt);
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1.0f);
        g.drawString(font,title,left+10,top+8,CYAN);
        Component profile=t("level",state.level(),HudNumber.shortValue(state.experience()),
                HudNumber.shortValue(state.nextExperience()),state.skillPoints());
        int headerEnd=left+W-10, headerStart=Math.max(left+18+font.width(title), headerEnd-font.width(profile));
        String header=font.plainSubstrByWidth(profile.getString(),Math.max(0,headerEnd-headerStart));
        g.drawString(font,header,headerStart,top+8,MUTED);
        int[] tabX={8,106,216,326},tabW={92,104,104,104};
        g.fill(left+tabX[tab]+3,top+47,left+tabX[tab]+tabW[tab]-3,top+49,CYAN);
        if(tab==0){
            int[] slot=nodePosition(selectedNode);
            int xx=left+GRAPH_X+slot[0]*GRAPH_X_STEP, yy=top+GRAPH_Y+slot[1]*GRAPH_Y_STEP;
            g.renderOutline(xx-2,yy-2,120,36,BRANCH_ORDER[pathIndex].color);
            g.fill(xx+3,yy+3,xx+5,yy+29,BRANCH_ORDER[pathIndex].color);
            renderNode(g);
        }
        else if(tab==1)renderUpgrade(g);
        else if(tab==2)renderSynergy(g);
        else PacePanel.render(g,font,left,top,pace,state.experience(),state.nextExperience());
        g.pose().popPose();
    }

    private void renderNode(GuiGraphics g) {
        Path path=BRANCH_ORDER[pathIndex];
        Node node=ProgressionCatalog.nodes(path).get(selectedNode);
        int rank=state.skills().getOrDefault(node.id(),0);
        Component name=t("node."+node.id()+".name");
        g.drawWordWrap(font,name,left+296,top+81,244,path.color);
        g.drawWordWrap(font,t("node."+node.id()+".desc"),left+296,top+108,244,TEXT);
        g.drawString(font,t("node_rank",rank>0?1:0),left+296,top+157,MUTED);
        int level = path == Path.DESTRUCTION ? Math.max(node.requiredLevel(),
                ProgressionCatalog.requiredLevelGear(Gear.VOLCANIC.id)) : node.requiredLevel();
        g.drawWordWrap(font,t("node_meta",level,node.pointCost()),left+296,top+177,244,MUTED);
        if(!node.prerequisite().isEmpty()) {
            g.drawWordWrap(font,t("requires",Component.translatable(
                    "progression.mineflux.node."+node.prerequisite()+".name")),left+296,top+201,244,MUTED);
        }
        Gear gear = Gear.byId(state.gearId());
        boolean power = path == Path.DESTRUCTION;
        Gear needed = ProgressionReadout.powerTool(node);
        boolean matching = !power || gear == needed && state.level()>=ProgressionReadout.powerLevel(node);
        if (power) g.drawWordWrap(font,t("power_rule"),left+296,top+221,244,0xFFFACC15);
        Component status=rank>0?(power && !matching?t("power_needs",Component.translatable("item.mineflux."+needed.id),ProgressionReadout.powerLevel(node)):t("owned")):
                power&&!MiningAttributes.canStudyPower(gear,state.level())?t("power_locked"):
                state.level()<node.requiredLevel()?t("locked_level"):
                !node.prerequisite().isEmpty()&&state.skills().getOrDefault(node.prerequisite(),0)==0
                        ?t("locked_path"):t("points",state.skillPoints());
        g.drawWordWrap(font,status,left+296,top+254,244,rank>0&&(!power||matching)?0xFF4ADE80:TEXT);
    }

    private void renderUpgrade(GuiGraphics g) {
        Upgrade upgrade=ProgressionCatalog.upgrades().get(selectedUpgrade);
        int level=state.upgrades().getOrDefault(upgrade.id(),0);
        int maximum=upgrade.maxLevel();
        g.drawWordWrap(font,t("upgrade."+upgrade.id()+".name"),left+296,top+82,244,0xFFFACC15);
        g.drawWordWrap(font,t("upgrade."+upgrade.id()+".desc"),left+296,top+112,244,TEXT);
        g.drawString(font,t("rank",level,maximum),left+296,top+157,MUTED);
        if(level<maximum) {
            double current=level*upgrade.amount(),next=(level+1)*upgrade.amount();
            boolean percent=switch(upgrade.effect()) {case SPEED,FORTUNE,SALE,RARE,COOLDOWN->true;default->false;};
            String suffix=percent?"%":"";double scale=percent?100:1;
            g.drawWordWrap(font,t("preview",String.format(MineFluxLocale.locale(),"%.2f%s",current*scale,suffix),
                    String.format(MineFluxLocale.locale(),"%.2f%s",next*scale,suffix)),left+296,top+184,244,0xFF67E8F9);
            g.drawString(font,t("price",HudNumber.shortValue(upgrade.costAt(level))),left+296,top+239,0xFFFACC15);
        } else g.drawString(font,t("max"),left+296,top+239,0xFF4ADE80);
    }

    private void renderSynergy(GuiGraphics g) {
        Synergy synergy=Synergy.values()[selectedSynergy];boolean active=synergy.id.equals(state.activeSynergy());
        g.drawWordWrap(font,Component.translatable("synergy.mineflux."+synergy.id+".name"),
                left+296,top+82,244,active?0xFF4ADE80:0xFFA78BFA);
        g.drawWordWrap(font,Component.translatable("synergy.mineflux."+synergy.id+".desc"),
                left+296,top+108,244,TEXT);
        var req=ProgressionReadout.requirements(synergy,profile,state.gearId(),state.deck());
        int ok=0xFF74DCB0,missing=0xFFFACC85;
        g.drawWordWrap(font,t(req.tool()?"kit_ready":"kit_missing",Component.translatable("item.mineflux."+synergy.gearId)),
                left+296,top+165,244,req.tool()?ok:missing);
        g.drawWordWrap(font,t(req.card()?"deck_ready":"deck_missing",ArcanaText.name(synergy.card)),
                left+296,top+186,244,req.card()?ok:missing);
        g.drawWordWrap(font,t("path_count",t("path."+synergy.path.id()),req.learned(),req.needed()),
                left+296,top+207,244,req.learned()>=req.needed()?ok:missing);
        if(state.level()<req.levelGate())g.drawString(font,t("kit_level",req.levelGate()),left+296,top+230,missing);
        g.drawString(font,active?t("active"):t("inactive"),left+296,top+250,
                active?0xFF4ADE80:0xFFFACC15);
    }

    @Override public boolean isPauseScreen(){return false;}
}
