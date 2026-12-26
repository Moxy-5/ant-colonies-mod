package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.entity.load.CarriedLoad;
import com.antcolonies.savanna.animal.PulledLegs;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A bug driver ants have killed, coming apart (docs/plans/driver-ants-behaviour.md, step 3): first whole, with the ants still at its legs, then
 * without the parts that were carried off. Or one part alone, dropped on the way, or laid down at home. What still lies free smells, and
 * whoever smells it comes and takes some; what was laid down at home was counted there and is nobody's any more. It is no carcass of the
 * savanna's ({@code RemainsEntity}): the scavengers leave it to the ants.
 */
public class BugInPieces extends Entity implements GeoEntity, JawHeld {
    /** Free parts smell so far (blocks), and lie this long at most; at home a part lies this long till it is eaten (ticks). My picks. */
    static final double SMELLS = 10.0;
    /**
     * What still lies there smells one block farther every so many ticks, up to so far: a cricket that ran before they had it lay 11 to 15 blocks beside their road, nobody
     * smelt it all night, and the whole raid stayed out for it till long after sunrise (measured 24 December 2026).
     */
    private static final int SPREADS = 100;
    private static final double SMELLS_MOST = 30.0;
    private static final int LIES = 24000, EATEN_AFTER = 600;

    private static final EntityDataAccessor<String> DATA_LOOK = SynchedEntityData.defineId(BugInPieces.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_COAT = SynchedEntityData.defineId(BugInPieces.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(BugInPieces.class, EntityDataSerializers.FLOAT);
    /** A bit for every part still there. */
    private static final EntityDataAccessor<Integer> DATA_PARTS = SynchedEntityData.defineId(BugInPieces.class, EntityDataSerializers.INT);
    /** One part by itself, as it came out of an ant's jaws: where they had it is its own place. */
    private static final EntityDataAccessor<Boolean> DATA_ALONE = SynchedEntityData.defineId(BugInPieces.class, EntityDataSerializers.BOOLEAN);
    /** Which ants have it by which leg ("by": their numbers in the game, 0: nobody). */
    private static final EntityDataAccessor<CompoundTag> DATA_HELD = SynchedEntityData.defineId(BugInPieces.class, EntityDataSerializers.COMPOUND_TAG);

    /** Those that lie in the loaded land now (the server's; the ants ask here instead of searching the land). */
    private static final List<BugInPieces> LYING = new ArrayList<>();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Who goes for which part or has hold of it (by its bit), and who has it in her jaws. Not saved: after a load they find it anew. */
    private DriverAntEntity[] takes = {};
    private boolean[] holds = {};
    /** So far round from her usual place she stands who goes for it (degrees): something is in the way there. */
    private double[] round = {};
    private boolean served;
    private int age;
    /** Drawing only. */
    @Nullable
    private PulledLegs pulledLegs;

    public BugInPieces(EntityType<? extends BugInPieces> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LOOK, PreyBug.FIELD_CRICKET.look);
        builder.define(DATA_COAT, 0);
        builder.define(DATA_SIZE, 1.0F);
        builder.define(DATA_PARTS, 0);
        builder.define(DATA_ALONE, false);
        builder.define(DATA_HELD, new CompoundTag());
    }

    // --- how one comes to lie there ---

    /** This dead bug from now on, in the same place and pose, with the same ants at its legs. */
    public static void open(SmallCreature dead, PreyBug bug, int coat) {
        if (!(dead.level() instanceof ServerLevel level) || !(SavannaEntities.BUG_IN_PIECES.get().create(level) instanceof BugInPieces body)) {
            return;
        }
        body.is(dead.look(), coat, dead.getScale(), bug.all());
        body.moveTo(dead.getX(), dead.getY(), dead.getZ(), dead.yBodyRot, 0.0F);
        Catch.handOver(dead, body);
        level.addFreshEntity(body);
        dead.discard();
    }

    /** One part by itself, where an ant's jaws let it go, lying the way she looks. {@code served}: at home, counted, and nobody's any more. */
    static void lay(ServerLevel level, BugLoads.Held part, Vec3 at, float yaw, boolean served) {
        BugInPieces one = SavannaEntities.BUG_IN_PIECES.get().create(level);
        if (one == null) {
            return;
        }
        one.is(part.look(), part.coat(), part.size(), 1 << part.part().bit());
        one.entityData.set(DATA_ALONE, true);
        one.served = served;
        one.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        level.addFreshEntity(one);
    }

    private void is(String look, int coat, float size, int parts) {
        entityData.set(DATA_LOOK, look);
        entityData.set(DATA_COAT, coat);
        entityData.set(DATA_SIZE, size);
        entityData.set(DATA_PARTS, parts);
        int most = preyBug().parts().size();
        takes = Arrays.copyOf(takes, most);
        holds = Arrays.copyOf(holds, most);
        round = Arrays.copyOf(round, most);
    }

    // --- what it is (both sides) ---

    public String look() {
        return entityData.get(DATA_LOOK);
    }

    @Override
    public PreyBug preyBug() {
        PreyBug bug = PreyBug.of(look());
        return bug == null ? PreyBug.FIELD_CRICKET : bug;
    }

    public int coat() {
        return entityData.get(DATA_COAT);
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    public int parts() {
        return entityData.get(DATA_PARTS);
    }

    public boolean has(PreyBug.Part part) {
        return (parts() & 1 << part.bit()) != 0;
    }

    /** One part by itself. */
    public boolean alone() {
        return entityData.get(DATA_ALONE);
    }

    /** Laid down at home (the server). */
    public boolean served() {
        return served;
    }

    // --- the ants at it (the server) ---

    /** Every one in this land that has a part nobody has laid down at home yet. */
    public static List<BugInPieces> free(Level level) {
        return LYING.stream().filter(one -> one.level() == level && !one.served && !one.isRemoved()).toList();
    }

    /** The nearest that smells to her and has a part for her. */
    @Nullable
    static BugInPieces smelt(DriverAntEntity ant) {
        BugInPieces nearest = null;
        double least = Double.MAX_VALUE;
        for (BugInPieces one : LYING) {
            double far = one.distanceToSqr(ant), smells = Math.min(SMELLS_MOST, SMELLS + (double) one.age / SPREADS);
            if (far < least && far < smells * smells && one.level() == ant.level() && !one.served && !one.isRemoved() && one.pick(ant) != null) {
                least = far;
                nearest = one;
            }
        }
        return nearest;
    }

    /** The one she already goes for, or was handed; null: none. */
    @Nullable
    static BugInPieces takenBy(DriverAntEntity ant) {
        for (BugInPieces one : LYING) {
            if (!one.isRemoved() && one.level() == ant.level() && one.takenPart(ant) != null) {
                return one;
            }
        }
        return null;
    }

    @Nullable
    PreyBug.Part takenPart(DriverAntEntity ant) {
        for (int bit = 0; bit < takes.length; bit++) {
            if (takes[bit] == ant) {
                return preyBug().parts().get(bit);
            }
        }
        return null;
    }

    /** A leg an ant already has in her jaws, as the bug died in them. */
    void handOver(int leg, DriverAntEntity ant) {
        PreyBug.Part part = preyBug().legPart(leg);
        if (part != null) {
            takes[part.bit()] = ant;
            holds[part.bit()] = true;
            round[part.bit()] = 0.0;
            sayWhoHolds();
        }
    }

    /** Where else she may stand round what she takes (degrees from her usual place), if a wall or a ledge is there. */
    private static final double[] ROUND = {0.0, 45.0, -45.0, 90.0, -90.0, 135.0, -135.0, 180.0};

    /** How far round she has room and ground to stand and take this part; NaN: nowhere. */
    private double room(PreyBug.Part part, DriverAntEntity ant) {
        for (double left : ROUND) {
            Vec3 at = stand(part, ant, 1.0, left);
            var box = ant.getDimensions(ant.getPose()).makeBoundingBox(at.x, getY() + 0.02, at.z);
            if (ant.level().noCollision(ant, box) && !ant.level().noCollision(ant, box.move(0.0, -0.3, 0.0))) {
                return left;
            }
        }
        return Double.NaN;
    }

    /** Nowhere round it is flat ground for her to stand on, as on a slope: she takes this part from as near as she gets. */
    boolean noRoom(PreyBug.Part part) {
        return Double.isNaN(round[part.bit()]);
    }

    /** The part she would take: nobody's, with nothing left before it (but what is hard to get at), near her and about right for her strength. */
    @Nullable
    private PreyBug.Part pick(DriverAntEntity ant) {
        PreyBug.Part best = null;
        double least = Double.MAX_VALUE;
        int still = parts();
        for (PreyBug.Part part : preyBug().parts()) { // (what comes off first is first in the list)
            if (!has(part) || taken(part.bit())) {
                continue;
            }
            boolean hard = Double.isNaN(room(part, ant));
            if (hard) {
                still &= ~(1 << part.bit());
            }
            if ((still & part.before()) != 0) {
                continue;
            }
            double fits = part.weight() > ant.strength() ? 0.25 * part.weight() / ant.strength() : 0.1 * (ant.strength() - part.weight());
            double score = stand(part, ant, 0.0).distanceTo(ant.position()) + fits + (hard ? 1.0 : 0.0);
            if (score < least) {
                least = score;
                best = part;
            }
        }
        return best;
    }

    private boolean taken(int bit) {
        return takes[bit] != null && takes[bit].isAlive() && !takes[bit].isRemoved();
    }

    /** From now on nobody else goes for this part. Null: there is none for her. */
    @Nullable
    PreyBug.Part claim(DriverAntEntity ant) {
        PreyBug.Part part = pick(ant);
        if (part != null) {
            takes[part.bit()] = ant;
            holds[part.bit()] = false;
            round[part.bit()] = room(part, ant);
        }
        return part;
    }

    /** Her jaws have closed on it. */
    void hold(PreyBug.Part part) {
        holds[part.bit()] = true;
        sayWhoHolds();
    }

    boolean holds(PreyBug.Part part) {
        return holds[part.bit()];
    }

    void leave(DriverAntEntity ant) {
        for (int bit = 0; bit < takes.length; bit++) {
            if (takes[bit] == ant) {
                takes[bit] = null;
                holds[bit] = false;
            }
        }
        sayWhoHolds();
    }

    /** It comes off in her jaws: gone from here, and in the same tick hers. */
    CarriedLoad take(PreyBug.Part part) {
        CarriedLoad load = BugLoads.load(new BugLoads.Held(look(), preyBug(), coat(), size(), part));
        entityData.set(DATA_PARTS, parts() & ~(1 << part.bit()));
        takes[part.bit()] = null;
        holds[part.bit()] = false;
        sayWhoHolds();
        if (parts() == 0) {
            discard();
        }
        return load;
    }

    /** Where her jaws have this part; a leg pulled out so far (0: as it lies, 1: straight). */
    Vec3 holdAt(PreyBug.Part part, double pulled) {
        return alone() ? position() : preyBug().hold(part, position(), getYRot(), size(), pulled);
    }

    /** Where she stands with it in her jaws: at a part by itself behind it, as whoever let it go stood. */
    Vec3 stand(PreyBug.Part part, DriverAntEntity ant, double pulled) {
        return stand(part, ant, pulled, takes[part.bit()] == ant ? round[part.bit()] : 0.0);
    }

    private Vec3 stand(PreyBug.Part part, DriverAntEntity ant, double pulled, double left) {
        return PreyBug.from(holdAt(part, pulled), getYRot(), (alone() ? 180.0 : preyBug().standsFrom(part)) + left, JawReach.jaws(ant), 0.0);
    }

    private void sayWhoHolds() {
        int[] by = new int[preyBug().legs.size()];
        for (PreyBug.Part part : preyBug().parts()) {
            if (part.leg() >= 0 && holds[part.bit()] && takes[part.bit()] != null) {
                by[part.leg()] = takes[part.bit()].getId();
            }
        }
        if (!Arrays.equals(by, entityData.get(DATA_HELD).getIntArray("by"))) {
            CompoundTag tag = new CompoundTag();
            tag.putIntArray("by", by);
            entityData.set(DATA_HELD, tag);
        }
    }

    // --- its days ---

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(onGround() ? Vec3.ZERO : new Vec3(motion.x * 0.9, (motion.y - 0.04) * 0.98, motion.z * 0.9));
        move(MoverType.SELF, getDeltaMovement().add(0.0, onGround() ? -0.04 : 0.0, 0.0));
        if (level().isClientSide) {
            return;
        }
        for (int bit = 0; bit < takes.length; bit++) {
            if (takes[bit] != null && !taken(bit)) {
                leave(takes[bit]); // (she died, or her land was unloaded)
            }
        }
        if (parts() == 0 || ++age >= (served ? EATEN_AFTER : LIES)) {
            discard();
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide) {
            LYING.add(this);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!level().isClientSide) { // (in single player both sides share this list, and a player's copy equals the server's one)
            LYING.remove(this);
        }
    }

    /** The world was closed. */
    public static void clear() {
        LYING.clear();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        String look = tag.getString("look");
        PreyBug bug = PreyBug.of(look);
        if (bug == null) {
            return; // (nothing of it is there: gone at its first tick)
        }
        is(look, Mth.clamp(tag.getInt("coat"), 0, bug.coats.length - 1), tag.getFloat("size"), tag.getInt("parts") & bug.all());
        entityData.set(DATA_ALONE, tag.getBoolean("alone"));
        served = tag.getBoolean("served");
        age = tag.getInt("age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("look", look());
        tag.putInt("coat", coat());
        tag.putFloat("size", size());
        tag.putInt("parts", parts());
        tag.putBoolean("alone", alone());
        tag.putBoolean("served", served);
        tag.putInt("age", age);
    }

    // --- drawing ---

    @Override
    public int pulledBy(int leg) {
        int[] by = entityData.get(DATA_HELD).getIntArray("by");
        return leg < by.length ? by[leg] : 0;
    }

    @Override
    public PulledLegs pulledLegs() {
        if (pulledLegs == null) {
            pulledLegs = new PulledLegs(preyBug().legs.size(), true);
        }
        return pulledLegs;
    }

    @Override
    public double drawnSize() {
        return Math.max(0.05, size());
    }

    @Override
    public Vec3 drawnAt(float partialTick) {
        return getPosition(partialTick);
    }

    @Override
    public float drawnYaw(float partialTick) {
        return getYRot(); // (it never turns; and just made, the turn before is not known here)
    }

    @Override
    public int ticks() {
        return tickCount;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = 48.0 * getViewScale();
        return distanceSqr < reach * reach;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // (it lies as it was made)
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
