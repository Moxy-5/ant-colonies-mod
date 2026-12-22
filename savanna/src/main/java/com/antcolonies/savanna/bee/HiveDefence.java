package com.antcolonies.savanna.bee;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AngryBeeSwarm;
import com.antcolonies.savanna.animal.HoneyBeeEntity;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveWall;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * A wild hive's temper (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 4; fun first, inspired by the East
 * African lowland honey bee, every number my pick). A hive is calm; a player who comes within {@link #NEAR} blocks of its
 * comb gets a <b>warning</b> (20 guards buzz round their head, the curtain ripples) for {@link #WARN_TICKS}; walked off
 * past {@link #CALMS} it calms, still near at the end (or closer than {@link #CLOSE}) it <b>erupts</b>: its wall thins, a
 * swarm of up to 120 pours off it after its target ({@link AngryBeeSwarm}) and its real bees out become stingers. Hitting
 * it, breaking it, a shot into it or a blast within {@link #BLAST} blocks erupt it at once. Its swarm home, it is
 * <b>touchy</b> for {@link #TOUCHY_TICKS}: anyone coming near sets it off again with no warning.
 *
 * <p>Any hour and any weather (only its calm bees keep to the day and dry). Survival, adventure and creative players all
 * anger it (a creative player is never hurt); a spectator never (the film camera is one). Animals do not yet (the honey
 * badger later). Nothing here is saved: a hive loaded again is calm, and the hive book judges its wall again.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class HiveDefence {
    /** A player this near its comb is warned, this near erupts it at once; walked this far off in the warning it calms. */
    public static final double NEAR = 3.0, CLOSE = 1.5, CALMS = 6.0;
    /** A blast this near a hive erupts it. */
    public static final double BLAST = 6.0;
    /** The warning's length, and how long a hive stays touchy after its swarm is home (ticks). */
    public static final int WARN_TICKS = 100, TOUCHY_TICKS = 1200;
    /** How often the hives' tempers are looked at (ticks). */
    static final int EVERY = 5;

    public enum Mood {
        WARNING, ANGRY, TOUCHY
    }

    /** A hive's temper while it is not calm. */
    static final class Temper {
        Mood mood;
        long since;
        @Nullable
        UUID target;
        @Nullable
        AngryBeeSwarm swarm;
    }

    private static final Map<ServerLevel, Map<Long, Temper>> TEMPERS = new WeakHashMap<>();

    private HiveDefence() {
    }

    /** Forgets every world's tempers (the server stopped: an angry hive's swarm would keep its closed world in memory, BUGS 658). */
    public static void clear() {
        TEMPERS.clear();
    }

    private static Map<Long, Temper> tempers(ServerLevel level) {
        return TEMPERS.computeIfAbsent(level, l -> new HashMap<>());
    }

    // ---------------------------------------------------------------- what others ask

    /** The hive's mood now, or null when it is calm. */
    @Nullable
    public static Mood mood(ServerLevel level, BlockPos hive) {
        Temper t = tempers(level).get(hive.asLong());
        return t == null ? null : t.mood;
    }

    /** Whether its swarm is out (its wall left as the eruption set it: the hive book does not judge it meanwhile). */
    public static boolean holdsWall(ServerLevel level, BlockPos hive) {
        return mood(level, hive) == Mood.ANGRY;
    }

    /** An angry hive and its swarm, for the real bees' sending ({@link HiveBees}: stingers first). */
    public record Angry(BlockPos hive, AngryBeeSwarm swarm) {
    }

    /** The hives whose swarm is out now (also those broken while it was). */
    public static List<Angry> angry(ServerLevel level) {
        List<Angry> out = new ArrayList<>();
        for (Map.Entry<Long, Temper> e : tempers(level).entrySet()) {
            Temper t = e.getValue();
            if (t.mood == Mood.ANGRY && t.swarm != null && !t.swarm.isRemoved()) {
                out.add(new Angry(BlockPos.of(e.getKey()), t.swarm));
            }
        }
        return out;
    }

    /** The swarm of a hive, if one is out (warning or angry). */
    @Nullable
    public static AngryBeeSwarm swarmOf(ServerLevel level, BlockPos hive) {
        Temper t = tempers(level).get(hive.asLong());
        return t == null || t.swarm == null || t.swarm.isRemoved() ? null : t.swarm;
    }

    /**
     * Where its comb is: the middle of its bees (a hanging comb's two blocks meet there; a closed hollow's, the middle of
     * its hole's opening; an opened one's, its apron).
     */
    public static Vec3 middle(ServerLevel level, BlockPos hive) {
        BlockState s = level.getBlockState(hive);
        if (s.getBlock() instanceof CavityHiveBlock && !s.getValue(CavityHiveBlock.OPENED)) {
            return HiveSlots.place(hive, HiveSlots.mouth(), com.antcolonies.savanna.block.hive.HiveModels.quarterTurns(s));
        }
        if (s.getBlock() instanceof CavityHiveBlock) {
            Direction f = s.getValue(HiveBlock.FACING);
            return Vec3.atBottomCenterOf(hive).add(f.getStepX() * 0.55, 0.0, f.getStepZ() * 0.55);
        }
        if (s.getBlock() instanceof HiveBlock h && !h.twoBlocks(s)) {
            return Vec3.atCenterOf(hive);
        }
        return Vec3.atBottomCenterOf(hive);
    }

    /** Who counts as a player near a hive: alive, in the world, not a spectator. */
    static boolean counts(@Nullable Entity e) {
        return e instanceof LivingEntity l && l.isAlive() && !l.isRemoved() && !l.isSpectator();
    }

    /** How far a creature is from a hive's comb: from the comb's middle to the nearest part of its body. */
    public static double far(Vec3 middle, Entity e) {
        return Math.sqrt(e.getBoundingBox().distanceToSqr(middle));
    }

    // ---------------------------------------------------------------- set off

    /**
     * Something angered the hive whose upper block is {@code hive}: {@code by} is its target. With {@code warnFirst}
     * a calm hive only warns; otherwise it erupts. An angry hive keeps its first target till its chase ends.
     */
    public static void provoke(ServerLevel level, BlockPos hive, LivingEntity by, boolean warnFirst) {
        if (!counts(by) || HiveSmoke.smoked(level, hive)) {
            return;          // smoked (stage 5): its alarm smell hidden, nothing angers it
        }
        Hive page = HiveBook.get(level).at(hive);
        if (page != null && page.bivouac) {
            return;          // a swarm's cluster (stage 6): gorged on honey and with no comb to guard, it is gentle
        }
        Temper t = tempers(level).get(hive.asLong());
        if (t != null && t.mood == Mood.ANGRY) {
            return;
        }
        if (t != null && t.mood == Mood.WARNING) {
            erupt(level, hive, t, by);
            return;
        }
        if (warnFirst && (t == null || level.getGameTime() - t.since >= TOUCHY_TICKS)) {
            warn(level, hive, by);
        } else {
            erupt(level, hive, t == null ? new Temper() : t, by);
        }
    }

    private static void warn(ServerLevel level, BlockPos hive, LivingEntity by) {
        AngryBeeSwarm swarm = AngryBeeSwarm.warn(level, hive, middle(level, hive), by);
        if (swarm == null) {
            return;
        }
        Temper t = new Temper();
        t.mood = Mood.WARNING;
        t.since = level.getGameTime();
        t.target = by.getUUID();
        t.swarm = swarm;
        tempers(level).put(hive.asLong(), t);
    }

    private static void erupt(ServerLevel level, BlockPos hive, Temper t, LivingEntity by) {
        BlockState s = level.getBlockState(hive);
        if (!(s.getBlock() instanceof HiveBlock block) || !HiveBlock.upper(s)) {
            return;
        }
        int bees = HiveSlots.launchers(block, s).length;
        if (bees <= 0) {
            return;
        }
        if (t.swarm != null && !t.swarm.isRemoved()) {
            t.swarm.erupt(by, bees);
        } else {
            t.swarm = AngryBeeSwarm.erupt(level, hive, middle(level, hive), by, bees);
            if (t.swarm == null) {
                return;
            }
        }
        t.mood = Mood.ANGRY;
        t.since = level.getGameTime();
        t.target = by.getUUID();
        tempers(level).put(hive.asLong(), t);
        // the wall thins in one swap: the bees that flew are drawn by the swarm now
        if (s.getValue(HiveBlock.WALL) == HiveWall.FULL) {
            wall(level, hive, s, block, HiveWall.THINNED);
        }
        // its bees out are the first to meet the intruder (the guards first)
        for (HoneyBeeEntity bee : HiveBees.outOf(level, hive)) {
            bee.defend(t.swarm);
        }
    }

    private static void wall(ServerLevel level, BlockPos hive, BlockState upper, HiveBlock block, HiveWall wall) {
        BlockState top = upper.setValue(HiveBlock.WALL, wall);
        level.setBlock(hive, top, Block.UPDATE_ALL);
        if (block.twoBlocks(top)) {
            level.setBlock(hive.below(), top.setValue(HiveBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER),
                    Block.UPDATE_ALL);
        }
    }

    // ---------------------------------------------------------------- the swarm's own news

    /**
     * The swarm's bees are back on their comb ({@link AngryBeeSwarm}): the hive book judges its wall again (full, unless
     * it is short of bees) at once, the stings it gave are taken off its bees, and it is touchy for a while.
     */
    public static void home(ServerLevel level, BlockPos hive, int stings) {
        Temper t = tempers(level).get(hive.asLong());
        if (t != null) {
            t.mood = Mood.TOUCHY;
            t.since = level.getGameTime();
            t.swarm = null;
            t.target = null;
        }
        HiveBook book = HiveBook.get(level);
        Hive h = book.at(hive);
        if (h != null) {
            h.bees = Math.max(0, h.bees - stings);
            book.setDirty();
            book.show(level, h);
        }
    }

    /** A warning's guards are back in (it calmed): nothing changed on the comb. */
    public static void calmed(ServerLevel level, BlockPos hive) {
        Temper t = tempers(level).get(hive.asLong());
        if (t != null && t.mood == Mood.WARNING) {
            tempers(level).remove(hive.asLong());
        }
    }

    // ---------------------------------------------------------------- the server's clock

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 3) {
            return;
        }
        Map<Long, Temper> tempers = tempers(level);
        long now = level.getGameTime();
        // tempers that ended by themselves: a swarm unloaded with its land, a touchy hive calmed down; and a hive gone
        // in the middle of its warning (its log chopped, a fire) calls its guards off, or they followed for good
        for (Iterator<Map.Entry<Long, Temper>> it = tempers.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Temper> e = it.next();
            Temper t = e.getValue();
            BlockPos hive = BlockPos.of(e.getKey());
            if (t.mood == Mood.TOUCHY && now - t.since >= TOUCHY_TICKS) {
                it.remove();
            } else if (t.mood == Mood.WARNING && t.swarm != null && !t.swarm.isRemoved() && HiveBook.get(level).at(hive) == null) {
                t.swarm.calm();
            } else if (t.mood != Mood.TOUCHY && (t.swarm == null || t.swarm.isRemoved())) {
                it.remove();             // (its swarm is gone without coming home: the hive book judges the wall again)
                if (t.mood == Mood.ANGRY && HiveBook.landReady(level, hive)) {
                    HiveBook book = HiveBook.get(level);
                    Hive h = book.at(hive);
                    if (h != null) {
                        book.show(level, h);
                    }
                }
            }
        }
        List<ServerPlayer> players = level.players();
        for (Hive h : HiveBook.get(level).all()) {
            Temper t = tempers.get(h.pos.asLong());
            if (t != null && t.mood == Mood.ANGRY) {
                continue;
            }
            if (!HiveBook.landReady(level, h.pos) || !(level.getBlockState(h.pos).getBlock() instanceof HiveBlock)) {
                continue;
            }
            // smoke (stage 5): its wall parts within a quarter second of a fire lit under it, and a warning or
            // touchiness ends; the smoke gone, the hive book judges its wall again
            boolean smoked = HiveSmoke.smoked(level, h.pos);
            if (smoked != (level.getBlockState(h.pos).getValue(HiveBlock.WALL) == HiveWall.PARTED)) {
                HiveBook.get(level).show(level, h);
            }
            if (smoked) {
                if (t != null && t.mood == Mood.WARNING && t.swarm != null) {
                    t.swarm.calm();
                } else if (t != null) {
                    tempers.remove(h.pos.asLong());
                }
                continue;
            }
            Vec3 middle = middle(level, h.pos);
            if (t != null && t.mood == Mood.WARNING) {
                Entity target = t.target == null ? null : level.getEntity(t.target);
                double d = counts(target) ? far(middle, target) : Double.MAX_VALUE;
                if (d > CALMS) {
                    if (t.swarm != null) {
                        t.swarm.calm();
                    } else {
                        tempers.remove(h.pos.asLong());
                    }
                } else if (d <= CLOSE || (now - t.since >= WARN_TICKS && d <= NEAR)) {
                    erupt(level, h.pos, t, (LivingEntity) target);
                } else if (now - t.since >= WARN_TICKS) {
                    if (t.swarm != null) {
                        t.swarm.calm();
                    } else {
                        tempers.remove(h.pos.asLong());
                    }
                }
                continue;
            }
            if (players.isEmpty()) {
                continue;
            }
            Player near = null;
            double best = NEAR;
            for (ServerPlayer p : players) {
                if (counts(p) && p.level() == level) {
                    double d = far(middle, p);
                    if (d <= best) {
                        best = d;
                        near = p;
                    }
                }
            }
            if (near != null) {
                provoke(level, h.pos, near, true);
            }
        }
    }

    // ---------------------------------------------------------------- what sets a hive off

    /** The upper block of the hive at {@code pos} (either half), or null. */
    @Nullable
    static BlockPos hiveAt(BlockState state, BlockPos pos) {
        if (!(state.getBlock() instanceof HiveBlock)) {
            return null;
        }
        return HiveBlock.upper(state) ? pos : pos.above();
    }

    /**
     * A name tag on a honey bee or a queen: nothing, the tag kept. They are never saved and go into their hive for good,
     * and the tag went with them (review R20-57).
     */
    @SubscribeEvent
    public static void onNameTag(PlayerInteractEvent.EntityInteract event) {
        if (event.getItemStack().is(net.minecraft.world.item.Items.NAME_TAG)
                && (event.getTarget() instanceof HoneyBeeEntity || event.getTarget() instanceof com.antcolonies.savanna.animal.HoneyBeeQueenEntity)) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);
        }
    }

    /** A player starting to break a hive (a hit): it erupts. */
    @SubscribeEvent
    public static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }
        BlockPos hive = hiveAt(level.getBlockState(event.getPos()), event.getPos());
        if (hive != null) {
            provoke(level, hive, event.getEntity(), false);
        }
    }

    /**
     * A player breaking a hive, or the wood a hanging comb hangs from: its swarm erupts with no home to go back to (the
     * rest of a colony whose wood is chopped leaves for a new one, {@link HiveSwarming#cutLoose}).
     */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos hive = hiveAt(event.getState(), event.getPos());
        if (hive == null) {
            BlockPos under = event.getPos().below();
            BlockState below = level.getBlockState(under);
            if (below.getBlock() instanceof HiveBlock && !(below.getBlock() instanceof CavityHiveBlock) && HiveBlock.upper(below)) {
                hive = under;
            }
        }
        if (hive != null) {
            provoke(level, hive, event.getPlayer(), false);
        }
    }

    /** A player's arrow, trident or snowball into a hive: it erupts at the shooter. */
    @SubscribeEvent
    public static void onShot(ProjectileImpactEvent event) {
        if (!(event.getProjectile().level() instanceof ServerLevel level) || !(event.getRayTraceResult() instanceof BlockHitResult hit)) {
            return;
        }
        BlockPos hive = hiveAt(level.getBlockState(hit.getBlockPos()), hit.getBlockPos());
        if (hive != null && event.getProjectile().getOwner() instanceof Player shooter) {
            provoke(level, hive, shooter, false);
        }
    }

    /** A blast near a hive: it erupts at whoever set it off, or else at the nearest player. */
    @SubscribeEvent
    public static void onBlast(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = event.getExplosion().center();
        Entity cause = event.getExplosion().getIndirectSourceEntity();
        for (Hive h : HiveBook.get(level).all()) {
            if (h.pos.distToCenterSqr(at) > BLAST * BLAST) {
                continue;
            }
            LivingEntity target = cause instanceof Player p && counts(p) ? p : null;
            if (target == null) {
                Player p = level.getNearestPlayer(h.pos.getX() + 0.5, h.pos.getY() + 0.5, h.pos.getZ() + 0.5, 16.0, HiveDefence::counts);
                target = p;
            }
            if (target != null) {
                provoke(level, h.pos, target, false);
            }
        }
    }

    /** For the tests: every hive calm again, swarms and all. */
    public static void calmAll(ServerLevel level) {
        for (Temper t : tempers(level).values()) {
            if (t.swarm != null) {
                t.swarm.discard();
            }
        }
        tempers(level).clear();
    }
}
