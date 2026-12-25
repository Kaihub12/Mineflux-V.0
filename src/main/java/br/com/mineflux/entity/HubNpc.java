package br.com.mineflux.entity;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.hub.HubData;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.Workshop;
import br.com.mineflux.net.ProgressionService;
import br.com.mineflux.mine.MineManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** NPC fixo do HUB. Descarta-se sozinho se pertencer a uma versão antiga do mapa. */
public class HubNpc extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE =
            SynchedEntityData.defineId(HubNpc.class, EntityDataSerializers.INT);
    private int hubGeneration;

    public HubNpc(EntityType<? extends HubNpc> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoAi(true);
        setSilent(true);
    }

    public void configure(HubLayout.Role role, int generation) {
        entityData.set(ROLE, role.ordinal());
        hubGeneration = generation;
        setCustomName(Component.translatable("npc.mineflux." + role.name().toLowerCase(java.util.Locale.ROOT)));
        setCustomNameVisible(false);
        moveTo(role.pos.x() + 0.5, role.pos.y(), role.pos.z() + 0.5, role.pos.yaw(), 0);
        setYBodyRot(role.pos.yaw());
        setYHeadRot(role.pos.yaw());
    }

    public boolean belongsToGeneration(int generation) { return hubGeneration==generation; }

    public HubLayout.Role role() {
        return HubLayout.Role.byId(entityData.get(ROLE));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Role", entityData.get(ROLE));
        tag.putInt("HubGeneration", hubGeneration);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ROLE, tag.getInt("Role"));
        hubGeneration = tag.getInt("HubGeneration");
        setCustomNameVisible(false);
    }

    @Override
    public void tick() {
        if(level() instanceof ServerLevel scope && !br.com.mineflux.hub.LegacyMaintenanceFence.allows(scope.getServer()))return;
        if(level() instanceof ServerLevel l && l.dimension()==br.com.mineflux.hub.HubManager.HUB && !br.com.mineflux.hub.HubManager.isCurrentHub(l))return;
        // Native super.tick may invoke mod callbacks reentrantly. Do not allow a fence
        // to be armed between that native update and this tick's managed writes.
        if(level() instanceof ServerLevel serverLevel&&br.com.mineflux.hub.LegacyMaintenanceFence.needsWriteScope(serverLevel.getServer())){
            try(var write=br.com.mineflux.hub.LegacyMaintenanceFence.beginWrite(serverLevel.getServer())){tickUnheld();}
        }else tickUnheld();
    }
    private void tickUnheld(){
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (hubGeneration > 0 && tickCount % 40 == 0 && HubData.get(server).generation() != hubGeneration) {
                discard();
                return;
            }
            if (tickCount % 2 == 0) {
                Player nearest = server.getNearestPlayer(this, 7.0);
                float baseYaw = role().pos.yaw();
                float yaw = baseYaw;
                if (nearest != null && !nearest.isSpectator()) {
                    double dx = nearest.getX() - getX();
                    double dz = nearest.getZ() - getZ();
                    yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
                }
                float torso = baseYaw + Math.clamp(net.minecraft.util.Mth.wrapDegrees(yaw - baseYaw), -22F, 22F);
                setYBodyRot(net.minecraft.util.Mth.approachDegrees(yBodyRot, torso, 3F));
                float headYaw=torso+Math.clamp(net.minecraft.util.Mth.wrapDegrees(yaw-torso),-40F,40F);
                setYHeadRot(net.minecraft.util.Mth.approachDegrees(getYHeadRot(),headYaw,5F));
            }
        }
    }

    @Override
    public InteractionResult interactAt(Player player, net.minecraft.world.phys.Vec3 hit, InteractionHand hand) {
        return mobInteract(player, hand);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(serverPlayer))return InteractionResult.PASS;
            if(level().dimension()==br.com.mineflux.hub.HubManager.HUB && !br.com.mineflux.hub.HubManager.inHub(serverPlayer))return InteractionResult.PASS;
            swing(InteractionHand.MAIN_HAND, true);
            serverPlayer.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(),
                    net.minecraft.sounds.SoundSource.NEUTRAL, 0.50F, 1.20F);
            if (role() == HubLayout.Role.CURATOR) {
                br.com.mineflux.net.Curator.show(serverPlayer, true);
            } else if (role() == HubLayout.Role.ENGINEER) {
                Workshop.show(serverPlayer, true);
            } else if (role() == HubLayout.Role.MERCHANT) {
                MineManager.show(serverPlayer, true);
            } else if (role() == HubLayout.Role.PROGRESSION) {
                ProgressionService.showFromNpc(serverPlayer, true);
            } else {
                if (role() == HubLayout.Role.OPERATOR) {
                    br.com.mineflux.player.Profile.sync(serverPlayer);
                    MineManager.show(serverPlayer, false);
                }
                PacketDistributor.sendToPlayer(serverPlayer, new Network.OpenMenu(role().ordinal()));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
