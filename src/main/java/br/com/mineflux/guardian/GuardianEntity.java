package br.com.mineflux.guardian;

import br.com.mineflux.core.GuardianEncounter;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Physical, temporary manifestation: no authority to award, damage, drop, or edit terrain. */
public final class GuardianEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> GEM = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TELL = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BEAT = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TX = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TZ = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CX = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CZ = SynchedEntityData.defineId(GuardianEntity.class,EntityDataSerializers.FLOAT);

    public GuardianEntity(EntityType<? extends GuardianEntity> type, Level level) {
        super(type,level);
        setNoAi(true);
        setNoGravity(true);
        setSilent(true);
        noPhysics=true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(GEM,0);b.define(PHASE,0);b.define(TELL,0);b.define(STAGE,0);b.define(BEAT,0);
        b.define(AGE,0);b.define(DURATION,1);b.define(TX,0F);b.define(TZ,0F);
        b.define(CX,0F);b.define(CZ,0F);
    }
    public int gemOrdinal(){return entityData.get(GEM);}
    public int phase(){return entityData.get(PHASE);}
    public int tell(){return entityData.get(TELL);}
    public int stage(){return entityData.get(STAGE);}
    public int beat(){return entityData.get(BEAT);}
    public int phaseAge(){return entityData.get(AGE);}
    public int phaseDuration(){return entityData.get(DURATION);}
    public double targetX(){return entityData.get(TX);}
    public double targetZ(){return entityData.get(TZ);}
    public double cueX(){return entityData.get(CX);}
    public double cueZ(){return entityData.get(CZ);}

    /** Only GuardianService calls this, after it computes state from authoritative world observations. */
    void pose(GuardianEncounter e,long now,boolean force){
        if(!(level() instanceof ServerLevel))return;
        if(!force&&now%5!=0&&phase()==e.phase()&&tell()==e.tell()&&stage()==e.stage()&&beat()==e.beat())return;
        entityData.set(GEM,e.gemOrdinal());
        entityData.set(PHASE,e.phase());
        entityData.set(TELL,e.tell());
        entityData.set(STAGE,e.stage());entityData.set(BEAT,e.beat());
        entityData.set(AGE,(int)Math.clamp(now-e.phaseStarted(),0L,16000L));
        entityData.set(DURATION,(int)Math.clamp(e.phaseEnds()-e.phaseStarted(),1L,16000L));
        entityData.set(TX,(float)e.targetX());entityData.set(TZ,(float)e.targetZ());
        entityData.set(CX,(float)e.cueX());entityData.set(CZ,(float)e.cueZ());
    }
    /** Alternate physical arena presentation only: private route markers never enter the public rig. */
    void poseAscension(br.com.mineflux.core.ascension.AscensionEncounter encounter,long now){
        if(!(level() instanceof ServerLevel))return;
        var v=encounter.view();
        int defense=v.guard()==null?5:switch(v.guard()){
            case BULWARK->0;case LOCK->1;case MIRROR->2;case HUNT->3;case TRACK->5;
        };
        int phase=switch(v.phase()){
            case PACT->0;case TELEGRAPH->1;case OPEN->2;case ESCAPE->3;
            case COMPLETE->4;case FAILED,CANCELLED->5;
        };
        if(now%5!=0&&gemOrdinal()==defense&&phase()==phase&&stage()==v.seals()+1&&tell()==(v.reading()?2:1))return;
        boolean changed=phase()!=phase||stage()!=v.seals()+1||gemOrdinal()!=defense;
        entityData.set(GEM,defense);entityData.set(PHASE,phase);
        entityData.set(TELL,v.reading()?2:1);entityData.set(STAGE,v.seals()+1);
        entityData.set(BEAT,0);
        int rem=(int)Math.clamp(v.phaseRemaining(),0,600);
        int nominal=changed?Math.max(1,rem):Math.max(phaseDuration(),Math.max(1,rem));
        entityData.set(AGE,Math.clamp(nominal-rem,0,nominal));entityData.set(DURATION,nominal);
        entityData.set(TX,(float)encounter.guardianTargetX());entityData.set(TZ,(float)encounter.guardianTargetZ());
        // GuardianCueView's legacy public marker accepts |x|,|z| <= 5 only.
        // The owner gets distinct route/echo/mark geometry via AscensionNet.
        entityData.set(CX,6F);entityData.set(CZ,6F);
    }
    @Override public void tick(){
        if(level() instanceof ServerLevel l&&!br.com.mineflux.hub.LegacyMaintenanceFence.allows(l.getServer()))return;
        if(level() instanceof ServerLevel l && !GuardianService.owns(l,this)){discard();return;}
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setDeltaMovement(Vec3.ZERO);
    }
    @Override public InteractionResult interactAt(Player p,Vec3 hit,InteractionHand hand){
        return mobInteract(p,hand);
    }
    @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
        if(p instanceof ServerPlayer sp&&!br.com.mineflux.hub.LegacyMaintenanceFence.actor(sp))return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp&&hand==InteractionHand.MAIN_HAND)
            GuardianService.interact(sp,this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public boolean hurt(DamageSource source,float amount){return false;}
    @Override public boolean isPushable(){return false;}
    @Override protected void doPush(Entity other){}
    @Override public boolean removeWhenFarAway(double distance){return false;}
}
