package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The martial eagle (M9 savanna land animals, 2026-11-29, {@code docs/plans/martial-eagle-game.md}; its model and clips from
 * the model workshop, {@code tools/martial_eagle_models.py}, {@code tools/martial_eagle_anims.py}, the card
 * {@code docs/handoff/martial_eagle.md}). Animals are fun first: inspired by the real martial eagle (<i>Polemaetus
 * bellicosus</i>), every number my pick.
 * <p>
 * Three layers, as every animal's: its mind ({@link EagleMind}: its day, its perch, its hunt, its meal, its shyness), its
 * legs in the air ({@link EagleFlight}: flight the game places, no physics), and its body here (what it is doing, synced
 * as one byte, and the clip each doing plays, blended 8 ticks as the card's checks were made). Its hunt on the scrub hare
 * ends in the approved duet {@code eagle_snatch} (framework {@link Duets}; its table is this animal's, the hare its
 * partner B), which it flies into from its stoop ({@link Duets.Stage#flyIn}).
 */
public class MartialEagleEntity extends PathfinderMob implements GeoEntity, HasLife, Duets.Dancer, com.antcolonies.debug.FilmFacts {
    /**
     * What it is doing (synced): each doing plays its clip ({@link #DOING_CLIPS}). Neon's flight set (2026-11-29): it climbs
     * nose up ({@link #CLIMB}), glides fast and tucked between thermals and home ({@link #GLIDE_FAST}), and soaring level it
     * now and then looks down for prey, flaps twice, rides out a gust or calls (the four glide one-shots). Sitting on her
     * egg (2026-11-30 evening, Neon's clips): she sits down on it ({@link #SIT_DOWN}), broods ({@link #INCUBATE}), turns
     * it now and then ({@link #EGG_TURN}) and stands up off it ({@link #STAND_UP}). Building (2026-11-30 night, Neon's
     * clips): it picks up a stick ({@link #STICK_GATHER}) or plucks a dry grass tuft ({@link #GRASS_GATHER}), flies home
     * with it in its beak ({@link #CARRY_STICK}, {@link #CARRY_GRASS}) and works it into its nest ({@link #PLACE_STICK},
     * {@link #PLACE_GRASS}). Food for the chick (2026-12-01, Neon's clips): the male carries a hare home in his talons,
     * flapping while he climbs with it ({@link #CARRY_FLAP}) and gliding ({@link #GLIDE_CARRY}), drops it on the nest as
     * he lands ({@link #LAND_CARRY}), and she feeds the chick from it ({@link #FEED_CHICK}).
     */
    public static final byte PERCH = 0, PERCH_ALERT = 1, PERCH_CALL = 2, PERCH_PREEN = 3, PERCH_ROUSE = 4, TAKEOFF = 5,
            FLAP = 6, SOAR = 7, BANK_LEFT = 8, BANK_RIGHT = 9, STOOP = 10, STRIKE = 11, LAND = 12, STAND = 13, MANTLE = 14,
            FEED = 15, LIFT_OFF = 16, CLIMB = 17, GLIDE_FAST = 18, GLIDE_SCAN = 19, GLIDE_FLAP = 20, GLIDE_GUST = 21,
            GLIDE_CALL = 22, SIT_DOWN = 23, INCUBATE = 24, EGG_TURN = 25, STAND_UP = 26, STICK_GATHER = 27, CARRY_STICK = 28,
            PLACE_STICK = 29, GRASS_GATHER = 30, CARRY_GRASS = 31, PLACE_GRASS = 32, CARRY_FLAP = 33, GLIDE_CARRY = 34,
            LAND_CARRY = 35, FEED_CHICK = 36;
    static final String[] DOING_CLIPS = {"perch_idle", "perch_alert", "perch_call", "perch_preen", "perch_rouse", "takeoff",
            "fly_flap", "soar_glide", "bank_left", "bank_right", "stoop_dive", "stoop_strike", "land_flare", "idle", "mantle",
            "mantle_feed", "mantle_takeoff", "fly_climb", "glide_fast", "glide_scan", "glide_flap_burst", "glide_gust",
            "glide_call", "nest_sit_down", "nest_incubate", "nest_egg_turn", "nest_stand_up", "stick_gather", "fly_carry_stick",
            "nest_place_stick", "grass_gather", "fly_carry_grass", "nest_place_grass", "fly_carry_flap", "glide_carry",
            "land_carry", "nest_feed_chick"};
    /**
     * What it carries in its beak (synced; drawn by {@code client/MartialEagleRenderer}): nothing, a stick of one of the
     * ground sticks' four looks ({@code block/EagleStickBlock}), or a dry grass tuft; or, in its talons, a hare for its
     * chick ({@link #LOAD_HARE}, the hare itself {@link #carriedHare}).
     */
    public static final byte LOAD_NONE = 0, LOAD_FORK = 1, LOAD_THORN = 2, LOAD_GREEN = 3, LOAD_SCATTER = 4, LOAD_GRASS = 5,
            LOAD_HARE = 6;

    /** The model is drawn at half its size (the card: 1.25 blocks tall perched at 0.5). */
    public static final float MODEL_SCALE = 0.5F;
    /** The clips' blend (ticks): the card's verified 8 (read by {@code tools/clip_check.py}). */
    public static final int BLEND = 8;
    /** Drawn this far off (blocks): it soars high; Minecraft would draw its box only to about 60. */
    static final double DRAW_DISTANCE = 160.0;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(MartialEagleEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(MartialEagleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(MartialEagleEntity.class);
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(MartialEagleEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Byte> DATA_LOAD = SynchedEntityData.defineId(MartialEagleEntity.class, EntityDataSerializers.BYTE);
    /** The hare it carries in its talons (its entity id, -1 none; drawn at its feet by its renderer). */
    private static final EntityDataAccessor<Integer> DATA_PREY = SynchedEntityData.defineId(MartialEagleEntity.class, EntityDataSerializers.INT);

    /** Its duets (the swoop on the scrub hare), read from its own table; the hare plays its part from the same one. */
    public static final Duets DUETS = Duets.of(MartialEagleEntity.class, SavannaMod.MODID, "martial_eagle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Set on its place by its game code (a duet), not moving there itself: nothing pushes it. */
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, DUETS, DATA_DUET, placement);
    final EagleFlight flight = new EagleFlight(this);
    final EagleMind mind = new EagleMind(this);

    /** The game tick its doing started. */
    int doingSince;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;
    /** Drawing only: the last tick it moved over the ground (standing: walking or still). */
    private int movedTick = -100;

    /** Its tree (a giant tree's foot, or the column of the perch an egg's eagle found), and its perch (the block it stands on). */
    @Nullable
    BlockPos home;
    @Nullable
    BlockPos perch;
    /** The game day it last ate (it hunts once a day at most). */
    long fedDay = Long.MIN_VALUE;
    /**
     * Its nest (in its tree's fork: {@code worldgen/EagleNests}), its mate (the pair's other: both kept), and whether it
     * is a fledgling leaving for a range of its own far off ({@link #fledge}: gone once no one is near; never one a player
     * keeps, {@link #kept}). 2026-11-30.
     */
    @Nullable
    BlockPos nest;
    @Nullable
    java.util.UUID mate;
    boolean leaving;
    /**
     * Before each egg (2026-11-30 night): whether she has brought her fresh load of dead grass to line the nest with, and
     * whether he has brought the nest's next step (till 32: a nest grows deeper over the years). Both start again when
     * she lays.
     */
    boolean relined, toppedUp;
    /**
     * Food for the chick (2026-12-01): the hare he carries (kept by its id across a save), and how many hares he has brought
     * his chick on which day (he brings it {@link EagleMind#CHICK_MEALS} a day, then hunts for himself).
     */
    @Nullable
    java.util.UUID preyId;
    /** Ticks in a row its hare was not found: it may lie in a piece of land that loads a little later than its own. */
    private int preyLost;
    long broughtDay = Long.MIN_VALUE;
    int brought;
    /** A fledgling's range is this far off its nest (blocks), the way it happens to go. */
    static final double LEAVE_FAR = 400.0;
    /**
     * The pale young eagle (stage 3, 2026-11-30 evening; Neon's juvenile coat): a fledged chick is a teen of its life
     * file, and stays round its nest tree this long (3 days, my pick; real ones stay weeks) before it leaves for good;
     * meanwhile its range and soaring height are these (short practice flights round its tree; my picks).
     */
    public static final int HOME_TICKS = 3 * 24000;
    static final double YOUNG_RANGE = 24.0, YOUNG_SOAR = 14.0;
    /**
     * Led by a game test or the film camera ("Led:1b"): its mind is off, so only what it is sent to do moves it.
     */
    public boolean led;
    /** Its range and soaring height over the ground (blocks; tests set smaller ones so it stays over its own arena). */
    public double range = EagleMind.RANGE, soarHeight = EagleMind.SOAR_HEIGHT;

    /**
     * Where its eyes go when it perches or stands (drawn only, {@code client/MartialEagleModel}): a player or a big animal
     * moving within 24 blocks, a hare within 32 (my picks).
     */
    public final Attention attention = new Attention(32.0, MartialEagleEntity::catchesEye);

    public MartialEagleEntity(EntityType<? extends MartialEagleEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 16.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        // (none: its mind, EagleMind, decides what it does; its flight places it)
    }

    @Override
    public AnimalLife life() {
        return life;
    }

    @Override
    public Duets.Player duet() {
        return duet;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, PERCH);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_LOAD, LOAD_NONE);
        builder.define(DATA_PREY, -1);
        Duets.Player.define(builder, DATA_DUET);
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /** Starts a doing and its clip; a one-shot started again plays from its start (the same loop goes on as it is). */
    public void setDoing(byte doing) {
        if (doing == doing() && !oneShot(doing)) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
    }

    /** Ticks since its doing started. */
    int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into its doing's clip it is (clip ticks; below 0 while the clip is being blended into). */
    int clipTick() {
        return doingFor() - BLEND;
    }

    /** A doing whose clip plays once (its clip file says so). */
    static boolean oneShot(byte doing) {
        return doing >= 0 && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** How long a one-shot doing lasts (ticks: its blend in, then its clip). */
    static int doingTicks(byte doing) {
        return clips().ticks(DOING_CLIPS[doing]) + BLEND;
    }

    /** Whether a one-shot doing has played out. */
    boolean doingDone() {
        byte d = doing();
        return oneShot(d) && doingFor() >= doingTicks(d);
    }

    /**
     * Whether its looping doing's clip passed tick {@code at} of its loop this tick (a sound on the clip's own beat: the
     * loop plays at {@link #loopRate}, after the blend, as the body's player plays it).
     */
    boolean loopPassed(int at) {
        int len = clips().ticks(DOING_CLIPS[doing()]);
        double now = (doingFor() - BLEND) * loopRate(), before = now - loopRate();
        return len > 0 && now >= 0 && Math.floor((now - at) / len) > Math.floor((before - at) / len);
    }

    /** Whether it is on its perch (any perched doing). */
    public boolean perched() {
        return perchedDoing(doing());
    }

    /** Whether it is in the air (flying, soaring, stooping, landing or taking off): its flight places it, no gravity. */
    public boolean airborne() {
        return isNoGravity() && !perchedDoing(doing());
    }

    static boolean perchedDoing(byte d) {
        return d <= PERCH_ROUSE || d >= SIT_DOWN && d <= STAND_UP || placingDoing(d) || d == FEED_CHICK;
    }

    /** Whether it is working a stick or a tuft into its nest. */
    static boolean placingDoing(byte d) {
        return d == PLACE_STICK || d == PLACE_GRASS;
    }

    /** What it carries in its beak ({@link #LOAD_NONE} and the rest; both sides). */
    public byte load() {
        return entityData.get(DATA_LOAD);
    }

    void setLoad(byte load) {
        entityData.set(DATA_LOAD, load);
    }

    /** The hare it carries in its talons (both sides; null with none, or not yet known here). */
    @Nullable
    public ScrubHareEntity carriedHare() {
        int id = entityData.get(DATA_PREY);
        return id >= 0 && level().getEntity(id) instanceof ScrubHareEntity h ? h : null;
    }

    /** Takes a hare up in its talons, or lets it go (null). */
    void carry(@Nullable ScrubHareEntity hare) {
        entityData.set(DATA_PREY, hare == null ? -1 : hare.getId());
        preyId = hare == null ? null : hare.getUUID();
        preyLost = 0;
        setLoad(hare == null ? LOAD_NONE : LOAD_HARE);
    }

    /** Whether it carries a hare in its talons. */
    public boolean carriesHare() {
        return load() == LOAD_HARE;
    }

    /** Whether it carries a dry grass tuft (else a stick, if anything). */
    public boolean carriesGrass() {
        return load() == LOAD_GRASS;
    }

    /** Whether it is sitting on its egg (sitting down, brooding or turning it; standing up is not sitting). */
    public static boolean sittingDoing(byte d) {
        return d >= SIT_DOWN && d <= EGG_TURN;
    }

    /** Whether she is sitting on her egg now (tests). */
    public boolean sitting() {
        return sittingDoing(doing());
    }

    /** Her next turn of her egg comes now (tests). */
    public void turnEggNowForTests() {
        mind.turnEggNow();
    }

    /** Whether it is on or over a kill (mantling, feeding, or leaving it). */
    public boolean onKill() {
        byte d = doing();
        return d == MANTLE || d == FEED;
    }

    /** The game day now (its meals are counted in days), from the one shared day clock. */
    long day() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) / 24000L;
    }

    /** The time of day now (0 to 23999, 0 = 6:00), from the one shared day clock. */
    long dayTime() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
    }

    // --- what catches its eye ------------------------------------------------------------------------------------------

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof ScrubHareEntity) {
            return distance < 32.0 ? 0.8 : 0;
        }
        if (seen instanceof Player p) {
            return !p.isSpectator() && distance < 24.0 ? 0.5 : 0;
        }
        return moving && seen.getBbWidth() > 0.6F && distance < 24.0 ? 0.3 : 0;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        Duets.Step played = duet.tick();                // (on its duet's spot this tick, both sides: before the placement)
        placement.afterTick();
        double dx = getX() - xo, dz = getZ() - zo;
        if (dx * dx + dz * dz > 1.0E-4) {
            movedTick = tickCount;
        }
        if (!level().isClientSide && leaving && (tickCount + getId()) % 40 == 0 && !kept() && outOfSight()) {
            discard();                                  // a fledgling gone off to a range of its own
            return;
        }
        if (level().isClientSide) {
            if (isNoGravity() || duet.on()) {
                yBodyRot = getYRot();                    // in the air its body faces its way (no walking body turn)
                yHeadRot = getYRot();
            }
            attention.tick(this);
            return;
        }
        fallDistance = 0.0F;
        holdPrey();
        if (leaving || youngAtHome() && life.age() >= HOME_TICKS) {     // its days at home are over
            if (!kept()) {
                if (!leaving) {
                    leaveHome();
                }
            } else if (mind.offNest()) {
                settle(leaving ? blockPosition() : nest);
            }
        }
        mind.tick(played);
    }

    /**
     * Whether no player is near enough to see it, spectators too ({@link #DRAW_DISTANCE} over the ground, as far as the game
     * sends it to players).
     */
    private boolean outOfSight() {
        for (Player p : level().players()) {
            double dx = p.getX() - getX(), dz = p.getZ() - getZ();
            if (dx * dx + dz * dz <= DRAW_DISTANCE * DRAW_DISTANCE) {
                return false;
            }
        }
        return true;
    }

    /**
     * A fledgling saved on its way (its land unloaded before it was out of sight, as with a short simulation distance, or the
     * world closed) has left all the same: it does not come back with the land, so none pile up half gone. One a player
     * keeps does.
     */
    @net.neoforged.fml.common.EventBusSubscriber(modid = SavannaMod.MODID)
    public static final class Left {
        private Left() {
        }

        @net.neoforged.bus.api.SubscribeEvent
        public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
            if (event.loadedFromDisk() && event.getEntity() instanceof MartialEagleEntity e && e.leaving && !e.kept()) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * The hare in its talons kept with it: found again by its id after a load (its entity id is new), whichever of the two
     * loads first, let go if it is gone or has fallen meanwhile (a hare held by nobody falls); the hare itself is kept under the eagle (so it is sent to players as the eagle is) and drawn at the eagle's feet.
     */
    private void holdPrey() {
        if (load() != LOAD_HARE) {
            return;
        }
        ScrubHareEntity h = carriedHare();
        if (h == null && preyId != null && level() instanceof net.minecraft.server.level.ServerLevel server
                && server.getEntity(preyId) instanceof ScrubHareEntity found && !found.isRemoved()) {
            entityData.set(DATA_PREY, found.getId());
            h = found;
        }
        if (h == null || h.isRemoved()) {
            if (preyId == null || ++preyLost > ScrubHareEntity.HOLD_LOST) {
                carry(null);                                // (gone: lost in a save, or taken away)
            }
            return;
        }
        if (!h.carried()) {
            carry(null);                                    // (it fell while its eagle was not there: left lying)
            return;
        }
        preyLost = 0;
        h.followCarrier(this);
    }

    /** In the air its flight places it each tick (no physics); on the ground (a kill, an egg's) the game's own. */
    @Override
    public void travel(Vec3 travelVector) {
        if (isNoGravity() && !duet.on()) {
            return;
        }
        super.travel(travelVector);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, net.minecraft.core.BlockPos pos) {
        // (a bird: no fall damage, no landing dust)
    }

    /** Placed (in a duet) or in the air, nothing shoves it off its way, nor does it shove anything. */
    @Override
    public boolean isPushable() {
        return !placement.placed() && !isNoGravity() && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!placement.placed() && !isNoGravity()) {
            super.doPush(other);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) {
            mind.hurt(source);
        }
        return hit;
    }

    /** Dead in the air, it falls. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        ScrubHareEntity h = carriedHare();
        if (h != null) {
            h.letFall();                                    // what it carried falls with it
        }
        carry(null);
        setNoGravity(false);
        duet.cut();
    }

    /** The death clip is played to its end, and it lies a second more before the body goes. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Laid with the land (or from an egg): kept for good. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    /** Its spread wings (3.3 blocks across) and a duet's clip root (up to 1.9 blocks over its box) are drawn outside its box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.8 * getScale(), 2.0 * getScale(), 1.8 * getScale());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off
        }
        life.setUp(false, level.getRandom());
        life.apply();
        setPersistenceRequired();
        return out;
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        if (perch != null) {
            tag.put("Perch", NbtUtils.writeBlockPos(perch));
        }
        tag.putLong("FedDay", fedDay);
        if (led) {
            tag.putBoolean("Led", true);
        }
        if (range != EagleMind.RANGE) {
            tag.putDouble("Range", range);
        }
        if (soarHeight != EagleMind.SOAR_HEIGHT) {
            tag.putDouble("SoarHeight", soarHeight);
        }
        if (nest != null) {
            tag.put("Nest", NbtUtils.writeBlockPos(nest));
        }
        if (mate != null) {
            tag.putUUID("Mate", mate);
        }
        if (leaving) {
            tag.putBoolean("Leaving", true);
        }
        if (load() != LOAD_NONE) {
            tag.putByte("Load", load());
            tag.putInt("Claim", mind.claim());
        }
        tag.putBoolean("Relined", relined);
        tag.putBoolean("ToppedUp", toppedUp);
        if (preyId != null) {
            tag.putUUID("Prey", preyId);
        }
        tag.putLong("BroughtDay", broughtDay);
        tag.putInt("Brought", brought);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        perch = NbtUtils.readBlockPos(tag, "Perch").orElse(null);
        fedDay = tag.contains("FedDay") ? tag.getLong("FedDay") : Long.MIN_VALUE;
        led = tag.getBoolean("Led");
        range = tag.contains("Range") ? tag.getDouble("Range") : EagleMind.RANGE;
        soarHeight = tag.contains("SoarHeight") ? tag.getDouble("SoarHeight") : EagleMind.SOAR_HEIGHT;
        nest = NbtUtils.readBlockPos(tag, "Nest").orElse(null);
        mate = tag.hasUUID("Mate") ? tag.getUUID("Mate") : null;
        leaving = tag.getBoolean("Leaving");
        setLoad(tag.getByte("Load"));
        mind.claim(tag.getInt("Claim"));
        relined = tag.getBoolean("Relined");
        toppedUp = tag.getBoolean("ToppedUp");
        preyId = tag.hasUUID("Prey") ? tag.getUUID("Prey") : null;
        broughtDay = tag.contains("BroughtDay") ? tag.getLong("BroughtDay") : Long.MIN_VALUE;
        brought = tag.getInt("Brought");
        life.apply();
    }

    /** For the in-game camera's recordings: its doing, its mind's phase, its perch and its duet. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("phase", mind.phase().name().toLowerCase(java.util.Locale.ROOT));
        out.put("perch", perch == null ? "" : perch.toShortString());
        Duets.Duet playing = duet.duet();
        out.put("duet", playing == null ? "none" : playing.name());
        out.put("load", load());
        if (playing != null) {
            out.put("duet_tick", duet.clipTick());
        }
    }

    /** What it is about, for tests' messages. */
    public String about() {
        return "doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor() + ", " + mind.about()
                + ", at " + String.format("%.2f %.2f %.2f", getX(), getY(), getZ()) + ", perch " + perch + ", home " + home
                + ", day " + dayTime();
    }

    /**
     * For game tests: the perch an eagle finds on the tree round {@code around} (its mind's rule), where it stands on a
     * perch, whether a perch still stands, and a nest's way in as it reads the world.
     */
    @Nullable
    public static BlockPos findPerchForTests(Level level, BlockPos around, int reach) {
        return EagleMind.findPerch(level, around, reach);
    }

    public static Vec3 perchSpotForTests(Level level, BlockPos perch) {
        return EagleMind.spot(level, perch);
    }

    public static boolean perchStandsForTests(Level level, BlockPos perch) {
        return EagleMind.perchStands(level, perch);
    }

    public static boolean wayInForTests(Level level, BlockPos nest) {
        return EagleMind.lane(level, nest) != null;
    }

    /** For game tests and films: its mind's phase now. */
    public String phaseForTests() {
        return mind.phase().name();
    }

    /** Its home and its perch (set before it first ticks: its tree's foot, and the branch it sits on; worldgen and tests). */
    public void homeForTests(@Nullable BlockPos home, @Nullable BlockPos perch) {
        this.home = home;
        this.perch = perch;
    }

    @Nullable
    public BlockPos perchForTests() {
        return perch;
    }

    /** Its nest (worldgen and tests). */
    public void nestForTests(@Nullable BlockPos nest) {
        this.nest = nest;
    }

    @Nullable
    public BlockPos nestForTests() {
        return nest;
    }

    /** Her fresh lining brought (tests and films: so she lays without fetching one first). */
    public void relinedForTests(boolean relined) {
        this.relined = relined;
    }

    /** A hare killed in its feet, as its swoop leaves one (tests). */
    public void killForTests(ScrubHareEntity hare) {
        mind.killForTests(hare);
    }

    /** Fed for today (tests: so it does not hunt). */
    public void fedForTests() {
        fedDay = day();
    }

    /** Fed on this game day (tests: a day after today, as if the world's clock was set back since). */
    public void fedOnDayForTests(long day) {
        fedDay = day;
    }

    /** How many hares it has brought its chick today (tests). */
    public int broughtForTests() {
        return broughtDay == day() ? brought : 0;
    }

    /** His top-up before this egg brought (tests). */
    public void toppedUpForTests(boolean toppedUp) {
        this.toppedUp = toppedUp;
    }

    /** The step of its nest it fetches a load for now (0 none, -1 her lining; tests). */
    public int claimForTests() {
        return mind.claim();
    }

    /** Whether it keeps to its nest now (a female with an egg or a chick there, or about to lay; tests). */
    public boolean keepsNestForTests() {
        return mind.keepsNest();
    }

    /** Whether it is a fledgling leaving for a range of its own. */
    public boolean leaving() {
        return leaving;
    }

    /** Whether it is a pale young eagle (a teen of its life: a fledged chick; both sides, for its coat). */
    public boolean young() {
        return life.stage() == com.antcolonies.animal.LifeStage.TEEN;
    }

    /** Whether it is a young eagle still at home: round its nest tree, roosting on its nest. */
    boolean youngAtHome() {
        return young() && !leaving && nest != null;
    }

    /** Its mate's id, alive or not, loaded or not (tests). */
    @Nullable
    public java.util.UUID mateForTests() {
        return mate;
    }

    /** The pair: each the other's mate, for good. */
    public void pairWith(MartialEagleEntity other) {
        mate = other.getUUID();
        other.mate = getUUID();
    }

    /** Its mate, alive and in loaded land, or null. */
    @Nullable
    MartialEagleEntity mateNow() {
        if (mate != null && level() instanceof net.minecraft.server.level.ServerLevel server
                && server.getEntity(mate) instanceof MartialEagleEntity m && m.isAlive()) {
            return m;
        }
        return null;
    }

    /**
     * A grown chick fledges (2026-11-30; the pale young eagle 2026-11-30 evening): it becomes a young martial eagle of its
     * sex where it stands (a teen of its life: Neon's juvenile coat, 0.84 of its grown size), which stays round its nest
     * tree {@link #HOME_TICKS}: its nest its perch and roost, short practice flights round the tree, no hunting (its
     * parents feed it unseen) and no breeding; then it leaves ({@link #leaveHome}). A chick with no nest left leaves at once.
     * A name it was given stays its own, and then it does not leave ({@link #settle}); a lead on it falls off, and does not
     * keep it (only a name does, or a lead on it while it is tied).
     */
    static void fledge(net.minecraft.server.level.ServerLevel level, MartialEagleChickEntity chick) {
        MartialEagleEntity e = com.antcolonies.savanna.registry.SavannaEntities.MARTIAL_EAGLE.get().create(level);
        if (e == null) {
            return;
        }
        e.moveTo(chick.getX(), chick.getY(), chick.getZ(), chick.getYRot(), 0.0F);
        e.finalizeSpawn(level, level.getCurrentDifficultyAt(chick.blockPosition()), MobSpawnType.BREEDING, null);
        e.life.setUp(false, chick.life().sex(), level.getRandom());
        e.life.setAge(0);                               // a teen: the pale young eagle
        e.setCustomName(chick.getCustomName());
        e.setCustomNameVisible(chick.isCustomNameVisible());
        e.nest = chick.nest;
        e.home = chick.nest != null ? chick.nest : chick.blockPosition();
        e.range = YOUNG_RANGE;
        e.soarHeight = YOUNG_SOAR;
        if (chick.nest == null || !(level.getBlockState(chick.nest).getBlock() instanceof com.antcolonies.savanna.block.EagleNestBlock)) {
            if (e.kept()) {
                e.settle(chick.blockPosition());
            } else {
                e.leaveHome();
            }
        }
        if (chick.isLeashed()) {
            chick.dropLeash(true, true);
        }
        level.addFreshEntity(e);
        chick.discard();
    }

    /**
     * A young eagle leaves home for good: off far ({@link #LEAVE_FAR}) the way it happens to go, for a range of its own;
     * not kept (gone once no one is near, {@link #tick}), so eagles never pile up round a nest. Its nest is kept only to
     * leave it along its open side.
     */
    void leaveHome() {
        double a = getRandom().nextDouble() * Math.PI * 2.0;
        home = BlockPos.containing(getX() + Math.cos(a) * LEAVE_FAR, getY(), getZ() + Math.sin(a) * LEAVE_FAR);
        perch = null;
        range = EagleMind.RANGE;
        soarHeight = EagleMind.SOAR_HEIGHT;
        leaving = true;
    }

    /** Whether a player keeps it: named, or on a lead (a lead just loaded is not tied yet). */
    private boolean kept() {
        return com.antcolonies.animal.PlayersOwn.is(this) || mayBeLeashed();
    }

    /**
     * A young eagle a player keeps does not leave (review R22-40: named, its name was lost, it flew off and was
     * gone): its days at home over, it gives up the nest, so its parents can breed again, and lives on round this place as
     * a grown eagle with no nest does: its own perch, a grown one's range and height, and hunting once it is grown.
     */
    private void settle(BlockPos at) {
        leaving = false;
        nest = null;
        home = at;
        range = EagleMind.RANGE;
        soarHeight = EagleMind.SOAR_HEIGHT;
        mind.settled();
    }

    // --- sounds (vanilla ones, my picks: a whistled call, the rustle of big wings, a scream when hurt) ------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PARROT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F + (random.nextFloat() - 0.5F) * 0.08F;
    }

    /** Its whistled call (the perch call's and the glide call's sound moment, their clips' tick 7). */
    void call() {
        playSound(SoundEvents.PARROT_AMBIENT, 1.6F, 0.55F + random.nextFloat() * 0.1F);
    }

    /** One beat of its big wings (a flap, a takeoff's power beats). */
    void wingBeat() {
        playSound(SoundEvents.PARROT_FLY, 0.6F, 0.5F + random.nextFloat() * 0.1F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(MartialEagleEntity.class, SavannaMod.MODID, "martial_eagle");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> HELD_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SteadyController<MartialEagleEntity> body = new SteadyController<>(this, "body", BLEND, this::animate);
        body.clock((eagle, clip, tick) -> eagle.duet.clock(clip, tick));   // a duet's clip at the duet's moment
        body.setCustomInstructionKeyframeHandler(note -> {
        });         // (the duet clip's stage note is for the tools only)
        controllers.add(body);
    }

    /** How fast its looping clips play: 0.94 to 1.06 of their speed, fixed for each eagle (no two in step). */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.94 + 0.12 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<MartialEagleEntity> state) {
        AnimationController<MartialEagleEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        String duetClip = duet.clip();
        if (duetClip != null) {                         // a duet wins over everything else it does
            return state.setAndContinue(HELD_CLIPS.computeIfAbsent(duetClip, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (oneShot(d)) {
                player.forceAnimationReset();            // a one-shot started (again): from its start
            }
        }
        if (d < 0 || d >= DOING_CLIPS.length) {
            d = PERCH;
        }
        String clip = DOING_CLIPS[d];
        if (oneShot(d)) {
            return state.setAndContinue(HELD_CLIPS.computeIfAbsent(clip, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        if (d == STAND && tickCount - movedTick <= 3) {
            return state.setAndContinue(WALK);
        }
        if (d != STOOP) {
            player.setAnimationSpeed(loopRate());
        }
        return state.setAndContinue(clips().anim(clip));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
