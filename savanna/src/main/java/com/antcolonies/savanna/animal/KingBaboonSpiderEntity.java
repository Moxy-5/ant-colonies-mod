package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The king baboon spider (<i>Pelinobius muticus</i>, 2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}; Neon's v12
 * model and 13 clips, {@code docs/handoff/king_baboon_spider.md}). Animals are fun first: inspired by the real East African
 * tarantula, every number my pick.
 * <p>
 * A night hunter: from 19:00 to 5:30 it sits low at its home in ambush ({@code burrow_crouch}), by day still in cover near
 * it. Its display is the real one the "king baboon" is known for: a player or anything as big as a warthog coming within 3
 * blocks makes it rear up with its front legs and palps raised and its fangs out ({@code threat_in}, {@code threat_hold}),
 * rasping at the clip's ticks 4, 14 and 24; a survival player who stays within its reach a second, or who hits it, gets the
 * downward fang strike ({@code threat_bite}: a heart and 4 s of poison at its tick 5). It folds its fangs away
 * ({@code threat_out}) once the threat is past 5 blocks; badly hurt with the threat still near, it scuttles off.
 * <p>
 * Not yet (the plan's step 2): its burrow ({@code dig_bulldoze}, in by day) and its hunt ({@code bite_lunge} on the
 * cricket, the shield bug and the sun beetle).
 */
public class KingBaboonSpiderEntity extends SmallCreature {
    /** What it is doing (its clip by number, {@link #CLIPS}). */
    public static final byte CROUCH = 1, THREAT_IN = 2, THREAT_HOLD = 3, THREAT_BITE = 4, THREAT_OUT = 5, BITE_LUNGE = 6, DIG = 7;
    static final String[] CLIPS = {"idle", "burrow_crouch", "threat_in", "threat_hold", "threat_bite", "threat_out",
            "bite_lunge", "dig_bulldoze"};

    /** Neon's drawn scale (v12: a 0.70-block legspan). */
    public static final float MODEL_SCALE = 0.35F;
    public static final BlockMoves MOVES = BlockMoves.of(KingBaboonSpiderEntity.class, com.antcolonies.savanna.SavannaMod.MODID,
            "king_baboon_spider");

    /** Its display: what comes within this many blocks sets it off (a crouching player half that), and it holds while within this. */
    static final double THREAT_REACH = 3.0, HOLD_REACH = 5.0;
    /** Its fangs reach this far past the middle of its box to the near side of what it strikes (blocks, at size 1). */
    static final double BITE_REACH = 0.75;
    /** A survival player within its reach this long (ticks) gets the strike. */
    static final int BITE_AFTER = 20;
    /** The strike's tick in its clip (Neon's card: 5), its damage and its poison (ticks). */
    static final int BITE_TICK = 5, POISON_TICKS = 80;
    static final float BITE_DAMAGE = 2.0F;
    /** The rasps in {@code threat_hold} (its ticks; Neon's card: 4, 14 and 24 of its 28). */
    static final int[] RASP_TICKS = {4, 14, 24};
    /** The threat past {@link #HOLD_REACH} this long (ticks) and it folds its fangs away. */
    static final int CALM_AFTER = 20;
    /** Out at night from 19:00 to 5:30 (Minecraft's scale). */
    static final long NIGHT_FROM = 13000L, NIGHT_TO = 23500L;
    /** It hides by day in cover within this many blocks of its home. */
    static final int COVER_REACH = 8;
    /** Hurt below this share of its health with a threat near, it scuttles off this far (blocks). */
    static final float FLEE_BELOW = 0.5F;
    static final int FLEE_FAR = 6;

    /** What sets it off now (null: nothing), who hurt it (its foe, until its tick), and how long a survival player has been in reach. */
    @Nullable
    Entity threat;
    @Nullable
    LivingEntity foe;
    int foeUntil, inReachFor, threatGoneFor;
    /** Until when it scuttles off (its tick), from where. */
    int fleeUntil;
    @Nullable
    Vec3 fleeFrom;
    /** Where it hides by day (found once a day). */
    @Nullable
    BlockPos hide;

    public KingBaboonSpiderEntity(EntityType<? extends KingBaboonSpiderEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    public String model() {
        return "king_baboon_spider";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected BlockMoves moves() {
        return MOVES;
    }

    /** Its legs reach about 14 px out from its middle line (half its 31.9 px span, less the bent tips). */
    @Override
    protected double feetOutPx() {
        return 14.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 40.0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FleeGoal(this));
        goalSelector.addGoal(2, new ThreatGoal(this));
        goalSelector.addGoal(3, new DayGoal(this));
    }

    /** After the rearing up, the display; after the strike, the display again. */
    @Override
    protected byte after(byte doing) {
        return doing == THREAT_IN || doing == THREAT_BITE ? THREAT_HOLD : CALM;
    }

    /** No block move while it displays (its display stands it where it is). */
    @Override
    protected boolean mayStartMove() {
        return super.mayStartMove() && threat == null;
    }

    /** Whether it is out (night). */
    public boolean night() {
        return between(NIGHT_FROM, NIGHT_TO);
    }

    /** Whether it is in its display (rearing, holding, striking or folding). */
    public boolean displaying() {
        byte d = doing();
        return d >= THREAT_IN && d <= THREAT_OUT;
    }

    public boolean fleeing() {
        return tickCount < fleeUntil;
    }

    // --- what sets it off ---------------------------------------------------------------------------------------------

    /**
     * How near this may come before it rears (blocks; 0: never): a player 3 (crouching 1.5; spectators never), anything
     * as big as a warthog or bigger 3 (another small creature never).
     */
    double threatReach(Entity e) {
        if (!e.isAlive() || e.isInvisible() || e == this) {
            return 0.0;
        }
        if (e instanceof Player p) {
            return p.isSpectator() ? 0.0 : p.isCrouching() ? THREAT_REACH / 2 : THREAT_REACH;
        }
        if (e instanceof LivingEntity && !(e instanceof SmallCreature) && e.getBbWidth() >= 0.8F) {
            return THREAT_REACH;
        }
        return 0.0;
    }

    /** Its watch (every 4 ticks): the nearest thing within its reach, or its foe while it stays near. */
    void watch() {
        if (foe != null && (!foe.isAlive() || tickCount >= foeUntil || distanceTo(foe) > HOLD_REACH * 2)) {
            foe = null;
        }
        Entity nearest = foe != null && distanceTo(foe) < HOLD_REACH ? foe : null;
        double best = nearest != null ? 0.0 : Double.MAX_VALUE;
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(HOLD_REACH, 2.0, HOLD_REACH))) {
            double reach = threatReach(e);
            if (reach <= 0) {
                continue;
            }
            double d = distanceTo(e);
            // a threat already set off holds it while within its hold reach; a new one must come within its reach
            boolean counts = e == threat ? d < HOLD_REACH : d < reach;
            if (counts && d / reach < best) {
                best = d / reach;
                nearest = e;
            }
        }
        if (nearest != null) {
            threat = nearest;
            threatGoneFor = 0;
        } else if (threat != null) {
            threatGoneFor += 4;
            if (threatGoneFor >= CALM_AFTER) {
                threat = null;
            }
        }
    }

    /** How far its fangs reach to the near side of this (blocks, by its size). */
    double biteReach() {
        return BITE_REACH * Mth.clamp(getScale(), 0.5, 1.2);
    }

    /** Whether this is within its fangs' reach (centre to the near side of its box). */
    boolean inReach(Entity e) {
        return distanceTo(e) - e.getBbWidth() / 2 <= biteReach();
    }

    /** The strike lands at its clip's tick on its threat if still within its reach: a heart, and poison on a player. */
    void biteLands() {
        Entity t = threat;
        if (!(t instanceof LivingEntity target) || !target.isAlive() || !inReach(target)) {
            return;
        }
        float damage = (float) (BITE_DAMAGE * Mth.clamp(getScale(), 0.5, 1.2));
        if (target.hurt(damageSources().mobAttack(this), damage) && target instanceof Player) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 0), this);
        }
    }

    @Override
    protected void hurtBy(DamageSource source) {
        if (source.getEntity() instanceof LivingEntity by && !(by instanceof Player p && p.isSpectator())) {
            foe = by;
            foeUntil = tickCount + 200;
            threat = by;
            threatGoneFor = 0;
            if (by instanceof Player p && !p.isCreative() && inReach(by) && doing() == THREAT_HOLD) {
                setDoing(THREAT_BITE);                   // hit within reach: it strikes back at once
            }
        }
        if (getHealth() < getMaxHealth() * FLEE_BELOW) {
            fleeUntil = tickCount + 120;
            fleeFrom = source.getEntity() != null ? source.getEntity().position()
                    : source.getSourcePosition() != null ? source.getSourcePosition() : position();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !free()) {
            return;
        }
        if ((tickCount + getId()) % 4 == 0) {
            watch();
        }
        byte d = doing();
        if (d == THREAT_BITE && clipTick() == BITE_TICK) {
            biteLands();
        }
        if (d == THREAT_HOLD) {
            int t = Math.floorMod(clipTick(), clips().ticks("threat_hold"));
            for (int rasp : RASP_TICKS) {
                if (t == rasp) {
                    playSound(SoundEvents.SPIDER_AMBIENT, 0.35F, 1.7F + random.nextFloat() * 0.2F);
                }
            }
        }
    }

    // --- its mind -----------------------------------------------------------------------------------------------------

    /** Badly hurt with a threat near: its fangs folded away, it scuttles off. */
    static final class FleeGoal extends Goal {
        private final KingBaboonSpiderEntity s;

        FleeGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && s.fleeing() && s.fleeFrom != null;
        }

        @Override
        public void start() {
            s.halt();
        }

        @Override
        public void tick() {
            byte d = s.doing();
            if (d == THREAT_HOLD || d == THREAT_IN) {
                s.setDoing(THREAT_OUT);                  // its fangs away first
                return;
            }
            if (d != CALM) {
                if (d != THREAT_OUT && d != THREAT_BITE) {
                    s.setDoing(CALM);
                }
                return;
            }
            if (!s.onTheWay()) {
                Vec3 away = LandRandomPos.getPosAway(s, FLEE_FAR, 2, s.fleeFrom);
                if (away == null || !s.go(away.x, away.y, away.z, s.pace("walk_fast"))) {
                    s.fleeUntil = s.tickCount;           // nowhere to go: it stands
                }
            }
        }

        @Override
        public void stop() {
            s.halt();
            s.threat = null;
        }
    }

    /** The display: rearing up at a threat, rasping, striking a survival player who stays in reach or hits it. */
    static final class ThreatGoal extends Goal {
        private final KingBaboonSpiderEntity s;

        ThreatGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && (s.threat != null || s.displaying());
        }

        @Override
        public void start() {
            s.halt();
            s.inReachFor = 0;
        }

        @Override
        public void tick() {
            Entity t = s.threat;
            byte d = s.doing();
            if (t != null) {
                s.face(t.getX(), t.getZ());
                if (!s.displaying()) {
                    s.setDoing(d == CROUCH || d == DIG || d == BITE_LUNGE ? CALM : THREAT_IN);
                    return;
                }
                boolean bites = t instanceof Player p && !p.isCreative() && !p.isSpectator() || t == s.foe;
                s.inReachFor = bites && s.inReach(t) ? s.inReachFor + 1 : 0;
                if (d == THREAT_HOLD && s.inReachFor >= BITE_AFTER) {
                    s.setDoing(THREAT_BITE);
                    s.inReachFor = 0;
                } else if (d == THREAT_OUT) {
                    s.setDoing(THREAT_IN);               // back before its fangs were away
                }
            } else if (d == THREAT_HOLD || d == THREAT_IN) {
                s.setDoing(THREAT_OUT);                  // gone: its fangs folded away
            }
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !s.fleeing();
        }
    }

    /**
     * Its day and night: at night at its home, low in ambush ({@code burrow_crouch}); by day still in cover within
     * {@link #COVER_REACH} of its home (where it is when there is none).
     */
    static final class DayGoal extends Goal {
        private final KingBaboonSpiderEntity s;
        private long hideDay = -1;

        DayGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && s.threat == null && !s.fleeing() && !s.displaying();
        }

        @Override
        public void tick() {
            BlockPos home = s.home();
            if (home == null) {
                return;
            }
            BlockPos spot;
            if (s.night()) {
                spot = home;
            } else {
                long day = com.antcolonies.colony.Colony.dayTimeAt(s.level(), home) / 24000L;
                if (s.hide == null || hideDay != day) {
                    hideDay = day;
                    BlockPos at = s.blockPosition();
                    s.hide = coverNear(s, home);
                    if (s.hide == null) {
                        s.hide = at.distSqr(home) <= COVER_REACH * COVER_REACH ? at : home;
                    }
                }
                spot = s.hide;
            }
            double dx = spot.getX() + 0.5 - s.getX(), dz = spot.getZ() + 0.5 - s.getZ();
            boolean there = dx * dx + dz * dz < 0.35 * 0.35 && Math.abs(spot.getY() - s.getY()) < 1.0;
            if (!there) {
                if (s.doing() != CALM) {
                    s.setDoing(CALM);
                    return;
                }
                if (!s.onTheWay() && !s.go(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, s.pace("walk"))) {
                    if (spot.equals(s.hide)) {
                        s.hide = s.blockPosition();      // no way to its cover: it stays where it is
                    }
                }
                return;
            }
            s.halt();
            s.setDoing(s.night() ? CROUCH : CALM);       // ambush by night, still by day
        }

        /** The cover nearest its home within its reach. */
        @Nullable
        private static BlockPos coverNear(KingBaboonSpiderEntity s, BlockPos home) {
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(home.offset(-COVER_REACH, -1, -COVER_REACH), home.offset(COVER_REACH, 1, COVER_REACH))) {
                if (!s.level().isLoaded(p)) {
                    continue;
                }
                BlockState st = s.level().getBlockState(p);
                if (!cover(st) || !s.level().getBlockState(p.below()).isFaceSturdy(s.level(), p.below(), net.minecraft.core.Direction.UP)) {
                    continue;
                }
                double dd = p.distSqr(home);
                if (dd < bestD) {
                    bestD = dd;
                    best = p.immutable();
                }
            }
            return best;
        }

        @Override
        public void stop() {
            s.halt();
        }
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    protected String aboutMore() {
        return ", threat " + (threat == null ? "-" : threat.getName().getString() + " at " + String.format("%.2f", distanceTo(threat)))
                + ", foe " + (foe == null ? "-" : foe.getName().getString()) + ", fleeing " + fleeing() + ", hide " + hide;
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("threat", threat == null ? "" : threat.getType().toShortString() + " " + threat.getId());
        out.put("fleeing", fleeing());
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    public float getVoicePitch() {
        return 1.6F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
