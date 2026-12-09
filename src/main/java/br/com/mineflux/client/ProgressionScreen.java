package br.com.mineflux.client;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionCatalog.Node;
import br.com.mineflux.core.ProgressionCatalog.Path;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import br.com.mineflux.core.ProgressionCatalog.Upgrade;
import br.com.mineflux.net.Network;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Árvore gráfica do jogador e central de melhorias permanentes. */
public final class ProgressionScreen extends Screen {
    private static final int W=430,H=292, TEXT=0xFFE2E8F0, MUTED=0xFF9FB2C2, CYAN=0xFF22D3EE;
    private Network.ProgressionView state;
    private int left,top,tab,pathIndex,selectedNode,selectedUpgrade,selectedSynergy;

    public ProgressionScreen(Network.ProgressionView state) { super(t("title")); this.state=state; }
    void update(Network.ProgressionView next) { state=next;rebuildWidgets(); }

    @Override protected void init() {
        left=(width-W)/2;top=(height-H)/2;
        addButton(8,28,92,t("tab.skills"),()->{tab=0;rebuildWidgets();},tab!=0);
        addButton(105,28,112,t("tab.upgrades"),()->{tab=1;rebuildWidgets();},tab!=1);
        addButton(222,28,100,t("tab.synergies"),()->{tab=2;rebuildWidgets();},tab!=2);
        addButton(330,28,92,Component.translatable("gui.done"),this::onClose,true);
        if(tab==0) {
            Path path=Path.values()[pathIndex];
            List<Node> nodes=ProgressionCatalog.nodes(path);
            for(int i=0;i<Path.values().length;i++) {
                final int n=i;Path p=Path.values()[i];
                addButton(10+i*82,51,78,t("path."+p.id()),()->{pathIndex=n;selectedNode=0;rebuildWidgets();},i!=pathIndex);
            }
            selectedNode=Math.clamp(selectedNode,0,nodes.size()-1);
            for(int i=0;i<nodes.size();i++) {
                final int n=i;Node node=nodes.get(i);
                Component name=Component.translatable("progression.mineflux.node."+node.id()+".name");
                Component label=Component.literal(name.getString()+(state.skills().getOrDefault(node.id(),0)>0?"  ✓":""));
                addButton(12,74+i*22,180,label,()->{selectedNode=n;rebuildWidgets();},i!=selectedNode);
            }
            Node node=nodes.get(selectedNode);
            int rank=state.skills().getOrDefault(node.id(),0);
            boolean prerequisite=node.prerequisite().isEmpty()||state.skills().getOrDefault(node.prerequisite(),0)>0;
            boolean canBuy=rank==0&&state.level()>=node.requiredLevel()&&state.skillPoints()>=node.pointCost()&&prerequisite;
            addButton(224,237,194,t("buy_skill",node.pointCost()),()->send(1,node.id(),0),canBuy);
            long resetCost=ProgressionCatalog.resetCost(state.level(),state.skills().size());
            addButton(12,264,180,t("reset",Economy.abbreviated(resetCost)),()->send(3,"",0),!state.skills().isEmpty()&&state.coins()>=resetCost);
        } else if(tab==1) {
            List<Upgrade> upgrades=ProgressionCatalog.upgrades();
            selectedUpgrade=Math.clamp(selectedUpgrade,0,upgrades.size()-1);
            for(int i=0;i<upgrades.size();i++) {
                final int n=i;Upgrade upgrade=upgrades.get(i);
                int rank=state.upgrades().getOrDefault(upgrade.id(),0);
                Component label=Component.literal(t("upgrade."+upgrade.id()+".name").getString()+"  "+rank+"/"+upgrade.maxLevel());
                addButton(12,54+i*23,180,label,()->{selectedUpgrade=n;rebuildWidgets();},i!=selectedUpgrade);
            }
            Upgrade upgrade=upgrades.get(selectedUpgrade);int level=state.upgrades().getOrDefault(upgrade.id(),0);
            long cost=upgrade.costAt(level);
            addButton(224,237,194,level>=upgrade.maxLevel()?t("max"):t("buy_upgrade",Economy.abbreviated(cost)),
                    ()->send(2,upgrade.id(),level),level<upgrade.maxLevel()&&state.coins()>=cost);
        } else {
            Synergy[] synergies=Synergy.values();selectedSynergy=Math.clamp(selectedSynergy,0,synergies.length-1);
            for(int i=0;i<synergies.length;i++) {
                final int n=i;Synergy synergy=synergies[i];
                Component label=Component.literal(Component.translatable("synergy.mineflux."+synergy.id+".name").getString()
                        +(synergy.id.equals(state.activeSynergy())?"  ✓":""));
                addButton(12,57+i*34,180,label,()->{selectedSynergy=n;rebuildWidgets();},i!=selectedSynergy);
            }
        }
        addButton(336,264,82,Component.translatable("gui.done"),this::onClose,true);
    }

    private void addButton(int x,int y,int w,Component label,Runnable action,boolean active) {
        FluxButton button=new FluxButton(left+x,top+y,w,18,label,b->action.run());
        button.active=active;addRenderableWidget(button);
    }
    private static Component t(String key,Object... args){return Component.translatable("progression.mineflux."+key,args);}
    private void send(int action,String id,int level){PacketDistributor.sendToServer(new Network.ProgressionAction(action,id,level));}

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {
        g.fill(0,0,width,height,0xB9080D13);g.fill(left,top,left+W,top+H,0xF20F1720);
        g.fill(left+8,top+22,left+W-8,top+23,CYAN);g.renderOutline(left,top,W,H,0xFF425564);
        g.fill(left+8,top+48,left+W-8,top+49,0xFF334155);
        g.fill(left+8,top+260,left+W-8,top+261,0xFF334155);
        // Conexões e nós da árvore: cada caminho abre seus oito nós encadeados.
        if(tab==0) {
            for(int i=0;i<7;i++)g.fill(left+24,top+92+i*22,left+26,top+112+i*22,0xFF475569);
            for(int i=0;i<8;i++) {
                int rank=state.skills().getOrDefault(ProgressionCatalog.nodes(Path.values()[pathIndex]).get(i).id(),0);
                int color=rank>0?Path.values()[pathIndex].color:(i==0||state.skills().getOrDefault(Path.values()[pathIndex].id()+"_"+i,0)>0?0xFF64748B:0xFF334155);
                g.fill(left+19,top+79+i*22,left+31,top+91+i*22,color);
            }
        }
        g.fill(left+206,top+(tab==0?74:52),left+207,top+256,0xFF293746);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        super.render(g,mx,my,dt);
        g.drawString(font,title,left+10,top+8,CYAN);
        g.drawString(font,t("level",state.level(),Economy.abbreviated(state.experience()),Economy.abbreviated(state.nextExperience()),state.skillPoints()),left+145,top+8,0xFFFACC15);
        if(tab==0)renderNode(g);
        else if(tab==1)renderUpgrade(g);
        else renderSynergy(g);
    }

    private void renderNode(GuiGraphics g) {
        Node node=ProgressionCatalog.nodes(Path.values()[pathIndex]).get(selectedNode);
        int rank=state.skills().getOrDefault(node.id(),0);
        Component name=t("node."+node.id()+".name");
        g.drawWordWrap(font,name,left+218,top+76,200,Path.values()[pathIndex].color);
        g.drawWordWrap(font,t("node."+node.id()+".desc"),left+218,top+96,200,TEXT);
        g.drawString(font,t("node_meta",node.requiredLevel(),node.pointCost()),left+218,top+174,MUTED);
        if(!node.prerequisite().isEmpty())g.drawWordWrap(font,t("requires",Component.translatable("progression.mineflux.node."+node.prerequisite()+".name")),left+218,top+190,200,MUTED);
        boolean pathReady=node.prerequisite().isEmpty()||state.skills().getOrDefault(node.prerequisite(),0)>0;
        Component status=rank>0?t("owned"):state.level()<node.requiredLevel()?t("locked_level"):
                !pathReady?t("locked_path"):t("points",state.skillPoints());
        g.drawString(font,status,left+218,top+219,rank>0?0xFF4ADE80:TEXT);
    }

    private void renderUpgrade(GuiGraphics g) {
        Upgrade upgrade=ProgressionCatalog.upgrades().get(selectedUpgrade);int level=state.upgrades().getOrDefault(upgrade.id(),0);
        int maximum=upgrade.maxLevel();
        g.drawWordWrap(font,t("upgrade."+upgrade.id()+".name"),left+218,top+58,200,0xFFFACC15);
        g.drawWordWrap(font,t("upgrade."+upgrade.id()+".desc"),left+218,top+96,200,TEXT);
        g.drawString(font,t("rank",level,maximum),left+218,top+139,MUTED);
        if(level<maximum) {
            double current=level*upgrade.amount(),next=(level+1)*upgrade.amount();
            boolean percent=switch(upgrade.effect()) {case SPEED,FORTUNE,SALE,RARE,COOLDOWN->true;default->false;};
            String suffix=percent?"%":"";double scale=percent?100:1;
            g.drawWordWrap(font,t("preview",String.format(Locale.ROOT,"%.2f%s",current*scale,suffix),
                    String.format(Locale.ROOT,"%.2f%s",next*scale,suffix)),left+218,top+158,200,0xFF67E8F9);
            g.drawString(font,t("price",Economy.abbreviated(upgrade.costAt(level))),left+218,top+208,0xFFFACC15);
        } else g.drawString(font,t("max"),left+218,top+208,0xFF4ADE80);
    }

    private void renderSynergy(GuiGraphics g) {
        Synergy synergy=Synergy.values()[selectedSynergy];boolean active=synergy.id.equals(state.activeSynergy());
        g.drawWordWrap(font,Component.translatable("synergy.mineflux."+synergy.id+".name"),left+218,top+58,200,active?0xFF4ADE80:0xFFA78BFA);
        g.drawWordWrap(font,Component.translatable("synergy.mineflux."+synergy.id+".desc"),left+218,top+80,200,TEXT);
        g.drawWordWrap(font,t("synergy_requirements",Component.translatable("item.mineflux."+synergy.gearId),
                Component.literal(synergy.card.title),synergy.requiredNodes),left+218,top+146,200,MUTED);
        g.drawString(font,active?t("active"):t("inactive"),left+218,top+213,active?0xFF4ADE80:0xFFFACC15);
    }
    @Override public boolean isPauseScreen(){return false;}
}
