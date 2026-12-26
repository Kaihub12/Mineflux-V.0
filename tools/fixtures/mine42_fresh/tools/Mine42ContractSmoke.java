package br.com.mineflux.mine.fresh42;
import br.com.mineflux.core.*;
import br.com.mineflux.core.mapdraft.MinePilotLayout;
import br.com.mineflux.core.mapdraft.MinePilotLayout.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

/** Actual vanilla registry + collision shape, in an in-memory BlockGetter.
 * No server, game, profile, real player, dimension load or gameplay assertion. */
public final class Mine42ContractSmoke {
    static int checks=0;
    static void require(boolean ok,String reason){checks++;if(!ok)throw new AssertionError(reason);}
    static void rejected(Runnable f){try{f.run();}catch(IllegalArgumentException|NullPointerException ex){checks++;return;}throw new AssertionError("invalid reservation accepted");}
    static final UUID WORLD=UUID.fromString("00000000-0000-0000-0000-000000000042");
    static final UUID SELECT=UUID.fromString("00000000-0000-0000-1111-000000000042");
    static final UUID OWNER=UUID.fromString("12345678-1234-1234-1234-123456789012"), PEER=UUID.fromString("23456789-1234-1234-1234-123456789012");
    static Mine42Lease lease(int mine,int slot){
        return new Mine42Lease(new Mine42Lease.WorldIdentity(WORLD,SELECT,"a".repeat(64)),new UUID(10,slot),OWNER,new UUID(20,slot),PEER,new UUID(30,slot),mine,1024+256*slot,Mine42Plan.digest(mine));
    }
    record Grid(Map<BlockPos,BlockState> cells) implements BlockGetter {
        public BlockEntity getBlockEntity(BlockPos p){return null;}
        public BlockState getBlockState(BlockPos p){return cells.getOrDefault(p,Blocks.AIR.defaultBlockState());}
        public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
        public int getMinBuildHeight(){return -64;}
        public int getHeight(){return 384;}
    }
    static final double H=.299,EPS=1e-5;
    static AABB body(int center,Foot f,double y){double x=center+f.x()+.5,z=f.z()+.5;return new AABB(x-H,y+EPS,z-H,x+H,y+1.8,z+H);}
    static boolean collision(Grid g,AABB box){
        for(int x=(int)Math.floor(box.minX);x<=Math.ceil(box.maxX);x++)
            for(int z=(int)Math.floor(box.minZ);z<=Math.ceil(box.maxZ);z++)
                for(int y=(int)Math.floor(box.minY);y<=Math.ceil(box.maxY);y++){
                    var p=new BlockPos(x,y,z);
                    for(var b:g.getBlockState(p).getCollisionShape(g,p).toAabbs())if(b.move(x,y,z).intersects(box))return true;
                }
        return false;
    }
    static boolean land(Grid g,int cx,Foot f){
        if(collision(g,body(cx,f,f.y())))return false;
        var pos=BlockPos.containing(cx+f.x()+.5,f.y()-EPS,f.z()+.5);
        var state=g.getBlockState(pos);double plane=f.y()-pos.getY();
        return state.getFluidState().isEmpty()&&state.getCollisionShape(g,pos).toAabbs().stream()
            .anyMatch(v->Math.abs(v.maxY-plane)<EPS&&v.minX<=.5-H+EPS&&v.maxX>=.5+H-EPS&&v.minZ<=.5-H+EPS&&v.maxZ>=.5+H-EPS);
    }
    static void ladder(Grid grid,int cx,Hatch h,String label){
        require(land(grid,cx,h.base()),label+" hatch base");require(land(grid,cx,h.approach()),label+" hatch approach");
        require(!collision(grid,body(cx,h.top(),h.top().y())),label+" hatch top");
        for(int y=(int)h.base().y();y<(int)h.top().y();y++){
            var f=new Foot(h.base().x(),2*y,h.base().z());var p=new BlockPos(cx+f.x(),y,f.z());var s=grid.getBlockState(p);
            require(s.getBlock() instanceof LadderBlock,label+" ladder missing");var dir=s.getValue(LadderBlock.FACING);
            require(dir.getName().equals(h.facing())&&grid.getBlockState(p.relative(dir.getOpposite())).isFaceSturdy(grid,p.relative(dir.getOpposite()),dir),label+" backing");
            require(!collision(grid,body(cx,f,y)),label+" ladder collision");
        }
    }
    public static void main(String[] args){
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        var used=new HashSet<BlockPos>();
        for(int mine=0;mine<8;mine++){
            final int id=mine;var l=lease(mine,mine);var world=l.world();var plan=Mine42Plan.geometry(mine);var m=plan.manifest();var legacy=MineLayout.Mine.byId(mine);
            require(l.binds(OWNER,l.roundId()),"owner");require(l.binds(PEER,l.peerRound()),"peer");
            require(!l.binds(OWNER,l.peerRound())&&!l.binds(PEER,l.roundId())&&!l.binds(UUID.randomUUID(),l.roundId()),"round/member mismatch");
            for(var mode:Mine42Lease.WorldMode.values())for(var phase:Mine42Lease.Phase.values())for(var required:Mine42Lease.Phase.values())
                for(boolean exclusive:new boolean[]{true,false})for(boolean storage:new boolean[]{true,false})
                    require(l.matchesEvidence(mode,world,l,phase,required,exclusive,storage)==(mode==Mine42Lease.WorldMode.FRESH42_READY&&phase!=Mine42Lease.Phase.HELD&&phase==required&&exclusive&&storage),"phase/evidence");
            require(!l.matchesEvidence(Mine42Lease.WorldMode.FRESH42_READY,new Mine42Lease.WorldIdentity(WORLD,UUID.randomUUID(),"a".repeat(64)),l,Mine42Lease.Phase.STAGING,Mine42Lease.Phase.STAGING,true,true),"other selector");
            require(!l.matchesEvidence(Mine42Lease.WorldMode.FRESH42_READY,world,lease(mine,mine+1),Mine42Lease.Phase.STAGING,Mine42Lease.Phase.STAGING,true,true),"other slot");
            require(!l.authorized(null,null,Mine42Lease.Phase.STAGING)&&!l.fixture(null),"no real QA world");
            rejected(()->new Mine42Lease(world,l.nonce(),OWNER,l.roundId(),OWNER,l.peerRound(),id,l.chamberX(),l.digest()));
            rejected(()->new Mine42Lease(world,l.nonce(),OWNER,l.roundId(),PEER,l.roundId(),id,l.chamberX(),l.digest()));
            rejected(()->new Mine42Lease(world,l.nonce(),OWNER,l.roundId(),null,l.peerRound(),id,l.chamberX(),l.digest()));
            rejected(()->new Mine42Lease(world,l.nonce(),OWNER,l.roundId(),PEER,l.peerRound(),id,l.chamberX()+1,l.digest()));
            rejected(()->new Mine42Lease(world,l.nonce(),OWNER,l.roundId(),PEER,l.peerRound(),id,l.chamberX(),"d".repeat(64)));
            rejected(()->Mine42Plan.geometry(-1));rejected(()->Mine42Plan.geometry(8));
            require(m.spawn().equals(new Foot(0,130,10))&&m.peerSpawn().equals(new Foot(2,130,10)),"spawn parity");
            require(m.playerBounds().equals(new Limits(-15,15,45,89,-15,15)),"bounds parity");
            require(m.exits().size()==3&&m.exits().stream().allMatch(f->f.y()==65&&MineLayout.onExit(legacy,legacy.originX()+f.x(),(int)f.y(),f.z())),"exit parity");
            var staticBlocks=new HashMap<BlockPos,BlockState>();var cache=new HashMap<String,BlockState>();int cx=l.chamberX();
            plan.emitStatic(cx,(x,y,z,s)->{
                var p=new BlockPos(x,y,z);
                require(!MineLayout.isMineable(legacy,x-cx+legacy.originX(),y,z),"static mask intrusion");
                var state=cache.computeIfAbsent(s,Mine42Plan::parse);
                require(!state.hasBlockEntity()&&state.getFluidState().isEmpty(),"state safety");
                require(staticBlocks.put(p,state)==null&&used.add(p),"overlapping slot/static");
            });
            var expected=Mine42Plan.canonicalMask(id,cx);
            require(expected.size()==3444,"mask count");
            var ore=Mine42Plan.refill(l,42,0);var next=Mine42Plan.refill(l,42,1);
            require(ore.keySet().equals(expected)&&next.keySet().equals(expected)&&!ore.equals(next),"cycle mask/seed");
            require(!Collections.disjoint(ore.values(),next.values()),"base ore types");
            require(Mine42Plan.refill(l,42,1).equals(next),"deterministic cycle");
            for(int cycle=0;cycle<4;cycle++){
                final int c=cycle;var canonical=new HashMap<BlockPos,BlockState>();
                MineLayout.fillPit(legacy,l.seed(42,c),(x,y,z,s)->canonical.put(new BlockPos(x-legacy.originX()+cx,y,z),cache.computeIfAbsent(s,Mine42Plan::parse)));
                var emitted=Mine42Plan.refill(l,42,c);
                require(emitted.equals(canonical)&&Collections.disjoint(emitted.keySet(),staticBlocks.keySet()),"exact v11 generator, static untouched");
            }
            // FULL/HALF/EMPTY masks. Geometry includes actual half slabs, true ladder shape and asymmetric lower gallery.
            for(int state=0;state<3;state++){
                var cells=new HashMap<>(staticBlocks);var it=ore.entrySet();
                for(var e:it)if(state==0||state==1&&((e.getKey().getX()+e.getKey().getY()+e.getKey().getZ())&1)==0)cells.put(e.getKey(),e.getValue());
                var grid=new Grid(cells);
                require(land(grid,cx,m.spawn()),"spawn collision mine"+mine);
                require(land(grid,cx,m.peerSpawn()),"peer collision");
                var feet=new ArrayList<>(List.of(m.quickFace(),m.lowerEntry()));
                feet.addAll(m.exits());feet.addAll(m.lowerFaces());feet.addAll(m.rimCandidates());feet.addAll(m.descent());
                for(var f:feet)require(land(grid,cx,f),"mine"+mine+" oreState"+state+" landing "+f);
                for(var h:m.hatches())ladder(grid,cx,h,"mine"+mine);
                var d=m.descent();
                for(int j=1;j<d.size();j++){
                    var a=d.get(j-1);var b=d.get(j);double y=Math.max(a.y(),b.y());var u=body(cx,a,y);var v=body(cx,b,y);
                    require(Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z())==1&&Math.abs(a.feet2()-b.feet2())<=1,"adjacent descent");
                    require(!collision(grid,new AABB(Math.min(u.minX,v.minX),y+EPS,Math.min(u.minZ,v.minZ),Math.max(u.maxX,v.maxX),y+1.8,Math.max(u.maxZ,v.maxZ))),"descent sweep");
                }
            }
            System.out.println("MINE="+mine+" geometry="+m.digest()+" static="+staticBlocks.size()+" lease/world/member checks; spawn/peer/exits/descent/lower/hatches/rim (full/half/empty); identical refill cycles0-3; 3444 ore cells");
        }
        System.out.println("PASS "+checks+" checks; actual vanilla BlockState/voxel shape; in-memory BlockGetter; no server/gameplay");
    }
}
