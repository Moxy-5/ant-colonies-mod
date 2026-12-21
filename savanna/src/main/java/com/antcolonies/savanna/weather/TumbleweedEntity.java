package com.antcolonies.savanna.weather;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.worldgen.DrylandsWind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A tumbleweed of the drylands ({@code docs/plans/drylands-wind.md}, part 3; Neon's model, and the motion of its page
 * {@code references/deadwood_flats/neon_wind_effects.html}): a ball of dry thorn and grass the wind rolls along. It goes with {@link DrylandsWind}'s gusts,
 * bounces, hops a step of the ground, and is held by a rock, a dead trunk or a wall in its way till a gust works it loose round the side.
 *
 * <p>Right-clicked it opens over a second and gives what it has picked up: a few sticks and one find of the user's own list, a silver one twice as
 * lucky at the good ones. Hit, it breaks into a stick or two. Alight, it burns out as it rolls and sets nothing else alight. It is no living
 * thing: it pushes nobody, nothing hunts it, and it is never saved with the world. {@link DrylandsWeather} sends them past players.
 */
public class TumbleweedEntity extends Entity implements GeoEntity {
    public static final byte ROLLING = 0, HELD = 1, OPENING = 2;
    /** What can be seen of it at a moment, for the straw and the dust that fly ({@link #onScreen}). */
    public static final int CRACKLES = 1, POPS = 2, BREAKS = 3, LANDS = 4;
    /** Half its height at size 1, in blocks: the middle it rolls about. */
    public static final double RADIUS = 0.46;
    /** Opening: its finds fall out on this tick, and it is gone on that one (as in Neon's clip). */
    public static final int POP_TICK = 11, GONE_TICK = 19;
    /** One that nobody sent falls to pieces after this long, and one alight has burnt out after that (ticks). */
    static final int OLDEST = 3600;
    public static final int BURNS = 80;
    /** How long the thorns that let it go leave it be (ticks): long enough to be blown out of that bush, not past the next thicket. */
    private static final int FREE_OF_THORNS = 40;

    /** Its colour, by the land it is of: the flats' gold and, luckier, silver; the red thornveld's copper, which finds what a gold one does. */
    public enum Colour {
        GOLD, SILVER, COPPER
    }

    /** Finds worth a chime. */
    public static final TagKey<Item> RARE_FINDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "tumbleweed_rare_finds"));
    public static final ResourceKey<LootTable> GOLD_FINDS = finds("gameplay/tumbleweed"), SILVER_FINDS = finds("gameplay/tumbleweed_silver");

    /** Set by the client ({@code client/TumbleweedRenderer}). */
    @FunctionalInterface
    public interface OnScreen {
        void happens(TumbleweedEntity weed, int what);
    }

    public static OnScreen onScreen = (weed, what) -> {
    };

    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(TumbleweedEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_COLOUR = SynchedEntityData.defineId(TumbleweedEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(TumbleweedEntity.class, EntityDataSerializers.FLOAT);
    private static final byte BREAK_EVENT = 60, LAND_EVENT = 61, SPRING_EVENT = 62;
    private static final double DT = 0.05, FALLS = 12.5;

    // the server's own: blocks a second, as on the page
    private double vx, vy, vz;
    private int stateTicks, hopping, shoved, burning, hold, sinceHeld = 1000, heldInAll, side = 1, sinceThorns = 1000;
    private boolean inThorns;
    private Direction held = Direction.WEST;
    private double[] ownWind;

    public TumbleweedEntity(EntityType<? extends TumbleweedEntity> type, Level level) {
        super(type, level);
    }

    private static ResourceKey<LootTable> finds(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, path));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, ROLLING);
        builder.define(DATA_COLOUR, (byte) 0);
        builder.define(DATA_SIZE, 1.0F);
    }

    /** For {@code /summon antcolonies:tumbleweed ~ ~ ~ {silver:1b}} (or copper) and a film's {@code {opening:1b}}; none is ever saved. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        look(tag.getBoolean("silver") ? Colour.SILVER : tag.getBoolean("copper") ? Colour.COPPER : Colour.GOLD);
        if (tag.getBoolean("opening")) {
            state(OPENING);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("silver", colour() == Colour.SILVER);
        tag.putBoolean("copper", colour() == Colour.COPPER);
    }

    /** Its colour, and a size of its own. */
    public void look(Colour colour) {
        entityData.set(DATA_COLOUR, (byte) colour.ordinal());
        entityData.set(DATA_SIZE, 0.94F + random.nextFloat() * 0.18F);
    }

    public Colour colour() {
        return Colour.values()[entityData.get(DATA_COLOUR)];
    }

    /** It rolls over the player's plates and tripwires and sets none off (review R17-8). */
    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    /** No portal takes it: each one would load the land at the other end. */
    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    public byte state() {
        return entityData.get(DATA_STATE);
    }

    private void state(byte state) {
        entityData.set(DATA_STATE, state);
        stateTicks = 0;
    }

    /** How long things have held it, all together (ticks). */
    int heldInAll() {
        return heldInAll;
    }

    /** A wind of its own from now on in place of the land's: its way ({@code x}, {@code z}, of length 1) and its strength, 0 to 1. */
    public void blow(double x, double z, double gust) {
        ownWind = new double[] {x, z, gust};
    }

    /** A dust devil's wind ({@link DustDevilEntity}), on top of the land's: so much faster each way (blocks a second), and upward at least {@code up}. It tears one loose from what holds it. */
    void whirled(double x, double y, double z, double up) {
        if (state() == OPENING) {
            return;
        }
        if (state() == HELD) {
            if (Math.hypot(x, z) < 0.15) {
                return;
            }
            sinceHeld = sinceThorns = 0;
            state(ROLLING);
        }
        vx += x;
        vy = Math.max(vy + y, up);
        vz += z;
    }

    // ---------------------------------------------------------------- a tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            seen();
            return;
        }
        stateTicks++;
        if (state() == OPENING) {
            open();
            return;
        }
        if (isOnFire() && burnt()) {
            return;
        }
        long time = level().getGameTime();
        double wx = ownWind != null ? ownWind[0] : DrylandsWind.x(time), wz = ownWind != null ? ownWind[1] : DrylandsWind.z(time);
        double gust = ownWind != null ? ownWind[2] : DrylandsWind.gust(time, level().getDayTime());
        if (state() == HELD) {
            held(wx, wz, gust);
        } else {
            roll(wx, wz, gust);
        }
        if (tickCount > OLDEST) {
            fallToPieces();
        }
    }

    private void roll(double wx, double wz, double gust) {
        double wet = level().getRainLevel(1), deep = getFluidHeight(FluidTags.WATER);
        double most = (0.25 + 3.4 * gust) * (1 - 0.8 * wet) * (deep > 0 ? 0.4 : 1);
        sinceHeld++;
        if (++sinceThorns > FREE_OF_THORNS && thornsAt(position())) {
            caught(Direction.getNearest(vx, 0, vz));
            return;
        }
        if (shoved > 0) {
            shoved--;
        } else {
            vx += (wx * most - vx) * DT * 1.45;
            vz += (wz * most - vz) * DT * 1.45;
        }
        vy += deep > 0.2 ? (0.9 - vy) * DT * 6 : -FALLS * DT; // (it floats)
        double x = getX(), z = getZ(), wantX = vx * DT, wantZ = vz * DT;
        go();
        if (verticalCollisionBelow) {
            if (vy < -1.4) {
                vy *= -0.36;
                level().broadcastEntityEvent(this, LAND_EVENT);
                playSound(SoundEvents.GRASS_STEP, 0.25F, 0.7F + random.nextFloat() * 0.2F);
            } else if (gust > 0.52 && Math.hypot(vx, vz) > 1.2 && random.nextDouble() < DT * 1.45) {
                spring(2.0 + random.nextDouble() * 1.6);
            } else {
                vy = 0;
            }
        } else if (verticalCollision) {
            vy = 0;
        }
        if (hopping > 0) { // (on its way up a step: it keeps pressing on)
            hopping--;
            return;
        }
        boolean stoppedX = Math.abs(getX() - x - wantX) > 1.0E-4, stoppedZ = Math.abs(getZ() - z - wantZ) > 1.0E-4;
        if ((stoppedX || stoppedZ) && (verticalCollisionBelow || deep > 0)) {
            boolean alongX = stoppedX && (!stoppedZ || Math.abs(vx) >= Math.abs(vz));
            meets(alongX ? vx > 0 ? Direction.EAST : Direction.WEST : vz > 0 ? Direction.SOUTH : Direction.NORTH);
        }
    }

    private void go() {
        Vec3 way = new Vec3(vx * DT, vy * DT, vz * DT);
        setDeltaMovement(way);
        move(MoverType.SELF, way);
    }

    private void spring(double up) {
        vy = up;
        level().broadcastEntityEvent(this, SPRING_EVENT);
    }

    /** Something is in its way: a step of the ground is hopped; a rock, a trunk or a wall holds it; what it only brushes lets it by. */
    private void meets(Direction way) {
        boolean alongX = way.getAxis() == Direction.Axis.X;
        double into = Math.abs(alongX ? vx : vz);
        if (canHop(way)) {
            spring(5.6 + random.nextDouble() * 0.6);
            hopping = 14;
            into = Math.max(into, 1.6);
            vx = alongX ? way.getStepX() * into : vx;
            vz = alongX ? vz : way.getStepZ() * into;
            return;
        }
        if (into < 0.6 * Math.hypot(vx, vz)) {
            vx = alongX ? 0 : vx;
            vz = alongX ? vz : 0;
            return;
        }
        boolean again = sinceHeld < 100; // (still working its way round the same thing: on to the same side, and sooner)
        hold = again ? 15 + random.nextInt(30) : 60 + random.nextInt(140);
        side = again ? side : random.nextBoolean() ? 1 : -1;
        held = way;
        vx = vz = 0;
        inThorns = false;
        state(HELD);
        playSound(SoundEvents.GRASS_STEP, 0.3F, 0.6F + random.nextFloat() * 0.2F);
    }

    /** Whether a thorn bush's crown is there: a black thorn's or a sickle bush's, grown. Its thorns stop no animal (they slow it), but hook a tumbleweed. */
    private boolean thornsAt(Vec3 at) {
        BlockPos pos = BlockPos.containing(at.x, at.y + 0.3, at.z);
        BlockState there = level().getBlockState(pos);
        if (there.getBlock() instanceof PlantGuardBlock) {
            there = PlantGuardBlock.plant(level(), PlantGuardBlock.root(pos, there));
        }
        return there != null && there.getBlock() instanceof WoodlandBushBlock bush && (bush.plant() == WoodlandPlant.BLACK_THORN || bush.plant() == WoodlandPlant.SICKLE_BUSH);
    }

    /** Hooked by a thorn bush it was blown into, half in its crown: there it shudders, for 10 to 30 seconds and then till a strong gust tears it loose. */
    private void caught(Direction way) {
        hold = 200 + random.nextInt(400);
        held = way;
        vx = vz = 0;
        inThorns = true;
        state(HELD);
        playSound(SoundEvents.AZALEA_LEAVES_HIT, 0.5F, 0.6F + random.nextFloat() * 0.2F);
    }

    /** Ground no more than a block higher, with room on it. */
    private boolean canHop(Direction way) {
        double reach = getBbWidth() / 2 + 0.1;
        for (int aside = -1; aside <= 1; aside++) {
            BlockState there = level().getBlockState(BlockPos.containing(getX() + (way.getStepX() + way.getStepZ() * aside * 0.8) * reach, getY() + 0.1,
                    getZ() + (way.getStepZ() + way.getStepX() * aside * 0.8) * reach));
            if (there.getBlock() instanceof BoulderBlock || there.is(TreeBlocks.TREE_WOOD) || there.is(BlockTags.LOGS)) {
                return false;
            }
        }
        return level().noCollision(this, getBoundingBox().move(0, 1.02, 0)) && level().noCollision(this, getBoundingBox().move(way.getStepX() * 0.2, 1.02, way.getStepZ() * 0.2));
    }

    /** It trembles where it is held, till a gust lifts it round the side (out of thorns: over them), the wind turns, or what held it is gone. */
    private void held(double wx, double wz, double gust) {
        heldInAll++;
        vy -= FALLS * DT;
        go();
        if (verticalCollisionBelow) {
            vy = 0;
        }
        if (inThorns) {
            boolean gone = stateTicks % 5 == 0 && !thornsAt(position());
            if (gone || stateTicks > hold && gust > 0.62) {
                if (!gone) { // (up and over, the way the wind goes)
                    spring(5.2);
                    vx = wx * 3.4;
                    vz = wz * 3.4;
                    shoved = 14;
                    playSound(SoundEvents.AZALEA_LEAVES_HIT, 0.5F, 0.9F + random.nextFloat() * 0.2F);
                }
                sinceHeld = sinceThorns = 0;
                state(ROLLING);
            }
            return;
        }
        boolean turned = held.getStepX() * wx + held.getStepZ() * wz < 0.2;
        if (turned || stateTicks % 5 == 0 && level().noCollision(this, getBoundingBox().move(held.getStepX() * 0.12, 0.01, held.getStepZ() * 0.12))) {
            sinceHeld = 0;
            state(ROLLING);
        } else if (stateTicks > hold && gust > 0.55) {
            Direction round = side > 0 ? held.getClockWise() : held.getCounterClockWise();
            if (!level().noCollision(this, getBoundingBox().move(round.getStepX() * 0.3, 0.05, round.getStepZ() * 0.3))) {
                side = -side; // (shut in on that side)
                stateTicks = hold / 2;
                return;
            }
            spring(3.2);
            vx = round.getStepX() * 2.2 - held.getStepX() * 0.5;
            vz = round.getStepZ() * 2.2 - held.getStepZ() * 0.5;
            shoved = 14;
            sinceHeld = 0;
            state(ROLLING);
        }
    }

    // ---------------------------------------------------------------- opened, broken, burnt

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!isAlive() || state() == OPENING || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        ItemStack with = player.getItemInHand(hand);
        if (with.is(ItemTags.CREEPER_IGNITERS)) { // (flint and steel, a fire charge)
            if (!level().isClientSide && !isOnFire()) {
                playSound(with.is(Items.FIRE_CHARGE) ? SoundEvents.FIRECHARGE_USE : SoundEvents.FLINTANDSTEEL_USE, 1, 0.9F + random.nextFloat() * 0.2F);
                light();
                if (with.isDamageableItem()) {
                    with.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                } else {
                    with.consume(1, player);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (isOnFire()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            state(OPENING);
            playSound(SoundEvents.MANGROVE_ROOTS_BREAK, 0.8F, 1.2F + random.nextFloat() * 0.2F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void open() {
        vx *= 0.6;
        vz *= 0.6;
        vy -= FALLS * DT;
        go();
        if (verticalCollisionBelow) {
            vy = 0;
        }
        if (stateTicks == POP_TICK) {
            boolean rare = false;
            for (ItemStack find : finds((ServerLevel) level())) {
                rare |= find.is(RARE_FINDS);
                toss(find);
            }
            playSound(SoundEvents.BUNDLE_DROP_CONTENTS, 0.8F, 1.0F + random.nextFloat() * 0.2F);
            if (rare) {
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.4F, 1.3F);
                ((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.6, getZ(), 10, 0.25, 0.25, 0.25, 0.03);
            }
        } else if (stateTicks >= GONE_TICK) {
            discard();
        }
    }

    /** What it has picked up, by its colour's list. */
    private List<ItemStack> finds(ServerLevel level) {
        LootParams with = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, position()).withParameter(LootContextParams.THIS_ENTITY, this)
                .create(LootContextParamSets.GIFT);
        return level.getServer().reloadableRegistries().getLootTable(colour() == Colour.SILVER ? SILVER_FINDS : GOLD_FINDS).getRandomItems(with);
    }

    private void toss(ItemStack what) {
        double a = random.nextDouble() * Math.PI * 2, out = 0.045 + random.nextDouble() * 0.065;
        ItemEntity item = new ItemEntity(level(), getX(), getY() + RADIUS, getZ(), what, Math.cos(a) * out, 0.28 + random.nextDouble() * 0.08, Math.sin(a) * out);
        item.setDefaultPickUpDelay();
        level().addFreshEntity(item);
    }

    /** A blow breaks it into a stick or two and what it had picked up is lost; fire lights it; nothing else hurts it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getDirectEntity();
        if (level().isClientSide || !isAlive() || isInvulnerableTo(source)) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FIRE) || by != null && by.isOnFire() && source.is(DamageTypeTags.IS_PROJECTILE)) {
            light();
            return false;
        }
        if (by == null || state() == OPENING) {
            return false;
        }
        if (!(by instanceof Player player && player.getAbilities().instabuild)) {
            toss(new ItemStack(Items.STICK, 1 + random.nextInt(2)));
        }
        fallToPieces();
        return true;
    }

    private void fallToPieces() {
        playSound(SoundEvents.MANGROVE_ROOTS_BREAK, 0.6F, 1.0F + random.nextFloat() * 0.2F);
        level().broadcastEntityEvent(this, BREAK_EVENT);
        discard();
    }

    private void light() {
        setRemainingFireTicks(Math.max(getRemainingFireTicks(), BURNS + 20));
    }

    /** Alight it rolls on till it has burnt out; water or rain puts it out. Whether it is gone. */
    private boolean burnt() {
        if (isInWaterOrRain()) {
            clearFire();
            burning = 0;
            return false;
        }
        light();
        if (++burning < BURNS) {
            return false;
        }
        ((ServerLevel) level()).sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 12, 0.2, 0.2, 0.2, 0.02);
        playSound(SoundEvents.FIRE_EXTINGUISH, 0.4F, 1.2F);
        discard();
        return true;
    }

    // ---------------------------------------------------------------- what it is to the rest of the world

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    /** It rolls up a ramp of earth. */
    @Override
    public float maxUpStep() {
        return 0.3F;
    }

    /** No steps of its own, and no sculk hears it. */
    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    // ---------------------------------------------------------------- on a player's screen

    private int lerpSteps, shownTicks;
    private double lerpX, lerpY, lerpZ;
    private byte shown = ROLLING;
    private boolean placed;
    /** How far it has rolled about its middle, the way it rolls, its wobble (radians), and how tall it is for its size, now and a tick ago. */
    private float roll, rollO, heading, headingO, wobble, wobbleO, tall = 1, tallO = 1, tallV;

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpSteps = 3;
    }

    private void seen() {
        if (!placed) {
            placed = true;
            roll = rollO = random.nextFloat() * Mth.TWO_PI;
            heading = headingO = (float) Math.atan2(DrylandsWind.LEE.getStepX(), DrylandsWind.LEE.getStepZ());
        }
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps--, lerpX, lerpY, lerpZ, getYRot(), getXRot());
        }
        rollO = roll;
        headingO = heading;
        wobbleO = wobble;
        tallO = tall;
        if (shown != state()) {
            shown = state();
            shownTicks = 0;
            roll = rollO = turn(roll); // (from where it lies it settles upright the short way)
        }
        shownTicks++;
        tallV += ((1 - tall) * 65 - tallV * 9) * (float) DT;
        tall = Mth.clamp(tall + tallV * (float) DT, 0.7F, 1.25F);
        if (shown == OPENING) {
            wobble *= 0.5F;
            if (shownTicks == 1 || shownTicks == POP_TICK) {
                onScreen.happens(this, shownTicks == 1 ? CRACKLES : POPS);
            }
            return;
        }
        double dx = getX() - xo, dz = getZ() - zo, went = Math.sqrt(dx * dx + dz * dz);
        if (went > 0.004) {
            heading += turn((float) Math.atan2(dx, dz) - heading) * 0.3F;
            roll += (float) (went / (RADIUS * size()));
            wobble = Mth.sin(tickCount * 0.225F + getId() * 2.1F) * 0.16F;
        } else {
            wobble *= 0.6F;
        }
    }

    /** The same turn, half a round at most either way (radians). */
    private static float turn(float a) {
        return Mth.wrapDegrees(a * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case BREAK_EVENT -> onScreen.happens(this, BREAKS);
            case LAND_EVENT -> {
                tall = 0.76F;
                onScreen.happens(this, LANDS);
            }
            case SPRING_EVENT -> tall = 1.14F;
            default -> super.handleEntityEvent(id);
        }
    }

    /** How far it has rolled, {@code partial} of a tick on; opening it settles upright in its first fifth of a second. */
    public float roll(float partial) {
        return Mth.lerp(partial, rollO, roll) * (shown == OPENING ? Math.max(0, 1 - (shownTicks - 1 + partial) / 4) : 1);
    }

    public float heading(float partial) {
        return Mth.lerp(partial, headingO, heading);
    }

    public float wobble(float partial) {
        return Mth.lerp(partial, wobbleO, wobble);
    }

    public float tall(float partial) {
        return Mth.lerp(partial, tallO, tall);
    }

    // ---------------------------------------------------------------- Neon's clips

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle"), SHUDDER = RawAnimation.begin().thenLoop("snag_shudder"),
            UNBUNDLE = RawAnimation.begin().thenPlayAndHold("unbundle");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<TumbleweedEntity> body = new AnimationController<>(this, "body", 0,
                at -> at.setAndContinue(state() == OPENING ? UNBUNDLE : state() == HELD ? SHUDDER : IDLE));
        body.setCustomInstructionKeyframeHandler(note -> { // (its moments are the server's ticks: POP_TICK, GONE_TICK)
        });
        controllers.add(body);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
