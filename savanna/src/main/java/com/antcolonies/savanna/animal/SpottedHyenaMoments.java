package com.antcolonies.savanna.animal;

import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.registry.SavannaSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The spotted hyena's idle moments ({@link IdleMoments}; the films the user loved, {@code docs/plans/idle-moments.md}; every
 * number my pick), beside its sniffing, sitting and laughing, never instead of them. A grown one scratches, yawns, rolls, and
 * greets another; a cub takes a waving plant for somebody, dozes off, tries to call, plays with a stick, and pesters, climbs
 * or pulls against another. What a moment needs of the world is here too: the plant, the stick, what is heard, the dust.
 */
final class SpottedHyenaMoments {
    /** How likely a calm pause has a moment in it, a grown one's and a cub's, and one's yawn as it gets up at dusk. */
    static final float GROWN = 1.0F / 6.0F, CUB = 1.0F / 3.0F, ON_GETTING_UP = 0.5F;
    /** From one moment to the next that may come (ticks). By day a resting cub gets up to play about once in so many seconds. */
    private static final int REST = 400, CUB_PLAYS = 75;
    /** The room each needs round it (blocks). */
    private static final double ROOM = 1.2, ROLL_ROOM = 1.6;

    /** It noses about this long for its stick, stands a moment with it (ticks); and after the game stands with it a bit, then chews it up. */
    private static final int NOSES = 50, HAS_IT = 12, CARRIES = 24, CHEWS = 2 * SpottedHyenaEntity.CRUNCH_LOOP;
    /** The plant of {@code cub_shy}: its middle this far ahead of the cub's (the cub's own px), looked for this near (blocks), gone to for at most so long (ticks). */
    private static final double PLANT_AHEAD = 32.5 / 16.0;
    private static final int PLANT_NEAR = 5, GOES = 160;
    /** The clips' moments that are heard or seen (clip ticks): the plant's two gusts; the call; she wriggles in the dust, and shakes it off. */
    private static final int GUST = 1, GUST_AGAIN = 61, CALLS = 38, WRIGGLES = 46, WRIGGLED = 100, SHAKES = 147;

    private static final List<IdleMoments.Moment<SpottedHyenaEntity>> TABLE = List.of(
            IdleMoments.Moment.alone("scratch_ear", 4, h -> !h.isCub() && IdleMoments.room(h, ROOM)),
            IdleMoments.Moment.alone("yawn_stretch", 4, h -> !h.isCub() && IdleMoments.room(h, ROOM)),
            IdleMoments.Moment.alone("roll_back", 1, h -> !h.isCub() && IdleMoments.room(h, ROLL_ROOM)),
            new IdleMoments.Moment<>("greet", 3, SpottedHyenaMoments::grownUp, IdleMoments.Stays.NEITHER, true, SpottedHyenaMoments::grownUp),
            IdleMoments.Moment.alone("cub_shy", 3, h -> h.isCub() && h.moments.findPlant()),
            IdleMoments.Moment.alone("cub_doze", 2, h -> h.isCub() && IdleMoments.room(h, ROOM)),
            IdleMoments.Moment.alone("cub_whoop", 2, h -> h.isCub() && IdleMoments.room(h, ROOM)),
            IdleMoments.Moment.alone("cub_stick", 3, h -> h.isCub() && IdleMoments.room(h, ROOM)),
            new IdleMoments.Moment<>("pester", 4, SpottedHyenaEntity::isCub, IdleMoments.Stays.A, true, SpottedHyenaMoments::grownUp),
            new IdleMoments.Moment<>("cub_climb", 6, SpottedHyenaEntity::isCub, IdleMoments.Stays.A, true,
                    o -> !o.isCub() && o.doing() == SpottedHyenaEntity.REST),
            new IdleMoments.Moment<>("cub_tug", 4, SpottedHyenaEntity::isCub, IdleMoments.Stays.NEITHER, false, SpottedHyenaEntity::isCub));

    private final SpottedHyenaEntity h;
    final IdleMoments<SpottedHyenaEntity> idles;
    /** The plant it takes for somebody, and where it stands before it. */
    @Nullable
    private BlockPos plant;
    private Vec3 before = Vec3.ZERO;

    SpottedHyenaMoments(SpottedHyenaEntity h) {
        this.h = h;
        idles = new IdleMoments<>(h, REST, TABLE);
    }

    /** A grown one standing about, on the spot. */
    private static boolean grownUp(SpottedHyenaEntity h) {
        return !h.isCub() && h.doing() == SpottedHyenaEntity.CALM && !h.walking();
    }

    /** A calm pause of its night begins. */
    void pause() {
        idles.roll(h.isCub() ? CUB : GROWN);
    }

    /** It lies by day: a cub is not one to lie still for long. */
    void lies() {
        if (h.isCub() && h.doing() == SpottedHyenaEntity.REST && (h.tickCount + h.getId()) % 20 == 0
                && (idles.asked() != null ? h.getRandom().nextInt(5) == 0 : h.getRandom().nextInt(CUB_PLAYS) == 0)) {
            idles.roll(1.0F);
        }
    }

    /** Once a tick (server): its moment goes on or is broken off; what is heard and seen of it; and no stick is left in its mouth. */
    void tick() {
        idles.check();
        if (h.stick() != SpottedHyenaEntity.NO_STICK && !idles.on()) {
            crumbs(false);
        }
        // the stick two cubs pull at is B's as their clips end (a tick before: screens must not see it back with A)
        Duets.Duet pair = h.duet().duet();
        if (pair != null && pair.name().equals("cub_tug") && h.duet().clipTick() >= pair.ticks() - 1) {
            h.holdStick(h.duet().show().asB() ? SpottedHyenaEntity.LONG_STICK : SpottedHyenaEntity.NO_STICK);
        }
        int t = h.clipTick();
        switch (h.doing()) {
            case SpottedHyenaEntity.CUB_SHY -> {
                if (t == GUST || t == GUST_AGAIN) {
                    rustle();
                }
            }
            case SpottedHyenaEntity.CUB_WHOOP -> heard(t == CALLS, SoundEvents.WOLF_WHINE, 0.7F, 1.35F);
            case SpottedHyenaEntity.ROLL_BACK -> {
                if (t >= WRIGGLES && t <= WRIGGLED && t % 6 == 0) {
                    dust(3);
                }
                if (t == SHAKES) {
                    dust(14);
                }
                heard(t == SHAKES, SoundEvents.WOLF_SHAKE, 0.6F, 0.8F);
            }
            default -> {
            }
        }
    }

    /** What is heard of its pair's duets, at their beats. */
    static void sounds(SpottedHyenaEntity h) {
        Duets.Show show = h.duet().show();
        Duets.Beat beat = h.duet().beat();
        if (show == null || beat == null) {
            return;
        }
        boolean b = show.asB();
        switch (beat.name()) {
            case "sniff_a" -> h.moments.heard(!b, SoundEvents.FOX_SNIFF, 0.6F, 0.7F);
            case "sniff_b" -> h.moments.heard(b, SoundEvents.FOX_SNIFF, 0.6F, 0.7F);
            case "tug_again" -> h.moments.heard(b, SavannaSounds.HYENA_GROWL.get(), 0.4F, 1.6F);
            case "shaken_off" -> h.moments.heard(!b, SavannaSounds.HYENA_GROWL.get(), 0.5F, 0.9F);
            case "takes_the_other_end" -> h.moments.heard(true, SavannaSounds.HYENA_GROWL.get(), 0.4F, b ? 1.7F : 1.5F);
            case "bump", "lets_go" -> h.moments.heard(b, SoundEvents.GENERIC_SMALL_FALL, 0.6F, 1.2F);
            default -> {
            }
        }
    }

    private void heard(boolean now, SoundEvent sound, float volume, float pitch) {
        if (now) {
            h.playSound(sound, volume, pitch);
        }
    }

    // --- before and after ---------------------------------------------------------------------------------------------

    IdleMoments.Before before(String moment, int ticks) {
        return switch (moment) {
            case "cub_shy" -> toThePlant(ticks);
            case "cub_stick" -> findsStick(ticks, SpottedHyenaEntity.STICK);
            case "cub_tug" -> idles.begunByIt() ? findsStick(ticks, SpottedHyenaEntity.LONG_STICK) : IdleMoments.Before.READY;
            default -> IdleMoments.Before.READY;
        };
    }

    /** It noses at the ground, and comes up with a stick. */
    private IdleMoments.Before findsStick(int ticks, byte stick) {
        if (ticks < NOSES) {
            h.want(SpottedHyenaEntity.SNIFF);
            return IdleMoments.Before.WAIT;
        }
        if (ticks == NOSES) {
            h.holdStick(stick);
            h.setDoing(SpottedHyenaEntity.CALM);
        }
        return ticks < NOSES + HAS_IT ? IdleMoments.Before.WAIT : IdleMoments.Before.READY;
    }

    /** The one left with the stick stands with it, chews it up, and it is gone. */
    boolean after(int ticks) {
        if (h.stick() == SpottedHyenaEntity.NO_STICK) {
            return true;
        }
        if (ticks >= CARRIES) {
            h.setDoing(SpottedHyenaEntity.CRUNCH);
            if (h.clipTick() >= 0 && h.clipTick() % SpottedHyenaEntity.CRUNCH_LOOP == SpottedHyenaEntity.CRACK_AT) {
                bits(4);
            }
        }
        if (ticks < CARRIES + SpottedHyenaEntity.BLEND + CHEWS) {
            return false;
        }
        crumbs(true);
        h.setDoing(SpottedHyenaEntity.CALM);
        return true;
    }

    /** Its stick is gone: chewed up, or dropped in a hurry (a dry snap). */
    private void crumbs(boolean chewed) {
        bits(8);
        h.holdStick(SpottedHyenaEntity.NO_STICK);
        heard(!chewed, SoundEvents.BAMBOO_BREAK, 0.5F, 1.2F);
    }

    private void bits(int count) {
        Vec3 at = ahead(0.95);
        seen(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.STICK)), at.x, h.getY() + 0.35 * h.getScale(), at.z, count, 0.08, 0.03);
    }

    /** This far ahead of its middle (blocks at its full size). */
    private Vec3 ahead(double blocks) {
        double r = h.yBodyRot * Mth.DEG_TO_RAD, d = blocks * h.getScale();
        return new Vec3(h.getX() - Math.sin(r) * d, h.getY(), h.getZ() + Math.cos(r) * d);
    }

    private void seen(net.minecraft.core.particles.ParticleOptions what, double x, double y, double z, int count, double spread, double speed) {
        if (h.level() instanceof ServerLevel level) {
            level.sendParticles(what, x, y, z, count, spread, spread * 0.5, spread, speed);
        }
    }

    /** The ground's dust round it. */
    private void dust(int count) {
        BlockState ground = h.level().getBlockState(h.blockPosition().below());
        seen(new BlockParticleOption(ParticleTypes.BLOCK, ground), h.getX(), h.getY() + 0.15, h.getZ(), count, 0.45 * h.getScale(), 0.05);
    }

    // --- the plant ----------------------------------------------------------------------------------------------------

    /** A small plant near by, with flat open ground before it to stand on; whether there is one. */
    private boolean findPlant() {
        plant = null;
        BlockPos at = h.blockPosition();
        double reach = PLANT_AHEAD * h.getScale(), best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-PLANT_NEAR, 0, -PLANT_NEAR), at.offset(PLANT_NEAR, 0, PLANT_NEAR))) {
            if (!LandReady.at(h.level(), p) || !waves(p)) {
                continue;
            }
            Vec3 mid = middle(p);
            // (from its own side of it, else a little to the left or the right)
            double way = Math.atan2(h.getZ() - mid.z, h.getX() - mid.x);
            for (double off : new double[] {0.0, 0.7, -0.7}) {
                double x = mid.x + Math.cos(way + off) * reach, z = mid.z + Math.sin(way + off) * reach, far = HomeGroup.flat(h.position(), x, z);
                if (far < best && stands(BlockPos.containing(x, h.getY() + 0.01, z))) {
                    best = far;
                    plant = p.immutable();
                    before = new Vec3(x, h.getY(), z);
                }
            }
        }
        return plant != null;
    }

    private boolean stands(BlockPos p) {
        var level = h.level();
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP);
    }

    /** Whether something small enough to be met eye to eye, and that waves, grows here. */
    private boolean waves(BlockPos p) {
        BlockState s = h.level().getBlockState(p);
        return (s.getBlock() instanceof BushBlock || s.getBlock() instanceof SwayingPlant) && s.getFluidState().isEmpty()
                && s.getCollisionShape(h.level(), p).isEmpty() && s.getShape(h.level(), p).max(net.minecraft.core.Direction.Axis.Y) >= 0.45;
    }

    private Vec3 middle(BlockPos p) {
        Vec3 off = h.level().getBlockState(p).getOffset(h.level(), p);
        return new Vec3(p.getX() + 0.5 + off.x, p.getY(), p.getZ() + 0.5 + off.z);
    }

    /** Up to the plant, and turned to it. */
    private IdleMoments.Before toThePlant(int ticks) {
        if (plant == null || ticks > GOES || !waves(plant)) {
            return IdleMoments.Before.NO;
        }
        double off = HomeGroup.flat(h.position(), before.x, before.z);
        if (off > 0.12) {
            if (off > 1.5) {
                if (h.getNavigation().isDone()) {
                    h.getNavigation().moveTo(before.x, before.y, before.z, h.stroll(false));
                }
            } else {
                h.getNavigation().stop();
                h.getMoveControl().setWantedPosition(before.x, before.y, before.z, h.stroll(false));
            }
            return IdleMoments.Before.WAIT;
        }
        h.getNavigation().stop();
        h.setDeltaMovement(h.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        Vec3 mid = middle(plant);
        float yaw = (float) (Mth.atan2(mid.z - h.getZ(), mid.x - h.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        IdleMoments.face(h, yaw, SpottedHyenaEntity.FACE_TURN);
        if (Math.abs(Mth.wrapDegrees(yaw - h.yBodyRot)) > 2.0F) {
            return IdleMoments.Before.WAIT;
        }
        return IdleMoments.room(h, 0.6) ? IdleMoments.Before.READY : IdleMoments.Before.NO;
    }

    /** The wind in it. */
    private void rustle() {
        if (plant != null && waves(plant)) {
            Vec3 mid = middle(plant);
            seen(new BlockParticleOption(ParticleTypes.BLOCK, h.level().getBlockState(plant)), mid.x, plant.getY() + 0.5, mid.z, 5, 0.15, 0.02);
            h.level().playSound(null, plant, SoundEvents.GRASS_STEP, SoundSource.NEUTRAL, 0.6F, 0.8F);
        }
    }
}
