package com.antcolonies.command;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeJob;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CubeShape;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.cubes.GroundVersions;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.body.BodySizes;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Trying out the digging by cubes by hand (docs/plans/half-tunnels.md): {@code /antcolonies cubes bite}, {@code straight},
 * {@code slope}, {@code steep}, {@code shaft} and {@code info}, all at the block looked at. They dig the way an insect
 * will, through {@link CubeDig}, for no colony. {@code bank} and {@code busy} lay a whole tunnel and send insects through it.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class CubeCommands {
    private static final double REACH = 8;
    private static final int LONGEST = 32;
    /** From how far (blocks) {@code bank} takes its one insect, and {@code busy} its many. */
    private static final double NEAR = 16, NEAR_MANY = 24;
    private static final int USUAL_CROWD = 24;
    private static final SimpleCommandExceptionType NOTHING_THERE = new SimpleCommandExceptionType(Component.literal("Look at a block near you."));

    private CubeCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        var cubes = Commands.literal("cubes")
                .then(Commands.literal("info").executes(context -> info(context.getSource())))
                .then(Commands.literal("bite").executes(context -> bite(context.getSource(), 1))
                        .then(Commands.argument("size", IntegerArgumentType.integer(1, 8))
                                .executes(context -> bite(context.getSource(), IntegerArgumentType.getInteger(context, "size")))))
                .then(Commands.literal("straight")
                        .then(Commands.argument("blocks", IntegerArgumentType.integer(1, LONGEST)).executes(context -> {
                            Direction way = way(context.getSource());
                            BlockPos start = lookedAt(context.getSource()).getBlockPos();
                            int blocks = IntegerArgumentType.getInteger(context, "blocks");
                            return dig(context.getSource(), blocks, i -> new CubeJob(start.relative(way, i), CubeShape.straight(way, 1)));
                        })));
        cubes.then(Commands.literal("bank").executes(context -> bank(context.getSource())));
        cubes.then(Commands.literal("busy").executes(context -> busy(context.getSource(), USUAL_CROWD))
                .then(Commands.argument("how_many", IntegerArgumentType.integer(2, TunnelBank.MOST))
                        .executes(context -> busy(context.getSource(), IntegerArgumentType.getInteger(context, "how_many")))));
        for (String kind : new String[] {"slope", "steep", "shaft"}) {
            cubes.then(Commands.literal(kind)
                    .then(Commands.argument("blocks", IntegerArgumentType.integer(1, LONGEST)).executes(context -> {
                        Direction way = way(context.getSource());
                        int blocks = IntegerArgumentType.getInteger(context, "blocks");
                        CubeShape shape = switch (kind) {
                            case "slope" -> CubeShape.slope(way, 1, blocks);
                            case "steep" -> CubeShape.steepSlope(way, 1, blocks);
                            default -> CubeShape.shaft(way.getOpposite(), way, 1, blocks);
                        };
                        BlockPos start = lookedAt(context.getSource()).getBlockPos();
                        return dig(context.getSource(), 1, i -> new CubeJob(start, shape));
                    })));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(cubes));
    }

    /** Lays a bank with a tunnel through it before the player, with a window along it, and sends the nearest small insect through. */
    private static int bank(CommandSourceStack source) throws CommandSyntaxException {
        TunnelBank bank = layBank(source);
        List<AbstractAntEntity> near = smallOnes(source, NEAR);
        if (near.isEmpty()) {
            return say(source, 0, "The bank is laid. No insect small enough for its tunnel is near: summon one, then give this command again.");
        }
        AbstractAntEntity insect = near.get(0);
        TunnelBank.place(insect, bank.at(0, 0, 0));
        TunnelBank.sendThrough(insect, bank);
        return say(source, 1, "The bank is laid; the " + insect.getType().getDescription().getString() + " goes through it and back, over and over.");
    }

    /** The same bank with many insects in it at once, half of them from each end. */
    private static int busy(CommandSourceStack source, int wanted) throws CommandSyntaxException {
        TunnelBank bank = layBank(source);
        List<AbstractAntEntity> near = smallOnes(source, NEAR_MANY);
        int sent = bank.sendAll(near.subList(0, Math.min(wanted, near.size())));
        String words = sent == 0 ? "The bank is laid, but nobody goes through it." : "The bank is laid; " + sent + (sent == 1 ? " insect goes" : " insects go")
                + " through it and back, over and over.";
        if (near.size() < wanted) {
            words += " You asked for " + wanted + ", and I found " + near.size() + " small enough within " + (int) NEAR_MANY + " blocks. Summon more, for example "
                    + example(source.getLevel(), near) + ", then give this command again.";
        } else if (sent < wanted) {
            words += " There is no room at its ends for all " + wanted + ": stand on open, flat ground, and give this command again.";
        }
        return say(source, sent, words);
    }

    private static TunnelBank layBank(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Direction way = player.getDirection();
        TunnelBank.sendNobody();
        TunnelBank bank = TunnelBank.everything(source.getLevel(), player.blockPosition().relative(way, 2), way);
        bank.openWindows();
        return bank;
    }

    /** The insects near the player that fit the small tunnels, the nearest first. */
    private static List<AbstractAntEntity> smallOnes(CommandSourceStack source, double reach) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        return source.getLevel().getEntitiesOfClass(AbstractAntEntity.class, player.getBoundingBox().inflate(reach), each -> each.isAlive() && each.fitsSmallTunnels())
                .stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).toList();
    }

    /** How to summon an insect that fits: one like the nearest, else the first kind there is that does. */
    private static String example(ServerLevel level, List<AbstractAntEntity> near) {
        EntityType<?> kind = !near.isEmpty() ? near.get(0).getType() : BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(each -> BodySizes.modelLength(each) > 0 && each.create(level) instanceof AbstractAntEntity insect && insect.fitsSmallTunnels())
                .findFirst().orElse(null);
        return kind == null ? "a small insect" : "/summon " + BuiltInRegistries.ENTITY_TYPE.getKey(kind);
    }

    private static Direction way(CommandSourceStack source) throws CommandSyntaxException {
        return source.getPlayerOrException().getDirection();
    }

    private static BlockHitResult lookedAt(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.pick(REACH, 1.0F, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit;
        }
        throw NOTHING_THERE.create();
    }

    /** A lump of {@code size} cubes each way, its middle at the cube looked at, over as many blocks as it touches. */
    private static int bite(CommandSourceStack source, int size) throws CommandSyntaxException {
        BlockHitResult hit = lookedAt(source);
        Vec3 inside = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.01)).scale(CubeMask.SIDE);
        int x0 = (int) Math.floor(inside.x) - (size - 1) / 2, y0 = (int) Math.floor(inside.y) - (size - 1) / 2,
                z0 = (int) Math.floor(inside.z) - (size - 1) / 2;
        Map<BlockPos, Long> lump = new LinkedHashMap<>();
        for (int x = x0; x < x0 + size; x++) {
            for (int y = y0; y < y0 + size; y++) {
                for (int z = z0; z < z0 + size; z++) {
                    lump.merge(new BlockPos(x >> 2, y >> 2, z >> 2), CubeMask.bit(x & 3, y & 3, z & 3), (a, b) -> a | b);
                }
            }
        }
        int gone = 0;
        for (Map.Entry<BlockPos, Long> part : lump.entrySet()) {
            gone += CubeDig.dig(source.getLevel(), null, part.getKey(), part.getValue(), null, null, CubeDig.NO_VERSION).cubes();
        }
        return say(source, gone, gone == 0 ? "Nothing here can be dug in cubes." : gone + " cubes dug.");
    }

    private static int dig(CommandSourceStack source, int jobs, IntFunction<CubeJob> jobAt) {
        ServerLevel level = source.getLevel();
        int gone = 0, done = 0;
        for (int j = 0; j < jobs; j++) {
            CubeJob job = jobAt.apply(j);
            for (int i = 0; i < job.shape().blocks(); i++) {
                gone += CubeDig.dig(level, null, job.block(i), CubeMask.FULL, job, null, CubeDig.NO_VERSION).cubes();
            }
            done += job.done(CutSoils.ground(level)) ? 1 : 0;
        }
        return say(source, gone, gone + " cubes dug" + (done == jobs ? ", all of the shape." : "; part of the shape is not soil that can be dug in cubes."));
    }

    private static int info(CommandSourceStack source) throws CommandSyntaxException {
        BlockPos pos = lookedAt(source).getBlockPos();
        ServerLevel level = source.getLevel();
        int left = CubeMask.count(CutSoils.remaining(level, pos));
        return say(source, left, pos.toShortString() + ": " + left + " of 64 cubes left of " + CutSoils.soilAt(level, pos).getBlock().getName().getString()
                + "; ground version " + GroundVersions.version(level, new BoundingBox(pos)));
    }

    private static int say(CommandSourceStack source, int result, String words) {
        source.sendSuccess(() -> Component.literal(words), false);
        return result;
    }
}
