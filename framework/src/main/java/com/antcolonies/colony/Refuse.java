package com.antcolonies.colony;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.AntCorpseEntity;
import com.antcolonies.fight.Fights;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The colony's dead: bodies left where an ant or termite died. Ants carry them to the refuse chamber (one to a cell).
 * Species whose profile has {@code refuse.eat_fresh_ticks} (termites, which have no refuse chamber) carry a fresh body
 * into the fungus garden, where it is eaten and becomes a layer of comb, and wall an older one up with soil where it
 * lies. A body nobody deals with crumbles to dust.
 */
public class Refuse {
    // A dead ant that no worker brings to the refuse chamber crumbles to dust after the profile's
    // colony.profile().refuse().corpseDecayTicks().
    /** How long (in ticks) a worker on its way to a dead ant keeps the others away from it. */
    private static final int CORPSE_CLAIM_TICKS = 1200;

    private final Colony colony;
    private final UUID id;

    /** The dead ants a worker is on its way to: corpse -> game time when the claim runs out. Not saved. */
    private final Claims<UUID> claimedCorpses = new Claims<>();

    Refuse(Colony colony) {
        this.colony = colony;
        this.id = colony.getId();
    }

    /** Puts the body of a dead ant of this colony into the world, where it lies until a worker carries it away. */
    public AntCorpseEntity spawnCorpse(Level level, double x, double y, double z) {
        AntCorpseEntity corpse = new AntCorpseEntity(com.antcolonies.species.SpeciesBodies.of(colony.getSpecies()).corpse().get(), level);
        corpse.setColonyId(id);
        LineageIssue.mark(colony, corpse);
        corpse.moveTo(x, y, z, colony.random().nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(corpse);
        return corpse;
    }

    /** All the dead ants of this colony around the nest: in the refuse chamber, or lying where they died. */
    public List<AntCorpseEntity> getCorpses(Level level) {
        return level.getEntitiesOfClass(AntCorpseEntity.class, colony.nestArea(), corpse -> corpse.isAlive() && id.equals(corpse.getColonyId()));
    }

    /** The dead ants that lie in the refuse chamber. */
    public List<AntCorpseEntity> getRefuseCorpses(Level level) {
        Set<BlockPos> cells = new HashSet<>(colony.nest().getRefuseCells(level));
        return getCorpses(level).stream().filter(corpse -> cells.contains(corpse.blockPosition())).toList();
    }

    /** Whether this block is a floor cell of the refuse chamber (so a body lying there is where it belongs and stays). */
    public boolean isInRefuseChamber(Level level, BlockPos pos) {
        return colony.nest().getRefuseCells(level).contains(pos);
    }

    /** A free floor cell of the refuse chamber (one of {@link #corpseSpots}, at random), or null if there is none (not dug yet, or full). */
    @Nullable
    public BlockPos pickCorpseSpot(Level level, RandomSource random) {
        List<BlockPos> free = corpseSpots(level);
        return free.isEmpty() ? null : free.get(random.nextInt(free.size()));
    }

    /** The free floor cells of the refuse chamber (one body to a cell), empty if there is none. */
    public List<BlockPos> corpseSpots(Level level) {
        Set<BlockPos> taken = new HashSet<>();
        for (AntCorpseEntity corpse : getCorpses(level)) {
            taken.add(corpse.blockPosition());
        }
        List<BlockPos> free = new ArrayList<>();
        for (BlockPos pos : colony.nest().getRefuseCells(level)) {
            if (!taken.contains(pos) && level.getBlockState(pos).isAir()) {
                free.add(pos);
            }
        }
        return free;
    }

    /** A worker sets its dead nestmate down at {@code spot}. False if another body lies there (the worker looks for another spot). */
    public boolean placeCorpse(Level level, BlockPos spot) {
        if (!level.getBlockState(spot).isAir()) {
            return false;
        }
        for (AntCorpseEntity corpse : getCorpses(level)) {
            if (corpse.blockPosition().equals(spot)) {
                return false;
            }
        }
        spawnCorpse(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5).setPlaced(true);
        return true;
    }

    /** Whether this colony eats its fresh dead and buries the old ones (termites) instead of using a refuse chamber. */
    public boolean eatsOrBuries() {
        return colony.profile().refuse().eatsOrBuries();
    }

    /** Whether the body is still fresh enough to be eaten (only for species that eat their dead). */
    public boolean isFresh(AntCorpseEntity corpse) {
        return colony.profile().refuse().eatFreshTicks().map(ticks -> corpse.getAge() < ticks).orElse(false);
    }

    /**
     * Where a worker carrying a body takes it: a free cell of the refuse chamber, or for species that eat their dead a
     * spot on the fungus comb in a garden. Null if there is none.
     */
    @Nullable
    public BlockPos pickDestination(Level level, RandomSource random) {
        return eatsOrBuries() ? colony.food().pickFoodSpot(level, random) : pickCorpseSpot(level, random);
    }

    /** Every spot {@link #pickDestination} picks from: the refuse chamber's free cells, or the comb's spots. */
    public List<BlockPos> destinations(Level level, RandomSource random) {
        return eatsOrBuries() ? colony.food().foodSpots(level, random) : corpseSpots(level);
    }

    /**
     * The worker carrying a body sets it down at {@code spot}: in the refuse chamber, or it is eaten on the comb there
     * (one more layer of comb, like a piece of forage). False if that spot cannot take it (the worker looks for another).
     */
    public boolean setDown(Level level, BlockPos spot) {
        if (!eatsOrBuries()) {
            return placeCorpse(level, spot);
        }
        if (!colony.food().depositSeed(level, spot)) {
            return false;
        }
        level.playSound(null, spot, net.minecraft.sounds.SoundEvents.GENERIC_EAT, net.minecraft.sounds.SoundSource.NEUTRAL, 0.2F, 1.6F);
        return true;
    }

    /** A worker walls an old body up with soil where it lies: the body is gone under a thin layer of earth. */
    public void bury(Level level, AntCorpseEntity corpse) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), corpse.getX(), corpse.getY() + 0.1, corpse.getZ(), 8, 0.1, 0.05, 0.1, 0.0);
        }
        level.playSound(null, corpse.blockPosition(), net.minecraft.sounds.SoundEvents.GRAVEL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.3F, 1.4F);
        releaseCorpse(corpse);
        corpse.discard();
    }

    /**
     * The dead nestmate nearest to {@code near} that a worker should deal with, or null: not one that lies in the refuse
     * chamber already, not one another worker is on its way to, not one at a spot {@code canGo} rules out (a termite stays
     * in by day). Ants only take one while there is a free spot in the refuse chamber; termites only take a fresh one
     * while there is room on the comb (an old one they bury where it lies). {@code avoid}: bodies this worker found no way to.
     *
     * <p>M8 step 2f, a species that carries its dead out ({@link #carriesOut}): an old body, or a stranger's (a dead
     * raider), is only taken while it lies in the nest and a hole is open to drag it out by; one left out by a hole is
     * never taken again; and none is taken while a foe is within the species' {@code quiet_reach} of it.
     */
    @Nullable
    public AntCorpseEntity findLooseCorpse(Level level, BlockPos near, Set<UUID> avoid, java.util.function.Predicate<BlockPos> canGo) {
        boolean eats = eatsOrBuries();
        if (!eats && pickCorpseSpot(level, colony.random()) == null) {
            return null;
        }
        boolean roomToEat = eats && colony.food().pickFoodSpot(level, colony.random()) != null;
        boolean out = carriesOut();
        boolean wayOut = out && !colony.foragingHoles().waysOut(level).isEmpty();
        claimedCorpses.prune(level.getGameTime());
        Set<BlockPos> chamber = new HashSet<>(colony.nest().getRefuseCells(level));
        AntCorpseEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (AntCorpseEntity corpse : out ? bodiesInReach(level) : getCorpses(level)) {
            if (corpse.isPlaced() || corpse.isOut() || chamber.contains(corpse.blockPosition()) || claimedCorpses.contains(corpse.getUUID())
                    || avoid.contains(corpse.getUUID()) || !canGo.test(corpse.blockPosition())) {
                continue;
            }
            if (mustCarryOut(corpse) ? !wayOut || !colony.nest().isInside(level, corpse.blockPosition()) : eats && isFresh(corpse) && !roomToEat) {
                continue;
            }
            if (foeNear(level, corpse.blockPosition())) {
                continue;
            }
            double distance = corpse.distanceToSqr(near.getX() + 0.5, near.getY() + 0.5, near.getZ() + 0.5);
            if (distance < bestDistance) {
                best = corpse;
                bestDistance = distance;
            }
        }
        return best;
    }

    // --- M8 step 2f: the dead carried out, the paralysed carried in ------------------------------------------------------

    /** Whether this colony drags its old dead and strangers' bodies out by a hole (termites) instead of walling them up. */
    public boolean carriesOut() {
        return colony.profile().refuse().carriesOut();
    }

    /** Whether this body is one to drag out of the nest (a carry-out species: an old nestmate, or a stranger's body). */
    public boolean mustCarryOut(AntCorpseEntity corpse) {
        return carriesOut() && (!id.equals(corpse.getColonyId()) || !isFresh(corpse));
    }

    /** Whether this body is one to wall up where it lies (a species that eats its fresh dead and buries the old ones). */
    public boolean mustBury(AntCorpseEntity corpse) {
        return eatsOrBuries() && !carriesOut() && !isFresh(corpse);
    }

    /** The colony's own bodies round the nest, and strangers' bodies lying anywhere in its nest and galleries. */
    private List<AntCorpseEntity> bodiesInReach(Level level) {
        return level.getEntitiesOfClass(AntCorpseEntity.class, groundBox(2.0), corpse -> corpse.isAlive()
                && (id.equals(corpse.getColonyId()) || colony.nest().isInside(level, corpse.blockPosition())));
    }

    /** The colony's ground, its foraging radius and {@code more} blocks round the middle (as {@link Colony#nestArea}, deeper). */
    private AABB groundBox(double more) {
        double reach = colony.foragingRadius() + more;
        return new AABB(colony.getCenter()).inflate(reach, 0, reach).expandTowards(0, 8, 0).expandTowards(0, -12, 0);
    }

    /** Whether a foe of the colony is within the species' {@code quiet_reach} of {@code pos} (no such rule: never). */
    public boolean foeNear(Level level, BlockPos pos) {
        int reach = colony.profile().refuse().quietReach();
        if (reach <= 0) {
            return false;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(reach),
                living -> living.distanceToSqr(at) <= reach * reach && Fights.isFoe(colony.profile(), colony.getSpecies(), id, living)).isEmpty();
    }

    /**
     * Where a worker leaves a body it dragged out: the ground right beside each hole open now, on its outward side (the
     * air over the hole itself has no floor to stand on); empty while every hole is shut.
     */
    public List<BlockPos> wayOutMouths(Level level) {
        List<BlockPos> spots = new java.util.ArrayList<>();
        for (ForagingHoles.WayOut way : colony.foragingHoles().waysOut(level)) {
            BlockPos beside = way.outward() == null ? null : way.mouth().relative(way.outward());
            spots.add(beside != null && level.getBlockState(beside).getCollisionShape(level, beside).isEmpty() ? beside : way.mouth());
        }
        return spots;
    }

    /** A worker leaves the body it dragged out at {@code spot}, beside a hole: it fades there after the species' time. */
    public void setOut(Level level, AntCorpseEntity corpse, BlockPos spot) {
        corpse.dragTo(Vec3.atBottomCenterOf(spot));
        corpse.setOut(level.getGameTime(), colony.profile().refuse().carryOutFadeTicks().orElse(0));
        releaseCorpse(corpse);
        level.playSound(null, spot, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.NEUTRAL, 0.2F, 1.5F);
    }

    /**
     * The nestmate lying paralysed by a hunter's sting nearest {@code near} that a worker should fetch and carry in to be
     * eaten (a species with {@code eat_paralysed}), or null: one no hunter holds, with no foe within {@code quiet_reach},
     * not claimed by another worker, at a spot {@code canGo} allows, while there is room on the comb.
     */
    @Nullable
    public AbstractAntEntity findParalysed(Level level, BlockPos near, Set<UUID> avoid, java.util.function.Predicate<BlockPos> canGo) {
        if (!colony.profile().refuse().eatParalysed() || colony.food().pickFoodSpot(level, colony.random()) == null) {
            return null;
        }
        claimedCorpses.prune(level.getGameTime());
        AbstractAntEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (AbstractAntEntity body : level.getEntitiesOfClass(AbstractAntEntity.class, groundBox(8.0),
                insect -> insect.isAlive() && id.equals(insect.getColonyId()) && insect.isParalysed() && !insect.isPinned()
                        && insect.nestCaste() != null)) { // (review R3-18: never the queen or the king, who are no number)
            if (claimedCorpses.contains(body.getUUID()) || avoid.contains(body.getUUID()) || !canGo.test(body.blockPosition())
                    || foeNear(level, body.blockPosition())) {
                continue;
            }
            double distance = body.distanceToSqr(near.getX() + 0.5, near.getY() + 0.5, near.getZ() + 0.5);
            if (distance < bestDistance) {
                best = body;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** A worker is on its way to this paralysed nestmate: the others leave it alone for a while. */
    public void claimBody(Level level, UUID body) {
        claimedCorpses.put(body, level.getGameTime() + CORPSE_CLAIM_TICKS);
    }

    public void releaseBody(UUID body) {
        claimedCorpses.remove(body);
    }

    /** A worker is on its way to this dead ant: the others leave it alone for a while. */
    public void claimCorpse(Level level, AntCorpseEntity corpse) {
        claimedCorpses.put(corpse.getUUID(), level.getGameTime() + CORPSE_CLAIM_TICKS);
    }

    public void releaseCorpse(AntCorpseEntity corpse) {
        claimedCorpses.remove(corpse.getUUID());
    }
}
