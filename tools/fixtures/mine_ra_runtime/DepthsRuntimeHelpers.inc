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
    private static void verifyParallelRamp(MinePilotPlan p){
        var d=p.manifest().descent(); int id=p.lease().mineId();
        var alt=new ArrayList<MinePilotLayout.Foot>();
        if(id==4){for(var f:d)alt.add(new MinePilotLayout.Foot(f.x()+1,f.feet2(),f.z()));}
        else{
            for(int i=0;i<10;i++)alt.add(new MinePilotLayout.Foot(-3-i,130-i,13));
            for(int z:new int[]{13,12,11})alt.add(new MinePilotLayout.Foot(-13,121,z));
            for(int i=10;i<=20;i++)alt.add(new MinePilotLayout.Foot(-13,130-i,20-i));
        }
        require(d.size()==(id==4?15:22)&&alt.size()==(id==4?15:24),"exact two ramp lanes");
        require(Collections.disjoint(d,alt),"ramp lanes never share a foot");
        for(int i=1;i<alt.size();i++)require(MinePilotCollision.step(level,p,alt.get(i-1),alt.get(i)),"outer lane turn or step "+i);
        int comparisons=0;
        for(int i=1;i<d.size();i++)for(int j=1;j<alt.size();j++){
            require(!swept(p,d.get(i-1),d.get(i)).intersects(swept(p,alt.get(j),alt.get(j-1))),
                    "any pair of opposing lanes must be physically disjoint "+i+"/"+j);
            comparisons++;
        }
        require(comparisons==(id==4?196:483),"exact ramp sweep matrix");
        for(int i=0;i<d.size();i++){
            int j=(id==5&&i>=10)?i+2:i;
            var a=d.get(i);var peer=alt.get(j);verifyPair(p,a,peer,"ramp "+i);
            require(MinePilotCollision.step(level,p,a,peer),"lateral transfer "+i);
            if(i==0)continue;
            require(MinePilotCollision.step(level,p,d.get(i-1),a),"inner lane turn or step "+i);
            int from=(id==5&&i-1>=10)?i+1:i-1;
            for(int t=from+1;t<=j;t++)require(!swept(p,d.get(i-1),a).intersects(swept(p,alt.get(t),alt.get(t-1))),"disjoint opposite sweeps "+i+"/"+t);
        }
        require(MinePilotCollision.step(level,p,d.get(d.size()-1),p.manifest().lowerEntry()),"inner lip to working floor");
    }
    // Frozen from the reviewed pure TSV geometry for both exact manifest digests.
    // 41/67 gallery feet PLUS two terminal ramp feet, totaling 43/69.
    // Derived from the independently exported frozen TSV. Never derive expected from live acceptance.
    private static List<MinePilotLayout.Foot> reviewedGalleryFeet(int id,int y){
        require((id==4&&y==116)||(id==5&&y==110),"reviewed gallery identity");
        int[][] rows=id==4?new int[][]{
            {9,-7,-6,-5,-1,0,1,5,6,7},{10,-8,-7,-6,-5,-4,-3,-2,-1,0,1,2,3,4,5,6,7,8},
            {11,-8,-6,-5,-4,-3,-2,-1,0,1,2,3,4,5,6,8}
        }:new int[][]{
            {-11,-5,-4,-3,-2,-1,0,1,2,3,4,5,6,7,8,9,10,11},
            {-10,-5,-4,-3,-1,0,1,2,3,4,5,6,7,8,9,10,11},
            {-9,-5,-4,-3,-2,-1,0,1,2,3,4,5,6,7,8,9,10,11},
            {-8,9,10,11},{-7,9,10,11},{-6,9,10,11},{-5,10,11},{-4,9,10,11},{-3,9,10,11}
        };
        var out=new ArrayList<MinePilotLayout.Foot>();
        for(var row:rows)for(int i=1;i<row.length;i++)out.add(new MinePilotLayout.Foot(row[0],y,row[i]));
        require(out.size()==(id==4?41:67)&&new HashSet<>(out).size()==out.size(),"reviewed gallery set");
        return List.copyOf(out);
    }
    private static List<MinePilotLayout.Foot> reviewedRampLips(int id,int y){
        require((id==4&&y==116)||(id==5&&y==110),"reviewed ramp lip identity");
        return id==4?List.of(new MinePilotLayout.Foot(12,y,-4),new MinePilotLayout.Foot(13,y,-4)):
                    List.of(new MinePilotLayout.Foot(-12,y,0),new MinePilotLayout.Foot(-13,y,0));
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
        try{action.run();}catch(IllegalStateException ex){matched=ex.getMessage().equals(message);}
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
        System.out.println("RA_DECK_GUARD_NEGATIVES_OK y="+y+" negatives=6");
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
    // Each mine retains historical support below the lower gallery, vacates the two body cells,
    // and compensates other selected ore to preserve the exact 1,722 removals.
    private static Set<BlockPos> halfMask(MinePilotPlan p){
        var ordered=new ArrayList<>(p.ore().keySet());
        ordered.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        var removed=new LinkedHashSet<BlockPos>();
        for(int i=0;i<ordered.size();i+=2)removed.add(ordered.get(i));
        {
            int x=p.lease().chamberX()+7;
            var support=new BlockPos(x,(int)p.manifest().lowerEntry().y()-1,0);var a=support.above();var b=a.above();
            var pinned=Set.of(support,a,b);
            require(pinned.stream().allMatch(p::mineable),"RA witness is historical ore");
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
        int id=p.lease().mineId();
        var f=new MinePilotLayout.Foot(7,p.manifest().lowerEntry().feet2(),0);
        var base=new BlockPos(p.lease().chamberX()+7,(int)f.y()-1,0);
        var a=base.above();var b=a.above();
        require(level.dimension().equals(MinePilotLease.LEVEL)&&level.getServer().isSameThread()
                &&level.getServer().getLevel(MinePilotLease.LEVEL)==level,"pit witness wrong level/thread");
        require(p.mineable(base)&&p.mineable(a)&&p.mineable(b),"pit witness correct historical mask");
        var q=readFloor(p,f);var s=level.getBlockState(base);var s0=level.getBlockState(a);var s1=level.getBlockState(b);
        var nativeBox=body(p,f,f.y());boolean nativeClear=level.noCollision(nativeBox);
        System.out.println("RA_HISTORICAL_PIT_PROBE mine="+id+" ore="+state+" dimension="+level.dimension().location()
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
            default -> throw new IllegalStateException("unknown pit witness state");
        }
    }
    private static void verifyPassingBays(MinePilotPlan p,List<MinePilotLayout.Foot> useful){
        int[][] bays=p.lease().mineId()==4?new int[][]{{-7,-5},{-1,1},{5,7}}:new int[][]{{-5,-3},{1,4},{9,11}};
        var points=new HashSet<>(useful);
        int index=0;int[] expected=p.lease().mineId()==4?new int[]{8,9,8}:new int[]{9,12,26};
        for(int[] bay:bays){
            int count=0;
            for(var f:points){
                if(f.z()<bay[0]||f.z()>bay[1])continue;
                for(int dx:new int[]{-1,1}){
                    var mate=new MinePilotLayout.Foot(f.x()+dx,f.feet2(),f.z());
                    if(!points.contains(mate)||!MinePilotCollision.step(level,p,f,mate))continue;
                    verifyPair(p,f,mate,"bay "+Arrays.toString(bay)+" "+f);count++;break;
                }
            }
            require(count>=4 && count==expected[index++],"two-width passing bay "+Arrays.toString(bay)+" nodes="+count);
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
    private static void verifyExpansionStates(MinePilotPlan p){
        verifyOrderedFill(p,0);verifyOrderedFill(p,1);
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
        verifyStatic(p);
        System.out.println("RA_REAL_MASK_CYCLE1_OK mine="+l.mineId()+" slots=3444 static_preserved=true staged_builder_writes="+job.writes());
    }

    // Compare callback order, coordinates and registry states; Map.equals alone cannot prove order.
    private record Emitted(BlockPos pos,BlockState state){}
    private static void verifyOrderedFill(MinePilotPlan p,int cycle){
        var l=p.lease();var mine=MineLayout.Mine.byId(l.mineId());long seed=level.getSeed()^l.roundId().getMostSignificantBits()^(l.roundId().getLeastSignificantBits()+cycle);
        require(l.seed(level,cycle)==seed,"independent cycle seed");
        var expected=new ArrayList<Emitted>();var actual=new ArrayList<Emitted>();
        MineLayout.fillPit(mine,seed,(x,y,z,s)->expected.add(new Emitted(new BlockPos(x-mine.originX()+l.chamberX(),y,z),MinePilotPlan.parse(s))));
        MineDepthsDraftLayout.fill(l.mineId(),l.chamberX(),seed,(x,y,z,s)->actual.add(new Emitted(new BlockPos(x,y,z),MinePilotPlan.parse(s))));
        require(expected.size()==3444&&expected.equals(actual),"3444 ordered callback positions and states cycle "+cycle);
    }
    // Third server JVM: no owner, no builder. Admit no player and write no terrain.
    private static int reopenIndex;
    private static MinePilotPlan reopenPlan;
    private static boolean isReopen(){return "reopen".equals(System.getenv("MINEFLUX_RA_QA_PHASE"));}
    private static void startReadback()throws IOException{
        require(Files.isRegularFile(work.resolve(OK))&&Files.isRegularFile(work.resolve(SEEDED)),"completed prior JVMs required");
        stage=-20;prepareReadback();
    }
    private static void prepareReadback()throws IOException{
        int id=4+reopenIndex,x=(id==4?1024:1280);
        var l=make(id,x,new UUID(42,x+1));
        require(l.markerMatches(level),"persisted exact lease "+id);
        reopenPlan=MinePilotPlan.compile(level,l);
        for(var sector:reopenPlan.sectors())pin(sector.chunk());
    }
    private static void tickReadback()throws IOException{
        var p=reopenPlan;
        for(var s:p.sectors())if(level.getChunkSource().getChunkNow(s.chunk().x,s.chunk().z)==null||!level.areEntitiesLoaded(s.chunk().toLong()))return;
        require(job==null,"no builder or fresh write path during readback");verifyStatic(p);
        var l=p.lease();var mine=MineLayout.Mine.byId(l.mineId());var seen=new HashSet<BlockPos>();
        long seed=level.getSeed()^l.roundId().getMostSignificantBits()^(l.roundId().getLeastSignificantBits()+1);
        MineLayout.fillPit(mine,seed,(x,y,z,s)->{var q=new BlockPos(x-mine.originX()+l.chamberX(),y,z);
            require(seen.add(q)&&p.mineable(q)&&level.getBlockState(q).equals(MinePilotPlan.parse(s)),"persisted cycle1 exact "+q);});
        require(seen.size()==3444&&seen.equals(p.ore().keySet()),"persisted complete mask");verifyRoutes(p,"reopen");
        System.out.println("RA_READONLY_REOPEN_OK mine="+l.mineId()+" slots=3444");release();
        if(++reopenIndex<2){prepareReadback();return;}
        Files.writeString(work.resolve("MINEFLUX_RA_REOPEN_OK"),"assertions="+assertions+"\n",StandardOpenOption.CREATE_NEW);stage=99;server.halt(false);
    }
