package com.antcolonies.savanna.colony;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8NativeRegistrationTests {
    private Phase8NativeRegistrationTests() {}

    /** Real join veto against a real native king; a local publication probe never fakes a canonical daughter. */
    @GameTest(template = "arena", timeoutTicks = 150, skyAccess = true)
    public static void phase8CancelledNativeRoyalJoinKeepsBothOriginals(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var origin = h.absolutePos(new BlockPos(31, 13, 30));
        var child = UUID.randomUUID();
        var parent = manager.createColony(SavannaSpecies.MACROTERMES, UUID.randomUUID(), origin.south(15));
        parent.setCount(Caste.WORKER, 3);
        int parentFood = parent.food().getFood();
        for (int x = 0; x < 7; x++) {
            var cell = origin.east(x);
            level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(cell.above(), Blocks.AIR.defaultBlockState());
        }
        var female = adult(level, parent.getId(), Sex.FEMALE, origin);
        var male = adult(level, parent.getId(), Sex.MALE, origin.east());
        var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        queen.stageLineageBody(child);
        king.stageLineageBody(child);
        place(queen, origin.east(2));
        place(king, origin.east(3));
        var denied = new AtomicBoolean();
        var triedEarly = new AtomicBoolean();
        Consumer<EntityJoinLevelEvent> forbid = event -> {
            if (event.getLevel() == level && event.getEntity() == king) {
                denied.set(true);
                event.setCanceled(true);
            }
        };
        try {
            var bus = NeoForge.EVENT_BUS;
            bus.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, forbid);
            try {
                h.assertTrue(!Phase8DaughterBinding.publishAfterRoyalRegistration(level, queen, king, () -> {
                    triedEarly.set(true);
                    return false;
                }) && denied.get() && !triedEarly.get(), "cancelled second body reached a publication attempt");
            } finally {
                bus.unregister(forbid);
            }
            h.assertTrue(level.getEntity(queen.getUUID()) == null && level.getEntity(king.getUUID()) == null
                    && manager.getColony(child) == null && parent.food().getFood() == parentFood
                    && level.getEntity(female.getUUID()) == female && level.getEntity(male.getUUID()) == male
                    && female.isAlive() && male.isAlive(), "rollback lost an original alate, staged a daughter, or changed food");
            var anotherQ = SavannaEntities.TERMITE_QUEEN.get().create(level);
            var anotherK = SavannaEntities.TERMITE_KING.get().create(level);
            anotherQ.stageLineageBody(child);
            anotherK.stageLineageBody(child);
            place(anotherQ, origin.east(2));
            place(anotherK, origin.east(3));
            var recheckedWithBoth = new AtomicBoolean();
            h.assertTrue(!Phase8DaughterBinding.publishAfterRoyalRegistration(level, anotherQ, anotherK, () -> {
                recheckedWithBoth.set(level.getEntity(anotherQ.getUUID()) == anotherQ
                        && level.getEntity(anotherK.getUUID()) == anotherK
                        && anotherQ.getColony() == null && anotherK.getColony() == null);
                return false; // no authenticated seal in this fixture, even after both bodies can join
            }) && recheckedWithBoth.get(), "clearing a physical veto did not permit an exact, still inert retry");
            h.assertTrue(manager.getColony(child) == null && level.getEntity(anotherQ.getUUID()) == null
                    && level.getEntity(anotherK.getUUID()) == null && parent.food().getFood() == parentFood
                    && level.getEntity(female.getUUID()) == female && level.getEntity(male.getUUID()) == male,
                    "refused recheck published or retired an original body");
            h.succeed();
        } finally {
            queen.discard();
            king.discard();
            female.discard();
            male.discard();
            manager.removeColony(parent.getId());
        }
    }

    private static TermiteAlateEntity adult(ServerLevel level, UUID natal, Sex sex, BlockPos cell) {
        var body = SavannaEntities.TERMITE_ALATE.get().create(level);
        body.bind(UUID.randomUUID(), natal, sex);
        place(body, cell);
        if (!level.addFreshEntity(body)) throw new IllegalStateException("Fixture alate insertion was refused");
        return body;
    }

    private static void place(Entity body, BlockPos cell) {
        body.moveTo(cell.getX() + .5, cell.getY(), cell.getZ() + .5, 0, 0);
    }
}
