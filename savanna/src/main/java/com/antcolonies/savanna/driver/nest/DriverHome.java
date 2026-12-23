package com.antcolonies.savanna.driver.nest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The driver ants' home and its digging: the colony part {@code driver_home}. (Step 0: keeps the plan, digs nothing; the digging session's.) */
public final class DriverHome {
    private final Colony colony;
    @Nullable
    private DriverPlan plan;

    public DriverHome(Colony colony) {
        this.colony = colony;
    }

    public static Optional<DriverHome> of(Colony colony) {
        return colony.part(SavannaParts.DRIVER_HOME);
    }

    public void begin(ServerLevel level, DriverPlan plan) {
        this.plan = plan;
    }

    /** Everything up to that stage, and the heap, at once. */
    public void cutNow(ServerLevel level, int ants) {
    }

    @Nullable
    public DriverPlan plan() {
        return plan;
    }

    public int stage() {
        return 0;
    }

    /** The slope and the start room are finished: the queen may go in. */
    public boolean roomReady() {
        return false;
    }

    public boolean holeOpen(int hole) {
        return false;
    }

    /** From the mouth down to the door cell, both included. */
    public List<BlockPos> holeWay(int hole) {
        return List.of();
    }

    /** The open box in the curtain's coordinates. */
    public AABB openRoom() {
        return new AABB(-2, 0, -1.5, 2, 2, 1.5);
    }

    public boolean hasWorkFor(DriverAntEntity ant) {
        return false;
    }

    /** Digging or carrying now. */
    public boolean isWorking(UUID ant) {
        return false;
    }

    /** For the rescue. */
    public Vec3 nearestFloor(Vec3 from) {
        return plan == null ? from : Vec3.atBottomCenterOf(plan.waitPlace());
    }

    public void tick(ServerLevel level) {
    }

    public void tickAway(ServerLevel level) {
    }

    public void save(CompoundTag tag) {
        if (plan != null) {
            tag.put("driver_plan", plan.save());
        }
    }

    public void load(CompoundTag tag) {
        plan = DriverPlan.load(tag.getCompound("driver_plan")).orElse(null);
    }

    /** Tests: something in every number that is saved. */
    public void fillForTests(ServerLevel level) {
        plan = new DriverPlan(new BlockPos(5, 60, 3), net.minecraft.core.Direction.EAST, 7L, true, 4, 5, new BlockPos(6, 60, 3));
    }
}
