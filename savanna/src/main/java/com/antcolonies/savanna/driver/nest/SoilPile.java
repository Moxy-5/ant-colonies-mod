package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A loose heap to look at: soil at a wall, or a crumb of food. Never saved. */
public final class SoilPile extends Entity {
    private static final EntityDataAccessor<BlockState> DATA_LOOK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.FLOAT);
    private int ticksLeft;

    public SoilPile(EntityType<? extends SoilPile> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** {@code ticks} 0: until removed. */
    public static SoilPile put(ServerLevel level, Vec3 at, BlockState look, float size, int ticks) {
        SoilPile pile = new SoilPile(SavannaEntities.SOIL_PILE.get(), level);
        pile.setPos(at);
        pile.entityData.set(DATA_LOOK, look);
        pile.setSize(size);
        pile.ticksLeft = ticks;
        level.addFreshEntity(pile);
        return pile;
    }

    /** 0 to 1. */
    public void setSize(float size) {
        entityData.set(DATA_SIZE, size);
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    public BlockState look() {
        return entityData.get(DATA_LOOK);
    }

    @Override
    public void tick() {
        if (!level().isClientSide && ticksLeft > 0 && --ticksLeft == 0) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LOOK, Blocks.DIRT.defaultBlockState());
        builder.define(DATA_SIZE, 1.0F);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
