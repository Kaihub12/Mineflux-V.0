    /** QA-only physical bodies; not two connected Minecraft clients/FakePlayers. */
    private static AABB body(MinePilotPlan p,MinePilotLayout.Foot f,double y) {
        double x=p.lease().chamberX()+f.x()+.5,z=f.z()+.5;
        return new AABB(x-.299,y+1e-5,z-.299,x+.299,y+1.8,z+.299);
    }
    private static AABB swept(MinePilotPlan p,MinePilotLayout.Foot a,MinePilotLayout.Foot b) {
        double y=Math.max(a.y(),b.y());AABB u=body(p,a,y),v=body(p,b,y);
        return new AABB(Math.min(u.minX,v.minX),y+1e-5,Math.min(u.minZ,v.minZ),
                Math.max(u.maxX,v.maxX),y+1.8,Math.max(u.maxZ,v.maxZ));
    }
    private static void verifyPair(MinePilotPlan p,MinePilotLayout.Foot a,MinePilotLayout.Foot b,String name){
        require(MinePilotCollision.safeFoot(level,p,a)&&MinePilotCollision.safeFoot(level,p,b)
                &&!body(p,a,a.y()).intersects(body(p,b,b.y())),"two independent bodies "+name);
    }
    private static MinePilotLayout.Foot f(int x,int h,int z){return new MinePilotLayout.Foot(x,h,z);}
    private static void step(MinePilotPlan p,MinePilotLayout.Foot a,MinePilotLayout.Foot b,String why){
        require(MinePilotCollision.step(level,p,a,b)&&MinePilotCollision.step(level,p,b,a)
                &&directBodyClear(swept(p,a,b)),"native two-way sweep "+why+" "+a+" -> "+b);
    }
    private static void verifyParallelRamp(MinePilotPlan p){
        int id=p.lease().mineId(),side=id==6?1:-1,n=id==6?9:8,end=3+n,turn=130-n;
        var inner=new ArrayList<MinePilotLayout.Foot>();var outer=new ArrayList<MinePilotLayout.Foot>();
        for(int d=0;d<=n;d++){inner.add(f(side*(3+d),130-d,13));outer.add(f(side*(3+d),130-d,14));}
        inner.add(f(side*end,turn,12));inner.add(f(side*end,turn,11));
        for(int z=14;z>=10;z--)outer.add(f(side*(end+1),turn,z));
        outer.add(f(side*end,turn,10));
        for(int d=1;d<=n;d++){inner.add(f(side*(end-d),turn-d,11));outer.add(f(side*(end-d),turn-d,10));}
        require(inner.equals(p.manifest().descent())&&Collections.disjoint(outer,inner)
            &&new HashSet<>(inner).size()==inner.size()&&new HashSet<>(outer).size()==outer.size(),"frozen hairpin");
        for(var lane:List.of(inner,outer))for(int i=1;i<lane.size();i++)step(p,lane.get(i-1),lane.get(i),"ramp");
        // A stronger check than moving in lockstep: no inner sweep intersects any
        // outer sweep, even if participants meet going opposite ways at the bend.
        for(int i=1;i<inner.size();i++)for(int j=1;j<outer.size();j++){
            require(!swept(p,inner.get(i-1),inner.get(i)).intersects(swept(p,outer.get(j),outer.get(j-1))),
                    "two independent ramp sweeps "+i+"/"+j);
        }
        for(int d=0;d<=n;d++)for(var pair:List.of(
            List.of(f(side*(3+d),130-d,13),f(side*(3+d),130-d,14)),
            List.of(f(side*(end-d),turn-d,11),f(side*(end-d),turn-d,10)))){
            verifyPair(p,pair.get(0),pair.get(1),"paired inclines");step(p,pair.get(0),pair.get(1),"lateral");
        }
        var low=p.manifest().lowerEntry();step(p,inner.getLast(),low,"lower lip");
        step(p,outer.getLast(),f(low.x(),low.feet2(),10),"outer lower lip");
        // No unmarked >3-block lateral drop from the intermediate steps or landing.
        for(var lane:List.of(inner,outer))for(var a:lane)if(a.feet2()<129)
            for(int[] v:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int x=a.x()+v[0],z=a.z()+v[1],h=a.feet2();if(!MinePilotCollision.clear(level,p,f(x,h,z)))continue;
                boolean support=false;for(int dh=1;dh>=-6;dh--)if(MinePilotCollision.safeFoot(level,p,f(x,h+dh,z))){support=true;break;}
                require(support,"unguarded lateral drop "+a+" / "+x+","+z);
            }
    }
    // Frozen audited static deck, NOT inferred from runtime ore or collision.
    // C/F playable feet y56/y57 plus two last ramp contacts, respectively.
    private static List<MinePilotLayout.Foot> reviewedGalleryFeet(int id,int h){
        require((id==6&&h==112)||(id==7&&h==114),"reviewed gallery identity");
        var out=new ArrayList<MinePilotLayout.Foot>();
        for(int z=9;z<=11;z++)for(int x=id==6?-11:-2;x<=(id==6?2:11);x++)if(x!=0||z!=9)out.add(f(x,h,z));
        for(int z=id==6?3:-2;z<=8;z++)for(int x=id==6?-11:9;x<=(id==6?-9:11);x++){
            if(id==7&&x==10&&z>=1&&z<=3)continue;
            out.add(f(x,h,z));
        }
        require(out.size()==(id==6?59:71)&&new HashSet<>(out).size()==out.size(),"frozen gallery cardinality");
        return List.copyOf(out);
    }
    private static List<MinePilotLayout.Foot> reviewedRampLips(int id,int h){
        require((id==6&&h==112)||(id==7&&h==114),"reviewed lips identity");int x=id==6?3:-3;
        return List.of(f(x,h,10),f(x,h,11));
    }
    private static boolean historicalPitColumn(MinePilotLayout.Foot f){
        return Math.abs(f.x())<=8&&Math.abs(f.z())<=8;
    }
    private record FloorFacts(boolean oreSupport,boolean supported,boolean bodyClear,boolean nativeSafe){}
    // Test the frozen specification before there is any opportunity to filter by
    // observed collision/ore. Then inspect every OTHER exterior cell at this Y:
    // a newly accessible deck or an inconsistent collision result cannot pass.
    private static void checkDeck(int y,List<MinePilotLayout.Foot> gallery,List<MinePilotLayout.Foot> lips,
            java.util.function.Function<MinePilotLayout.Foot,FloorFacts> read){
        var expected=new LinkedHashSet<>(gallery);
        require(expected.size()==gallery.size(),"duplicate reviewed gallery");
        for(var f:lips)require(expected.add(f),"duplicate reviewed ramp lip");
        for(var f:expected){
            require(f.feet2()==y&&Math.abs(f.x())<=15&&Math.abs(f.z())<=15&&!historicalPitColumn(f),
                "reviewed deck crosses pit or bounds "+f);
            var q=read.apply(f);
            require(!q.oreSupport(),"reviewed deck has ore support "+f);
            require(q.supported(),"reviewed deck missing support "+f);
            require(q.bodyClear(),"reviewed deck body obstructed "+f);
            require(q.nativeSafe(),"reviewed deck native foot unsafe "+f);
        }
        for(int x=-15;x<=15;x++)for(int z=-15;z<=15;z++){
            var f=new MinePilotLayout.Foot(x,y,z);
            if(historicalPitColumn(f)||expected.contains(f))continue;
            var q=read.apply(f);
            require(!q.nativeSafe()&&!(q.supported()&&q.bodyClear()),"unexpected exterior deck "+f);
        }
    }
    // Direct native-state shapes, independently of Level.noCollision.
    // This fixture's pinned materials are cubes, bottom slabs or ladders;
    // inspect adjacent cells as well so protruding geometry cannot be missed.
    private static boolean directBodyClear(AABB a){
        for(int x=(int)Math.floor(a.minX)-1;x<=(int)Math.floor(a.maxX)+1;x++)
            for(int y=(int)Math.floor(a.minY)-1;y<=(int)Math.floor(a.maxY)+1;y++)
                for(int z=(int)Math.floor(a.minZ)-1;z<=(int)Math.floor(a.maxZ)+1;z++){
                    var pos=new BlockPos(x,y,z);
                    var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
                    require(chunk!=null,"native shape chunk unavailable "+pos);
                    var st=level.getBlockState(pos);
                    require(st.equals(chunk.getBlockState(pos)),"native shape level/chunk mismatch "+pos);
                    for(var box:st.getCollisionShape(level,pos).toAabbs())
                        if(a.intersects(box.move(x,y,z)))return false;
                }
        return true;
    }
    private static FloorFacts readFloor(MinePilotPlan p,MinePilotLayout.Foot f){
        var q=new BlockPos(p.lease().chamberX()+f.x(),(int)f.y()-1,f.z());
        var chunk=level.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4);
        require(chunk!=null,"native floor chunk unavailable "+q);
        var st=level.getBlockState(q);
        require(st.equals(chunk.getBlockState(q)),"native floor level/chunk mismatch "+q);
        boolean supported=false;
        for(var box:st.getCollisionShape(level,q).toAabbs())
            if(Math.abs(box.maxY-1.0)<1e-5&&box.minX<=.201+1e-5&&box.maxX>=.799-1e-5
                    &&box.minZ<=.201+1e-5&&box.maxZ>=.799-1e-5&&st.getFluidState().isEmpty())supported=true;
        return new FloorFacts(p.mineable(q),supported,directBodyClear(body(p,f,f.y())),
                MinePilotCollision.safeFoot(level,p,f));
    }
    // Pure guard controls: mutate observations, not live blocks. Exact messages
    // ensure the relevant negative was tested, not an incidental earlier denial.
    private static void deckRejects(Runnable action,String message){
        boolean matched=false;
        try{action.run();}catch(IllegalStateException ex){matched=message.equals(ex.getMessage());}
        require(matched,"deck negative not rejected by intended gate "+message);
    }
    private static void verifyDeckGuards(int y,List<MinePilotLayout.Foot> gallery,List<MinePilotLayout.Foot> lips){
        var reviewed=new HashSet<>(gallery);reviewed.addAll(lips);
        var good=new FloorFacts(false,true,true,true);var absent=new FloorFacts(false,false,false,false);
        var first=gallery.get(0);var extra=new MinePilotLayout.Foot(15,y,15);
        java.util.function.Function<MinePilotLayout.Foot,FloorFacts> baseline=f->reviewed.contains(f)?good:absent;
        checkDeck(y,gallery,lips,baseline);
        var ore=new FloorFacts(true,true,true,true);
        var missing=new FloorFacts(false,false,true,false);
        var blocked=new FloorFacts(false,true,false,false);
        var mismatch=new FloorFacts(false,true,true,false);
        deckRejects(()->checkDeck(y,gallery,lips,f->f.equals(first)?ore:baseline.apply(f)),"reviewed deck has ore support "+first);
        deckRejects(()->checkDeck(y,gallery,lips,f->f.equals(first)?missing:baseline.apply(f)),"reviewed deck missing support "+first);
        deckRejects(()->checkDeck(y,gallery,lips,f->f.equals(first)?blocked:baseline.apply(f)),"reviewed deck body obstructed "+first);
        deckRejects(()->checkDeck(y,gallery,lips,f->f.equals(first)?mismatch:baseline.apply(f)),"reviewed deck native foot unsafe "+first);
        deckRejects(()->checkDeck(y,gallery,lips,f->f.equals(extra)?good:baseline.apply(f)),"unexpected exterior deck "+extra);
        var bad=new ArrayList<>(gallery);bad.set(0,new MinePilotLayout.Foot(7,y,0));
        deckRejects(()->checkDeck(y,bad,lips,baseline),"reviewed deck crosses pit or bounds "+bad.get(0));
        // This is a deliberately safe-looking mining foot, outside gallery
        // domain solely by its immutable historical x/z coordinates.
        var exposed=new MinePilotLayout.Foot(7,y,0);
        checkDeck(y,gallery,lips,f->f.equals(exposed)?ore:baseline.apply(f));
        System.out.println("CF_DECK_GUARD_NEGATIVES_OK y="+y+" negatives=6");
    }
    private static List<MinePilotLayout.Foot> usefulFeet(MinePilotPlan p){
        int id=p.lease().mineId(), y=p.manifest().lowerEntry().feet2();
        var gallery=reviewedGalleryFeet(id,y);var lips=reviewedRampLips(id,y);
        require(new HashSet<>(gallery).containsAll(p.manifest().lowerFaces()),"every declared working face is in reviewed gallery");
        verifyDeckGuards(y,gallery,lips);
        checkDeck(y,gallery,lips,f->readFloor(p,f));
        return gallery;
    }
    // Deterministic half mask. This is purely the disposable QA mutation;
    // historical ore fill, order, seed, IDs and count remain unchanged.
    // Both retain support (7,55 or 56,0), vacates the two body cells,
    // and compensates other selected ore to preserve the exact 1,722 removals.
    private static Set<BlockPos> halfMask(MinePilotPlan p){
        var ordered=new ArrayList<>(p.ore().keySet());
        ordered.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        var removed=new LinkedHashSet<BlockPos>();
        for(int i=0;i<ordered.size();i+=2)removed.add(ordered.get(i));
        {
            int x=p.lease().chamberX()+7;
            int y=p.lease().mineId()==6?56:57;var support=new BlockPos(x,y-1,0);var a=support.above();var b=a.above();
            var pinned=Set.of(support,a,b);
            require(pinned.stream().allMatch(p::mineable),"C/F witness is historical ore");
            removed.remove(support);removed.add(a);removed.add(b);
            for(var q:ordered){
                if(removed.size()==1722)break;
                if(pinned.contains(q))continue;
                if(removed.size()>1722)removed.remove(q);else removed.add(q);
            }
            require(!removed.contains(support)&&removed.contains(a)&&removed.contains(b),"exact half witness selection");
        }
        require(removed.size()==1722&&removed.stream().allMatch(p::mineable),"exact deterministic half ore workload");
        return Set.copyOf(removed);
    }
    private static void verifyHistoricPitProbe(MinePilotPlan p,String state){
        int id=p.lease().mineId(),y=id==6?56:57;require(id==6||id==7,"C/F only");
        var f=new MinePilotLayout.Foot(7,2*y,0);
        var base=new BlockPos(p.lease().chamberX()+7,y-1,0);
        var a=base.above();var b=a.above();
        require(level.dimension().equals(MinePilotLease.LEVEL)&&level.getServer().isSameThread()
                &&level.getServer().getLevel(MinePilotLease.LEVEL)==level,"pit witness wrong level/thread");
        require(p.mineable(base)&&p.mineable(a)&&p.mineable(b),"pit witness correct historical mask");
        var q=readFloor(p,f);var s=level.getBlockState(base);var s0=level.getBlockState(a);var s1=level.getBlockState(b);
        var nativeBox=body(p,f,f.y());boolean nativeClear=level.noCollision(nativeBox);
        System.out.println("CF_HISTORICAL_PIT_PROBE mine="+id+" ore="+state+" dimension="+level.dimension().location()
                +" chamber="+p.lease().chamberX()+" support="+base+" "+s+" body0="+s0+" body1="+s1
                +" box="+nativeBox+" shapeClear="+q.bodyClear()+" nativeClear="+nativeClear
                +" nativeSafe="+q.nativeSafe()+" supported="+q.supported());
        require(q.oreSupport()&&historicalPitColumn(f),"pit witness never an authored deck cell");
        switch(state){
            case "full" -> require(s.equals(p.ore().get(base))&&s0.equals(p.ore().get(a))&&s1.equals(p.ore().get(b))
                    &&q.supported()&&!q.bodyClear()&&!nativeClear&&!q.nativeSafe(),"full ore body must block direct and native collision");
            case "half" -> require(s.equals(p.ore().get(base))&&s0.isAir()&&s1.isAir()
                    &&q.supported()&&q.bodyClear()&&nativeClear&&q.nativeSafe(),"half historical exposed ore foot witness");
            case "empty" -> require(s.isAir()&&s0.isAir()&&s1.isAir()
                    &&!q.supported()&&q.bodyClear()&&nativeClear&&!q.nativeSafe(),"empty historical pit witness");
            case "reopen","regen" -> require(!s.isAir()&&!s0.isAir()&&!s1.isAir()&&q.supported()&&!q.bodyClear()&&!nativeClear&&!q.nativeSafe(),"refilled historical pit blocks body");
            default -> throw new IllegalStateException("unknown pit witness state");
        }
    }
    private static void verifyPassingBays(MinePilotPlan p,List<MinePilotLayout.Foot> useful){
        int id=p.lease().mineId(),h=p.manifest().lowerEntry().feet2();
        int[][] bays=id==6?new int[][]{{-10,-7,9,11},{-6,-3,9,11},{-11,-9,3,6}}:
            new int[][]{{1,4,9,11},{8,11,8,11},{9,11,-2,0}};
        for(var r:bays){
            var box=new HashSet<MinePilotLayout.Foot>();
            for(var a:useful)if(a.x()>=r[0]&&a.x()<=r[1]&&a.z()>=r[2]&&a.z()<=r[3])box.add(a);
            int count=0;for(var a:box)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                var b=f(a.x()+d[0],h,a.z()+d[1]);
                if(box.contains(b)&&MinePilotCollision.step(level,p,a,b)){
                    verifyPair(p,a,b,"passing bay "+Arrays.toString(r));count++;break;
                }
            }
            require(count>=4,"bay allows two bodies to pass "+Arrays.toString(r));
        }
        for(var a:p.manifest().lowerFaces()){
            boolean ore=false;
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})for(int dy:new int[]{0,1})
                if(p.mineable(new BlockPos(p.lease().chamberX()+a.x()+d[0],h/2+dy,a.z()+d[1])))ore=true;
            require(ore,"working face meets historical ore "+a);
        }
        if(id==7){
            for(int z=0;z<4;z++){
                var a=f(9,h,z);var b=f(11,h,z);
                step(p,a,f(9,h,z+1),"west bypass");step(p,b,f(11,h,z+1),"east bypass");
                require(!swept(p,a,f(9,h,z+1)).intersects(swept(p,b,f(11,h,z+1))),"two independent loop sweeps");
                if(z>0)require(!MinePilotCollision.clear(level,p,f(10,h,z)),"solid return-channel spine");
            }
            for(int z:new int[]{0,4}){step(p,f(9,h,z),f(10,h,z),"junction west");step(p,f(10,h,z),f(11,h,z),"junction east");}
        }
    }
    /** Compare every declared static cell and whole reserved chunk counts.
     * During these explicit test mutations only ore coordinates may change. */
    private static void verifyStatic(MinePilotPlan p){
        require(p.sectors().size()==16,"16 reserved sectors");
        for(var sector:p.sectors()){
            var ch=level.getChunkSource().getChunkNow(sector.chunk().x,sector.chunk().z);
            require(ch!=null&&level.areEntitiesLoaded(sector.chunk().toLong()),"FULL/entity ready for QA read");
            require(ch.getBlockEntitiesPos().isEmpty(),"no new block entities");
            int expected=0;
            for(var c:sector.cells()){
                var q=c.pos();
                require(Math.abs(q.getX()-p.lease().chamberX())<=20&&Math.abs(q.getZ())<=20
                        &&q.getY()>=52&&q.getY()<=101&&p.mineable(q)==c.ore(),"cell bounds/mask "+q);
                var actual=ch.getBlockState(q);
                if(!c.ore())require(actual.equals(c.state()),"static changed "+q);
                require(ch.getBlockEntity(q)==null&&actual.getFluidState().isEmpty(),"no BE/fluid "+q);
                if(!actual.isAir())expected++;
            }
            int[] actualCount={0};
            for(var sec:ch.getSections())if(!sec.hasOnlyAir())sec.getStates().count((st,n)->{if(!st.isAir())actualCount[0]+=n;});
            require(actualCount[0]==expected,"no unexpected block in reserved chunk "+sector.chunk());
        }
    }
    private static void verifyCFStates(MinePilotPlan p){
        int expectedWrites=p.sectors().stream().mapToInt(MinePilotPlan.Sector::nonAir).sum();
        require(job.writes()==expectedWrites,"fresh actual writes equal final nonair count");
        verifyOre(p);verifyStatic(p);verifyHistoricPitProbe(p,"full");verifyRoutes(p,"full");
        // This direct block mutation is a test fixture, not the game's regen
        // or the staged builder. It deliberately exercises real full/half/empty shapes.
        var removed=halfMask(p);
        var order=new ArrayList<>(removed);
        order.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        for(var q:order){
            require(p.mineable(q),"half mutation restricted to own ore mask");
            require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"half mask test");
        }
        require(removed.size()==1722,"exact half");
        for(var e:p.ore().entrySet())require(removed.contains(e.getKey())?level.getBlockState(e.getKey()).isAir()
                :level.getBlockState(e.getKey()).equals(e.getValue()),"half actual state "+e.getKey());
        verifyStatic(p);verifyHistoricPitProbe(p,"half");verifyRoutes(p,"half");
        for(var q:p.ore().keySet()){
            require(p.mineable(q),"empty mutation restricted to own ore mask");
            if(!level.getBlockState(q).isAir())require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"empty mask test");
            require(level.getBlockState(q).isAir(),"empty actual state");
        }
        verifyStatic(p);verifyHistoricPitProbe(p,"empty");verifyRoutes(p,"empty");
        // Independent old fill, cycle one; verify only the actual 3444 targets
        // and unchanged geometry with real states; still not production regen.
        var l=p.lease();var mine=MineLayout.Mine.byId(l.mineId());
        var expected=new LinkedHashMap<BlockPos,BlockState>();
        MineLayout.fillPit(mine,l.seed(level,1),(x,y,z,s)->{
            var q=new BlockPos(x-mine.originX()+l.chamberX(),y,z);
            require(expected.put(q,MinePilotPlan.parse(s))==null,"cycle1 duplicate");
        });
        require(expected.size()==3444&&expected.keySet().equals(p.ore().keySet()),"cycle1 exact mask");
        for(var e:expected.entrySet()){
            var q=e.getKey();require(p.mineable(q)&&level.getBlockState(q).isAir(),"cycle1 only empty own ore");
            require(level.setBlock(q,e.getValue(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"cycle1 fixture fill");
            require(level.getBlockState(q).equals(e.getValue()),"cycle1 exact old RNG");
        }
        verifyStatic(p);verifyRoutes(p,"regen");verifyHistoricPitProbe(p,"regen");
        System.out.println("CF_REAL_MASK_CYCLE1_OK mine="+l.mineId()+" slots=3444 static_preserved=true staged_builder_writes="+job.writes());
    }

    // Read-only verification after a *second* server shutdown. No allocator,
    // terrain writes, or direct regeneration on this third JVM.
    private static final List<MinePilotPlan> reopened=new ArrayList<>();
    private static void startReopen() throws IOException {
        require(!Files.exists(work.resolve("MINEFLUX_CF_REOPEN_OK")),"reopen witness must be fresh");
        for(int[] k:new int[][]{{6,1024},{7,1280}}){
            var q=make(k[0],k[1],new UUID(42,k[1]+1));
            require(q.markerMatches(level),"saved lease marker survives restart "+k[0]);
            var p=MinePilotPlan.compile(level,q);reopened.add(p);
            for(var sector:p.sectors())pin(sector.chunk());
        }
        pin(new ChunkPos(FOREIGN));pin(new ChunkPos(NEIGHBOR));pinEntity(new ChunkPos(ENTITY_POS));stage=70;
    }
    private static void tickReopen() throws IOException {
        if(!entityResident()||!resident(FOREIGN)||!resident(NEIGHBOR))return;
        for(var p:reopened)for(var s:p.sectors())
            if(level.getChunkSource().getChunkNow(s.chunk().x,s.chunk().z)==null||!level.areEntitiesLoaded(s.chunk().toLong()))return;
        var e=level.getEntity(FOREIGN_ENTITY_ID);
        require(e instanceof ArmorStand&&e.blockPosition().equals(ENTITY_POS),"persisted foreign actor after both JVMs");
        require(level.getBlockState(FOREIGN).is(Blocks.CHEST)&&level.getBlockEntity(FOREIGN)!=null
            &&level.getBlockState(NEIGHBOR).is(Blocks.DIAMOND_BLOCK),"foreign sentinel/chest survive reopen");
        for(var p:reopened){
            var l=p.lease();var m=MineLayout.Mine.byId(l.mineId());int[] count={0};
            MineLayout.fillPit(m,l.seed(level,1),(x,y,z,s)->{
                var pos=new BlockPos(x-m.originX()+l.chamberX(),y,z);
                require(p.mineable(pos)&&level.getBlockState(pos).equals(MinePilotPlan.parse(s)),"persisted cycle1 ore "+pos);count[0]++;
            });
            require(count[0]==3444,"persisted cycle1 slots");
            verifyStatic(p);verifyRoutes(p,"reopen");verifyHistoricPitProbe(p,"reopen");
            System.out.println("CF_REOPEN_CYCLE1_OK mine="+l.mineId()+" slots=3444 static_preserved=true deck="+(l.mineId()==6?61:73));
        }
        release();unpinEntity(new ChunkPos(ENTITY_POS));stage=99;
        Files.writeString(work.resolve("MINEFLUX_CF_REOPEN_OK"),"MINEFLUX_CF_REOPEN_OK",StandardOpenOption.CREATE_NEW);server.halt(false);
    }
