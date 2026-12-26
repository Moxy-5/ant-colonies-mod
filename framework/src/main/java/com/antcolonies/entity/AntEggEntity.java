package com.antcolonies.entity;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * An egg of one colony. It just lies on the floor (it falls if the floor goes away), is saved with the world, and
 * disappears when its colony is gone. Once a worker has put it in its place (the nursery, or the queen's room while there is none) it hatches after a while into a larva (see AntLarvaEntity).
 */
public class AntEggEntity extends Entity {
    /** How big it is drawn ({@code SpeciesBodies.eggSize}), told to the players' games. Saved. */
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(AntEggEntity.class, EntityDataSerializers.FLOAT);

    @Nullable
    private UUID colonyId;
    /** The game time when the egg hatches; -1 until it lies in the nursery (the clock starts there). Saved. */
    private long hatchAt = -1;
    /** True once a worker has set the egg down in its place (the nursery, or the queen's room while there is none). Saved. */
    private boolean placed;

    public AntEggEntity(EntityType<? extends AntEggEntity> type, Level level) {
        super(type, level);
    }

    @Nullable
    public UUID getColonyId() {
        return colonyId;
    }

    public void setColonyId(@Nullable UUID colonyId) {
        this.colonyId = colonyId;
    }

    /** The game time when the egg hatches; -1 until it lies in its place (the clock starts there). */
    public long getHatchAt() {
        return hatchAt;
    }

    public void setHatchAt(long gameTime) {
        hatchAt = gameTime;
    }

    public boolean isPlaced() {
        return placed;
    }

    public void setPlaced(boolean placed) {
        this.placed = placed;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SIZE, 1.0F);
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    public void setSize(float size) {
        entityData.set(DATA_SIZE, size);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        colonyId = tag.hasUUID("colony") ? tag.getUUID("colony") : null;
        hatchAt = tag.contains("hatchAt") ? tag.getLong("hatchAt") : -1;
        placed = tag.getBoolean("placed");
        setSize(tag.contains("size") ? tag.getFloat("size") : 1.0F);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (colonyId != null) {
            tag.putUUID("colony", colonyId);
        }
        tag.putLong("hatchAt", hatchAt);
        tag.putBoolean("placed", placed);
        if (size() != 1.0F) {
            tag.putFloat("size", size());
        }
    }

    /** The game time of this one's last server tick (not saved: after a load it has always just come back). */
    private long lastServerTick = Long.MIN_VALUE;

    @Override
    public void tick() {
        if (level() instanceof ServerLevel serverLevel) {
            // Back from being frozen in unloaded land while its colony was away: it is one of the colony's numbers now.
            long now = serverLevel.getGameTime();
            boolean gap = now != lastServerTick + 1;
            lastServerTick = now;
            if ((gap || tickCount % 20 == 0) && com.antcolonies.colony.AwayLife.backFromFrozen(serverLevel, this, colonyId)) {
                return;
            }
        }
        super.tick();
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(0, onGround() ? 0 : (motion.y - 0.04) * 0.98, 0);
        move(MoverType.SELF, getDeltaMovement());
        // Once a second: is the colony still there, is it time to hatch?
        if (level().isClientSide || tickCount % 20 != 0 || colonyId == null || !(level() instanceof ServerLevel level)) {
            return;
        }
        ColonyManager manager = ColonyManager.get(level);
        Colony colony = manager.getColony(colonyId);
        if (colony == null) {
            discard(); // the queen died
            return;
        }
        long now = level.getGameTime();
        if (hatchAt < 0) {
            if (placed || colony.brood().isInNursery(level, blockPosition())) {
                hatchAt = now + colony.profile().brood().hatchTicks(); // a worker put it in its place: the clock starts
            }
        } else if (now >= hatchAt && colony.brood().hatchEgg(level, this)) {
            manager.markChanged();
        }
    }
}
