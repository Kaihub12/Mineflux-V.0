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
        var d=p.manifest().descent();int side=p.lease().mineId()==2?-1:1;
        var alt=d.stream().map(f->new MinePilotLayout.Foot(f.x()+side,f.feet2(),f.z())).toList();
        for(int i=0;i<d.size();i++){
            verifyPair(p,d.get(i),alt.get(i),"ramp "+i);
            require(MinePilotCollision.step(level,p,d.get(i),alt.get(i)),"ramp lateral transfer "+i);
            if(i>0)require(MinePilotCollision.step(level,p,d.get(i-1),d.get(i))
                    &&MinePilotCollision.step(level,p,alt.get(i-1),alt.get(i))
                    &&!swept(p,d.get(i-1),d.get(i)).intersects(swept(p,alt.get(i),alt.get(i-1))),
                    "two disjoint opposite ramp sweeps "+i);
        }
    }
    private static List<MinePilotLayout.Foot> usefulFeet(MinePilotPlan p){
        int y=p.manifest().lowerEntry().feet2(),lo=p.lease().mineId()==2?-11:7,hi=p.lease().mineId()==2?-9:11;
        List<MinePilotLayout.Foot> out=new ArrayList<>();
        for(int x=lo;x<=hi;x++)for(int z=-11;z<=10;z++){
            var f=new MinePilotLayout.Foot(x,y,z);
            if(!MinePilotCollision.safeFoot(level,p,f))continue;
            var support=new BlockPos(p.lease().chamberX()+x,(int)f.y()-1,z);
            require(!p.mineable(support),"useful floor depends on ore "+f);
            out.add(f);
        }
        return List.copyOf(out);
    }
    private static void verifyPassingBays(MinePilotPlan p,List<MinePilotLayout.Foot> useful){
        int[][] bays=p.lease().mineId()==2?new int[][]{{-7,-5},{-2,1},{5,7}}:new int[][]{{-9,-8},{-2,1},{5,7}};
        var points=new HashSet<>(useful);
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
            require(count>=4,"two-width passing bay "+Arrays.toString(bay)+" nodes="+count);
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
        int expectedWrites=p.sectors().stream().mapToInt(MinePilotPlan.Sector::nonAir).sum();
        require(job.writes()==expectedWrites,"fresh actual writes equal final nonair count");
        verifyOre(p);verifyStatic(p);verifyRoutes(p,"full");
        // This direct block mutation is a test fixture, not the game's regen
        // or the staged builder. It deliberately exercises real full/half/empty shapes.
        var removed=new HashSet<BlockPos>();int i=0;
        for(var q:p.ore().keySet())if((i++&1)==0){
            require(p.mineable(q),"half mutation restricted to own ore mask");
            require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"half mask test");
            removed.add(q);
        }
        require(removed.size()==1722,"exact half");
        for(var e:p.ore().entrySet())require(removed.contains(e.getKey())?level.getBlockState(e.getKey()).isAir()
                :level.getBlockState(e.getKey()).equals(e.getValue()),"half actual state "+e.getKey());
        verifyStatic(p);verifyRoutes(p,"half");
        for(var q:p.ore().keySet()){
            require(p.mineable(q),"empty mutation restricted to own ore mask");
            if(!level.getBlockState(q).isAir())require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"empty mask test");
            require(level.getBlockState(q).isAir(),"empty actual state");
        }
        verifyStatic(p);verifyRoutes(p,"empty");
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
        System.out.println("MG_REAL_MASK_CYCLE1_OK mine="+l.mineId()+" slots=3444 static_preserved=true staged_builder_writes="+job.writes());
    }
