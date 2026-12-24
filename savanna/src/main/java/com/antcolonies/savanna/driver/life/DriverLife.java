package com.antcolonies.savanna.driver.life;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.curtain.CurtainPlan;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What is round the driver ant queen: the living curtain over her, the young at her sides, who stands pressed to her, and
 * how many of the colony are real ants. The colony part {@code driver_life}.
 */
public final class DriverLife {
    /** Seconds the first curtain takes to fill (my pick), and how often the wished number is told to it. */
    private static final int FILLS = 180, TELL_EVERY = 10;
    /** The share of its places taken at 20 ants (at 150: all). */
    private static final float FEWEST = 0.15F;
    /** Beside her line: how far the young lie, and where along her (blocks from her entity's place, ahead). */
    private static final double YOUNG_SIDE = 0.35;
    private static final double[] YOUNG_ALONG = {-0.45, -0.2, -0.7, 0.05};
    /** Where they press to her: ahead of her place, and which side (1: her left). Behind her middle, where her round side meets the clips. */
    private static final double[][] PRESS = {{-0.50, 1}, {-0.62, -1}, {-0.74, 1}, {-0.38, -1}, {-0.62, 1}, {-0.50, -1}, {-0.38, 1}, {-0.74, -1}};
    private static final int PRESS_KEPT = 40;
    /** A queen with nobody left lives this long (seconds: one day of the game; my pick). */
    private static final int ALONE = 1200;

    private final Colony colony;
    @Nullable
    private UUID curtain;
    /** 0 to 1: how far the first curtain has filled. */
    private float filled;
    @Nullable
    private Integer real;
    private boolean realTold;
    private int seconds, alone;
    private final Map<UUID, Integer> places = new HashMap<>();
    private final Map<UUID, long[]> pressing = new HashMap<>();
    private final long[] arrivedAt = new long[PRESS.length];
    private long laidAt;

    public DriverLife(Colony colony) {
        this.colony = colony;
    }

    public static Optional<DriverLife> of(Colony colony) {
        return colony.part(SavannaParts.DRIVER_LIFE);
    }

    /** How many of the colony are real ants near a player, kept over a load. */
    public void setRealAnts(int count) {
        real = Math.max(0, count);
        realTold = false;
    }

    /** The curtain's file is read beside the game, once: on the server's own thread it held the game up for a quarter of a second. */
    private static final java.util.concurrent.CompletableFuture<Void> PLAN_READ = java.util.concurrent.CompletableFuture.runAsync(CurtainPlan::current);

    public void tick(ServerLevel level) {
        seconds++;
        if (real != null && !realTold) {
            colony.population().setStress(real);
            realTold = true;
        }
        DriverHome home = DriverHome.of(colony).orElse(null);
        DriverPlan plan = home == null ? null : home.plan();
        if (plan == null) {
            return;
        }
        beside(level);
        if (PLAN_READ.isDone() && (curtain != null || home.roomReady() && colony.getQueen(level) instanceof DriverAntQueenEntity queen && DriverQueenGoal.liesAt(queen, plan))) {
            hang(level, home, plan);
        }
    }

    // --- the curtain ---

    private void hang(ServerLevel level, DriverHome home, DriverPlan plan) {
        Vec3 middle = plan.point(0.0, 0.0, 0.0);
        if (!LandReady.at(level, BlockPos.containing(middle)) || !level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(middle)))) {
            return;
        }
        LivingCurtain hangs = null;
        for (LivingCurtain one : level.getEntitiesOfClass(LivingCurtain.class, AABB.ofSize(middle, 4.0, 4.0, 4.0))) {
            if (hangs == null || one.getUUID().equals(curtain)) {
                if (hangs != null) {
                    hangs.discard();
                }
                hangs = one;
            } else {
                one.discard();
            }
        }
        boolean fresh = hangs == null;
        if (fresh) {
            hangs = SavannaEntities.LIVING_CURTAIN.get().create(level);
            if (hangs == null) {
                return;
            }
            hangs.moveTo(middle.x, middle.y, middle.z, plan.front().toYRot(), 0.0F);
            hangs.setAtOnce(0, 0); // (it starts at a thousand, and setAnts would let those climb away before our own came)
            tellRoom(hangs, home);
            level.addFreshEntity(hangs);
        } else if (hangs.position().distanceToSqr(middle) > 1.0E-6) { // (one that hung here before, a little out of place)
            hangs.moveTo(middle.x, middle.y, middle.z, plan.front().toYRot(), 0.0F);
        }
        tellRoom(hangs, home);
        hangs.belongTo(colony.getId());
        if (!hangs.getUUID().equals(curtain) || filled < 1.0F) {
            curtain = hangs.getUUID();
            filled = Math.min(1.0F, filled + 1.0F / FILLS);
            ColonyManager.get(level).markChanged();
        }
        boolean out = DriverRaid.of(colony).map(DriverRaid::isOn).orElse(false);
        if (hangs.isNight() != out) {
            hangs.setNight(out);
        }
        int wanted = Math.round(CurtainPlan.current().slots.size() * share(colony.getCount(Caste.WORKER)) * filled);
        if (fresh) {
            hangs.setAtOnce(wanted, 0);
        } else if (hangs.ants() != wanted && seconds % TELL_EVERY == 0) {
            hangs.setAnts(wanted);
        }
    }

    /** How far the room is dug and which holes are open: its ants run about and come and go only there. Just after a load that is not known yet, and it keeps what it saved. */
    private static void tellRoom(LivingCurtain hangs, DriverHome home) {
        AABB dug = home.openRoom();
        boolean left = home.holeOpen(DriverPlan.LEFT), right = home.holeOpen(DriverPlan.RIGHT);
        if (dug.getXsize() > 0.0 && (left || right)) {
            hangs.setRoom((float) dug.minX, (float) dug.maxX, (float) dug.minZ, (float) dug.maxZ, left, right);
        }
    }

    /** The share of the curtain's places a colony of so many fills. */
    static float share(int members) {
        return FEWEST + (1.0F - FEWEST) * Mth.clamp((members - 20) / 130.0F, 0.0F, 1.0F);
    }

    /** The curtain is there in full at once (a colony that has lived here for long). */
    public void fillNow() {
        filled = 1.0F;
    }

    /** Its nest's curtain, if it hangs. */
    @Nullable
    public LivingCurtain curtain(ServerLevel level) {
        return curtain != null && level.getEntity(curtain) instanceof LivingCurtain hangs ? hangs : null;
    }

    public void colonyEnded(ServerLevel level) {
        LivingCurtain hangs = curtain(level);
        if (hangs != null) {
            hangs.discard();
        }
    }

    /** Once a second by the queen: true when she has long been left with nobody at all, no worker and no young. */
    public boolean leftAlone(ServerLevel level) {
        alone = colony.getMemberCount() > 0 || colony.brood().countEggs(level) > 0 || colony.brood().countLarvae(level) > 0 ? 0 : alone + 1;
        return alone > ALONE;
    }

    // --- the young at her sides ---

    /** Every egg and grub lying in the room is put to a place of its own at her side (the shared code leaves them in a block's middle: inside her). */
    void besideNow(ServerLevel level, DriverPlan plan) {
        List<Entity> young = new java.util.ArrayList<>(colony.brood().getEggs(level));
        young.addAll(colony.brood().getLarvae(level));
        places.keySet().removeIf(id -> young.stream().noneMatch(one -> one.getUUID().equals(id)));
        Vec3 ahead = Vec3.directionFromRotation(0.0F, plan.queenYaw());
        List<BlockPos> floor = colony.nest().getAllRoomCells(level);
        for (Entity one : young) {
            if (!floor.contains(one.blockPosition())) {
                continue;
            }
            int place = places.computeIfAbsent(one.getUUID(), id -> free());
            double along = YOUNG_ALONG[place / 2 % YOUNG_ALONG.length] + place / 8 * 0.11, side = place % 2 == 0 ? YOUNG_SIDE : -YOUNG_SIDE;
            Vec3 at = plan.queenPlace().add(ahead.x * along - ahead.z * side, 0.0, ahead.z * along + ahead.x * side);
            if (Mth.square(one.getX() - at.x) + Mth.square(one.getZ() - at.z) > 0.03 * 0.03) {
                one.setPos(at.x, one.getY(), at.z);
            }
        }
    }

    public void beside(ServerLevel level) {
        DriverHome.of(colony).filter(DriverHome::roomReady).map(DriverHome::plan).ifPresent(plan -> besideNow(level, plan));
    }

    private int free() {
        for (int i = 0;; i++) {
            if (!places.containsValue(i)) {
                return i;
            }
        }
    }

    // --- who presses to her ---

    /** A place at her side for this ant, on the side the ant is now (not through her): 1 her left, -1 her right. -1 if all are taken. */
    int takePress(UUID ant, long now, int side) {
        pressing.values().removeIf(kept -> now - kept[1] > PRESS_KEPT);
        for (int i = 0; i < PRESS.length; i++) {
            int place = i;
            if (PRESS[i][1] == side && pressing.values().stream().noneMatch(kept -> kept[0] == place)) {
                pressing.put(ant, new long[] {place, now});
                return place;
            }
        }
        return -1;
    }

    void keepPress(UUID ant, long now) {
        long[] kept = pressing.get(ant);
        if (kept != null) {
            kept[1] = now;
        }
    }

    void leavePress(UUID ant) {
        pressing.remove(ant);
    }

    /** An egg came out just now. */
    public void laid(long now) {
        laidAt = now;
    }

    long laidAt() {
        return laidAt;
    }

    /** She is at her place now: true for her neighbour on whose left she pushed in, once. */
    void arrived(int place, long now) {
        arrivedAt[place] = now;
    }

    /** Whether a sister pushed in on the left of the one at this place within the last ticks. */
    boolean pushedAt(int place, long now) {
        // (facing the queen from her left side, the ant's own left is towards the queen's head; from the right side towards her tail)
        double side = PRESS[place][1], next = PRESS[place][0] + side * 0.12;
        for (int i = 0; i < PRESS.length; i++) {
            if (PRESS[i][1] == side && Math.abs(PRESS[i][0] - next) < 0.02 && now - arrivedAt[i] < 100) {
                return true;
            }
        }
        return false;
    }

    static Vec3 pressPoint(DriverAntQueenEntity queen, int place, double off) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, queen.getYRot());
        double along = PRESS[place][0], left = PRESS[place][1] * off;
        return queen.position().add(ahead.x * along + ahead.z * left, 0.0, ahead.z * along - ahead.x * left);
    }

    // --- saving ---

    public void save(CompoundTag tag) {
        CompoundTag life = new CompoundTag();
        if (curtain != null) {
            life.putUUID("curtain", curtain);
        }
        life.putFloat("filled", filled);
        if (real != null) {
            life.putInt("real", real);
        }
        tag.put("driver_life", life);
    }

    public void load(CompoundTag tag) {
        CompoundTag life = tag.getCompound("driver_life");
        curtain = life.hasUUID("curtain") ? life.getUUID("curtain") : null;
        filled = life.getFloat("filled");
        real = life.contains("real") ? life.getInt("real") : null;
        realTold = false;
    }

    public void fillForTests(ServerLevel level) {
        curtain = new UUID(3L, 5L);
        filled = 0.5F;
        real = 40;
    }
}
