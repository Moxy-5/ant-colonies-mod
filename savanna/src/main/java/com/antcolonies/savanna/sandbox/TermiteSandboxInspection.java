package com.antcolonies.savanna.sandbox;

import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.goal.AllogroomGoal;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.entity.goal.CarryCorpseGoal;
import com.antcolonies.entity.goal.CarryEggGoal;
import com.antcolonies.entity.goal.ClipGrassGoal;
import com.antcolonies.entity.goal.DigGoal;
import com.antcolonies.entity.goal.EatGoal;
import com.antcolonies.entity.goal.FeedLarvaGoal;
import com.antcolonies.entity.goal.FeedQueenGoal;
import com.antcolonies.entity.goal.FleeGoal;
import com.antcolonies.entity.goal.GatherFoodGoal;
import com.antcolonies.entity.goal.GoInsideGoal;
import com.antcolonies.entity.goal.GroomGoal;
import com.antcolonies.entity.goal.NoticeGoal;
import com.antcolonies.entity.goal.ScoutGoal;
import com.antcolonies.entity.goal.SealGoal;
import com.antcolonies.entity.goal.StandByQueenGoal;
import com.antcolonies.entity.goal.StoreFoodGoal;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.entity.goal.BuildMoundGoal;
import com.antcolonies.savanna.entity.goal.PlugHoleGoal;
import com.antcolonies.savanna.entity.goal.RetreatGoal;
import com.antcolonies.savanna.entity.goal.ShapeMoundGoal;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Read-only views of real, loaded workers. No discovery, role registration or pathfinding here. */
final class TermiteSandboxInspection {
    static final double REACH = 24;
    static final double TOLERANCE = 0.13;

    private TermiteSandboxInspection() {}

    @Nullable
    static TermiteWorkerEntity target(ServerPlayer player, UUID colony) {
        var level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(REACH));
        // An observation lid is a physical roof, not an obstacle to looking at the worker.
        Vec3 stop = BlockGetter.traverseBlocks(eye, end, level, (world, pos) -> {
            if (!LandReady.at(world, pos)) return new AABB(pos).clip(eye, end).orElse(eye);
            var state = world.getBlockState(pos);
            if (state.is(Blocks.GLASS) || state.is(Blocks.TINTED_GLASS)
                    || state.getBlock() instanceof StainedGlassBlock) return null;
            var hit = state.getCollisionShape(world, pos).clip(eye, end, pos);
            return hit == null ? null : hit.getLocation();
        }, world -> end);
        TermiteWorkerEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (var worker : level.getEntitiesOfClass(TermiteWorkerEntity.class,
                new AABB(eye, stop).inflate(TOLERANCE), w -> w.isAlive() && colony.equals(w.getColonyId()))) {
            double score = aimScore(eye, stop, worker.getBoundingBox());
            if (score < bestScore) {
                bestScore = score;
                best = worker;
            }
        }
        return best;
    }

    /** Prefer direct hits over near misses, then the first hit along the ray. */
    static double aimScore(Vec3 eye, Vec3 stop, AABB bounds) {
        if (eye.equals(stop)) return Double.POSITIVE_INFINITY;
        if (bounds.contains(eye)) return 0;
        var exact = bounds.clip(eye, stop);
        if (exact.isPresent()) return eye.distanceTo(exact.get());
        Vec3 centre = bounds.getCenter();
        Vec3 ray = stop.subtract(eye);
        double progress = centre.subtract(eye).dot(ray) / ray.lengthSqr();
        if (progress < 0 || progress > 1) return Double.POSITIVE_INFINITY;
        var padded = bounds.inflate(TOLERANCE);
        if (!padded.contains(eye) && padded.clip(eye, stop).isEmpty()) return Double.POSITIVE_INFINITY;
        return REACH + 1 + eye.distanceTo(centre);
    }

    static Component detail(ServerLevel level, Colony colony, TermiteWorkerEntity worker) {
        String age = worker.getGrownUpAt() == AbstractAntEntity.AGE_NOT_SET ? "unknown" : worker.getAgeTicks() + " ticks";
        String meal = worker.getLastMeal() == Colony.NOT_SET ? "unknown" : worker.getLastMeal() + " (game tick)";
        String role = colony.assignedRole(worker.getUUID()).map(r -> r.name().toLowerCase(Locale.ROOT)).orElse("unassigned");
        var nav = worker.getNavigator();
        String route = nav.hasFailed() ? "no path: " + nav.whyNoWay()
                : nav.isDone() ? "no active route"
                : (nav.heldForCrowd() ? "yielding; " : "") + "heading to " + coordinates(nav.getGoal());
        var claim = colony.food().claimedPlant(level, worker.getUUID());
        String resource = claim == null ? "none" : coordinates(claim)
                + (colony.foodMap().investigating(claim) ? " (investigating)"
                   : colony.foodMap().confirmed(claim) ? " (confirmed)" : " (unconfirmed)");
        String observed = (colony.nest().phase6Active() || Phase7Trial.active(colony)) ? "\nWorker " + worker.getUUID()
                + " at " + worker.blockPosition().subtract(colony.getCenter()).toShortString()
                + " relative to entrance | tick " + level.getGameTime() : "";
        if (Phase7Trial.active(colony)) observed += worker.isSheltered() ? " | sheltered" : " | exposed";
        return Component.literal("Macrotermes " + form(worker) + " #" + shortId(worker.getUUID())
                + "  |  colony #" + shortId(colony.getId())).withStyle(colour(worker))
                .append(Component.literal("\nAdult age: " + age + "  |  Last meal: " + meal
                        + "\nAssigned role: " + role + "  |  Activity: " + activity(worker, colony, claim)
                        + "\nCargo: " + cargo(worker) + "  |  Local alarm: "
                        + (colony.isAlarmed(level, worker.blockPosition()) ? "exposed" : "clear")
                        + "\nNavigation: " + route
                        + "\nPrivate discovery: " + (colony.foodMap().hasPrivateDiscovery(worker.getUUID()) ? "yes" : "no")
                        + "  |  Plant claim: " + resource + observed).withStyle(ChatFormatting.WHITE));
    }

    static Component label(ServerLevel level, Colony colony, TermiteWorkerEntity worker) {
        var claim = colony.food().claimedPlant(level, worker.getUUID());
        return Component.literal(form(worker) + " " + shortId(worker.getUUID()) + " · " + activity(worker, colony, claim)
                + (worker.getLoad().isEmpty() ? "" : " • " + cargo(worker))).withStyle(colour(worker));
    }

    private static String coordinates(@Nullable BlockPos pos) {
        return pos == null ? "unknown" : pos.toShortString();
    }

    private static String shortId(UUID id) {
        return id.toString().substring(0, 6);
    }

    private static String form(TermiteWorkerEntity worker) {
        return worker.workerForm() == TermiteWorkerEntity.Form.MAJOR ? "Major" : "Minor";
    }

    private static ChatFormatting colour(TermiteWorkerEntity worker) {
        return worker.workerForm() == TermiteWorkerEntity.Form.MAJOR ? ChatFormatting.GOLD : ChatFormatting.AQUA;
    }

    private static String cargo(TermiteWorkerEntity worker) {
        var stack = worker.getCarriedSeed();
        if (worker.isFoodInCrop() && worker.isCarryingBread()) return "nodule in crop";
        if (!stack.isEmpty()) return stack.getCount() + "× " + stack.getHoverName().getString();
        if (worker.isCarrying()) return "soil";
        if (worker.isCarryingEgg()) return "egg";
        if (worker.isCarryingCorpse()) return "corpse";
        return worker.getLoad().isEmpty() ? "none" : "other load";
    }

    private static String activity(TermiteWorkerEntity worker, Colony colony, @Nullable BlockPos claim) {
        var running = worker.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning)
                .min(Comparator.comparingInt(WrappedGoal::getPriority));
        if (running.isEmpty()) return worker.getNavigator().isDone() ? "no active goal" : "walking";
        var goal = running.get().getGoal();
        if (goal instanceof ClipGrassGoal clip) {
            if (worker.isCarryingSeed()) return "cut complete";
            if (clip.cuttingNow()) return "cutting";
            if (clip.closingIn()) return "positioning to cut";
            return claim != null && colony.foodMap().investigating(claim) ? "investigating" : "approaching plant";
        }
        if (goal instanceof StoreFoodGoal) {
            if (!worker.isCarryingSeed()) return "delivery task ending";
            return worker.getNavigator().isDone() ? "seeking garden access" : "carrying to garden";
        }
        if (goal instanceof GoInsideGoal)
            return colony.foodMap().needsToReport(worker) ? "returning with discovery" : "going inside";
        if (goal instanceof ScoutGoal) return "scouting";
        if (goal instanceof GatherFoodGoal) return "collecting loose food";
        if (goal instanceof DigGoal) return "digging";
        if (goal instanceof FleeGoal) return "fleeing";
        if (goal instanceof RetreatGoal) return "retreating";
        if (goal instanceof AntWanderGoal) return "wandering";
        if (goal instanceof RandomLookAroundGoal) return "looking around";
        if (goal instanceof BuildMoundGoal || goal instanceof ShapeMoundGoal) return "building mound";
        if (goal instanceof SealGoal || goal instanceof PlugHoleGoal) return "sealing";
        if (goal instanceof GroomGoal || goal instanceof AllogroomGoal) return "grooming";
        if (goal instanceof EatGoal) return "meal task";
        if (goal instanceof CarryEggGoal) return "moving egg";
        if (goal instanceof CarryCorpseGoal) return "moving body";
        if (goal instanceof FeedQueenGoal) return "queen care";
        if (goal instanceof FeedLarvaGoal) return "brood care";
        if (goal instanceof NoticeGoal) return "alert";
        if (goal instanceof StandByQueenGoal) return "standing by queen";
        return "other task";
    }
}
