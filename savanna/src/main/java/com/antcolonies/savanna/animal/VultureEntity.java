package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.animal.Attention;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
 * The vulture (2026-12-21, {@code docs/plans/vulture.md}; Neon's model in three coats and 18 clips, approved by the user
 * 2026-12-19, {@code docs/handoff/vulture.md}): the deadwood flats' bird. Animals are fun first: every number my pick.
 * <p>
 * By day its loose flock circles high in one kettle, over a carcass when there is one within 96 blocks; there they come
 * down one by one, hop up to it, feed and squabble, and leave for whoever is stronger. Between its bouts in the air it
 * sits on the highest perch near; there it roosts through the night and spreads its wings to the morning sun.
 * <p>
 * In the air {@link VultureFlight} places it (no gravity, no pathfinder); on its feet {@link VultureGoals} walk it.
 */
public class VultureEntity extends PathfinderMob implements GeoEntity, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced), each with its clip. Calm is standing, or on the move. Climb to the right bank: its loops in the air. */
    public static final byte CALM = 0, PERCH = 1, BASK = 2, PECK = 3, THREATEN_IN = 4, THREATEN = 5, THREATEN_OUT = 6, TAKEOFF = 7,
            CLIMB = 8, FLAP = 9, SOAR = 10, BANK_LEFT = 11, BANK_RIGHT = 12, LAND = 13, DEATH = 14, DEATH_AIR = 15;
    static final String[] DOING_CLIPS = {"idle", "perch_idle", "sun_bask", "peck_feed", "threaten_in", "threaten", "threaten_out",
            "takeoff", "fly_climb", "fly_flap", "soar_glide", "bank_left", "bank_right", "land", "death", "death_air"};

    /** Its three coats (synced, saved): the crimson the user chose, and one in twenty of each other. */
    public static final byte COAT_CRIMSON = 0, COAT_BLEACHED = 1, COAT_GRIFFON = 2;
    static final float RARE_SHARE = 0.05F;

    /** Neon's card: 1.01 blocks tall, 3.1 across the wings. */
    public static final float MODEL_SCALE = 0.625F;
    /** The clips' blend (ticks): the card's checked 8. */
    public static final int BLEND = 8;
    /** Drawn this far off (blocks), and never removed within this many of a player. */
    static final double DRAW_DISTANCE = 160.0, KEEP_NEAR = 112.0;
    /** Its paces on its feet (blocks a second): its strut and its hop. */
    static final double WALK_PACE = 0.45, HOP_PACE = 1.1;
    static final int WALK_HOLD = 3;
    /** Its stomach ({@link Hunger}): empty this long after a full meal (ticks); this many bites fill one that has just grown hungry. */
    static final int STOMACH = 16000, MEAL = 4;
    static final float BITE = (1.0F - Hunger.PECKISH_ABOVE) / MEAL;
    /** It roosts from 18:30; in the morning each goes up at its own time from 7:30 to 8:30. */
    static final long NIGHT_FROM = 12500L, NIGHT_TO = 23500L, UP_FROM = 1500L, UP_SPREAD = 1000L;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(VultureEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(VultureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(VultureEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    final Gaits gaits = BodyPlans.gaitsOf("vulture");
    private final GaitShift gaitShift = new GaitShift();
    final VultureFlight flight = new VultureFlight(this);

    int doingSince;
    private int movedTick = -100;
    private double stride;
    private int shownDoingId = -1;

    /** Its flock's home (its kettles stand within {@link #range} of it). */
    @Nullable
    BlockPos home;
    final Hunger hunger = new Hunger(STOMACH);
    /** On its feet it goes up after this, and comes down to no meal before this (its ticks). */
    int spellUntil = 100, waryUntil;
    /** Where it was scared off, and when (it perches elsewhere for half a minute). */
    @Nullable
    private Vec3 scaredAt;
    private int scaredTick;
    /** Another vulture threatened it: it keeps off that one till then. */
    @Nullable
    Entity yieldTo;
    int yieldUntil;
    private final Wariness players = new Wariness();
    /** Led by a game test or the film camera ("Led:1b"): its own mind is off. */
    public boolean led;
    /** How far from home its kettles stand, and how high over the ground (tests set smaller ones, to stay over their arena). */
    public double range = 48.0, soarHeight = VultureFlight.HEIGHT;

    /** Where its eyes go on its feet (drawn only, {@code client/VultureModel}): a player within 16 blocks, else anything stirring within 12. */
    public final Attention attention = new Attention(16.0, VultureEntity::catchesEye);

    public VultureEntity(EntityType<? extends VultureEntity> type, Level level) {
        super(type, level);
        moveControl = new HeavyTurn(this, 30.0F);
        hunger.set(level.getGameTime(), Hunger.Mood.HUNGRY);  // (one from an egg or a summon; those the world sends roll theirs)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 14.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        VultureGoals.register(this, goalSelector);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_COAT, COAT_CRIMSON);
    }

    public byte coat() {
        return entityData.get(DATA_COAT);
    }

    public void setCoat(byte coat) {
        entityData.set(DATA_COAT, coat == COAT_BLEACHED || coat == COAT_GRIFFON ? coat : COAT_CRIMSON);
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /** Starts a doing and its clip; the one it is on goes on as it is, unless it is a one-shot that has played out. */
    void setDoing(byte doing) {
        if (doing == doing() && !playedOut()) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
    }

    int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into its doing's clip it is (clip ticks; below 0 while the clip is still being eased into). */
    int clipTick() {
        return doingFor() - BLEND;
    }

    private static boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** Whether its doing is a one-shot that has played out. */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && doingFor() >= clips().ticks(DOING_CLIPS[d]) + BLEND;
    }

    /** What a one-shot of its feet leads into once played out. */
    private static byte after(byte doing) {
        return doing == BASK ? PERCH : doing == THREATEN_IN ? THREATEN : CALM;
    }

    /** Whether its own mind runs, and it is on its feet. */
    boolean onItsFeet() {
        return !led && flight.phase() == VultureFlight.Phase.GROUND;
    }

    Hunger.Mood mood() {
        return hunger.mood(level().getGameTime());
    }

    /** Whether it comes down to a carcass: always, unless it is full (it never hunts). */
    boolean wantsFood() {
        return mood() != Hunger.Mood.FULL;
    }

    /** Whether it is so hungry that it waits on the ground beside a hunter's meal. */
    boolean starving() {
        return mood() == Hunger.Mood.STARVING;
    }

    /** Whether no more goes in: its meal ends. */
    boolean stuffed() {
        return hunger.food(level().getGameTime()) > 1.0F - BITE / 2.0F;
    }

    /** The time of day where it is (0 is 6:00, 1000 an hour), from the one shared day clock. */
    long dayTime() {
        return Math.floorMod(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    boolean roosting() {
        long t = dayTime();
        return t >= NIGHT_FROM && t < NIGHT_TO;
    }

    /** Whether it is morning, before its own time to go up. */
    boolean morning() {
        long t = dayTime();
        return t >= NIGHT_TO || t < UP_FROM + Math.floorMod(getUUID().getLeastSignificantBits(), UP_SPREAD);
    }

    /** The speed setting that moves it this many blocks a second on level land (the honey badger's sum). */
    double speedFor(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** Turned this way, all of it. */
    void face(float yaw) {
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    /** Turns on the spot to face a place; true once it does (within 20 degrees). */
    boolean faceTo(double x, double z) {
        float off = Mth.wrapDegrees(VultureFlight.yawOf(x - getX(), z - getZ()) - yBodyRot);
        face(yBodyRot + Mth.clamp(off, -14.0F, 14.0F));
        return Math.abs(off) < 20.0F;
    }

    // --- whom it gives way to -------------------------------------------------------------------------------------------

    /**
     * How near this one may come before it leaves (blocks; 0: it does not mind it). THE ONE PLACE TO ADD AN ANIMAL IT GIVES
     * WAY TO. A lion lying at rest by its kill is minded only close by, so the flock feeds behind sleeping lions' backs.
     */
    private double givesWayTo(LivingEntity e) {
        if (e instanceof LionEntity lion) {
            return lion.isCub() || lion.doing() == LionEntity.REST ? 3.5 : 10.0;
        }
        if (e instanceof SpottedHyenaEntity hyena) {
            return hyena.isCub() || hyena.down() ? 3.5 : 8.0;
        }
        if (e instanceof CheetahEntity cheetah) {
            return cheetah.hasMeal() ? 8.0 : 0.0;       // (while it has a meal left to eat)
        }
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach();
        }
        if (e instanceof Player p && !p.isSpectator() && !p.isInvisible()) {
            return !players.minds(p, tickCount) ? 2.5 : p.isCrouching() ? 4.0 : 8.0;
        }
        return 0.0;
    }

    /** Whoever is too near a place for it to be there, or null. */
    @Nullable
    LivingEntity threat(Vec3 at) {
        return threat(at, 0.0);
    }

    /** The same, with this much more room to each of them (blocks). */
    @Nullable
    LivingEntity threat(Vec3 at, double more) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(10.0 + more, 6.0, 10.0 + more),
                e -> e != this && e.isAlive() && !(e instanceof VultureEntity))) {
            double reach = givesWayTo(e);
            if (reach > 0.0 && e.distanceToSqr(at) < (reach + more) * (reach + more)) {
                return e;
            }
        }
        return null;
    }

    /** Off its feet, away from whoever scares it; with a roof over it, it walks for the open first. A starving one is soon back. */
    void scared(Entity by) {
        scaredAt = by.position();
        scaredTick = tickCount;
        waryUntil = tickCount + (starving() ? 100 : 400);
        up(by.position());
    }

    /** Whether it was scared off near this place in the last half minute. */
    boolean scaredNear(Vec3 at) {
        return scaredAt != null && tickCount - scaredTick < 600 && scaredAt.distanceToSqr(at) < 20.0 * 20.0;
    }

    /** Off its feet, away from this place (null: the way it faces), or, under a roof, a walk toward the open. */
    void up(@Nullable Vec3 from) {
        if (!flight.takeOff(from) && getNavigation().isDone()) {
            setDoing(CALM);
            Vec3 to = LandRandomPos.getPos(this, 8, 4);
            if (to != null) {
                getNavigation().moveTo(to.x, to.y, to.z, speedFor(HOP_PACE));
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && onItsFeet()) {
            if (source.getEntity() != null) {
                scared(source.getEntity());
            } else {
                up(null);
            }
        }
        return hit;
    }

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof Player p) {
            return Attention.playerInReach(p, distance, 16.0, 8.0) && !p.isSpectator() ? 0.5 : 0;
        }
        return moving && distance < 12.0 ? 1.0 : 0;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            if (isNoGravity()) {
                yBodyRot = getYRot();                        // in the air its body faces its way
                yHeadRot = getYRot();
            } else {
                attention.tick(this);
            }
            return;
        }
        fallDistance = 0.0F;
        if (led || isNoAi() || !isAlive()) {
            return;
        }
        if (home == null) {
            home = blockPosition();
        }
        flight.flock();
        if (!onItsFeet()) {
            flight.tick();
            return;
        }
        byte d = doing();
        if (playedOut()) {
            setDoing(after(d));
        }
        if ((tickCount + getId()) % 10 == 0) {
            LivingEntity near = threat(position());
            if (near != null) {
                scared(near);
            }
        }
    }

    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    double drawnSize() {
        return getScale() * MODEL_SCALE;
    }

    /** In the air its flight places it (no physics); on its feet, and falling dead, the game's own. */
    @Override
    public void travel(Vec3 travelVector) {
        if (!isNoGravity()) {
            super.travel(travelVector);
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        // (a bird: no fall damage, no landing dust)
    }

    @Override
    public boolean isPushable() {
        return !isNoGravity() && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!isNoGravity()) {
            super.doPush(other);
        }
    }

    /** Dead in the air, it crumples and falls. */
    @Override
    public void die(DamageSource source) {
        boolean air = isNoGravity();
        super.die(source);
        if (!level().isClientSide) {
            setDoing(air ? DEATH_AIR : DEATH);
            setNoGravity(false);
        }
    }

    /** Its death clip played to its end, and down on the ground (five seconds at most), it lies a second more. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND + 20 && (onGround() || deathTime > 100) && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Kept near a player, else removed far away (Minecraft's own rule past 128). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    /** Its spread wings, 3.1 blocks across, reach far outside its box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.6, 0.8, 1.6);
    }

    // --- spawning by itself ---------------------------------------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        float coat = level.getRandom().nextFloat();
        setCoat(coat < RARE_SHARE ? COAT_BLEACHED : coat < RARE_SHARE * 2.0F ? COAT_GRIFFON : COAT_CRIMSON);
        if (spawnType == MobSpawnType.NATURAL || spawnType == MobSpawnType.CHUNK_GENERATION) {
            hunger.set(level.getLevel().getGameTime(), 0.15F + 0.55F * level.getRandom().nextFloat());
        } else if (Hunger.byHand(spawnType)) {
            hunger.set(level.getLevel().getGameTime(), Hunger.Mood.STARVING);
        }
        return out;
    }

    /** Where it may spawn by itself: on any whole dry block at the ground's top (the gemsbok's rule: cracked pans and stone too). */
    public static boolean canSpawn(EntityType<VultureEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getBlockState(pos.below()).isSolidRender(level, pos.below()) && level.getFluidState(pos).isEmpty()
                && pos.getY() == com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ());
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", coat());
        hunger.save(tag, level().getGameTime());
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    /** One saved in the air (Minecraft keeps its "no gravity") goes on circling; one saved on its feet stands. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setCoat(tag.getByte("Coat"));
        if (!hunger.load(tag)) {                             // saved before 2026-12-23: it knew only when it is hungry again
            long now = level().getGameTime(), left = Math.max(0L, tag.getLong("HungryAt") - now);
            hunger.set(now, Hunger.PECKISH_ABOVE + left / (float) STOMACH);
        }
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        led = tag.getBoolean("Led");
        if (tag.getBoolean("NoGravity") && !led) {
            flight.inTheAir();
        }
    }

    // --- for films and tests --------------------------------------------------------------------------------------------

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("flight", flight.phase().name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Put in the air where it is, circling, and no perching for these ticks. */
    public void inTheAirForTests(int ticks) {
        flight.inTheAir();
        flight.boutUntil = tickCount + ticks;
    }

    public void setHomeForTests(BlockPos home) {
        this.home = home;
    }

    public String phaseForTests() {
        return flight.phase().name();
    }

    /** How full it is, 0 to 1 ({@link Hunger}). */
    public float foodForTests() {
        return hunger.food(level().getGameTime());
    }

    /** So full, this long ago (ticks). */
    public void foodForTests(float food, long ago) {
        hunger.set(level().getGameTime() - ago, food);
    }

    public String about() {
        return String.format("%s for %d, flight %s, at %.1f %.1f %.1f, %s, day %d", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)],
                doingFor(), flight.about(), getX(), getY(), getZ(), hunger.about(level().getGameTime()), dayTime());
    }

    // --- sounds (vanilla ones, quiet, my picks: a vulture has no song, it hisses) -----------------------------------------

    void hiss() {
        playSound(SoundEvents.CAT_HISS, 0.5F, 0.6F + random.nextFloat() * 0.1F);
    }

    void wingBeat() {
        playSound(SoundEvents.PARROT_FLY, 0.4F, 0.45F + random.nextFloat() * 0.1F);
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
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F + random.nextFloat() * 0.08F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.CHICKEN_STEP, 0.1F, 0.8F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    static Clips clips() {
        return Clips.of(VultureEntity.class, SavannaMod.MODID, "vulture");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate));
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each vulture (no two in step). */
    public double loopRate() {
        return 0.92 + 0.16 * (Math.floorMod(getUUID().getLeastSignificantBits(), 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<VultureEntity> state) {
        AnimationController<VultureEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        byte d = doing();
        if (isDeadOrDying()) {
            return state.setAndContinue(clips().anim(d == DEATH_AIR || isNoGravity() ? "death_air" : "death"));
        }
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (oneShot(d)) {
                player.forceAnimationReset();                // a one-shot started (again): from its start
            }
        }
        if (d <= CALM && walking() && !isNoGravity()) {
            // its strut or its hop by how fast it goes, the clip's pace following its stride so its feet never slide
            double s = Gaits.perSize(stride, drawnSize());
            Gaits.Gait gait = gaitShift.shown(gaits.pick(s), s, player);
            player.setAnimationSpeed(gait.rate(s));
            return state.setAndContinue(gait.loop());
        }
        if (!oneShot(d)) {
            player.setAnimationSpeed(loopRate());
        }
        return state.setAndContinue(clips().anim(DOING_CLIPS[Mth.clamp(d, 0, DOING_CLIPS.length - 1)]));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
