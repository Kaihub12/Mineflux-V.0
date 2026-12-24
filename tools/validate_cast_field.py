#!/usr/bin/env python3
"""Isolated diagnostic of actual CastFieldView with lightweight game API stubs.
Not a real Minecraft session, compile of client dependencies, or network test.
"""
from pathlib import Path
import tempfile, shutil,subprocess
repo=Path(__file__).resolve().parent.parent
java=shutil.which('java')
javac=shutil.which('javac')
if not java or not javac: raise RuntimeError('Java 21 JDK must be on PATH')
temp=tempfile.TemporaryDirectory(prefix='r4-atlas-')
folder=Path(temp.name); loc={}
def make(path,body):
 p=folder/(path.replace('.','/')+'.java');p.parent.mkdir(parents=True,exist_ok=True);p.write_text('package '+path.rsplit('.',1)[0]+';\n'+body);return p
def proj(path):
 src=repo/'src/main/java'/(path.replace('.','/')+'.java'); dst=folder/(path.replace('.','/')+'.java');dst.parent.mkdir(parents=True,exist_ok=True);shutil.copy(src,dst)
C='br.com.mineflux.client.'; B='br.com.mineflux.core.'; Net='br.com.mineflux.net.'; M='net.minecraft.client.'; V='net.minecraft.world.phys.'; E='net.neoforged.neoforge.client.event.'; S='net.minecraft.core.'
proj(C+'CastFieldView');proj(B+'Infinity')
# The actual choreography or emitter isn't under test here; the harness exercises confirmation+coordinator only.
make(B+'ArsenalMotion','''public final class ArsenalMotion { public static final int LENGTH=32;
public static int gesture(int mask,double age){if(mask==63)return age>=0&&age<32?63:0;if(age<0||age>=32)return 0;int i=(int)(age*Integer.bitCount(mask)/32);while(i-->0)mask&=mask-1;return Integer.lowestOneBit(mask);}}''')
make(B+'PowerField','public class PowerField{public static final int MAX=96, LOW=24; public static double contactDepth(int i){return i==63?2.1:3;}}')
make('br.com.mineflux.mine.MineManager','public class MineManager{ public static final Object MINES=new Object(); }')
make(S+'BlockPos','public record BlockPos(int x,int y,int z){}')
make(S+'Direction','public record Direction(BlockPos normal){public BlockPos getNormal(){return normal;}}')
make(Net+'InfinityNet','import net.minecraft.core.*; public class InfinityNet{ public record Trace(String round,BlockPos pos,Direction face,int gem,int delay){} }')
make(V+'Vec3','''import net.minecraft.core.*; public class Vec3{public final double x,y,z;public Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
public static Vec3 atCenterOf(BlockPos p){return new Vec3(p.x()+.5,p.y()+.5,p.z()+.5);}public static Vec3 atLowerCornerOf(BlockPos p){return new Vec3(p.x(),p.y(),p.z());}
public Vec3 add(Vec3 o){return new Vec3(x+o.x,y+o.y,z+o.z);}public Vec3 subtract(Vec3 o){return add(o.scale(-1));}public Vec3 scale(double k){return new Vec3(x*k,y*k,z*k);}
public double lengthSqr(){return x*x+y*y+z*z;}public double length(){return Math.sqrt(lengthSqr());}public Vec3 normalize(){return scale(1./length());}}''')
make(M+'ParticleStatus','public enum ParticleStatus{ ALL,DECREASED,MINIMAL;}')
make(M+'multiplayer.ClientLevel','''import br.com.mineflux.mine.MineManager; public class ClientLevel{public long now=10;public Object dim=MineManager.MINES;public long getGameTime(){return now;}public Object dimension(){return dim;}}''')
make(M+'Minecraft','''import net.minecraft.world.phys.Vec3;import net.minecraft.client.multiplayer.*;public class Minecraft{
public static final Minecraft instance=new Minecraft();public ClientLevel level=new ClientLevel();public Player player=new Player();public Options options=new Options();public static Minecraft getInstance(){return instance;}public Object getCameraEntity(){return player;}
public static class Player{public boolean alive=true,hidden=false;public Vec3 getViewVector(float f){return new Vec3(1,0,0);}public boolean isAlive(){return alive;}public boolean isSpectator(){return false;}public boolean isInvisible(){return hidden;}public boolean isUsingItem(){return false;}public Item getOffhandItem(){return new Item();}}
public static class Item{public boolean isEmpty(){return true;}}
public static class Options{public Options particles(){return this;}public ParticleStatus mode=ParticleStatus.ALL;public ParticleStatus get(){return mode;}}}''')
make(C+'ClientHandlers','''public class ClientHandlers{public static Mining mining=new Mining();public static class Mining{public String id="r1"; public boolean yes=true;public Mining round(){return this;}public boolean active(){return yes;}public String id(){return id;}}}''')
make(E+'RenderLevelStageEvent','''public class RenderLevelStageEvent{public float partial=.5f;public Object getCamera(){return null;}public RenderLevelStageEvent getPartialTick(){return this;}public float getGameTimeDeltaPartialTick(boolean b){return partial;}}''')
make(C+'GemTrace','''import net.minecraft.client.*;import net.minecraft.world.phys.Vec3;public class GemTrace{static int detail=24;static Vec3 hand=new Vec3(0,0,0);static int limit(Minecraft mc){return detail;}static Vec3 wrist(Object camera){return hand;}}''')
make(C+'PowerFieldRenderer','''import net.minecraft.world.phys.Vec3;import net.neoforged.neoforge.client.event.RenderLevelStageEvent; public class PowerFieldRenderer{
static int calls,bit,budget; static double p,s; static Vec3 origin,forward,normal;static void draw(RenderLevelStageEvent e,Vec3 o,Vec3 f,Vec3 up,int b,double phase,int n,double scale,Vec3 faceNormal){calls++;bit=b;p=phase;s=scale;budget=n;origin=o;forward=f;normal=faceNormal;}}''')
make(C+'Driver','''import br.com.mineflux.net.InfinityNet.Trace;import net.minecraft.client.*;import net.minecraft.client.multiplayer.ClientLevel;import net.minecraft.core.*;import net.minecraft.world.phys.Vec3;import net.neoforged.neoforge.client.event.RenderLevelStageEvent; 
public class Driver {
static Minecraft mc=Minecraft.getInstance();static RenderLevelStageEvent e=new RenderLevelStageEvent();static int cases;
static void ok(boolean b){if(!b)throw new AssertionError("case "+(cases+1));cases++;}
static Trace trace(int g,int d){return new Trace("r1",new BlockPos(0,0,3),new Direction(new BlockPos(0,0,-1)),g,d);}
static void init(){CastFieldView.reset();mc.level=new ClientLevel();mc.player.alive=true;mc.player.hidden=false;mc.options.mode=ParticleStatus.ALL;ClientHandlers.mining.id="r1";GemTrace.detail=24;GemTrace.hand=new Vec3(0,0,0);PowerFieldRenderer.calls=0;}
static void confirm(int m){CastFieldView.confirm(mc,m,GemTrace.limit(mc));}
static void frame(){CastFieldView.render(e,CastFieldView.frameLimit(mc)-6);}
public static void main(String[] argv){
init();var t=trace(1,12);CastFieldView.trace(mc,t);frame();ok(PowerFieldRenderer.calls==0);confirm(1);ok(CastFieldView.replaces(t,mc));frame();ok(PowerFieldRenderer.bit==1&&PowerFieldRenderer.budget==90);mc.level.now+=12;frame();var dst=PowerFieldRenderer.origin.add(PowerFieldRenderer.forward.scale(3*PowerFieldRenderer.s));ok(Math.abs(dst.z-2.96)<1e-6 && Math.abs(dst.x-.5)<1e-6);GemTrace.hand=new Vec3(5,2,0);frame();ok(PowerFieldRenderer.origin.x==0);
// Estalo now exclusively consumes the private validated Snap ledger, never the legacy Trace ALL.
init();t=trace(63,18);CastFieldView.trace(mc,t);confirm(63);mc.level.now+=18;frame();ok(PowerFieldRenderer.calls==0&&!CastFieldView.replaces(t,mc));
init();t=trace(1,6);CastFieldView.trace(mc,t);confirm(3);frame();ok(CastFieldView.replaces(t,mc)&&PowerFieldRenderer.forward.z>.8);mc.level.now+=17;frame();ok(PowerFieldRenderer.bit==2 && PowerFieldRenderer.forward.x==1&&PowerFieldRenderer.s==1);
init();t=trace(1,0);CastFieldView.trace(mc,t);confirm(1);frame();ok(!CastFieldView.replaces(t,mc)&&PowerFieldRenderer.forward.x==1);
init();t=trace(1,12);CastFieldView.trace(mc,t);mc.level.now+=3;CastFieldView.tick(mc);confirm(1);ok(!CastFieldView.replaces(t,mc));
init();t=trace(1,12);CastFieldView.trace(mc,t);ClientHandlers.mining.id="r2";confirm(1);ok(!CastFieldView.replaces(t,mc));
init();t=trace(1,12);CastFieldView.trace(mc,t);mc.level=new ClientLevel();confirm(1);ok(!CastFieldView.replaces(t,mc));
init();confirm(-1);frame();ok(PowerFieldRenderer.calls==0);
init();confirm(1);mc.player.alive=false;CastFieldView.tick(mc);mc.player.alive=true;frame();ok(PowerFieldRenderer.calls==0);
init();confirm(1);mc.level=new ClientLevel();CastFieldView.tick(mc);frame();ok(PowerFieldRenderer.calls==0);
init();confirm(1);mc.level.now+=32;CastFieldView.tick(mc);frame();ok(PowerFieldRenderer.calls==0);
init();confirm(1);mc.level.now-=2;CastFieldView.tick(mc);frame();ok(PowerFieldRenderer.calls==0);
init();confirm(1);GemTrace.detail=0;CastFieldView.tick(mc);GemTrace.detail=24;frame();ok(PowerFieldRenderer.calls==0);
init();confirm(1);mc.options.mode=ParticleStatus.DECREASED;frame();ok(PowerFieldRenderer.budget==18);mc.player.hidden=true;frame();ok(PowerFieldRenderer.calls==1);
init();t=trace(1,4);CastFieldView.trace(mc,t);confirm(7);frame();ok(CastFieldView.replaces(t,mc)&&PowerFieldRenderer.bit==1);confirm(7);ok(CastFieldView.replaces(t,mc));confirm(-2);frame();ok(PowerFieldRenderer.calls==1&&!CastFieldView.visible(mc));
init();confirm(1);t=trace(1,12);mc.level.now+=1;CastFieldView.trace(mc,t);frame();ok(CastFieldView.replaces(t,mc)&&PowerFieldRenderer.forward.z>.8);
init();confirm(1);mc.level.now+=3;t=trace(1,12);CastFieldView.trace(mc,t);ok(!CastFieldView.replaces(t,mc));
init();confirm(1);mc.level.now+=1;t=trace(63,18);CastFieldView.trace(mc,t);ok(!CastFieldView.replaces(t,mc));
init();confirm(1);ClientHandlers.mining.id="r2";t=trace(1,12);CastFieldView.trace(mc,t);CastFieldView.tick(mc);ok(!CastFieldView.visible(mc)&&!CastFieldView.replaces(t,mc));
// Every axis-aligned surface, including floor and ceiling; the wrist approaches obliquely.
for(int[] xyz:new int[][]{{1,0,0},{-1,0,0},{0,0,-1},{0,0,1},{0,1,0},{0,-1,0}}){
    init();GemTrace.hand=new Vec3(-1.25,.75,-.91);
    var normal=new BlockPos(xyz[0],xyz[1],xyz[2]);var pos=new BlockPos(2,2,2);
    t=new Trace("r1",pos,new Direction(normal),1,12);CastFieldView.trace(mc,t);confirm(1);mc.level.now+=12;frame();
    var expected=Vec3.atLowerCornerOf(normal);var target=Vec3.atCenterOf(pos).add(expected.scale(.54));
    ok(PowerFieldRenderer.normal!=null && PowerFieldRenderer.normal.subtract(expected).lengthSqr()<1e-12);
    ok(PowerFieldRenderer.origin.add(PowerFieldRenderer.forward.scale(3*PowerFieldRenderer.s)).subtract(target).lengthSqr()<1e-12);
    GemTrace.hand=new Vec3(5,0,-1);mc.level.now++;frame();
    ok(PowerFieldRenderer.normal.subtract(expected).lengthSqr()<1e-12 && PowerFieldRenderer.origin.x==-1.25);
}
init();t=trace(63,18);CastFieldView.trace(mc,t);confirm(63);frame();ok(PowerFieldRenderer.calls==0&&!CastFieldView.visible(mc)&&!CastFieldView.replaces(t,mc));
init();t=trace(1,6);CastFieldView.trace(mc,t);confirm(3);frame();ok(PowerFieldRenderer.normal!=null);
mc.level.now+=17;frame();ok(PowerFieldRenderer.bit==2 && PowerFieldRenderer.normal==null);
init();confirm(1);frame();ok(PowerFieldRenderer.normal==null);
init();t=new Trace("r1",new BlockPos(50,0,3),new Direction(new BlockPos(0,0,-1)),1,12);
CastFieldView.trace(mc,t);confirm(1);frame();ok(PowerFieldRenderer.normal==null && PowerFieldRenderer.s==1);
init();confirm(1);ok(CastFieldView.render(e,0)==0&&PowerFieldRenderer.calls==0);
System.out.println("PASS coordinator: "+cases+" checks (isolated visual lifecycle harness)");}}''')
subprocess.run([javac,'-d',str(folder),*map(str,folder.rglob('*.java'))],check=True)
subprocess.run([java,'-cp',str(folder),C+'Driver'],check=True)
