package com.antcolonies.savanna.colony;

import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.Claims;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NestWalls;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.Route;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.MoundPieceBlock;
import com.antcolonies.savanna.block.MudCrustBlock;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.block.TermiteHoleBlock;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.block.TermiteMouthBlock;
import com.antcolonies.savanna.block.TermiteRampBlock;
import com.antcolonies.savanna.block.TermiteSpireBlock;
import com.antcolonies.savanna.block.TermiteTunnelBlock;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.registry.ModTags;
import com.antcolonies.savanna.species.SavannaNumbers.MoundNumbers;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.Phase8Masonry;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The termite mound of one colony (species whose profile has a {@code mound}; the others build the ant hill): how big
 * the colony lets it be now, where the next layer of soil goes, the chimney blocks to shape, what has to be cleared out
 * when the mound grows, and the galleries under it where the soil is dug.
 *
 * <p>How big: the colony earns blocks over time ({@link #getAllowance}: the profile's blocks per day, plus more per
 * worker, so age and size both count), and the mound's stage ({@link MoundPlan#stage}) is the tallest one whose blocks
 * it has earned. The termites build that stage block by block, layer by layer: one dug block gives the soil for one
 * mound block ({@link TermiteMoundBlock#FINISHED} pellets), and wet soil must set before more is stacked on it.
 *
 * <p>The cathedral (tunnel plan step 4): the plan's tunnels ({@link MoundPlan.Part#TUNNEL}) are built as soil and then
 * carved ({@link MoundShaping}); ramps, spire pieces and chimney mouths take one pellet each and go where the plan
 * puts them once what they stand on is there. The termites work from inside, by the rules of {@link MoundReach}.
 */
public class Mound {
    /** How long (in ticks) a termite's claim on a spot it carries soil to, or a chimney block it shapes, lasts. */
    static final int CLAIM_TICKS = 600;
    /** How long (in ticks) a termite that set out to dig soil counts as bringing some. */
    private static final int SOIL_CLAIM_TICKS = 600;
    /** How far down (in blocks) a wall at the foot of the mound is filled in to reach the ground (a dip, a slope). */
    private static final int MAX_FOOTING = 3;
    /**
     * How long (in ticks, 5 minutes) the termites may go without building anything before they move on to the next stage
     * anyway (my pick): a spot nobody can get to (a player broke the tunnels, odd ground) never stops the mound growing.
     */
    private static final int STALL_TICKS = 6000;
    /** How often (in ticks) they look whether the stage they build is finished. */
    private static final int STAGE_CHECK_TICKS = 100;
    /**
     * After this long (in ticks, a minute) without anything built, the termites may fall back on building from outside
     * (at night) or from 2 blocks away (my pick): before that a spot they cannot get to from inside just waits for the
     * tunnel that will lead to it (the plan never needs the fallbacks).
     */
    private static final int FALLBACK_AFTER_TICKS = 1200;
    /** How long (in ticks) a spot nobody found a way to from inside is left alone. */
    private static final int UNREACHABLE_TICKS = 200;
    /**
     * A watcher this near (blocks, sideways), and the mound holds its plan ({@link #keepShapes}): twice the 64 at which a
     * far colony comes back as real insects, so the second it takes to grow is over long before (my pick).
     */
    private static final int SHAPES_NEAR = 128;

    private final Colony colony;
    private final BlockPos center;

    /** Blocks the colony has earned for its mound (see {@link #getAllowance}). Saved. */
    private double allowance;
    /** Game time the allowance was last brought up to date. Saved. */
    private long updatedAt = Colony.NOT_SET;
    /** The stage the termites build now (see {@link #getStage}). Saved; 0 = not started yet (or an old save). */
    private int workStage;
    /** When the termites last built, carved, reshaped or cleared something (not saved: counts from the load). */
    private long lastProgress = Colony.NOT_SET;
    private long stageCheckedAt;

    /** Who carries soil to which spot, and who carves which tunnel (not saved). */
    private final Map<UUID, Claim> buildClaims = new HashMap<>();
    /** The shaping work: tunnels to carve, pieces to reshape or clear (see {@link MoundShaping}). */
    private final MoundShaping shaping = new MoundShaping(this);
    /** The soil drying where Minecraft gives no random ticks: beside a spectator, after a time away (R5-3). */
    private final MoundDrying drying;
    /** Spots a termite found no way to from inside, left alone until the game time given (not saved). */
    private final Map<BlockPos, Long> unreachable = new HashMap<>();
    /** Tunnel blocks a builder holds a window open in, until the game time given ({@link #plugStrayWindows}; not saved). */
    private final Map<BlockPos, Long> windowsHeld = new HashMap<>();
    /** A Cathedral channel has room for one holder while a temporary work opening is in use. */
    private final Map<BlockPos, WindowClaim> trialWindows = new HashMap<>();
    private record WindowClaim(UUID owner, Direction side, long until, @Nullable BlockState reservedFace) {}
    /** How often (ticks) the mound looks for windows nobody works through. */
    private static final int WINDOW_LOOK_TICKS = 100;
    /** Termites on their way to dig soil (not saved). */
    private final Claims<UUID> soilClaims = new Claims<>();
    private static final String TRIAL_MOUND_PREFIX = "phase6Mound";
    private static final String TRIAL_MOUND_SEED = TRIAL_MOUND_PREFIX + "Seed";
    private static final String TRIAL_MOUND_VARIANT = TRIAL_MOUND_PREFIX + "Cathedral";
    private static final String TRIAL_MOUND_DIGS = TRIAL_MOUND_PREFIX + "PartialDigs";
    private static final Set<String> TRIAL_MOUND_KEYS = Set.of(TRIAL_MOUND_SEED, TRIAL_MOUND_VARIANT,
            TRIAL_MOUND_DIGS, Phase8Masonry.KEY, Phase8Masonry.SURFACE);
    /** How many pellets are already owned by workers from each not-yet-completed dig. */
    private final Map<BlockPos, Integer> pelletsTaken = new HashMap<>();
    private static final int TRIAL_TRACKED_DIGS = 64;
    /** The marked scene's immutable identity; used to discard any cached answer from before enrollment. */
    @Nullable
    private Long trialPlanSeed;
    private boolean trialPlanCathedral;
    private static final boolean TRIAL_TRACE = Boolean.getBoolean("antcolonies.phase6.trace");
    @Nullable
    private java.util.function.Consumer<Phase6Press> trialPressObserver;

    @Nullable
    private Phase6Press lastPhase6Press;

    public record Phase6Press(long tick, UUID worker, BlockPos from, BlockPos at, BlockState before, BlockState after) {}

    /** Read-only transient observation; the saved world/ledger, not this, is the authority. */
    @Nullable
    public Phase6Press lastPhase6Press() {
        return lastPhase6Press;
    }

    /** Test-only observation of actual successful commits; no job or state is created. */
    public void observePhase6PressForTests(java.util.function.Consumer<Phase6Press> observer) {
        trialPressObserver = observer;
    }

    record Claim(BlockPos spot, long until) {
    }

    /** Worked out once per profile (it only changes on /reload). */
    @Nullable
    private MoundNumbers shapesFor;
    @Nullable
    private Long seedForTests;
    private boolean playRulesForTests;
    private int[] wallsAt = new int[0];
    /** The soil counts read from the save (empty in an older one): the stage is known at once, with no mound grown. */
    private int[] savedWalls = new int[0];
    /** How far each stage's foot reaches ({@link #footReach}); saved like the soil counts. */
    private int[] reachAt = new int[0];
    /** Every stage of the plan, held while a watcher is near ({@link #keepShapes}); not saved. */
    @Nullable
    private List<MoundPlan.Shape> held;
    private int cachedStage;
    private boolean crumbleDue; // the stage changed: leftovers of earlier stages still to crumble
    private Map<BlockPos, MoundPlan.Part> cachedParts = Map.of();
    @Nullable
    private MoundPlan.Shape cachedShape;
    @Nullable
    private List<BlockPos> galleries;
    private BlockPos galleriesHub = BlockPos.ZERO;
    private long spotsTick = Long.MIN_VALUE;
    private List<BlockPos> spots = List.of();

    Mound(Colony colony) {
        this.colony = colony;
        this.center = colony.getCenter();
        this.drying = new MoundDrying(this);
    }

    /** The shaping work of the plan: tunnels to carve, pieces to reshape or clear away. */
    public MoundShaping shaping() {
        return shaping;
    }

    /**
     * " | mound stage 3 (earned 5) of 32, 30/36 blocks finished, earned 41.2 blocks" for the colony list, or nothing
     * without the profile's mound numbers: the stage the termites build now, and the one the colony has earned (they
     * get there one stage at a time).
     */
    public String describe(Level level) {
        if (numbers() == null) {
            return "";
        }
        int h = getStage(level);
        // (never waits for a plan, R5-1: a mound whose soil counts are not known yet shows "?" until they are)
        String walls = wallsKnown(numbers(), waits(level)) ? String.valueOf(wallsAt[Math.max(1, Math.min(h, maxHeight(numbers())))]) : "?";
        return String.format(" | mound stage %d (earned %d) of %d, %d/%s blocks finished, earned %.1f blocks", h, getEarnedStage(level),
                maxHeight(numbers()), countFinished(level), walls, getAllowance(level));
    }

    Colony colony() {
        return colony;
    }

    /** The entrance of the nest, where the mound stands (the plan's offsets are from it). */
    BlockPos center() {
        return center;
    }

    /** The plan of the stage now being built (worked out by {@link #getParts}), or null before it is. */
    @Nullable
    MoundPlan.Shape shape() {
        return cachedShape;
    }

    /** Something of the mound was shaped: the build spots are worked out again, and the stage is still going. */
    void shaped(Level level) {
        spotsTick = Long.MIN_VALUE;
        progressed(level);
    }

    /** The mound numbers of the colony's species, or null if it builds no mound. */
    @Nullable
    public MoundNumbers numbers() {
        return colony.profile().section(SavannaNumbers.MOUND).orElse(null);
    }

    /** True once there is building to do: the species builds a mound and the colony has workers. */
    public boolean isActive() {
        return numbers() != null && !colony.isFounding();
    }

    public boolean phase6Cathedral() {
        return colony.nest().phase6Cathedral();
    }

    private int maxHeight(MoundNumbers numbers) {
        return MoundPlan.maxHeight(numbers, phase6Cathedral());
    }

    private void syncTrialGeometry() {
        if (!colony.nest().phase6Active()) {
            return;
        }
        long seed = colony.nest().phase6Seed();
        boolean cathedral = phase6Cathedral();
        if (trialPlanSeed != null && trialPlanSeed == seed && trialPlanCathedral == cathedral) {
            return;
        }
        trialPlanSeed = seed;
        trialPlanCathedral = cathedral;
        shapesFor = null;
        held = null;
        cachedStage = 0;
        cachedShape = null;
        cachedParts = Map.of();
        spotsTick = Long.MIN_VALUE;
        savedWalls = new int[0];
        reachAt = new int[0];
    }

    /** What makes this colony's mound look a little different from every other one (fixed per colony). */
    private long seed() {
        if (colony.nest().phase6Active()) {
            return colony.nest().phase6Seed();
        }
        return seedForTests != null ? seedForTests : colony.getId().getMostSignificantBits() ^ colony.getId().getLeastSignificantBits();
    }

    /** Tests only: gives this mound the shape of another colony's (from a save of the user's world). */
    public void setSeedForTests(long seed) {
        seedForTests = seed;
        savedWalls = new int[0];
        reachAt = new int[0];
        held = null;
        shapesFor = null;
        cachedStage = 0;
    }

    /**
     * Whether the soil counts of the mound's stages ({@link #wallsAt}) are known: from the mound grown since the game
     * started, else from the save. If neither, the mound is grown now ({@code wait}, about a second: a command, a
     * test, a mound set to a stage) or on a background thread, the answer false until it is done (the colony's own
     * ticking never waits: tick spikes, 2026-11-10).
     */
    private boolean wallsKnown(MoundNumbers numbers, boolean wait) {
        syncTrialGeometry();
        if (numbers.equals(shapesFor)) {
            return true;
        }
        int[] walls = MoundPlan.wallsIfKnown(numbers, seed(), phase6Cathedral());
        if (walls == null && savedWalls.length == maxHeight(numbers) + 1) {
            walls = savedWalls;
        }
        if (walls == null) {
            if (!wait) {
                MoundPlan.grownSoon(numbers, seed(), phase6Cathedral());
                return false;
            }
            MoundPlan.growth(numbers, seed(), phase6Cathedral());
            walls = MoundPlan.wallsIfKnown(numbers, seed(), phase6Cathedral());
        }
        shapesFor = numbers;
        wallsAt = walls;
        cachedStage = 0;
        return true;
    }

    /**
     * How far (blocks, flat) the mound's foot reaches from its middle at its stage now. Known from the mound grown since
     * the game started or from the save, with no shape needed (a scout looking round at a termite mound far from every
     * player froze the game 1 to 3 s while its shape was grown, tick spikes 2026-11-10); until it is known, about that
     * ({@link com.antcolonies.savanna.worldgen.MoundPlaces#footReach}).
     */
    public int footReach(Level level) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return 0;
        }
        int h = getStage(level);
        int[] known = MoundPlan.reachIfKnown(numbers, seed(), phase6Cathedral());
        if (known != null) {
            reachAt = known;
        } else if (reachAt.length != maxHeight(numbers) + 1) {
            MoundPlan.grownSoon(numbers, seed(), phase6Cathedral());
            return (int) Math.ceil(com.antcolonies.savanna.worldgen.MoundPlaces.footReach(h));
        }
        return reachAt[Math.max(1, Math.min(h, maxHeight(numbers)))];
    }

    /** The game test server waits for a mound's shape: its ticks outrun the second of growing (docs/BUGS.md 73). */
    private boolean waits(Level level) {
        return !playRulesForTests && level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer;
    }

    /** Tests only: this mound never waits for its plan, as in play (R5-1's test), though the test server else does. */
    public void playRulesForTests() {
        playRulesForTests = true;
    }

    /** How many blocks of soil the mound has at stage {@code h}. */
    public int wallsAt(int h) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return 0;
        }
        wallsKnown(numbers, true);
        return wallsAt[Math.max(1, Math.min(h, maxHeight(numbers)))];
    }

    /**
     * Every stage of the mound's plan: the one held while a watcher is near ({@link #keepShapes}), else the plan's own
     * (kept for the last few mounds asked for; grown on the spot, about a second, if it is not: only the crumbling
     * asks, right after {@link #getParts} had the plan).
     */
    private List<MoundPlan.Shape> stages(MoundNumbers numbers) {
        return held != null ? held : MoundPlan.growth(numbers, seed(), phase6Cathedral());
    }

    private MoundPlan.Shape stage(int h, MoundNumbers numbers) {
        List<MoundPlan.Shape> stages = stages(numbers);
        return stages.get(Math.max(1, Math.min(h, stages.size() - 1)));
    }

    /**
     * Once a second while the colony is away (near, {@link #tick} holds the plan): while a watcher is within
     * {@link #SHAPES_NEAR} blocks the mound holds on to its plan (asked for in the background on the way in, so it is
     * there before anything needs it); farther off it lets go, and only the soil counts stay.
     */
    void keepShapes(net.minecraft.server.level.ServerLevel level) {
        syncTrialGeometry();
        MoundNumbers numbers = numbers();
        if (numbers == null || !com.antcolonies.colony.Watchers.near(level, center, SHAPES_NEAR)) {
            held = null;
        } else if (held == null) {
            held = MoundPlan.growthSoon(numbers, seed(), phase6Cathedral());
        }
        if (held != null) {
            drying.tick(level, getParts(level)); // (its soil dries by the time it was left alone, before the player is there)
        }
    }

    /** Tests only: the mound's soil was last looked at this many ticks ago (it dries by that time on the next look). */
    public void leftAloneForTests(Level level, long ticks) {
        drying.last = level.getGameTime() - ticks;
    }

    /** Tests only: the mound's soil gets the random ticks of this many game ticks now ({@link MoundDrying}). */
    public void dryForTests(net.minecraft.server.level.ServerLevel level, long ticks) {
        drying.giveForTests(level, partsNow(level), ticks);
    }

    /**
     * The blocks the colony has earned for its mound by now: the profile's {@code blocks_per_day}, plus
     * {@code blocks_per_day_per_worker} for each worker it has, for every day since its first workers were born (never
     * more than the full mound). Worked out from the game time, so it keeps growing while the chunk is not loaded.
     */
    public double getAllowance(Level level) {
        MoundNumbers numbers = numbers();
        long now = level.getGameTime();
        if (numbers == null || colony.isFounding() || updatedAt == Colony.NOT_SET) {
            updatedAt = numbers == null || colony.isFounding() ? Colony.NOT_SET : now;
            return allowance;
        }
        int workers = colony.getCount(TermiteWorkerEntity.CASTE);
        double perTick = (numbers.blocksPerDay() + numbers.blocksPerDayPerWorker() * workers) / 24000.0;
        double most = wallsKnown(numbers, waits(level)) ? wallsAt[maxHeight(numbers)] : Double.MAX_VALUE; // (capped once known)
        allowance = Math.min(most, allowance + Math.max(0, now - updatedAt) * perTick);
        updatedAt = now;
        return allowance;
    }

    /** The tallest stage whose blocks the colony has earned (at least the first). */
    public int getEarnedStage(Level level) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return 0;
        }
        if (!wallsKnown(numbers, waits(level))) {
            return Math.max(1, workStage); // (its shape still being worked out: no further than it has got)
        }
        double earned = getAllowance(level);
        int h = 1;
        while (h < maxHeight(numbers) && wallsAt[h + 1] <= earned) {
            h++;
        }
        return h;
    }

    /**
     * The stage the termites build now: only read here, never moved on (R5-1: asking a far mound for its stage grew its
     * whole plan on the game's own thread, and moved the stage on with nothing built where the land was not loaded).
     * The stage moves in the two places that build: beside a player once a second ({@link #moveStageOn}), and with the
     * builder numbers ({@link #nextStage}). An old save (no stage saved yet) starts at the first stage and climbs.
     */
    public int getStage(Level level) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return 0;
        }
        int earned = getEarnedStage(level);
        if (workStage <= 0) {
            workStage = 1; // a new colony, or an old save: up from the first stage, one at a time
        }
        workStage = Math.min(workStage, earned);
        return workStage;
    }

    /**
     * Once a second beside a player ({@link #tick}): the termites finish one stage before they start the next, up to
     * the stage the colony has earned ({@link #getEarnedStage}): the stages are proven buildable one after the other
     * ({@link MoundGrowth}), not in jumps. If they have built nothing for {@link #STALL_TICKS} (a spot nobody can get
     * to), they move on anyway. The pieces of earlier stages where the plan has nothing any more crumble when a new
     * stage begins (see {@link MoundGrowth#crumblesAway}).
     */
    private void moveStageOn(Level level) {
        int earned = getEarnedStage(level);
        getStage(level);
        long now = level.getGameTime();
        if (lastProgress == Colony.NOT_SET || now - stageCheckedAt > 3L * STAGE_CHECK_TICKS) {
            lastProgress = now; // just loaded (or the colony was away): the stall clock starts now
        }
        if (now - stageCheckedAt < STAGE_CHECK_TICKS) {
            return;
        }
        stageCheckedAt = now;
        if (workStage < earned && stageKnown(level)
                && ((!phase6Cathedral() && now - lastProgress >= STALL_TICKS) || isStageDone(level))) {
            workStage++;
            lastProgress = now;
        }
    }

    /**
     * Whether the stage being built can be judged now: its plan is here (not still being grown in the background) and
     * every cell of it lies in loaded land. Without that nobody may call the stage finished or stalled (R5-1: in land
     * not loaded every cell was passed over, so the answer was always "finished").
     */
    private boolean stageKnown(Level level) {
        Map<BlockPos, MoundPlan.Part> parts = getParts(level);
        if (parts.isEmpty() || cachedStage != getStage(level)) {
            return false;
        }
        for (BlockPos pos : parts.keySet()) {
            if (!LandReady.at(level, pos)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Sets the mound's stage (debug command and tests): the colony has earned exactly the blocks of stage {@code h}; the
     * termites build their way up to it one stage after the other.
     */
    public void setStage(Level level, int h) {
        allowance = wallsAt(h);
        updatedAt = colony.isFounding() ? Colony.NOT_SET : level.getGameTime();
        workStage = Math.min(Math.max(workStage, 1), h);
    }

    /** Sets the stage the termites build now as well (tests, the instant build): stage {@code h} at once. */
    public void setWorkStage(Level level, int h) {
        setStage(level, h);
        workStage = h;
    }

    /**
     * The brain, step 2d ({@link BuildLife}): if the stage being built is finished (or {@code stalled}: nothing more of
     * it can be built, see {@link #STALL_TICKS}) and the colony has earned a taller one, the next stage starts now (the
     * real termites look every few seconds, {@link #moveStageOn}). True if it did. Never while the stage cannot be judged
     * ({@link #stageKnown}).
     */
    boolean nextStage(Level level, boolean stalled) {
        int stage = getStage(level);
        if (stage >= getEarnedStage(level) || !stageKnown(level)
                || (!stalled || phase6Cathedral()) && !isStageDone(level)) {
            return false;
        }
        workStage = stage + 1;
        stageCheckedAt = level.getGameTime();
        progressed(level);
        spotsTick = Long.MIN_VALUE;
        return true;
    }

    /** Something was built, carved, reshaped or cleared: the stage is still going. */
    private void progressed(Level level) {
        lastProgress = level.getGameTime();
    }

    /** Whether every cell of the stage being built is as the plan has it (nothing left to build, carve, reshape or clear). */
    private boolean isStageDone(Level level) {
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : getParts(level).entrySet()) {
            if (LandReady.at(level, entry.getKey()) && jobAt(level, entry.getKey(), entry.getValue()) != null) {
                return false;
            }
        }
        return true;
    }

    /** A colony's mound cells (none for a species without a mound): {@link #getParts} through its part. */
    public static Map<BlockPos, MoundPlan.Part> partsOf(Colony colony, Level level) {
        return colony.part(SavannaParts.MOUND).map(mound -> mound.getParts(level)).orElse(Map.of());
    }

    /**
     * The mound's cells inside the home ({@link Nest#isInside}): its hollow shaft once roofed over into {@code cells},
     * its built mouths, tunnels and spire pieces into {@code channels}.
     */
    void addInside(Level level, java.util.Set<BlockPos> cells, java.util.Set<BlockPos> channels) {
        getParts(level).forEach((pos, part) -> {
            if (part == MoundPlan.Part.OPEN) {
                // Only once roofed over: a young mound's shaft open to the sky is outside (termites coming home
                // stopped in it, clinging to its walls above the plug, the user's bug of 2026-10-13).
                if (com.antcolonies.colony.GroundTop.isRoofed(level, pos)) {
                    cells.add(pos);
                }
            } else if (part == MoundPlan.Part.MOUTH || part == MoundPlan.Part.TUNNEL || part == MoundPlan.Part.SPIRE) {
                channels.add(pos);
            }
        });
    }

    /**
     * Every cell of the mound at its stage now, in world positions. Empty if the colony builds no mound. Never grows
     * the plan on the game's own thread (R5-1, a freeze of one to two seconds a mound): while the plan is not here it is
     * asked for in the background and this answers with what it has, the cells of the stage it last knew or none (the
     * callers all take "no cells" as "nothing to do yet"). Who must have the cells now asks {@link #partsNow}.
     */
    public Map<BlockPos, MoundPlan.Part> getParts(Level level) {
        return parts(level, waits(level));
    }

    /**
     * {@link #getParts}, waiting (about a second) for a plan that is not here: only where the answer cannot come later
     * and happens once (the colony's end, a mound of new land put in, a mound put up at once by a command or a test).
     */
    public Map<BlockPos, MoundPlan.Part> partsNow(Level level) {
        return parts(level, true);
    }

    private Map<BlockPos, MoundPlan.Part> parts(Level level, boolean wait) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return Map.of();
        }
        int h = getStage(level);
        if (h != cachedStage) {
            List<MoundPlan.Shape> stages = held != null ? held : wait ? MoundPlan.growth(numbers, seed(), phase6Cathedral()) : MoundPlan.growthSoon(numbers, seed(), phase6Cathedral());
            if (stages == null) {
                return cachedParts; // (on its way)
            }
            MoundPlan.Shape shape = stages.get(Math.max(1, Math.min(h, stages.size() - 1)));
            Map<BlockPos, MoundPlan.Part> parts = new LinkedHashMap<>();
            shape.parts().forEach((offset, part) -> parts.put(center.offset(offset), part));
            cachedParts = parts;
            cachedShape = shape;
            cachedStage = h;
            crumbleDue = true; // done on the colony's next tick, not here: this is only a lookup
        }
        return cachedParts;
    }

    /**
     * Called once a second for the colony (by the queen): the plan is held (asked for in the background; nothing is
     * done while it is on its way), the stage moves on when it is finished ({@link #moveStageOn}), and the pieces of
     * earlier stages where the stage now being built has nothing crumble away, once after the stage has changed (see
     * {@link #crumbleLeftovers}).
     */
    public void tick(Level level) {
        syncTrialGeometry();
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return;
        }
        if (held == null) {
            // (the colony is here, its insects real: it holds its plan)
            held = waits(level) ? MoundPlan.growth(numbers, seed(), phase6Cathedral()) : MoundPlan.growthSoon(numbers, seed(), phase6Cathedral());
            if (held == null) {
                return;
            }
        }
        moveStageOn(level);
        Map<BlockPos, MoundPlan.Part> parts = getParts(level);
        if (crumbleDue && !parts.isEmpty()) {
            crumbleDue = false;
            crumbleLeftovers(level, numbers, cachedStage);
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            drying.tick(server, parts);
        }
        plugStrayWindows(level, parts);
    }

    /**
     * The pieces (ramps, spire pieces, mouths) of earlier stages in cells where stage {@code h} has nothing crumble away
     * (the termites could not get to them from inside: an old spire top the spire has grown away from).
     */
    private void crumbleLeftovers(Level level, MoundNumbers numbers, int h) {
        java.util.Set<BlockPos> earlier = new java.util.HashSet<>();
        for (int stage = 1; stage < h; stage++) {
            stage(stage, numbers).parts().forEach((offset, part) -> {
                if (isPiece(part)) {
                    earlier.add(offset);
                }
            });
        }
        for (BlockPos offset : earlier) {
            BlockPos pos = center.offset(offset);
            if (MoundGrowth.crumblesAway(cachedParts.get(pos)) && LandReady.at(level, pos) && isPieceBlock(level.getBlockState(pos))) {
                level.destroyBlock(pos, false);
            }
        }
    }

    /** A shaped piece of the mound (a ramp, a spire piece, a mouth), not a tunnel block. */
    static boolean isPieceBlock(BlockState state) {
        return state.getBlock() instanceof MoundPieceBlock && !(state.getBlock() instanceof TermiteTunnelBlock);
    }

    /**
     * What the plan still wants done in a cell now, the same as in the pretend mound ({@link MoundGrowth}): soil (or a
     * layer more of it), a piece, a carved tunnel (or a tunnel's doors into the shaft), a piece reshaped into the
     * plan's one (or filled up where it stands into the soil or tunnel block the plan has there: never cleared first, so
     * nothing above it is left hanging and a spire's channel is never cut), the shaft dug out. Null if nothing (done, or something it does
     * not change stands there: soil where a piece would go stays).
     */
    @Nullable
    public MoundGrowth.Job jobAt(Level level, BlockPos pos, MoundPlan.Part part) {
        BlockState state = level.getBlockState(pos);
        boolean empty = state.canBeReplaced() && state.getFluidState().isEmpty();
        boolean wet = state.getBlock() instanceof TermiteMoundBlock && !TermiteMoundBlock.isFinished(state);
        boolean crust = MudCrustBlock.isCrust(state); // a thin wall of mud, packed full with soil
        return switch (part) {
            case OPEN -> isClearJob(level, pos) ? MoundGrowth.Job.CLEAR : null;
            case WALL -> empty || wet || crust ? MoundGrowth.Job.SOIL : isPieceBlock(state) ? MoundGrowth.Job.RESHAPE : null;
            case TUNNEL -> empty || wet || crust ? MoundGrowth.Job.SOIL : shaping.isCarveJob(level, pos) ? MoundGrowth.Job.CARVE
                    : isPieceBlock(state) ? MoundGrowth.Job.RESHAPE : null;
            case RAMP, SPIRE, MOUTH -> empty ? MoundGrowth.Job.PIECE
                    : isPieceBlock(state) && !isPlannedPiece(state, pos, part) ? MoundGrowth.Job.RESHAPE : null;
        };
    }

    /** Whether the piece standing here is the one the plan wants (a ramp's corner follows the ramps beside it on its own). */
    private boolean isPlannedPiece(BlockState state, BlockPos pos, MoundPlan.Part part) {
        BlockPos offset = pos.subtract(center);
        return switch (part) {
            case RAMP -> state.getBlock() instanceof TermiteRampBlock && cachedShape != null
                    && state.getValue(TermiteRampBlock.FACING) == cachedShape.facing().get(offset);
            case SPIRE -> state.getBlock() instanceof TermiteSpireBlock && cachedShape != null
                    && state.getValue(TermiteSpireBlock.THICKNESS).equals(cachedShape.thickness().get(offset));
            case MOUTH -> phase6Cathedral() ? state.is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get()) : state.getBlock() instanceof TermiteMouthBlock;
            default -> true;
        };
    }

    /** How many blocks of the mound are finished (for the colony list). */
    public int countFinished(Level level) {
        int finished = 0;
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : getParts(level).entrySet()) {
            if (isSoil(entry.getValue()) && LandReady.at(level, entry.getKey()) && isWallDone(level, entry.getKey())) {
                finished++;
            }
        }
        return finished;
    }

    // ---- building ----

    /** Whether a part of the plan is built as soil: plain mound soil, or soil a tunnel is carved into afterwards. */
    static boolean isSoil(MoundPlan.Part part) {
        return part == MoundPlan.Part.WALL || part == MoundPlan.Part.TUNNEL;
    }

    /** Whether a part of the plan is a piece: a ramp, a spire piece or a chimney mouth (one pellet each). */
    static boolean isPiece(MoundPlan.Part part) {
        return part == MoundPlan.Part.RAMP || part == MoundPlan.Part.SPIRE || part == MoundPlan.Part.MOUTH;
    }

    /** A wall cell needs no more soil: a finished mound block, or anything else solid already fills it. */
    private static boolean isWallDone(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TermiteMoundBlock) {
            return TermiteMoundBlock.isFinished(state);
        }
        return !TermiteMoundBlock.isRoomForSoil(state);
    }

    /**
     * Every spot where a pellet of soil can go now: soil blocks of the mound still being built, empty ones whose floor
     * may be built on (see {@link TermiteMoundBlock#canStartAt}), and pieces (ramps, spire pieces, mouths) whose footing
     * is there. A wall at the foot of the mound over a dip is filled in from the ground up. Blocks being built come first
     * (they are finished before new ones are started), then the lowest. Worked out once a tick.
     */
    public List<BlockPos> getBuildSpots(Level level) {
        if (!isActive()) {
            return List.of();
        }
        long now = level.getGameTime();
        if (now == spotsTick) {
            return spots;
        }
        Set<BlockPos> nestCells = colony.nest().nestCells(level);
        List<BlockPos> found = new ArrayList<>();
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : getParts(level).entrySet()) {
            if (!LandReady.at(level, entry.getKey())) {
                continue;
            }
            BlockPos spot = isSoil(entry.getValue()) ? spotIn(level, entry.getKey(), nestCells)
                    : isPiece(entry.getValue()) && isPieceSpot(level, entry.getKey(), entry.getValue()) ? entry.getKey() : null;
            if (spot != null) {
                found.add(spot);
            }
        }
        found.sort(Comparator.comparing((BlockPos pos) -> !(level.getBlockState(pos).getBlock() instanceof TermiteMoundBlock))
                .thenComparingInt(BlockPos::getY));
        spots = found;
        spotsTick = now;
        return found;
    }

    /** Where the next layer for this wall goes: the wall itself, a cell under it at the foot of the mound, or nowhere yet. */
    @Nullable
    BlockPos spotIn(Level level, BlockPos wall, Set<BlockPos> nestCells) {
        BlockState state = level.getBlockState(wall);
        if (state.getBlock() instanceof TermiteMoundBlock) {
            return TermiteMoundBlock.isFinished(state) ? null : wall;
        }
        if (!TermiteMoundBlock.isRoomForSoil(state)) {
            return null;
        }
        if (TermiteMoundBlock.canStartAt(level, wall)) {
            return wall;
        }
        if (wall.getY() > center.getY()) {
            return null;
        }
        // The foot of the mound over a dip: fill it from the ground up.
        for (int i = 1; i <= MAX_FOOTING; i++) {
            BlockPos below = wall.below(i);
            if (nestCells.contains(below) || !LandReady.at(level, below)) {
                return null;
            }
            BlockState under = level.getBlockState(below);
            if (under.getBlock() instanceof TermiteMoundBlock) {
                return TermiteMoundBlock.isFinished(under) ? null : below;
            }
            if (!TermiteMoundBlock.isRoomForSoil(under)) {
                return null;
            }
            if (TermiteMoundBlock.canStartAt(level, below)) {
                return below;
            }
        }
        return null;
    }

    /**
     * Whether a piece can go here now: the cell is empty, and what it stands on is there (a ramp: soil that has set or a
     * tunnel block; a spire piece or a mouth: anything solid that is not wet soil, usually the piece under it).
     */
    boolean isPieceSpot(Level level, BlockPos pos, MoundPlan.Part part) {
        BlockState here = level.getBlockState(pos);
        return here.canBeReplaced() && here.getFluidState().isEmpty() && hasPieceSupport(level, pos, part);
    }

    /** Whether a piece has what it stands on here (see {@link #isPieceSpot}, without the cell having to be empty). */
    boolean hasPieceSupport(Level level, BlockPos pos, MoundPlan.Part part) {
        BlockPos below = pos.below();
        BlockState under = level.getBlockState(below);
        if (part == MoundPlan.Part.RAMP) {
            return TermiteMoundBlock.canBuildOn(under, level, below);
        }
        return !under.getCollisionShape(level, below).isEmpty() && !(under.getBlock() instanceof TermiteMoundBlock && !TermiteMoundBlock.isFinished(under));
    }

    /** Whether a pellet of soil can go here now. */
    public boolean isBuildSpot(Level level, BlockPos pos) {
        return getBuildSpots(level).contains(pos);
    }

    /** Whether this spot is a piece of the plan (a ramp, a spire piece, a mouth) rather than soil. */
    public boolean isPieceJob(Level level, BlockPos pos) {
        MoundPlan.Part part = getParts(level).get(pos);
        return part != null && isPiece(part);
    }

    /**
     * Whether termites may bite windows in their tunnels now to build outside (the user's rule: at night or after rain,
     * {@link Colony#isForagingTime}; always for a species that keeps no schedule).
     */
    public boolean mayOpenWindows(Level level) {
        return !colony.keepsASchedule() || colony.isForagingTime(level);
    }

    /**
     * Whether termites can work on this spot now: always while they may open windows (at night, in the rain), but by
     * day only from the shaft or the nest with no window: one of the cells round it is inside and no channel.
     */
    public boolean isWorkableNow(Level level, BlockPos spot) {
        if (mayOpenWindows(level)) {
            return true;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos cell = spot.offset(dx, dy, dz);
                    if ((dx != 0 || dy != 0 || dz != 0) && MoundReach.isHollowInside(level, colony, cell)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * A spot for this termite's soil (claimed for it, one termite to a spot: they do not push each other), or null if
     * there is none free. Blocks being built first, then the lowest, then the nearest. By day only spots that can be
     * worked on from inside ({@link #isWorkableNow}).
     */
    @Nullable
    public BlockPos pickBuildSpot(Level level, AbstractAntEntity ant) {
        long now = level.getGameTime();
        buildClaims.values().removeIf(claim -> claim.until <= now);
        unreachable.values().removeIf(until -> until <= now);
        BlockPos best = null;
        for (BlockPos spot : getBuildSpots(level)) {
            if (isClaimedByOther(buildClaims, spot, ant.getUUID()) || !isWorkableNow(level, spot) || unreachable.containsKey(spot)) {
                continue;
            }
            if (best == null) {
                best = spot;
                continue;
            }
            boolean bestStarted = level.getBlockState(best).getBlock() instanceof TermiteMoundBlock;
            boolean started = level.getBlockState(spot).getBlock() instanceof TermiteMoundBlock;
            if (started != bestStarted || spot.getY() != best.getY()) {
                break; // the list is sorted: nothing further on is better
            }
            if (spot.distSqr(ant.blockPosition()) < best.distSqr(ant.blockPosition())) {
                best = spot;
            }
        }
        if (best != null) {
            buildClaims.put(ant.getUUID(), new Claim(best, now + CLAIM_TICKS));
            if (TRIAL_TRACE) {
                tracePhase6(level, ant.getUUID(), "claim", best, "");
            }
        }
        return best;
    }

    static boolean isClaimedByOther(Map<UUID, Claim> claims, BlockPos spot, UUID ant) {
        for (Map.Entry<UUID, Claim> entry : claims.entrySet()) {
            if (!entry.getKey().equals(ant) && entry.getValue().spot.equals(spot)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasBuildClaim(Level level, UUID worker, BlockPos spot) {
        Claim claim = buildClaims.get(worker);
        return claim != null && claim.until > level.getGameTime() && claim.spot.equals(spot);
    }

    /** Back away with the pellet. Do not plan through the disputed spot or the temporary window. */
    @Nullable
    public Route phase6Withdraw(Level level, AbstractAntEntity ant, Foothold at, BlockPos spot, @Nullable Direction side) {
        if (!phase6Cathedral() || !ant.isAlive() || !colony.getId().equals(ant.getColonyId())
                || !at.isChannel() || !phase6SafeWork(level, ant, at.cell())) return null;
        var close = side == null ? null : new MoundSafePassage.Window(at.cell(), side);
        return MoundSafePassage.home(level, colony, ant, at, spot, close, false);
    }

    public void releaseBuildSpot(UUID ant) {
        buildClaims.remove(ant);
    }

    /** A termite found no way to this spot from inside: it is left alone for a while (another may carve the way to it). */
    public void markUnreachable(Level level, BlockPos spot) {
        unreachable.put(spot.immutable(), level.getGameTime() + UNREACHABLE_TICKS);
    }

    /** A builder bit a window open in this tunnel block and works through it, for at most this long. */
    public void windowHeld(Level level, BlockPos tunnel, int ticks) {
        windowsHeld.put(tunnel.immutable(), level.getGameTime() + ticks);
    }

    /** Acquire a Cathedral aperture without overwriting another builder's active channel claim. */
    public boolean phase6OpenWindow(Level level, AbstractAntEntity ant, BlockPos tunnel, Direction side, int duration) {
        if (!phase6Cathedral() || !ant.isAlive() || !colony.getId().equals(ant.getColonyId())
                || !LandReady.round(level, tunnel, 1) || !phase6SafeWork(level, ant, tunnel.relative(side))
                || !(level.getBlockState(tunnel).getBlock() instanceof TermiteTunnelBlock)) return false;
        long now = level.getGameTime();
        WindowClaim old = trialWindows.get(tunnel);
        if (old != null && old.until > now && (!old.owner.equals(ant.getUUID()) || old.side != side)) return false;
        BlockState reservedFace = null;
        Claim claim = buildClaims.get(ant.getUUID());
        BlockPos outside = tunnel.relative(side);
        // A ramp is placed in one press. Advertising a way out during the wind-up
        // invites commuters into the cell the builder needs to keep clear.
        if (claim != null && claim.until > now && claim.spot.equals(outside)
                && getParts(level).get(outside) == MoundPlan.Part.RAMP && level.isEmptyBlock(outside)
                && !level.getBlockState(tunnel).getValue(TermiteTunnelBlock.OPEN.get(side))
                && TermiteSandboxSession.ownsWorkWall(level, colony, tunnel)) {
            reservedFace = level.getBlockState(outside);
        } else if (!TermiteTunnelBlock.setWindow(level, tunnel, side, true)) {
            // The first pellet physically plugs the window. Reserve the same short reach for the next
            // press, but do not make a navigable aperture across the solid face while the worker waits.
            if (claim == null || claim.until <= now || !claim.spot.equals(tunnel.relative(side))
                    || !TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side)) return false;
            reservedFace = level.getBlockState(claim.spot);
        }
        trialWindows.put(tunnel.immutable(), new WindowClaim(ant.getUUID(), side, now + duration, reservedFace));
        return true;
    }

    /** On retreat/interruption, release only one's own opening. If unsafe it remains for a later safe check. */
    public void phase6ReleaseWindow(Level level, AbstractAntEntity ant, BlockPos tunnel, Direction side) {
        WindowClaim old = trialWindows.get(tunnel);
        if (old == null || !old.owner.equals(ant.getUUID()) || old.side != side) return;
        trialWindows.remove(tunnel);
        if (old.reservedFace == null || LandReady.at(level, tunnel) && TermiteSandboxSession.ownsWorkWall(level, colony, tunnel))
            closeTrialWindow(level, tunnel, side);
    }

    /** A dead builder's claim does not reserve a layer/window until its timeout. */
    public void phase6BuilderDeparted(Level level, AbstractAntEntity ant) {
        if (!phase6Cathedral()) return;
        releaseBuildSpot(ant.getUUID());
        shaping.releaseShapeJob(ant.getUUID());
        for (var entry : List.copyOf(trialWindows.entrySet())) {
            if (entry.getValue().owner.equals(ant.getUUID())) phase6ReleaseWindow(level, ant, entry.getKey(), entry.getValue().side);
        }
    }

    private boolean closeTrialWindow(Level level, BlockPos tunnel, Direction side) {
        BlockPos beside = tunnel.relative(side);
        if (!LandReady.round(level, tunnel, 2) || !(level.getBlockState(tunnel).getBlock() instanceof TermiteTunnelBlock)
                || !level.getBlockState(tunnel).getValue(TermiteTunnelBlock.OPEN.get(side))
                || getParts(level).get(beside) == MoundPlan.Part.OPEN || colony.nest().isInside(level, beside)
                || !MoundSafePassage.canClose(level, colony, new MoundSafePassage.Window(tunnel, side), null, null))
            return false;
        if (ownedWorkSlit(level, tunnel, side))
            return level.setBlockAndUpdate(tunnel, level.getBlockState(tunnel).setValue(TermiteTunnelBlock.OPEN.get(side), false));
        return TermiteTunnelBlock.setWindow(level, tunnel, side, false);
    }

    private boolean ownedWorkSlit(Level level, BlockPos tunnel, Direction side) {
        return side != Direction.DOWN && level.getBlockState(tunnel.relative(side)).is(SavannaBlocks.TERMITE_MOUND.get())
                && TermiteSandboxSession.ownsWorkWall(level, colony, tunnel);
    }

    /** The builder plugged its window again. */
    public void windowLetGo(BlockPos tunnel) {
        windowsHeld.remove(tunnel);
    }

    /**
     * The mound owns its windows (review R5-5): every few seconds each tunnel block of the plan with a side open to the
     * air outside that no builder holds is plugged. Before, only the builder's own goal closed its window, so one whose
     * builder died, went into the numbers or was unloaded while it worked stayed open for good (a way out by day past
     * the foraging holes). Windows already left open in a saved world are plugged the same way.
     */
    private void plugStrayWindows(Level level, Map<BlockPos, MoundPlan.Part> parts) {
        long now = level.getGameTime();
        if (now % WINDOW_LOOK_TICKS >= 20) {
            return; // (the tick comes once a second: one look in every WINDOW_LOOK_TICKS)
        }
        windowsHeld.values().removeIf(until -> until <= now);
        trialWindows.values().removeIf(claim -> claim.until <= now);
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : parts.entrySet()) {
            BlockPos pos = entry.getKey();
            if (entry.getValue() != MoundPlan.Part.TUNNEL || windowsHeld.containsKey(pos)
                    || trialWindows.containsKey(pos) || !LandReady.round(level, pos, 1)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TermiteTunnelBlock)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                if (state.getValue(TermiteTunnelBlock.OPEN.get(side)) && parts.get(beside) != MoundPlan.Part.OPEN
                        && (level.getBlockState(beside).getCollisionShape(level, beside).isEmpty()
                                || phase6Cathedral() && ownedWorkSlit(level, pos, side)) && !colony.nest().isInside(level, beside)) {
                    if (phase6Cathedral()) {
                        closeTrialWindow(level, pos, side);
                    } else {
                        TermiteTunnelBlock.setWindow(level, pos, side, false);
                    }
                    // Neighbor callbacks can replace the entire tunnel or reserve it again.
                    // Only continue scanning the same wall with the expected side closed.
                    var after = level.getBlockState(pos);
                    if ((after != state && after != state.setValue(TermiteTunnelBlock.OPEN.get(side), false))
                            || trialWindows.containsKey(pos) || windowsHeld.containsKey(pos)) break;
                    state = after;
                }
            }
        }
    }

    /**
     * Whether a termite found no way to this cell from inside a moment ago ({@link #markUnreachable}): the mound's one
     * memory of "no way there", for soil spots and shaping jobs alike (review R5-4, R5-8).
     */
    public boolean isUnreachable(Level level, BlockPos spot) {
        Long until = unreachable.get(spot);
        return until != null && until > level.getGameTime();
    }

    /**
     * Whether the termites may fall back on building from outside or from 2 blocks away now: only once nothing has been
     * built for a while (see {@link #FALLBACK_AFTER_TICKS}).
     */
    public boolean mayUseFallbacks(Level level) {
        return !phase6Cathedral() && lastProgress != Colony.NOT_SET && level.getGameTime() - lastProgress >= FALLBACK_AFTER_TICKS;
    }

    /** Trial commit: one live claim, one pellet, and an inside return route with the altered cell blocked. */
    @Nullable
    public Route phase6Press(Level level, AbstractAntEntity ant, BlockPos spot,
            @Nullable BlockPos tunnel, @Nullable Direction side) {
        return checkedPress(level, ant, spot, tunnel, side, null);
    }

    @Nullable
    private Route checkedPress(Level level, AbstractAntEntity ant, BlockPos spot, @Nullable BlockPos tunnel,
            @Nullable Direction side, @Nullable WindowClaim opened) {
        Claim claim = buildClaims.get(ant.getUUID());
        Foothold at = ant.getNavigator().getFoothold();
        if (!phase6Cathedral() || !ant.isAlive() || !colony.getId().equals(ant.getColonyId()) || ant.getCarriedBlock() == null
                || claim == null || claim.until <= level.getGameTime() || !spot.equals(claim.spot)
                || at == null || !LandReady.round(level, spot, 1) || !LandReady.round(level, at.cell(), 1)
                || !MoundReach.canBuildFrom(level, colony, at, spot, mayOpenWindows(level))
                || !phase6SafeWork(level, ant, spot)
                || !level.getEntitiesOfClass(LivingEntity.class, new AABB(spot), LivingEntity::isAlive).isEmpty()) {
            return null;
        }
        MoundSafePassage.Window closing = null;
        if (tunnel != null && side != null) {
            WindowClaim window = trialWindows.get(tunnel);
            if (window == null || window.until <= level.getGameTime() || !window.owner.equals(ant.getUUID())
                    || window.side != side || !tunnel.equals(at.cell()) || MoundReach.windowFor(level, colony, at, spot) != side
                    || !(level.getBlockState(tunnel).getBlock() instanceof TermiteTunnelBlock)
                    || opened != null && opened != window) return null;
            closing = new MoundSafePassage.Window(tunnel, side);
            if (window.reservedFace != null) {
                if (!(level instanceof net.minecraft.server.level.ServerLevel server) || server.getEntity(ant.getUUID()) != ant
                        || !(ant instanceof TermiteWorkerEntity) || !spot.equals(tunnel.relative(side))
                        || level.getBlockState(spot) != window.reservedFace
                        || !(window.reservedFace.isAir()
                                ? getParts(level).get(spot) == MoundPlan.Part.RAMP
                                        && TermiteSandboxSession.ownsWorkWall(level, colony, tunnel)
                                : TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side))) return null;
                if (opened == null) {
                    if (!MoundSafePassage.canClose(level, colony, closing, spot, ant)
                            || MoundSafePassage.home(level, colony, ant, at, spot, closing, false) == null) return null;
                    // Bite through the claimed tunnel face only during contact. Recheck the actual aperture,
                    // worker, receipts, support and retreat after synchronous neighbor callbacks.
                    var wall = level.getBlockState(tunnel);
                    var slit = wall.setValue(TermiteTunnelBlock.OPEN.get(side), true);
                    if (wall == slit) return null;
                    try {
                        if (!level.setBlockAndUpdate(tunnel, slit)) return null;
                        return checkedPress(level, ant, spot, tunnel, side, window);
                    } finally {
                        // A normal layer plugs itself through its neighbor update. If a callback interrupted
                        // the press, restore only this exact owned wall; defer to safe cleanup if occupied.
                        if (LandReady.round(level, tunnel, 2) && level.getBlockState(tunnel) == slit
                                && TermiteSandboxSession.ownsWorkWall(level, colony, tunnel)
                                && MoundSafePassage.canClose(level, colony, closing, spot, ant))
                            level.setBlockAndUpdate(tunnel, wall);
                    }
                }
            }
            if (!level.getBlockState(tunnel).getValue(TermiteTunnelBlock.OPEN.get(side))
                    || !MoundSafePassage.canClose(level, colony, closing, spot, ant)) return null;
        } else if (at.isChannel() && level.getBlockState(at.cell()).getBlock() instanceof TermiteTunnelBlock) {
            return null; // a tunnel press without its own actually open work aperture is never allowed
        }
        // A previous answer cannot justify a press once the site/footing has changed.
        spotsTick = Long.MIN_VALUE;
        if (!isPieceJob(level, spot) && (!level.getFluidState(spot).isEmpty() || !TermiteMoundBlock.canStartAt(level, spot))) return null;
        if (!isBuildSpot(level, spot)) return null;
        Route home = MoundSafePassage.home(level, colony, ant, at, spot, closing, false);
        if (home == null) return null;
        BlockState old = level.getBlockState(spot);
        if (!addLayer(level, spot)) return null;
        ant.setCarriedBlock(null);
        BlockState built = level.getBlockState(spot);
        lastPhase6Press = new Phase6Press(level.getGameTime(), ant.getUUID(), at.cell().immutable(), spot.immutable(), old, built);
        if (TRIAL_TRACE) {
            tracePhase6(level, ant.getUUID(), "press", spot, "from=" + at.cell().toShortString()
                    + " returnSteps=" + home.size() + " old=" + old + " new=" + built);
        }
        if (trialPressObserver != null) trialPressObserver.accept(lastPhase6Press);
        return home;
    }

    boolean phase6SafeWork(Level level, AbstractAntEntity ant, BlockPos target) {
        var raid = colony.part(SavannaParts.RAID_DEFENCE).orElse(null);
        return !ant.badlyWounded() && !colony.danger().isDangerous(level, target)
                && !colony.danger().isDangerous(level, ant.blockPosition())
                && (raid == null || raid.retreatFor(ant.getUUID()) == null);
    }

    /** A diagnostic, not a historical ledger; off unless explicitly requested. */
    public void tracePhase6(Level level, UUID ant, String kind, BlockPos cell, String detail) {
        if (TRIAL_TRACE && phase6Cathedral()) {
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[p6-build] t={} colony={} worker={} {} cell={} {}",
                    level.getGameTime(), colony.getId(), ant, kind, cell.toShortString(), detail);
        }
    }

    /**
     * Adds a layer of soil at {@code spot}. Termites in the way are lifted onto the new layer (or stepped aside); a
     * player or another creature in the cell stops it (false, try again later). False too if the spot is no longer one.
     */
    public boolean addLayer(Level level, BlockPos spot) {
        if (!isBuildSpot(level, spot)) {
            return false;
        }
        List<LivingEntity> inCell = level.getEntitiesOfClass(LivingEntity.class, new AABB(spot));
        for (LivingEntity living : inCell) {
            if (!(living instanceof AbstractAntEntity)) {
                return false;
            }
        }
        BlockState expected;
        if (isPieceJob(level, spot)) {
            // A piece: the plan's ramp, spire piece or mouth, fresh (it dries with age like the rest).
            BlockState piece = blockForStage(cachedShape, spot.subtract(center)).setValue(MoundSoil.AGE, 0);
            expected = Block.updateFromNeighbourShapes(piece, level, spot);
        } else {
            expected = SavannaBlocks.TERMITE_MOUND.get().nextLayer(level, spot);
        }
        if (expected == null || !TermiteSandboxSession.press(level, colony, spot, expected)) return false;
        progressed(level);
        spotsTick = Long.MIN_VALUE;
        BlockState now = level.getBlockState(spot);
        double top = spot.getY() + now.getCollisionShape(level, spot).max(Direction.Axis.Y);
        for (LivingEntity ant : inCell) {
            if (ant.getBoundingBox().minY < top) {
                NestWalls.liftOnto(level, ant, spot, top);
            }
        }
        return true;
    }

    // ---- soil ----

    /** Whether more soil is wanted: more spots ready for a layer (that can be worked on now) than termites already bringing soil. */
    public boolean wantsSoil(Level level) {
        long now = level.getGameTime();
        buildClaims.values().removeIf(claim -> claim.until <= now);
        soilClaims.prune(now);
        int spots = 0;
        for (BlockPos spot : getBuildSpots(level)) {
            if (isWorkableNow(level, spot)) {
                spots++;
            }
        }
        return spots > buildClaims.size() + soilClaims.size();
    }

    /**
     * The next block for a termite to bite, after the nest itself is dug (see {@link Nest#findDigTarget}): first the
     * mound's own soil where it must now be hollow (the old cap of a chimney that grew, a tunnel through the base), then,
     * if more soil is wanted, the next block of the galleries. A digger that goes for gallery soil is counted as
     * bringing some ({@code digger}, may be null when only asking).
     */
    @Nullable
    BlockPos findDigTarget(Level level, @Nullable UUID digger) {
        if (!isActive()) {
            return null;
        }
        BlockPos clear = findClearJob(level);
        if (clear != null) {
            return clear;
        }
        if (!wantsSoil(level)) {
            return null;
        }
        BlockPos next = colony.nest().firstDiggable(level, getGalleries(level));
        if (next != null && digger != null) {
            soilClaims.put(digger, level.getGameTime() + SOIL_CLAIM_TICKS);
        }
        return next;
    }

    /** The galleries under the mound in world positions, in digging order (below the bottom of the nest shaft). */
    List<BlockPos> getGalleries(Level level) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return List.of();
        }
        BlockPos hub = center.below(colony.nest().shaftDepth(level));
        if (galleries == null || !hub.equals(galleriesHub)) {
            List<BlockPos> cells = new ArrayList<>();
            for (BlockPos offset : MoundPlan.galleries(numbers.galleryLevels(), numbers.galleryRadius())) {
                cells.add(hub.offset(offset));
            }
            galleries = List.copyOf(cells);
            galleriesHub = hub;
        }
        return galleries;
    }

    /** Whether a block is the mound's own soil (or a bump of earth) in a cell that must now be hollow. */
    public boolean isClearJob(Level level, BlockPos pos) {
        if (!isActive() || getParts(level).get(pos) != MoundPlan.Part.OPEN || !LandReady.at(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        // A plug the termites packed into the entrance or a foraging hole is opened on the schedule, not cleared away.
        if ((pos.equals(center) || colony.foragingHoles().isHole(level, pos)) && colony.profile().nest().isPlug(state)) {
            return false;
        }
        return isMoundBlock(state) || state.is(ModTags.DIGGABLE);
    }

    /** The lowest block that must be cleared out of the mound and can be reached (see {@link Nest#standSpotsFor}). */
    @Nullable
    private BlockPos findClearJob(Level level) {
        BlockPos best = null;
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : getParts(level).entrySet()) {
            BlockPos pos = entry.getKey();
            if (entry.getValue() == MoundPlan.Part.OPEN && (best == null || pos.getY() < best.getY()) && isClearJob(level, pos)
                    && !colony.nest().standSpotsFor(level, pos).isEmpty()) {
                best = pos;
            }
        }
        return best;
    }

    /**
     * A termite bit a block: whether the bite gives it a soil pellet to carry. A block gives one pellet per layer of a
     * mound block ({@link TermiteMoundBlock#FINISHED}), so one dug block builds one mound block. Only while the mound
     * wants soil (or the termite went for gallery soil it was counted for): soil from digging the nest's rooms when the
     * mound has nothing to build is left behind, so termites are not left holding soil with nowhere to put it.
     */
    public boolean takePellet(Level level, BlockPos dug, UUID ant) {
        boolean counted = soilClaims.contains(ant);
        soilClaims.remove(ant);
        if (!counted && !wantsSoil(level)) {
            return false;
        }
        if (phase6Cathedral()) {
            // Never clear known live ownership just because another source starts. Abandoned entries
            // are conservative until a real block-completion event; the cap avoids unbounded saves.
            if (pelletsTaken.size() >= TRIAL_TRACKED_DIGS && !pelletsTaken.containsKey(dug)) {
                return false;
            }
        } else if (pelletsTaken.size() > 64) {
            pelletsTaken.clear(); // legacy behavior
        }
        int taken = pelletsTaken.getOrDefault(dug, 0);
        if (taken >= TermiteMoundBlock.FINISHED) {
            return false;
        }
        pelletsTaken.put(dug.immutable(), taken + 1);
        if (phase6Cathedral() && level instanceof net.minecraft.server.level.ServerLevel server) {
            com.antcolonies.colony.ColonyManager.get(server).markChanged();
            if (TRIAL_TRACE) {
                tracePhase6(level, ant, "pickup", dug, "sourcePellet=" + (taken + 1));
            }
        }
        return true;
    }

    /** The real diggers already own part of this source. Away work must leave it for a real completion. */
    boolean hasPhase6PartialDig(BlockPos target) {
        return phase6Cathedral() && pelletsTaken.containsKey(target);
    }

    /** The block is dug out: forget how many pellets it gave. */
    public void blockDug(Level level, BlockPos dug) {
        if (pelletsTaken.remove(dug) != null && phase6Cathedral() && level instanceof net.minecraft.server.level.ServerLevel server) {
            com.antcolonies.colony.ColonyManager.get(server).markChanged();
        }
        if (getParts(level).containsKey(dug)) {
            progressed(level);
        }
    }

    /** Any block of a termite mound: soil, the old chimney crown, a spire piece, a chimney mouth or a ramp. */
    static boolean isMoundBlock(BlockState state) {
        Block block = state.getBlock();
        return block instanceof TermiteMoundBlock || block instanceof TermiteHoleBlock || block instanceof MoundPieceBlock;
    }

    // ---- for testing ----

    /**
     * Puts the whole mound of stage {@code h} up at once (debug command): soil, spire pieces, chimney mouths and ramps
     * of the ages the plan gives them, the hollow shaft, and the foot filled down to the ground. Only air, plants, mound
     * blocks and diggable earth are replaced. Mound blocks left from a bigger or older mound round it are taken away.
     * The colony is set to that stage.
     */
    public void buildInstantly(Level level, int h) {
        MoundNumbers numbers = numbers();
        if (numbers == null) {
            return;
        }
        setWorkStage(level, h);
        cachedStage = 0;
        Map<BlockPos, MoundPlan.Part> parts = partsNow(level);
        MoundPlan.Shape shape = cachedShape;
        // Clear what is left of an earlier mound outside the new shape.
        int reach = MoundPlan.REACH + 1;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-reach, -MAX_FOOTING, -reach),
                center.offset(reach, maxHeight(numbers) + 8, reach))) {
            if (!parts.containsKey(pos) && isMoundBlock(level.getBlockState(pos)) && !isFooting(parts, pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        List<BlockPos> mouths = new ArrayList<>();
        List<BlockPos> tunnels = new ArrayList<>();
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : parts.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = level.getBlockState(pos);
            if (!(state.canBeReplaced() || isMoundBlock(state) || state.is(ModTags.DIGGABLE))) {
                continue;
            }
            BlockPos offset = pos.subtract(center);
            level.setBlock(pos, blockForStage(shape, offset), 2);
            if (entry.getValue() == MoundPlan.Part.MOUTH) {
                mouths.add(pos);
            }
            if (entry.getValue() == MoundPlan.Part.TUNNEL) {
                tunnels.add(pos);
            }
            if (isSoil(entry.getValue()) && offset.getY() == 0) {
                for (int i = 1; i <= MAX_FOOTING && TermiteMoundBlock.isRoomForSoil(level.getBlockState(pos.below(i))); i++) {
                    level.setBlock(pos.below(i), soil(3), 2);
                }
            }
        }
        // A mouth is slim on a lone spire and a full block beside soil (all the soil round it is there now); every tunnel
        // joins up with the channels round it and opens into the shaft beside it.
        for (BlockPos pos : mouths) {
            level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), 2);
        }
        for (BlockPos pos : tunnels) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TermiteTunnelBlock tunnel) {
                level.setBlock(pos, tunnel.stateFor(level, pos, state.getValue(MoundSoil.AGE), shaping.doorsOf(level, pos)), 2);
            }
        }
        spotsTick = Long.MIN_VALUE;
    }

    /** Soil under the foot of the mound, filling a dip down to the ground (kept when an old mound is cleared away). */
    private boolean isFooting(Map<BlockPos, MoundPlan.Part> parts, BlockPos pos) {
        if (pos.getY() >= center.getY()) {
            return false;
        }
        BlockPos foot = new BlockPos(pos.getX(), center.getY(), pos.getZ());
        MoundPlan.Part part = parts.get(foot);
        return part != null && isSoil(part);
    }

    /**
     * The block a cell of a planned mound gets when the mound is put up at once: soil, a tunnel block, a spire piece, a
     * chimney mouth or a ramp of the age the plan gives it, or air in the shaft. ({@code offset}: the cell's offset from
     * the entrance.) A mouth is put slim and a tunnel closed; the blocks beside them set them right once they are there.
     */
    public static BlockState blockFor(MoundPlan.Shape shape, BlockPos offset) {
        return blockFor(shape, offset, false);
    }

    public BlockState blockForStage(MoundPlan.Shape shape, BlockPos offset) {
        return blockFor(shape, offset, phase6Cathedral());
    }

    public static BlockState blockFor(MoundPlan.Shape shape, BlockPos offset, boolean cathedral) {
        int age = shape.age().getOrDefault(offset, 0);
        return switch (shape.parts().get(offset)) {
            case WALL -> soil(age);
            case TUNNEL -> SavannaBlocks.TERMITE_TUNNEL.get().defaultBlockState().setValue(MoundSoil.AGE, age);
            case OPEN -> Blocks.AIR.defaultBlockState();
            case MOUTH -> (cathedral ? SavannaBlocks.TERMITE_COMPACT_MOUTH.get() : SavannaBlocks.TERMITE_MOUTH.get())
                    .defaultBlockState().setValue(MoundSoil.AGE, age);
            case SPIRE -> SavannaBlocks.TERMITE_SPIRE.get().defaultBlockState().setValue(MoundSoil.AGE, age)
                    .setValue(TermiteSpireBlock.THICKNESS, shape.thickness().get(offset));
            case RAMP -> SavannaBlocks.TERMITE_RAMP.get().defaultBlockState().setValue(MoundSoil.AGE, age)
                    .setValue(TermiteRampBlock.FACING, shape.facing().get(offset))
                    .setValue(TermiteRampBlock.SHAPE, shape.corner().get(offset));
        };
    }

    /** Finished mound soil of an age (0 fresh to 3 old). */
    static BlockState soil(int age) {
        return SavannaBlocks.TERMITE_MOUND.get().defaultBlockState()
                .setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED).setValue(TermiteMoundBlock.AGE, age);
    }

    /** Tests only: a sample in every saved number (the save and load check, {@code AwayKit.everyPartSavesAndLoads}). */
    public void fillForTests(net.minecraft.server.level.ServerLevel level) {
        allowance = 3.5;
        updatedAt = level.getGameTime();
        workStage = 2;
        drying.last = level.getGameTime() - 7;
    }

    private final Phase8Masonry masonry = new Phase8Masonry();
    public Phase8Masonry masonry() { return masonry; }

    void save(CompoundTag tag) {
        syncTrialGeometry();
        masonry.save(tag);
        if (trialPlanSeed != null) {
            tag.putLong(TRIAL_MOUND_SEED, trialPlanSeed);
            tag.putBoolean(TRIAL_MOUND_VARIANT, trialPlanCathedral);
        }
        if (phase6Cathedral() && !pelletsTaken.isEmpty()) {
            ListTag digs = new ListTag();
            pelletsTaken.forEach((pos, count) -> {
                CompoundTag entry = new CompoundTag();
                entry.putLong("pos", pos.asLong());
                entry.putInt("count", count);
                digs.add(entry);
            });
            tag.put(TRIAL_MOUND_DIGS, digs);
        }
        tag.putDouble("moundAllowance", allowance);
        tag.putLong("moundUpdated", updatedAt);
        tag.putInt("moundWorkStage", workStage);
        if (drying.last != Colony.NOT_SET) {
            tag.putLong("moundDried", drying.last);
        }
        if (shapesFor != null) {
            tag.putIntArray("moundWalls", wallsAt);
        } else if (savedWalls.length > 0) {
            tag.putIntArray("moundWalls", savedWalls);
        }
        if (reachAt.length > 0) {
            tag.putIntArray("moundReach", reachAt);
        }
    }

    /** Validate before restoring work, cache hints, or partially owned soil from a marked scene. */
    private void readTrialMound(CompoundTag tag) {
        boolean active = colony.nest().phase6Active();
        for (String key : tag.getAllKeys()) {
            if (key.startsWith(TRIAL_MOUND_PREFIX) && (!active || !TRIAL_MOUND_KEYS.contains(key))) {
                throw new IllegalArgumentException("Phase 6 mound state without a compatible nest: " + key);
            }
        }
        if (!active) {
            return; // a true legacy save has no Phase 6 companions
        }
        if (!tag.contains(TRIAL_MOUND_SEED, Tag.TAG_LONG) || tag.getLong(TRIAL_MOUND_SEED) != colony.nest().phase6Seed()
                || !tag.contains(TRIAL_MOUND_VARIANT, Tag.TAG_BYTE)
                || tag.getByte(TRIAL_MOUND_VARIANT) != (phase6Cathedral() ? 1 : 0)) {
            throw new IllegalArgumentException("Phase 6 mound identity does not match its nest");
        }
        if (!tag.contains(TRIAL_MOUND_DIGS)) {
            return;
        }
        if (!phase6Cathedral() || !(tag.get(TRIAL_MOUND_DIGS) instanceof ListTag digs)
                || digs.size() > TRIAL_TRACKED_DIGS || !digs.isEmpty() && digs.getElementType() != Tag.TAG_COMPOUND) {
            throw new IllegalArgumentException("Invalid Phase 6 mound dig ledger");
        }
        for (int i = 0; i < digs.size(); i++) {
            CompoundTag entry = digs.getCompound(i);
            int count = entry.getInt("count");
            if (!entry.getAllKeys().equals(Set.of("pos", "count"))
                    || !entry.contains("pos", Tag.TAG_LONG) || !entry.contains("count", Tag.TAG_INT)
                    || count < 1 || count > TermiteMoundBlock.FINISHED
                    || pelletsTaken.putIfAbsent(BlockPos.of(entry.getLong("pos")), count) != null) {
                throw new IllegalArgumentException("Invalid Phase 6 mound dig entry");
            }
        }
    }

    void load(CompoundTag tag) {
        readTrialMound(tag);
        if ((tag.contains(Phase8Masonry.KEY) || tag.contains(Phase8Masonry.SURFACE))
                && (!phase6Cathedral() || !tag.contains(com.antcolonies.colony.RoyalLineage.KEY, Tag.TAG_COMPOUND)
                || tag.getCompound(com.antcolonies.colony.RoyalLineage.KEY).contains("birth") || colony.getId().version() != 8
                || !masonry.read(tag, center))) throw new IllegalArgumentException("Invalid Phase 8 construction ledger");
        syncTrialGeometry();
        allowance = tag.getDouble("moundAllowance");
        updatedAt = tag.contains("moundUpdated") ? tag.getLong("moundUpdated") : Colony.NOT_SET;
        workStage = tag.getInt("moundWorkStage"); // 0 in an old save: climbs up from the first stage
        drying.last = tag.contains("moundDried") ? tag.getLong("moundDried") : Colony.NOT_SET; // (an old save: from the first look)
        savedWalls = tag.getIntArray("moundWalls"); // (none in an older save: worked out in the background)
        reachAt = tag.getIntArray("moundReach");
    }
}
