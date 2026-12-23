package com.antcolonies.savanna.command;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * {@code /antcolonies legsin}: to see the legs-in walk ({@code client/LegsIn}) before the half-size tunnels are in the
 * game. In front of you it builds a passage of ordinary blocks 8 pixels wide and 8 tall, the open half of a row of stairs
 * with glass before it and over it, a floor of slabs at both ends; and two Matabele ants, one of 15 mm and the biggest of 18,
 * walk through it to and fro, past each other. They are led along by this class: the route planner does not see half
 * a stair as a way yet, so ants never go in there by themselves. The bodies are real: the game stops them at a wall like any
 * mob.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class NarrowPassage {
    /** The blocks of the passage, and of the floor at each end of it. */
    private static final int LONG = 3;
    private static final int END = 2;
    /** Each ant keeps to her own side of the passage, so that two can pass: her body this far from the wall (blocks). */
    private static final double CLEAR = 0.03;
    /**
     * She follows the lines between the points of her way, aiming this far ahead of her along the line (blocks), so she is
     * well on it before the passage begins. (Sent to a point itself, she circled it: a step is as long as it is near.)
     */
    private static final double AHEAD = 0.25;
    /** How fast they are led (the move control's speed: about 8 pixels a second, slow enough to look at the legs). */
    private static final double PACE = 0.5;

    /** Where a led ant goes: the points of its way, from the first to the last and back again. */
    private static final class Way {
        final List<Vec3> points;
        int next = 1;
        int step = 1;
        int turns;

        Way(List<Vec3> points) {
            this.points = points;
        }
    }

    /** On each led ant: nobody leads one from a saved world, so it is not let back in. */
    private static final String TAG = "antcolonies_legsin";
    private static final Map<MatabeleEntity, Way> LED = new WeakHashMap<>();

    private NarrowPassage() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("legsin").executes(context -> show(context.getSource()))));
    }

    private static int show(CommandSourceStack source) {
        Direction away = Direction.fromYRot(source.getRotation().y);
        BlockPos middle = BlockPos.containing(source.getPosition()).relative(away, 3);
        if (!isFree(source.getLevel(), middle, away)) {
            source.sendFailure(Component.literal("No room here: stand on open, flat ground with nothing in the 7 by 3 blocks before you."));
            return 0;
        }
        build(source.getLevel(), middle, away);
        source.sendSuccess(() -> Component.literal("Two ants walk through a passage 8 pixels wide. Come close (within 6 blocks) and look in from above."), true);
        return 1;
    }

    private static boolean isFree(ServerLevel level, BlockPos middle, Direction away) {
        Direction along = away.getClockWise();
        for (int a = -LONG / 2 - END; a <= LONG / 2 + END; a++) {
            for (int b = -1; b <= 1; b++) {
                for (int up = 0; up <= 1; up++) {
                    if (!level.getBlockState(middle.relative(along, a).relative(away, b).above(up)).canBeReplaced()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Builds the passage with its middle block here, its glass side toward the one who looks {@code away}, and puts the two
     * ants in, one at each end: the usual one first.
     */
    public static List<MatabeleEntity> build(ServerLevel level, BlockPos middle, Direction away) {
        Direction along = away.getClockWise();
        BlockState stair = Blocks.MUD_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, away);
        BlockState floor = Blocks.MUD_BRICK_SLAB.defaultBlockState();
        for (int a = -LONG / 2 - END; a <= LONG / 2 + END; a++) {
            boolean inside = Math.abs(a) <= LONG / 2;
            for (int b = -1; b <= 1; b++) {
                BlockPos at = middle.relative(along, a).relative(away, b);
                BlockState below = !inside ? floor : b == 0 ? stair : b < 0 ? Blocks.GLASS.defaultBlockState() : Blocks.MUD_BRICKS.defaultBlockState();
                level.setBlock(at, below, Block.UPDATE_ALL);
                level.setBlock(at.above(), inside && b == 0 ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        // The middle of the open half's floor: half a block up, a quarter of a block toward the glass.
        Vec3 heart = Vec3.atBottomCenterOf(middle).add(0.0, 0.5, 0.0).relative(away, -0.25);
        return List.of(lead(level, heart, along, away, 15.0F, 1), lead(level, heart, along, away, 18.0F, -1));
    }

    private static MatabeleEntity lead(ServerLevel level, Vec3 heart, Direction along, Direction away, float mm, int side) {
        MatabeleEntity ant = SavannaEntities.MATABELE_MAJOR.get().create(level);
        ant.setLengthMm(mm);
        double mouth = LONG / 2.0 + 0.7;
        double end = LONG / 2.0 + END - 0.5;
        Vec3 lane = heart.relative(away, (0.25 - ant.getBbWidth() / 2.0 - CLEAR) * side);
        // Out on the floor each turns round well to her own side, so they do not meet there.
        Vec3 wide = heart.relative(away, 0.25 + 0.6 * side);
        Way way = new Way(List.of(wide.relative(along, -end * side), lane.relative(along, -mouth * side), lane.relative(along, mouth * side),
                wide.relative(along, end * side)));
        ant.keepOutOfColonies();
        ant.forgetGoalsForFilm();
        ant.setPersistenceRequired();
        ant.addTag(TAG);
        Vec3 start = way.points.get(0);
        ant.moveTo(start.x, start.y, start.z, (side > 0 ? along : along.getOpposite()).toYRot(), 0.0F);
        level.addFreshEntity(ant);
        LED.put(ant, way);
        return ant;
    }

    /** How many times a led ant has come to an end of its way and turned back (for the tests). */
    public static int turnsOf(MatabeleEntity ant) {
        Way way = LED.get(ant);
        return way == null ? 0 : way.turns;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof MatabeleEntity ant) || ant.level().isClientSide || LED.isEmpty()) {
            return;
        }
        Way way = LED.get(ant);
        if (way == null || !ant.isAlive()) {
            return;
        }
        Vec3 from = way.points.get(way.next - way.step);
        Vec3 line = way.points.get(way.next).subtract(from);
        Vec3 along = line.normalize();
        double gone = (ant.getX() - from.x) * along.x + (ant.getZ() - from.z) * along.z;
        if (gone > line.length() - 0.05) {
            if (way.next + way.step < 0 || way.next + way.step >= way.points.size()) {
                way.step = -way.step;
                way.turns++;
            }
            way.next += way.step;
            return;
        }
        Vec3 to = from.add(along.scale(gone + AHEAD));
        ant.getMoveControl().setWantedPosition(to.x, ant.getY(), to.z, PACE);
    }
}
