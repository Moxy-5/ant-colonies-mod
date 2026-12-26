package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.cubes.GroundVersions;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.nest.DriverPlan.Job;
import com.antcolonies.savanna.driver.nest.DriverPlan.Kind;
import com.antcolonies.savanna.driver.nest.DriverPlan.Part;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntEntity.Build;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import org.jetbrains.annotations.Nullable;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Driver ants that swipe at a small test wall over and over, the same every run and without a colony, to film, to look at
 * frame by frame and to measure ({@code client/SwipeMeter}). Off in every ordinary game: only with
 * {@code -Dantcolonies.swipeBench=true} ({@code ./gradlew runFilm -PswipeBench}).
 *
 * <p>{@code /antcolonies driverbench <ants 0 to 8> <small|medium|soldier> <wall|down> [block] [hidden]}: the ants stand in a
 * row at the command's place, the wall before them in the way it faces. A new call takes the old bench away. The strikes are
 * {@link DriverFace}'s own and the cubes are really dug, as in a nest; between two swipes she is set to her next stand.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class SwipeBench {
    public static final boolean ON = Boolean.getBoolean("antcolonies.swipeBench");
    /** The name of an ant that is not drawn (the film's cameras ask for names too). */
    public static final String HIDDEN = "swipe-hidden";
    /** After so many swipes her two blocks are put back whole. */
    private static final int SWIPES = 8;
    /** The wall, in blocks to the left and right of the first ant, and how deep. */
    private static final int LEFT = 4, RIGHT = 5, DEEP = 3;
    /** The ants' and piles' numbers in the game: always the same, as the crumbs' dice are made from them. */
    private static final int IDS = 1_900_000_000;

    /** What is built: enough to build it again. {@code at}: where the first ant's cell is. {@code hall}: a tunnel one block wide, an ant at each half of its end. */
    public record Spot(ServerLevel level, BlockPos at, Direction ahead, Build build, boolean down, BlockState soil, boolean hidden, boolean hall) {
        /** The two blocks the first ant digs at. */
        public List<BlockPos> digs() {
            return SwipeBench.job(this, 0).parts().stream().map(Part::block).toList();
        }
    }

    private static final class Digger {
        final DriverAntEntity ant;
        final Job job;
        final int half;
        DriverSwipe swipe;
        int wait, ticks, endsAt, swipes, side = -1, cubes;
        boolean struck;
        @Nullable
        DriverFace.Strike strike;
        @Nullable
        SoilPile pile;
        LyingSoil dirt = new LyingSoil();

        Digger(DriverAntEntity ant, Job job, int half) {
            this.ant = ant;
            this.job = job;
            this.half = half;
        }
    }

    /** What stands now; null: nothing. (The meter reads it from the client's thread.) */
    @Nullable
    private static volatile Spot spot;
    private static final List<Digger> DIGGERS = new ArrayList<>();
    /** Only for {@link DriverFace}: a nest far away, its room's floor as high as the bench's. */
    private static DriverPlan plan;

    private SwipeBench() {
    }

    @Nullable
    public static Spot spot() {
        return spot;
    }

    // ---------------------------------------------------------------- what the players see of the soil

    /** SOIL PILE, THE BEGINNING OF A SWIPE: the pile lies behind her, what goes and when. */
    private static void tellBegin(ServerLevel level, Digger d) {
        SoilPile pile = pile(level, d);
        pile.bites(d.strike.cubes(), List.of(), d.strike.cubes().stream().map(Part::block).toList(), d.swipe, d.strike.stand(), SoilPile.groundUnder(level, d.strike.stand()), d.strike.yaw(), d.strike.down());
    }

    /** SOIL PILE, THE BREAK: these cubes have just gone, and the pile has grown. */
    private static void tellBreak(ServerLevel level, Digger d, List<Part> gone) {
        SoilPile pile = pile(level, d);
        LyingSoil.Lane lane = new LyingSoil.Lane(d.job.parts().get(0).block(), DriverFace.facing(d.job), d.half, d.strike.stand(),
                DriverSwipe.back(d.ant.build()) + (d.strike.down() ? 2 * Math.max(0, d.strike.front() - 1) : 0), d.strike.down(), plan::inQueen);
        int[] to = d.dirt.fit(LyingSoil.Ground.of(level), lane, DIGGERS.stream().map(o -> o.dirt).toList(), d.cubes);
        pile.lies(d.dirt);
        pile.breaks(gone, d.dirt, to);
    }

    /** Her pile, where she stands first. */
    private static SoilPile pile(ServerLevel level, Digger d) {
        if (d.pile == null || d.pile.isRemoved()) {
            d.pile = new SoilPile(SavannaEntities.SOIL_PILE.get(), level);
            d.pile.setId(d.ant.getId() + 100);
            d.pile.setLook(DriverSoil.loose(spot.soil()));
            d.pile.setPos(d.strike.stand());
            level.addFreshEntity(d.pile);
        }
        return d.pile;
    }

    // ---------------------------------------------------------------- building

    /** The ants stand to the right and left of the first one by turns. */
    private static BlockPos cell(Spot s, int n) {
        if (s.hall()) {
            return s.at();
        }
        return s.at().relative(s.ahead().getClockWise(), (n + 1) / 2 * (n % 2 == 1 ? 1 : -1));
    }

    /** One block and the one over it; or the slope's cubes in the ground before her, where nothing is over it any more. */
    private static Job job(Spot s, int n) {
        BlockPos block = cell(s, n).relative(s.ahead());
        Direction from = s.ahead().getOpposite();
        return s.down() ? new Job(0, Kind.RAMP, List.of(new Part(block.below(), DriverPlan.carved(from)), new Part(block, CubeMask.FULL)), List.of(), from, from)
                : new Job(0, Kind.ROOM, List.of(new Part(block, CubeMask.FULL), new Part(block.above(), CubeMask.FULL)), List.of(), from, null);
    }

    private static int half(Spot s, int n) {
        return s.hall() ? n & 1 : 0;
    }

    private static void clear() {
        for (Digger d : DIGGERS) {
            d.ant.discard();
            if (d.pile != null) {
                d.pile.discard();
            }
        }
        DIGGERS.clear();
        spot = null;
    }

    /** The same place again with so many ants. On the server's thread. */
    public static void build(Spot s, int ants) {
        clear();
        spot = s;
        Direction right = s.ahead().getClockWise();
        int wall = s.down() ? 2 : 1;                // (digging down, the ground before her is open)
        for (int x = -LEFT - 1; x <= RIGHT + 1; x++) {
            for (int z = -5; z < wall + DEEP; z++) {
                for (int y = -2; y < 4; y++) {
                    boolean soil = y < 0 || y < 2 && (z >= wall || s.hall() && x != 0) && x >= -LEFT && x <= RIGHT;
                    set(s.level(), s.at().relative(right, x).relative(s.ahead(), z).above(y), soil ? s.soil() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        plan = new DriverPlan(s.at().above(-DriverPlan.FLOOR).relative(s.ahead(), 64), s.ahead(), 0, true, 4, 4, s.at());
        for (int n = 0; n < ants; n++) {
            DIGGERS.add(new Digger(ant(s, n), job(s, n), half(s, n)));
        }
        for (int n = 0; n < ants; n++) {            // (their swipes begin evenly spread over one)
            DIGGERS.get(n).wait = 1 + n * swipeTicks(DIGGERS.get(n).ant, s.down()) / ants;
        }
    }

    private static void set(ServerLevel level, BlockPos at, BlockState state) {
        if (level.setBlock(at, state, Block.UPDATE_ALL)) {
            GroundVersions.mark(level, at);
        }
    }

    private static DriverAntEntity ant(Spot s, int n) {
        EntityType<DriverAntEntity> type = switch (s.build()) {
            case SMALL -> SavannaEntities.DRIVER_ANT_SMALL.get();
            case MEDIUM -> SavannaEntities.DRIVER_ANT_MEDIUM.get();
            case SOLDIER -> SavannaEntities.DRIVER_ANT_SOLDIER.get();
        };
        DriverAntEntity ant = type.create(s.level());
        ant.setId(IDS + n);
        ant.setUUID(new UUID(IDS, n));
        ant.getRandom().setSeed(n);
        ant.setLengthMm(n == 0 ? s.build().commonest : s.build().roll(RandomSource.create(41 + n)));
        ant.setCustomName(Component.literal(s.hidden() ? HIDDEN : "Digger" + n));
        ant.setPersistenceRequired();
        ant.setInvulnerable(true);
        ant.keepOutOfColonies();
        ant.forgetGoalsForFilm();
        DriverFace.Strike first = strike(s.level(), ant, job(s, n), half(s, n), -1);
        ant.moveTo(first.stand().x, first.stand().y, first.stand().z, first.yaw(), 0.0F);
        ant.setYBodyRot(first.yaw());
        ant.setYHeadRot(first.yaw());
        s.level().addFreshEntity(ant);
        return ant;
    }

    // ---------------------------------------------------------------- the swipes (DriverDigGoal's, without the walks)

    @Nullable
    private static DriverFace.Strike strike(ServerLevel level, DriverAntEntity ant, Job job, int half, int side) {
        return DriverFace.next(block -> DriverSite.isSoil(level.getBlockState(block)) ? CutSoils.remaining(level, block) : CubeMask.EMPTY,
                plan, job, half, DriverHome.cubesAStrike(ant.build()), DriverHome.reach(ant, false), DriverHome.reach(ant, true), side);
    }

    private static int swipeTicks(DriverAntEntity ant, boolean down) {
        int takes = ant.act(DriverClips.or(ant, down ? "dig_down" : "dig", "dig"));
        ant.stopActing();
        return takes;
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        Spot s = spot;
        if (s == null || event.getLevel() != s.level() || !s.level().tickRateManager().runsNormally()) {
            return;
        }
        for (Digger d : DIGGERS) {
            if (d.ant.isRemoved()) {                // (the film cleared its floor)
                clear();
                return;
            }
            if (d.wait > 0) {
                if (--d.wait == 0) {
                    begin(s, d);
                }
                continue;
            }
            d.ticks++;
            DriverStep.toward(d.ant, d.strike.stand(), 0.004);
            DriverStep.turn(d.ant, d.strike.yaw(), 6.0F);
            if (d.pile != null) {
                d.pile.atWork();
            }
            if (!d.struck && d.ticks >= d.swipe.swap()) {
                d.struck = true;
                breaks(s.level(), d);
            }
            if (d.ticks >= d.endsAt) {
                begin(s, d);
            }
        }
    }

    private static void begin(Spot s, Digger d) {
        d.strike = d.swipes < (s.hall() ? 12 : SWIPES) ? strike(s.level(), d.ant, d.job, d.half, d.side) : null;
        if (d.strike == null) {                     // the wall and the pile as they were
            for (int i = s.down() ? 1 : 0; i < d.job.parts().size(); i++) {
                set(s.level(), d.job.parts().get(i).block(), s.down() ? Blocks.AIR.defaultBlockState() : s.soil());
            }
            if (s.down()) {
                set(s.level(), d.job.parts().get(0).block(), s.soil());
            }
            d.swipes = 0;
            d.cubes = 0;
            d.side = -1;
            d.strike = strike(s.level(), d.ant, d.job, d.half, d.side);
            d.dirt = new LyingSoil();
            if (d.pile != null) {
                d.pile.lies(d.dirt);
            }
        }
        d.swipes++;
        d.ant.setPos(d.strike.stand());
        d.ant.stopActing();
        int takes = d.ant.act(DriverClips.or(d.ant, d.strike.down() ? "dig_down" : "dig", "dig"));
        d.swipe = DriverSwipe.of(d.ant.build(), DriverClips.at(d.ant, d.strike.down() ? DriverClips.Moment.DIG_DOWN_BREAK : DriverClips.Moment.DIG_BREAK));
        d.endsAt = Math.max(takes, d.swipe.gives() + 1);
        d.ticks = 0;
        d.struck = false;
        tellBegin(s.level(), d);
    }

    private static void breaks(ServerLevel level, Digger d) {
        List<Part> gone = new ArrayList<>();
        for (Part part : d.strike.cubes()) {
            CubeDig.Result result = CubeDig.dig(level, null, part.block(), part.cubes(), null, d.ant, CubeDig.NO_VERSION);
            if (result.cubes() > 0) {
                d.cubes += result.cubes();
                gone.add(new Part(part.block(), result.removed()));
            }
        }
        d.side = d.strike.side();
        if (!gone.isEmpty()) {
            tellBreak(level, d, gone);
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        DIGGERS.clear();
        spot = null;
    }

    // ---------------------------------------------------------------- the command

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        if (!ON) {
            return;
        }
        RequiredArgumentBuilder<CommandSourceStack, Integer> ants = Commands.argument("ants", IntegerArgumentType.integer(0, 8));
        for (Build build : Build.values()) {
            ants.then(Commands.literal(build.name().toLowerCase(java.util.Locale.ROOT))
                    .then(way("wall", event.getBuildContext(), build, false, false)).then(way("down", event.getBuildContext(), build, true, false))
                    .then(way("hall", event.getBuildContext(), build, false, true)));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("driverbench").then(ants)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> way(String name, CommandBuildContext context, Build build, boolean down, boolean hall) {
        return Commands.literal(name).executes(c -> bench(c, build, down, hall, false, false))
                .then(Commands.literal("hidden").executes(c -> bench(c, build, down, hall, false, true)))
                .then(Commands.argument("block", BlockStateArgument.block(context)).executes(c -> bench(c, build, down, hall, true, false))
                        .then(Commands.literal("hidden").executes(c -> bench(c, build, down, hall, true, true))));
    }

    private static int bench(CommandContext<CommandSourceStack> c, Build build, boolean down, boolean hall, boolean named, boolean hidden) {
        CommandSourceStack source = c.getSource();
        BlockState soil = named ? BlockStateArgument.getBlock(c, "block").getState() : GroundBlocks.RED_EARTH.get().defaultBlockState();
        if (!DriverSite.isSoil(soil)) {
            source.sendFailure(Component.literal("Swipe bench: driver ants do not dig that block"));
            return 0;
        }
        int ants = IntegerArgumentType.getInteger(c, "ants");
        build(new Spot(source.getLevel(), BlockPos.containing(source.getPosition()), Direction.fromYRot(source.getRotation().y), build, down, soil, hidden, hall), hall ? Math.min(2, ants) : ants);
        source.sendSuccess(() -> Component.literal("Swipe bench: " + ants + " at " + spot.at().toShortString()), false);
        return 1;
    }
}
