package com.antcolonies.savanna.animal;

import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaItems;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * What is left of a dead fish (M9 river life, 2026-11-15; {@code docs/DESIGN.md}, "Remains, the crab and the Nile
 * monitor"): meat on the bones in Minecraft's raw-meat style, no blood, lying on its side on the bed.
 *
 * <p>It counts bites the way the algae counts strands: each eater's bite ({@link #bite}) takes one, with a puff of meat
 * bits, and the look drops a stage (fresh, fed on, picked over, bones) each time a third of the bites is gone. It also
 * rots, a bite at a time, so the meat is gone within about a game day even if nothing eats it, and the bones crumble a
 * game day after that: remains never pile up, and nothing has to eat them to live (my picks, to check against the crab's
 * hunger when it comes). A player's hit breaks it at once.
 *
 * <p>The makers: the crocodile, tearing a catfish in two and leaving the front half ({@link Kind#CATFISH_TORN}), and the
 * catfish, whose jaws snap shut early on half the tilapia it catches, the front half falling away ({@link Kind#TILAPIA_HALF});
 * the lions' buffalo ({@link Kind#BUFFALO}); the king baboon spider's chewed ball ({@link Kind#BOLUS}, on land by its burrow);
 * whole fish that die and fish a player kills come later, their numbers tuned in a soak.
 */
public class RemainsEntity extends Entity implements GeoEntity {
    /** The kinds (the front half of a tilapia a catfish bit off, 2026-11-15), their game names (models {@code remains_<name>_<stage>}, {@code tools/remains_models.py game}) and bites (my picks). */
    public enum Kind {
        CATFISH("catfish", 12), CATFISH_TORN("catfish_torn", 9), TILAPIA("tilapia", 6), TILAPIA_HALF("tilapia_half", 3),
        /** A Cape buffalo's carcass (lion step 2, 2026-11-25): 38 bites at size 1, times its size; drawn in its death pose. */
        BUFFALO("buffalo", 38),
        /**
         * An impala's carcass (the cheetah's kill, 2026-12-21, {@code docs/plans/cheetah.md}): 16 bites at size 1; its look is
         * the impala's (ram, ewe or fawn, {@link #GOLDEN} added for the golden coat), drawn in its {@code dead} pose.
         */
        IMPALA("impala", 16),
        /**
         * A gemsbok's body (2026-12-21, {@code docs/plans/gemsbok.md}: what the flats' vultures and hyenas live on): 28 bites
         * at size 1; its look is the gemsbok's (bull, cow or calf), lying as its death clip ends.
         */
        GEMSBOK("gemsbok", 28),
        /**
         * A warthog's body (2026-12-22): 18 bites at a boar's size (my pick); its look is the warthog's (boar, sow or piglet),
         * lying as its death clip ends.
         */
        WARTHOG("warthog", 18),
        /**
         * An elephant's body (2026-12-21, {@code docs/plans/african-elephant.md}): 100 bites at a grown one's size (a feast for
         * a whole clan and flock); its look is the elephant's (bull, cow, tusker or calf), lying as its death clip ends.
         */
        ELEPHANT("elephant", 100),
        /**
         * The ball of a meal's hard bits a king baboon spider pushes out of its burrow after eating (the hunt's step C3,
         * 2026-12-04): drawn at the cricket's size it was chewed from, a third of its body long, on a box of its own size;
         * crickets come to it (3 meals of theirs, my pick).
         */
        BOLUS("bolus", 3);

        public final String name;
        public final int bites;

        Kind(String name, int bites) {
            this.name = name;
            this.bites = bites;
        }

        public static Kind byName(String name) {
            for (Kind k : values()) {
                if (k.name.equals(name)) {
                    return k;
                }
            }
            return CATFISH;
        }
    }

    /** Added to an impala carcass's look: it wore the golden coat. */
    public static final int GOLDEN = 8;
    /** Added to an impala carcass's look: it lies as the lioness's catch leaves it ({@code dead_limp}), not in {@code dead}. */
    public static final int LIMP = 16;

    /** Whether it lies in {@code dead_limp} ({@link #LIMP}). */
    public boolean limp() {
        return kind() == Kind.IMPALA && (look() & LIMP) != 0;
    }

    /** Whether this is a land animal's carcass (its own model in its death pose), not a fish's remains or a bolus. */
    public boolean carcass() {
        return kind() == Kind.BUFFALO || kind() == Kind.IMPALA || kind() == Kind.GEMSBOK || kind() == Kind.WARTHOG || kind() == Kind.ELEPHANT;
    }

    // --- the body eaten away piece by piece (Neon's bodies, docs/handoff/prey_carcasses.md, 2026-12-22) -----------------

    /**
     * The model of the animal this body was, which Neon's bodies are named by ({@code remains_<it>_meaty}, {@code _bones}),
     * or null: remains with no such bodies (the fish, a bolus, an elephant).
     */
    @Nullable
    public String animal() {
        return switch (kind()) {
            case BUFFALO -> BuffaloEntity.calfBody(size()) ? "buffalo_calf" : "buffalo";
            case IMPALA -> ImpalaEntity.Look.values()[Math.min(look() & 7, ImpalaEntity.Look.values().length - 1)].model;
            case GEMSBOK -> GemsbokEntity.Look.byIndex(look()).model;
            case WARTHOG -> warthogLook().model;
            default -> null;
        };
    }

    /** A warthog's body's look. */
    public WarthogEntity.Look warthogLook() {
        return WarthogEntity.Look.values()[net.minecraft.util.Mth.clamp(look(), 0, WarthogEntity.Look.values().length - 1)];
    }

    /** How many times its animal's model's own size it is drawn (as the living animal was). */
    public double drawnSize() {
        return size() * switch (kind()) {
            case BUFFALO -> BuffaloEntity.MODEL_SCALE;
            case IMPALA -> ImpalaEntity.MODEL_SCALE / ImpalaEntity.Look.values()[Math.min(look() & 7, ImpalaEntity.Look.values().length - 1)].share;
            case GEMSBOK -> GemsbokEntity.MODEL_SCALE / GemsbokEntity.Look.byIndex(look()).share;
            case WARTHOG -> WarthogEntity.MODEL_SCALE / warthogLook().share;
            default -> 1.0;
        };
    }

    /**
     * What is gone from it: a bit a piece of its meaty body ({@link CarcassPieces}), and from {@link #BONES_BIT} on a bit a
     * bone of its bare skeleton. 0: whole, still drawn as the animal that died, so nothing changes as the body takes the
     * dead animal's place; the first bite opens it, under the eater's mouth and its puff of meat.
     */
    public int eaten() {
        return entityData.get(DATA_EATEN);
    }

    /** The first bit of {@link #eaten} that is the bare skeleton's (the meaty body has 23 pieces). */
    public static final int BONES_BIT = 24;
    /** Untouched, it lies whole till this share of its meat has rotted (my pick: it opens by itself only late). */
    private static final double OPENS_AT = 0.25;

    /**
     * Its look brought up to the meat gone: as great a share of its pieces off as of its bites, each the nearest to the
     * mouth of those with nothing left over them (no mouth: any).
     */
    private void peel(@Nullable Vec3 mouth) {
        String animal = animal();
        int full = fullBites(), gone = full - bitesLeft();
        if (animal == null || gone <= 0) {
            return;
        }
        CarcassPieces pieces = CarcassPieces.of("remains_" + animal + "_meaty");
        int want = Math.max(1, (int) Math.ceil(pieces.meatPieces() * (double) gone / full)), eaten = eaten();
        double ahead = kind() == Kind.BUFFALO ? BuffaloEntity.DRAW_AHEAD_PX : 0.0;
        while (pieces.meatGone(eaten) < want) {
            int next = pieces.eat(eaten, p -> mouth == null ? random.nextDouble()
                    : com.antcolonies.entity.body.Spots.world(p.middle(), position(), getYRot(), drawnSize(), ahead).distanceToSqr(mouth));
            if (next == eaten) {
                break;
            }
            eaten = next;
        }
        entityData.set(DATA_EATEN, eaten);
    }

    /** Where an eater's mouth is, near enough: ahead of its middle, never past the body's. */
    private Vec3 mouthOf(Entity eater) {
        double r = Math.toRadians(eater instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : eater.getYRot());
        double out = Math.min(eater.getBbWidth(), eater.position().distanceTo(position()));
        return eater.position().add(-Math.sin(r) * out, 0.3 * eater.getBbHeight(), Math.cos(r) * out);
    }

    /** The loose leg bone's piece in every bare skeleton: the last to come off it. */
    public static final String LEG_BONE = "piece_loose_femur";

    /**
     * A bone eater cracks a bone off the bare skeleton (a rib, the other, the loose leg bone), if one is left: that piece's
     * name, or null. What is off is saved, so each comes off a body once.
     */
    @Nullable
    public String snapBone() {
        String animal = animal();
        if (animal == null || bitesLeft() > 0) {
            return null;
        }
        for (CarcassPieces.Piece p : CarcassPieces.of("remains_" + animal + "_bones").pieces()) {
            int bit = 1 << BONES_BIT + p.bit();
            if ((eaten() & bit) == 0) {
                entityData.set(DATA_EATEN, eaten() | bit);
                return p.id();
            }
        }
        return null;
    }

    /** How far a carcass's body reaches from its middle along the way it lies (blocks; half of that to its sides): where its eaters stand. */
    public double bodyReach() {
        return (kind() == Kind.ELEPHANT ? 2.6 : kind() == Kind.BUFFALO ? 1.7 : kind() == Kind.GEMSBOK || kind() == Kind.WARTHOG ? 1.0 : 0.8) * size();
    }

    /** The meat rots to the bones in this long, untouched (ticks: a game day, my pick). */
    public static final int ROTS_TICKS = 24000;
    /** The bones lie this long, then crumble (ticks: a game day, my pick). */
    public static final int BONES_TICKS = 24000;

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(RemainsEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BITES = SynchedEntityData.defineId(RemainsEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(RemainsEntity.class, EntityDataSerializers.INT);
    /** Lying on its other side: its back to the other hand (a tilapia a catfish held on its left side falls away as it lay). */
    private static final EntityDataAccessor<Boolean> DATA_OTHER_SIDE = SynchedEntityData.defineId(RemainsEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_EATEN = SynchedEntityData.defineId(RemainsEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(RemainsEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Ticks since the last bite rotted away, and since it was left as bones. */
    private int rot, bones;

    public RemainsEntity(EntityType<? extends RemainsEntity> type, Level level) {
        super(type, level);
    }

    /** Leaves remains of this kind at a place, lying along a heading (degrees, the fish's head that way), at a fish's size. */
    public static RemainsEntity leave(ServerLevel level, Kind kind, Vec3 at, float yaw, float size) {
        return leave(level, kind, at, yaw, size, TilapiaEntity.EVERYDAY);
    }

    /** The same, in the dead fish's colours (a tilapia's look, {@link TilapiaEntity#look()}: the user, 2026-11-15). */
    public static RemainsEntity leave(ServerLevel level, Kind kind, Vec3 at, float yaw, float size, int look) {
        RemainsEntity remains = SavannaEntities.REMAINS.get().create(level);
        if (remains == null) {
            return null;
        }
        remains.entityData.set(DATA_KIND, kind.ordinal());
        remains.entityData.set(DATA_SIZE, size);
        remains.entityData.set(DATA_BITES, remains.fullBites());
        remains.refreshDimensions();
        remains.entityData.set(DATA_LOOK, look);
        remains.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        remains.setYHeadRot(yaw);
        level.addFreshEntity(remains);
        return remains;
    }

    /** The mud the dead animal wore stays on its body while it is whole. */
    public void muddyAs(Entity animal) {
        com.antcolonies.coat.MudCoat.set(this, com.antcolonies.coat.MudCoat.coverage(animal), com.antcolonies.coat.MudCoat.dryness(animal),
                com.antcolonies.coat.MudCoat.tone(animal));
    }

    /** The bolus model's middle over its feet (the cricket's model px, {@code tools/remains_models.py}). */
    public static final float BOLUS_MIDDLE_PX = 3.5F;

    /**
     * Remains made only to be drawn by another's renderer, never put in the world (the players' side: the bolus in a king
     * baboon spider's jaws, 2026-12-04).
     */
    public static RemainsEntity drawn(Level level, Kind kind) {
        RemainsEntity remains = SavannaEntities.REMAINS.get().create(level);
        if (remains != null) {
            remains.entityData.set(DATA_KIND, kind.ordinal());
            remains.entityData.set(DATA_BITES, remains.fullBites());
        }
        return remains;
    }

    /** Sets the size it is drawn at (remains made only to be drawn). */
    public void drawnAt(float size) {
        if (size() != size) {
            entityData.set(DATA_SIZE, size);
        }
    }

    /** The colours of the fish it was (a tilapia's look, {@link TilapiaEntity#look()}; a catfish has only one). */
    public int look() {
        return entityData.get(DATA_LOOK);
    }

    /** Whether it lies on its other side (drawn mirrored, its back to the other hand). */
    public boolean onOtherSide() {
        return entityData.get(DATA_OTHER_SIDE);
    }

    /** Lays it on its other side. */
    public void lieOnOtherSide() {
        entityData.set(DATA_OTHER_SIDE, true);
    }

    /** A bolus's box: its own small size (the remains' usual box is a fish's, 0.7 wide). */
    private static final net.minecraft.world.entity.EntityDimensions BOLUS_BOX = net.minecraft.world.entity.EntityDimensions.scalable(0.12F, 0.08F);

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return kind() == Kind.BOLUS ? BOLUS_BOX.scale(size()) : super.getDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DATA_KIND.equals(data) || DATA_SIZE.equals(data)) {
            refreshDimensions();
        }
    }

    public Kind kind() {
        int i = entityData.get(DATA_KIND);
        return Kind.values()[i >= 0 && i < Kind.values().length ? i : 0];
    }

    /** Bites of meat left (0: only bones). */
    public int bitesLeft() {
        return entityData.get(DATA_BITES);
    }

    /** The fish's size it came from (1 a usual fish). */
    public float size() {
        return entityData.get(DATA_SIZE);
    }

    /** The look's stage: 1 fresh, 2 fed on, 3 picked over, 4 bones. */
    public int stage() {
        int full = fullBites(), left = bitesLeft();
        return left <= 0 ? 4 : 1 + Math.min(2, (full - left) * 3 / full);
    }

    /** Its bites when fresh: its kind's, a carcass's times its size (a cow about 34, a calf about 15). */
    public int fullBites() {
        Kind k = kind();
        return carcass() ? Math.max(1, Math.round(k.bites * size())) : k.bites;
    }

    /** A carcass's pose in the buffalo's spot table (its death's last frame, {@code tools/spots.py}): its feeding spots lie there. */
    public static final String CARCASS_POSE = "carcass";

    /** The table with the spots lions feed at on such a body (its animal's own), or null: they feed on none like it. */
    @Nullable
    public com.antcolonies.entity.body.Spots feedTable() {
        return switch (kind()) {
            case BUFFALO -> BuffaloEntity.SPOTS;
            case IMPALA -> ImpalaEntity.SPOTS;
            default -> null;
        };
    }

    /**
     * A feeding spot of a buffalo's or an impala's carcass (the Motion Studio phase 3, step 5): where it is in the world, on the carcass's
     * drawn body as it lies (the buffalo's spot table, drawn as {@code RemainsRenderer} draws the carcass: the living
     * buffalo's size and place).
     */
    public Vec3 spotAt(int spot) {
        if (kind() == Kind.IMPALA) {
            return com.antcolonies.entity.body.Spots.world(ImpalaEntity.SPOTS.at(spot, CARCASS_POSE, 0, false), position(), getYRot(), drawnSize(), 0.0);
        }
        return com.antcolonies.entity.body.Spots.world(BuffaloEntity.spotsFor(size()).at(spot, CARCASS_POSE, 0, false), position(), getYRot(),
                BuffaloEntity.MODEL_SCALE * size(), BuffaloEntity.DRAW_AHEAD_PX);
    }

    /** The den of the pride whose lion killed it (a carcass theirs to feed on), or null. */
    @Nullable
    public BlockPos killedBy() {
        return killedBy;
    }

    public void setKilledBy(@Nullable BlockPos den) {
        killedBy = den;
    }

    @Nullable
    private BlockPos killedBy;

    /** The look's stage for remains of this kind with this many bites left. */
    public static int stageOf(Kind kind, int left) {
        return left <= 0 ? 4 : 1 + Math.min(2, (kind.bites - left) * 3 / kind.bites);
    }

    /**
     * Sets up remains found already lying in new land ({@code worldgen/RiverRemainsFeature}): this kind, size and look,
     * on either side, at a random number of bites within the stage, part way through its rotting (so remains made
     * together never change look together), and bones already some way to crumbling (at most half their time).
     */
    public void setUp(Kind kind, float size, int look, int stage, boolean otherSide, net.minecraft.util.RandomSource random) {
        entityData.set(DATA_KIND, kind.ordinal());
        entityData.set(DATA_SIZE, size);
        entityData.set(DATA_LOOK, look);
        entityData.set(DATA_OTHER_SIDE, otherSide);
        java.util.List<Integer> lefts = new java.util.ArrayList<>();
        for (int left = 0; left <= kind.bites; left++) {
            if (stageOf(kind, left) == stage) {
                lefts.add(left);
            }
        }
        int left = lefts.isEmpty() ? kind.bites : lefts.get(random.nextInt(lefts.size()));
        entityData.set(DATA_BITES, left);
        rot = random.nextInt(ROTS_TICKS / kind.bites);
        bones = left == 0 ? random.nextInt(BONES_TICKS / 2) : 0;
    }

    /** Sets how many bites are left (for tests and the command), its look with it. */
    public void setBitesLeft(int left) {
        entityData.set(DATA_BITES, Math.max(0, Math.min(fullBites(), left)));
        peel(null);
    }

    /** How many bites eaters have taken since it was last loaded (its rotting not counted): whether anything gets at it. */
    public int bitesTaken() {
        return bitesTaken;
    }

    private int bitesTaken;

    /** An eater takes a bite: true if there was meat to take. A puff of meat bits flies off, more when the look changes. */
    public boolean bite(Entity eater) {
        int left = bitesLeft();
        if (left <= 0) {
            return false;
        }
        int before = stage();
        entityData.set(DATA_BITES, left - 1);
        bitesTaken++;
        peel(mouthOf(eater));
        puff(stage() != before ? 14 : 6);
        return true;
    }

    private void puff(int count) {
        if (kind() == Kind.BOLUS) {         // a few dark crumbs, no meat (a bolus is a thumbnail's size)
            if (level() instanceof ServerLevel server && count > 0) {
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BROWN_DYE)), getX(), getY() + 0.04,
                        getZ(), Math.max(1, count / 4), 0.03, 0.01, 0.03, 0.01);
            }
            return;
        }
        BloodMist.puff(this, count >= 14 ? 0.8F : 0.45F);     // in the water, a red cloud with the bits (2026-11-23)
        if (level() instanceof ServerLevel server) {
            ItemStack bits = new ItemStack(carcass() ? Items.BEEF
                    : kind() == Kind.TILAPIA || kind() == Kind.TILAPIA_HALF ? SavannaItems.TILAPIA.get() : SavannaItems.CATFISH.get());
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, bits), getX(), getY() + 0.15, getZ(),
                    count, 0.25 * size(), 0.08, 0.25 * size(), 0.04);
        }
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        if (onGround()) {
            setDeltaMovement(0, 0, 0);
        } else if (isInWater()) {
            setDeltaMovement(motion.x * 0.8, Math.max(-0.06, motion.y * 0.9 - 0.008), motion.z * 0.8);   // drifts down to the bed
        } else {
            setDeltaMovement(motion.x * 0.9, (motion.y - 0.04) * 0.98, motion.z * 0.9);
        }
        move(MoverType.SELF, getDeltaMovement());
        if (level().isClientSide) {
            return;
        }
        if (bitesLeft() > 0) {
            if (++rot >= ROTS_TICKS / fullBites()) {
                rot = 0;
                entityData.set(DATA_BITES, bitesLeft() - 1);
                if (eaten() != 0 || bitesLeft() <= fullBites() * (1.0 - OPENS_AT)) {
                    peel(null);
                }
            }
        } else if (++bones >= BONES_TICKS) {
            discard();
        }
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || level().isClientSide || isRemoved()) {
            return false;
        }
        if (source.getEntity() instanceof Player) {
            if (level() instanceof ServerLevel server) {
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE_MEAL)),
                        getX(), getY() + 0.15, getZ(), 10, 0.2 * size(), 0.05, 0.2 * size(), 0.05);
            }
            puff(bitesLeft() > 0 ? 8 : 0);
            level().playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.6F, 1.2F);
            discard();
            return true;
        }
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_BITES, Kind.CATFISH.bites);
        builder.define(DATA_EATEN, 0);
        builder.define(DATA_SIZE, 1.0F);
        builder.define(DATA_OTHER_SIDE, false);
        builder.define(DATA_LOOK, TilapiaEntity.EVERYDAY);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_KIND, Kind.byName(tag.getString("kind")).ordinal());
        entityData.set(DATA_SIZE, tag.contains("size") ? tag.getFloat("size") : 1.0F);
        refreshDimensions();
        killedBy = net.minecraft.nbt.NbtUtils.readBlockPos(tag, "killed_by").orElse(null);
        entityData.set(DATA_LOOK, carcass() ? tag.getInt("look") : tag.contains("look") ? net.minecraft.util.Mth.clamp(tag.getInt("look"), TilapiaEntity.YOUNG, TilapiaEntity.BREEDING) : TilapiaEntity.EVERYDAY);
        entityData.set(DATA_OTHER_SIDE, tag.getBoolean("other_side"));
        // a summon with no bites: fresh; its pieces by its look, so after it (a body saved before it had any: any pieces)
        int bites = tag.contains("bites") ? tag.getInt("bites") : fullBites();
        if (tag.contains("eaten")) {
            entityData.set(DATA_BITES, Math.max(0, Math.min(fullBites(), bites)));
            entityData.set(DATA_EATEN, tag.getInt("eaten"));
        } else {
            setBitesLeft(bites);
        }
        rot = tag.getInt("rot");
        bones = tag.getInt("bones");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("kind", kind().name);
        tag.putInt("bites", bitesLeft());
        tag.putInt("eaten", eaten());
        tag.putFloat("size", size());
        tag.putInt("look", look());
        tag.putBoolean("other_side", onOtherSide());
        tag.putInt("rot", rot);
        tag.putInt("bones", bones);
        if (killedBy != null) {
            tag.put("killed_by", net.minecraft.nbt.NbtUtils.writeBlockPos(killedBy));
        }
    }

    /** Drawn about 2 blocks long on a small box: culled by the drawn fish, not the box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        double reach = kind() == Kind.ELEPHANT ? 8.0 : carcass() ? 2.4 : kind() == Kind.BOLUS ? 0.12 : 1.6;   // a carcass is drawn 3.8 blocks long
        return getBoundingBox().inflate(reach * size(), kind() == Kind.ELEPHANT ? 5.0 : carcass() ? 1.0 : 0.3, reach * size());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        // a carcass as far as it is sent (6 chunks); a bolus, a few pixels across, only near (my pick)
        double reach = (carcass() ? 96.0 : kind() == Kind.BOLUS ? 24.0 : 64.0) * getViewScale();
        return distanceSqr < reach * reach;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // still: nothing moves on remains; a carcass holds its one-frame death pose
        controllers.add(new AnimationController<>(this, "pose", 0,
                state -> kind() == Kind.BUFFALO || kind() == Kind.WARTHOG || kind() == Kind.ELEPHANT ? state.setAndContinue(CARCASS)
                        : kind() == Kind.GEMSBOK ? state.setAndContinue(look() == GemsbokEntity.Look.CALF.ordinal() ? CALF : CARCASS)
                        : kind() == Kind.IMPALA ? state.setAndContinue(limp() ? LIMP_DEAD : DEAD) : PlayState.STOP));
    }

    private static final RawAnimation CARCASS = RawAnimation.begin().thenLoop("carcass"), CALF = RawAnimation.begin().thenLoop("carcass_calf"), DEAD = RawAnimation.begin().thenPlayAndHold("dead"),
            LIMP_DEAD = RawAnimation.begin().thenPlayAndHold("dead_limp");

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
