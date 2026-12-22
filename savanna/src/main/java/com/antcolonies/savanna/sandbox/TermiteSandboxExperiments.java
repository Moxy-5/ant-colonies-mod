package com.antcolonies.savanna.sandbox;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.SavannaParts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Deliberately disturb the real world. Never assign a goal, change a claim, or transfer a worker's load. */
public final class TermiteSandboxExperiments {
    private TermiteSandboxExperiments() {}

    private record Active(TermiteSandboxSession.Scene scene, Colony colony) {}

    private static Active active(ServerLevel level) {
        var session = TermiteSandboxSession.get(level);
        var scene = session.current();
        if (scene.kind() != TermiteSandboxSession.Kind.FORK)
            throw new IllegalStateException("Route, food and alarm controls are for the fork only.");
        Colony colony = session.colony(level);
        if (colony == null) throw new IllegalStateException("No matching live trial colony. Check /termites trial status.");
        if (!level.isPositionEntityTicking(scene.origin()))
            throw new IllegalStateException("Return to the fork with /termites trial visit before experimenting.");
        return new Active(scene, colony);
    }

    public static void alarm(ServerLevel level, boolean left) {
        Active target = active(level);
        Alarm alarm = target.colony().part(SavannaParts.ALARM)
                .orElseThrow(() -> new IllegalStateException("The colony has no alarm component."));
        // The virtual source is offset outboard: its radius reaches only the selected arm.
        alarm.trouble(level, Alarm.Kind.FOE, target.scene().alarm(left));
    }

    public static void route(ServerLevel level, boolean left, boolean closed) {
        Active target = active(level);
        BlockPos pos = target.scene().route(left);
        checkCell(level, target.scene(), pos);
        var before = level.getBlockState(pos);
        if (closed) {
            if (before.is(Blocks.RED_CONCRETE)) return;
            if (!before.isAir())
                throw new IllegalStateException("That route already has an obstruction. Remove it by hand.");
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), LivingEntity::isAlive).isEmpty())
                throw new IllegalStateException("A creature is in that doorway. Wait until it clears.");
        } else {
            if (before.isAir()) return;
            if (!before.is(Blocks.RED_CONCRETE))
                throw new IllegalStateException("Only the red test gate can be opened. Remove other blocks by hand.");
        }
        if (!level.setBlock(pos, (closed ? Blocks.RED_CONCRETE : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL))
            throw new IllegalStateException("The route could not be changed.");
    }

    public static void removeFood(ServerLevel level, boolean left) {
        Active target = active(level);
        BlockPos pos = target.scene().patch(left);
        checkCell(level, target.scene(), pos);
        if (!level.getBlockState(pos).is(Blocks.HAY_BLOCK))
            throw new IllegalStateException("No hay remains at that patch. Other blocks were left in place.");
        if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL))
            throw new IllegalStateException("The food could not be removed.");
        target.colony().food().rescanPlantsSoon();
        ColonyManager.get(level).markChanged();
    }

    private static void checkCell(ServerLevel level, TermiteSandboxSession.Scene scene, BlockPos pos) {
        if (!scene.bounds().contains(pos.getCenter()) || !level.isPositionEntityTicking(pos))
            throw new IllegalStateException("The experiment cell is not available. Return with /termites trial visit.");
    }
}
