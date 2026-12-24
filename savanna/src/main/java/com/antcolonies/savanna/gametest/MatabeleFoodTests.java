package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.PreyPileBlock;
import com.antcolonies.savanna.colony.NewLandMounds;
import com.antcolonies.savanna.colony.PreyPile;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.command.MatabeleCommands;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Matabele's food (M8 step 1e): the prey pile in the queen's room. Stocked (as {@code /antcolonies prey} does, until
 * the raids exist), hungry workers eat from it; a day on its layers have rotted, the pile lies still and dead, and the
 * rotten layers are carried out to a heap of remains beside the entrance, leaving the queen's room clear. With the pile
 * empty, hungry workers find nothing and starve.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MatabeleFoodTests {
    /** Stocked, eaten, rotted and carried out. */
    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true)
    public static void aMatabelePreyPileIsEatenThenRotsAndIsCarriedOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony colony = settled(helper);
        PreyPile pile = colony.part(SavannaParts.PREY_PILE).orElse(null);
        helper.assertTrue(pile != null, "a Matabele colony has no prey pile");
        long[] hungrySince = new long[1];
        MatabeleEntity[] clamped = new MatabeleEntity[1];
        MatabeleEntity[] wounded = new MatabeleEntity[2];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    helper.assertTrue(pile.stock(level, 6) == 6, "the pile did not take 6 layers");
                    helper.assertTrue(pile.edible() == 6, pile.edible() + " good layers after stocking 6");
                    List<BlockPos> heaps = heaps(level, colony);
                    helper.assertTrue(!heaps.isEmpty(), "no prey pile in the queen's room after stocking");
                    for (BlockPos pos : heaps) {
                        helper.assertFalse(level.getBlockState(pos).getValue(PreyPileBlock.DEAD), "a fresh pile looks dead");
                    }
                    // M8 step 2c: a worker in the nest comes home with a dead termite soldier's head locked on a leg.
                    MatabeleEntity hurt = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                            .filter(MatabeleEntity::canLoseLegs).findFirst().orElse(null);
                    helper.assertTrue(hurt != null, "no Matabele worker to put a clamped head on");
                    BlockPos room = colony.nest().getFinishedRoomCenter(level);
                    hurt.moveTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5, hurt.getYRot(), 0.0F); // home in the queen's room
                    com.antcolonies.entity.AbstractAntEntity holder = SavannaEntities.TERMITE_MAJOR_SOLDIER.get().create(level);
                    holder.moveTo(hurt.getX(), hurt.getY(), hurt.getZ(), 0.0F, 0.0F);
                    level.addFreshEntity(holder);
                    helper.assertTrue(hurt.clamp().clampOn(holder), "the soldier could not clamp on");
                    holder.kill();
                    hurt.clamp().becomeHead();
                    clamped[0] = hurt;
                    // M8 step 5: two more come home with a leg gone, one wound fresh, one infected and smelling of it.
                    List<MatabeleEntity> others = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                            .filter(ant -> ant != hurt && ant.canLoseLegs()).limit(2).toList();
                    helper.assertTrue(others.size() == 2, "no two Matabele workers to wound");
                    for (int i = 0; i < 2; i++) {
                        MatabeleEntity ant = others.get(i);
                        ant.moveTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5, ant.getYRot(), 0.0F);
                        ant.loseLeg(i == 0 ? 1 : 4);
                        wounded[i] = ant;
                    }
                    com.antcolonies.fight.FightNumbers.Rescue n = com.antcolonies.entity.Wounds.numbers(wounded[1]);
                    helper.assertTrue(n != null, "the Matabele has no rescue numbers");
                    wounded[1].wounds().setForTests(n.smellTicks() + 20, true);
                    helper.assertTrue(wounded[0].wounds().wantsLicking() && wounded[1].wounds().wantsDab(), "the wounds want no care: "
                            + wounded[0].wounds().describe() + " / " + wounded[1].wounds().describe());
                    // Every worker a day and a quarter without a meal: hungry, not yet slow.
                    hungrySince[0] = level.getGameTime() - 30000;
                    for (MatabeleEntity ant : TestIsolation.insectsOf(level, colony, MatabeleEntity.class)) {
                        ant.setLastMeal(hungrySince[0]);
                    }
                })
                .thenWaitUntil(() -> {
                    long fed = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream().filter(ant -> ant.getLastMeal() > hungrySince[0]).count();
                    helper.assertTrue(fed >= 3, "only " + fed + " hungry workers have eaten from the pile" + pile.describe(level));
                    helper.assertTrue(pile.edible() < 6, "nobody took a termite off the pile" + pile.describe(level));
                })
                // M8 step 2c: a nestmate in the nest takes the head off (real: 9 in 10 within a day, Frank et al. 2017).
                // (review R6-22: these three are in the nest with no foe; one that dies is a fault, never a pass)
                .thenWaitUntil(() -> helper.assertTrue(clamped[0].isAlive() && !clamped[0].clamp().isOn(),
                        "nobody in the nest has bitten the termite head off the worker at " + helper.relativePos(clamped[0].blockPosition())
                                + " (goals " + clamped[0].runningGoals() + ")"))
                // M8 step 5: nestmates lick the fresh wound and dab gland secretion on the infected one (Frank et al. 2018, 2023).
                .thenWaitUntil(() -> helper.assertTrue(wounded[0].isAlive() && wounded[0].wounds().licks() >= 1,
                        "nobody licked the fresh wound: " + wounded[0].wounds().describe() + " at " + helper.relativePos(wounded[0].blockPosition())))
                .thenWaitUntil(() -> helper.assertTrue(wounded[1].isAlive() && wounded[1].wounds().isDabbed(),
                        "nobody treated the infected wound: " + wounded[1].wounds().describe() + " at " + helper.relativePos(wounded[1].blockPosition())))
                .thenExecute(() -> {
                    pile.stock(level, 2); // (the queen may have been fed the rest meanwhile)
                    int good = pile.edible();
                    helper.assertTrue(good > 0, "nothing left on the pile to rot");
                    pile.ageForTests(level, PreyPile.ROT_TICKS);
                    helper.assertTrue(pile.edible() == 0 && pile.rotten() == good, "a day on, " + pile.edible() + " layers still good and "
                            + pile.rotten() + " rotten, not 0 and " + good);
                    for (BlockPos pos : heaps(level, colony)) {
                        helper.assertTrue(level.getBlockState(pos).getValue(PreyPileBlock.DEAD), "a rotten pile still twitches at " + pos.toShortString());
                    }
                })
                .thenWaitUntil(() -> {
                    // Carried out, by real ants or (after a while) the numbers: the room clear, a heap of remains beside the entrance.
                    helper.assertTrue(pile.rotten() == 0, pile.rotten() + " rotten layers still to carry out" + pile.describe(level));
                    helper.assertTrue(heaps(level, colony).isEmpty(), "prey pile heaps still in the nest at " + heaps(level, colony) + pile.describe(level));
                    BlockPos heap = pile.heap();
                    helper.assertTrue(heap != null && level.getBlockState(heap).is(SavannaBlocks.TERMITE_REMAINS.get()),
                            "no heap of termite remains beside the entrance" + pile.describe(level));
                    double off = Math.sqrt(heap.distToLowCornerSqr(colony.getCenter().getX(), heap.getY(), colony.getCenter().getZ()));
                    helper.assertTrue(off >= 1.5 && off <= 5, "the heap lies " + off + " blocks from the entrance");
                })
                .thenSucceed();
    }

    /**
     * Review R6-10 and R6-22 (the rescue out of a raid column had no test): a major hurt just outside the nest, two legs
     * gone, stands calling; a small nestmate stands beside it and a big one three blocks off. The small one may not take
     * it up (minors carry minors, majors anyone: {@code AbstractAntEntity.bigEnoughToCarry}, before only the raid asked
     * it); a nestmate big enough carries it into the nest and sets it down there. The end of it too (2026-12-22): it is
     * laid down in the hurt room, asked at its head and answers ("Still With Me?"), and after it the rescuer is free and
     * the hurt one on its legs.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aHurtMajorAtTheDoorIsCarriedInByABigNestmateNeverASmallOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony colony = settled(helper);
        MatabeleEntity[] hurt = new MatabeleEntity[1];
        MatabeleEntity[] small = new MatabeleEntity[1];
        boolean[] carried = new boolean[1];
        com.antcolonies.entity.AbstractAntEntity[] rescuer = new com.antcolonies.entity.AbstractAntEntity[1];
        java.util.Set<Byte> seen = new java.util.TreeSet<>(); // what the two were seen doing in the scene
        String[] wrong = new String[1];
        helper.onEachTick(() -> {
            if (carried[0]) {
                seen.add(hurt[0].getActivity());
                seen.add(rescuer[0].getActivity());
            }
            if (hurt[0] != null && hurt[0].getVehicle() instanceof com.antcolonies.entity.AbstractAntEntity carrier) {
                carried[0] = true;
                rescuer[0] = carrier;
                if (wrong[0] == null && (carrier == small[0] || !carrier.bigEnoughToCarry(hurt[0]))) {
                    wrong[0] = "a nestmate " + carrier.getBbWidth() + " wide took up the hurt one " + hurt[0].getBbWidth() + " wide";
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    List<MatabeleEntity> ants = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                            .filter(ant -> ant.canLoseLegs() && ant.getLoad().isEmpty() && !ant.isPassenger()).limit(3).toList();
                    helper.assertTrue(ants.size() == 3, "no three Matabele workers for the rescue");
                    hurt[0] = ants.get(0);
                    small[0] = ants.get(1);
                    MatabeleEntity big = ants.get(2);
                    hurt[0].setLengthMm(17.0F); // a big major,
                    small[0].setLengthMm(7.0F); // a small minor (well under 0.8 of its width)
                    big.setLengthMm(16.0F); // and a major nearly its size
                    helper.assertTrue(!small[0].bigEnoughToCarry(hurt[0]) && big.bigEnoughToCarry(hurt[0]), "the sizes do not make the scene: "
                            + small[0].getBbWidth() + " and " + big.getBbWidth() + " against " + hurt[0].getBbWidth());
                    BlockPos door = colony.nest().getEntrance();
                    BlockPos at = com.antcolonies.colony.GroundTop.cell(level, door.offset(4, 0, 0));
                    BlockPos beside = com.antcolonies.colony.GroundTop.cell(level, door.offset(4, 0, 1));
                    BlockPos off = com.antcolonies.colony.GroundTop.cell(level, door.offset(4, 0, -3));
                    hurt[0].moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, hurt[0].getYRot(), 0.0F);
                    small[0].moveTo(beside.getX() + 0.5, beside.getY(), beside.getZ() + 0.5, small[0].getYRot(), 0.0F);
                    big.moveTo(off.getX() + 0.5, off.getY(), off.getZ() + 0.5, big.getYRot(), 0.0F);
                    helper.assertTrue(!colony.nest().isInside(level, hurt[0].blockPosition()), "the hurt one is not outside the nest at "
                            + hurt[0].blockPosition().toShortString());
                    hurt[0].loseLeg(1);
                    hurt[0].loseLeg(4);
                    helper.assertTrue(hurt[0].needsRescue() && hurt[0].isCarriable(), "two legs gone should need carrying home");
                    hurt[0].callForHelp(level.getGameTime() + 1200); // it stands calling (a minute: long enough for any helper)
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(wrong[0] == null, wrong[0]);
                    helper.assertTrue(hurt[0].isAlive(), "the hurt major died");
                    helper.assertTrue(carried[0], "nobody carried the hurt major; it is at " + hurt[0].blockPosition().toShortString()
                            + ", calling " + hurt[0].isCallingForHelp() + ", goals " + hurt[0].runningGoals());
                    helper.assertTrue(!hurt[0].isPassenger() && colony.nest().isInside(level, hurt[0].blockPosition()),
                            "the hurt major is not set down in the nest: at " + hurt[0].blockPosition().toShortString() + " carried " + hurt[0].isPassenger());
                })
                .thenExecute(() -> {
                    helper.assertTrue(wrong[0] == null, wrong[0]);
                    helper.assertTrue(colony.nest().getHurtRoomCells(level).stream().anyMatch(cell -> cell.distManhattan(hurt[0].blockPosition()) <= 1),
                            "the hurt major is laid down at " + hurt[0].blockPosition().toShortString() + ", not in the hurt room");
                    helper.assertTrue(hurt[0].isLaid(), "the hurt major set down does not lie on its back");
                })
                .thenWaitUntil(() -> helper.assertTrue(!hurt[0].isLaid() && hurt[0].getActivity() < com.antcolonies.entity.AbstractAntEntity.ACTIVITY_LAID
                                && rescuer[0].isAlive() && !rescuer[0].isVehicle() && !rescuer[0].hasFullMandibles()
                                && rescuer[0].getActivity() < com.antcolonies.entity.AbstractAntEntity.ACTIVITY_LAID
                                && !rescuer[0].runsGoal(com.antcolonies.entity.goal.RescueGoal.class),
                        "the rescuer is not free, or the hurt one not on its legs: rescuer doing " + rescuer[0].getActivity() + " " + rescuer[0].runningGoals()
                                + " at " + rescuer[0].position() + ", the hurt one doing " + hurt[0].getActivity() + " at " + hurt[0].position() + ", seen " + seen))
                .thenExecute(() -> helper.assertTrue(seen.contains(com.antcolonies.entity.AbstractAntEntity.ACTIVITY_ASKS)
                                && (seen.contains(com.antcolonies.entity.AbstractAntEntity.ACTIVITY_ANSWERS_L)
                                || seen.contains(com.antcolonies.entity.AbstractAntEntity.ACTIVITY_ANSWERS_R))
                                && seen.contains(com.antcolonies.entity.AbstractAntEntity.ACTIVITY_GETS_UP),
                        "the rescuer did not ask the hurt one at its head, or had no answer: seen only " + seen))
                .thenSucceed();
    }

    /**
     * Review R6-5 (the user's call, 2026-11-28): after a raid broke up, a whole ant walking home by itself passes a
     * limping nestmate calling on the way: it stops, takes it up (real Megaponera coming back from a raid pick up a
     * caller, Frank et al. 2017), walks on home with it and it is set down in the nest. Before, the walk home outranked
     * the rescue and it walked past.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aNestmateWalkingHomeStopsForACallingLimperAndCarriesItHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony colony = settled(helper);
        MatabeleEntity[] hurt = new MatabeleEntity[1];
        MatabeleEntity[] walker = new MatabeleEntity[1];
        boolean[] takenUp = new boolean[1];
        String[] death = {null};
        helper.onEachTick(() -> {
            if (hurt[0] != null && walker[0] != null && hurt[0].getVehicle() == walker[0]) {
                takenUp[0] = true;
            }
            if (hurt[0] != null && death[0] == null && !hurt[0].isAlive()) {
                net.minecraft.world.damagesource.DamageSource source = hurt[0].getLastDamageSource();
                death[0] = "at tick " + helper.getTick() + " at " + hurt[0].blockPosition().toShortString() + " of "
                        + (source == null ? "nothing known" : source.getMsgId()) + ", health " + hurt[0].getHealth() + ", removed "
                        + hurt[0].getRemovalReason() + ", taken up before " + takenUp[0] + ", in a wall " + hurt[0].isInWall();
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    com.antcolonies.savanna.colony.Raids raids = colony.part(SavannaParts.RAIDS).orElse(null);
                    helper.assertTrue(raids != null, "a Matabele colony has no raids part");
                    List<MatabeleEntity> ants = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                            .filter(ant -> ant.canLoseLegs() && ant.getLoad().isEmpty() && !ant.isPassenger()).limit(2).toList();
                    helper.assertTrue(ants.size() == 2, "no two Matabele workers for the walk home");
                    hurt[0] = ants.get(0);
                    walker[0] = ants.get(1);
                    hurt[0].setLengthMm(11.0F);
                    walker[0].setLengthMm(15.0F); // (big enough to carry it)
                    BlockPos door = colony.getCenter();
                    BlockPos at = com.antcolonies.colony.GroundTop.cell(level, door.offset(0, 0, -10)); // (past home's 8 blocks)
                    BlockPos from = com.antcolonies.colony.GroundTop.cell(level, door.offset(-2, 0, -11));
                    hurt[0].moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, hurt[0].getYRot(), 0.0F);
                    walker[0].moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, walker[0].getYRot(), 0.0F);
                    hurt[0].loseLeg(1);
                    hurt[0].loseLeg(4);
                    raids.sendHome(level, hurt[0], "test: hurt on the way home");
                    raids.sendHome(level, walker[0], "test: walking home by itself");
                    helper.assertTrue(raids.isGoingHome(hurt[0].getUUID()) && raids.isGoingHome(walker[0].getUUID()),
                            "the two are not sent home along a trail (at " + at.toShortString() + " and " + from.toShortString() + ", the door "
                                    + door.toShortString() + ")");
                    helper.assertTrue(hurt[0].needsRescue() && hurt[0].isCarriable(), "two legs gone should need carrying home");
                    hurt[0].callForHelp(level.getGameTime() + 1200); // it stands calling
                })
                .thenWaitUntil(() -> helper.assertTrue(takenUp[0] || death[0] != null, "the nestmate walking home never took up the limper calling beside it: it is at "
                        + walker[0].blockPosition().toShortString() + " running " + walker[0].runningGoals() + ", the hurt one at "
                        + hurt[0].blockPosition().toShortString() + " calling " + hurt[0].isCallingForHelp()))
                .thenWaitUntil(() -> {
                    helper.assertTrue(hurt[0].isAlive(), "the hurt one died " + death[0] + "; at the check at " + hurt[0].blockPosition().toShortString() + " of "
                            + (hurt[0].getLastDamageSource() == null ? "nothing known" : hurt[0].getLastDamageSource().getMsgId())
                            + " (removed: " + hurt[0].getRemovalReason() + ", wound " + hurt[0].wounds().describe() + ", stays a body "
                            + hurt[0].staysABody() + ")"
                            + ", carried " + hurt[0].isPassenger() + ", its carrier at " + walker[0].blockPosition().toShortString()
                            + " running " + walker[0].runningGoals());
                    helper.assertTrue(!hurt[0].isPassenger() && colony.nest().isInside(level, hurt[0].blockPosition()),
                            "the hurt one is not set down in the nest: at " + hurt[0].blockPosition().toShortString() + " carried "
                                    + hurt[0].isPassenger() + ", its carrier running " + walker[0].runningGoals());
                })
                .thenSucceed();
    }

    /**
     * A rescuer attacked on its way home (2026-12-23): it sets the hurt nestmate down before it fights, never strikes with
     * it in its jaws (it did before), and after the fight the hurt one is not left out there: taken up again, or home.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aRescuerAttackedSetsTheHurtOneDownBeforeItFights(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony colony = settled(helper);
        MatabeleEntity[] hurt = new MatabeleEntity[1];
        MatabeleEntity[] carrier = new MatabeleEntity[1];
        com.antcolonies.savanna.entity.TermiteWorkerEntity[] foe = new com.antcolonies.savanna.entity.TermiteWorkerEntity[1];
        boolean[] struck = new boolean[1];
        String[] wrong = new String[1];
        helper.onEachTick(() -> {
            if (carrier[0] != null && carrier[0].isInABlow() && !struck[0]) {
                struck[0] = true;
                if (carrier[0].carriedNestmate() != null) {
                    wrong[0] = "the rescuer struck with the hurt nestmate still in its jaws";
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    List<MatabeleEntity> ants = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                            .filter(ant -> ant.canLoseLegs() && ant.getLoad().isEmpty() && !ant.isPassenger()).limit(2).toList();
                    helper.assertTrue(ants.size() == 2, "no two Matabele workers for the rescue");
                    hurt[0] = ants.get(0);
                    hurt[0].setLengthMm(11.0F);
                    MatabeleEntity big = ants.get(1);
                    big.setLengthMm(15.0F);
                    BlockPos door = colony.getCenter();
                    BlockPos at = com.antcolonies.colony.GroundTop.cell(level, door.offset(0, 0, -8));
                    BlockPos beside = com.antcolonies.colony.GroundTop.cell(level, door.offset(2, 0, -8));
                    hurt[0].moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
                    big.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
                    hurt[0].loseLeg(1);
                    hurt[0].loseLeg(4);
                    helper.assertTrue(big.pickUpHurt(hurt[0]), "the big one could not take the hurt one up");
                    foe[0] = com.antcolonies.gametest.TestAnts.lone(helper, com.antcolonies.savanna.registry.SavannaEntities.TERMITE_WORKER.get(),
                            MIDDLE, com.antcolonies.gametest.TestScenes.SURFACE, MIDDLE);
                    foe[0].moveTo(beside.getX() + 0.5, beside.getY(), beside.getZ() + 0.5, 0.0F, 0.0F);
                    big.setLastHurtByMob(foe[0]); // (attacked by it)
                    carrier[0] = big;
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(wrong[0] == null, wrong[0]);
                    helper.assertTrue(struck[0], "the rescuer never fought back: at " + carrier[0].blockPosition().toShortString() + ", the foe at "
                            + foe[0].blockPosition().toShortString() + " (alive " + foe[0].isAlive() + ")" + ", running " + carrier[0].runningGoals());
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(hurt[0].isAlive(), "the hurt one died");
                    helper.assertTrue(!carrier[0].isInABlow() && (hurt[0].isPassenger() || colony.nest().isInside(level, hurt[0].blockPosition())),
                            "the hurt one is left out there after the fight: at " + hurt[0].blockPosition().toShortString() + " calling "
                                    + hurt[0].isCallingForHelp() + " running " + hurt[0].runningGoals() + ", the rescuer running " + carrier[0].runningGoals());
                })
                .thenSucceed();
    }

    /**
     * An empty pile: the hungry workers find nothing to eat, walk on at their full speed all the same (a hungry
     * Matabele does not slow down, BUGS 450 and 451, 2026-11-27: the shared worker hunger's half speed, which this test
     * checked until then, left the slowed half of every raid behind and made columns creep behind a slowed scout),
     * then starve, and the colony counts them gone.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aMatabeleColonyWithAnEmptyPreyPileStarves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony colony = settled(helper);
        PreyPile pile = colony.part(SavannaParts.PREY_PILE).orElse(null);
        helper.assertTrue(pile != null, "a Matabele colony has no prey pile");
        List<MatabeleEntity> ants = new ArrayList<>();
        java.util.Map<MatabeleEntity, Double> normalSpeed = new java.util.HashMap<>();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    helper.assertTrue(pile.edible() == 0, "a new colony's pile is not empty");
                    // Every worker a few seconds short of starving.
                    ants.addAll(TestIsolation.insectsOf(level, colony, MatabeleEntity.class));
                    helper.assertTrue(ants.size() == 10, ants.size() + " real workers, not 10");
                    for (MatabeleEntity ant : ants) {
                        normalSpeed.put(ant, ant.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
                        // (three days without a meal, a day short of starving)
                        ant.setLastMeal(level.getGameTime() - colony.profile().worker().starveAfterTicks() + 24000);
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    // Three days without a meal: every worker still at its full speed. Then a few seconds short of starving.
                    for (MatabeleEntity ant : ants) {
                        double speed = ant.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                        helper.assertTrue(Math.abs(speed - normalSpeed.get(ant)) < 0.001,
                                "a hungry worker's speed is " + speed + ", not its full " + normalSpeed.get(ant) + " (a hungry Matabele does not slow down)");
                        ant.setLastMeal(level.getGameTime() - colony.profile().worker().starveAfterTicks() + 200);
                    }
                })
                .thenWaitUntil(() -> {
                    long alive = ants.stream().filter(MatabeleEntity::isAlive).count();
                    helper.assertTrue(alive == 0, alive + " workers still alive with nothing to eat");
                    helper.assertTrue(colony.getCount(Caste.WORKER) == 0, colony.getCount(Caste.WORKER) + " workers still counted after all starved");
                })
                .thenSucceed();
    }

    /** A colony of 10, all real, settled in a month-old dead mound in the arena's middle. */
    /**
     * BUGS 349: a worker come home with a termite's head on a leg is cared for in the rooms, by one nestmate at a time.
     * It was held still on its way in (the shaft's foot and the tunnel, where every ant coming home walks), frozen with a
     * route it could not walk (the watch's not-stuck alarm), and every free nestmate within reach set off for it at once
     * (35 in the soak). Here it is set down at the nest's entrance, over the dead mound's shaft, as it comes home: it is
     * never held still outside the rooms or while walking, no more than one nestmate goes to it, and the head comes off.
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aClampedAntHomeIsCaredForInTheRoomsByOneNestmate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.antcolonies.gametest.TestClock.still(helper, 13.0); // (between the raid hours: everyone stays in)
        Colony colony = settled(helper);
        MatabeleEntity[] hurt = new MatabeleEntity[1];
        int[] mostCarers = {0};
        long[] held = {0, 0}; // (ticks held still for care, the tick it was set down)
        String[] heldWrong = {null};
        helper.onEachTick(() -> {
            if (hurt[0] == null || !hurt[0].isAlive() || !hurt[0].clamp().isOn()) {
                return;
            }
            long carers = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                    .filter(ant -> ant.runsGoal(com.antcolonies.entity.goal.ClampCareGoal.class)).count();
            mostCarers[0] = Math.max(mostCarers[0], (int) carers);
            if (hurt[0].clamp().isHeldStill()) {
                held[0]++;
            }
            if (heldWrong[0] == null && hurt[0].clamp().isHeldStill()) {
                BlockPos at = hurt[0].blockPosition();
                if (!hurt[0].getNavigator().isDone()) {
                    heldWrong[0] = "held still with a route at " + helper.relativePos(at);
                } else if (!colony.nest().getAllRoomCells(level).contains(at)) {
                    heldWrong[0] = "held still outside the rooms at " + helper.relativePos(at);
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(colony.nest().getFinishedRoomCenter(level) != null, "the queen's room is not open yet"))
                .thenExecute(() -> {
                    BlockPos door = colony.getCenter(); // (the entrance, over the shaft down to the rooms)
                    helper.assertFalse(colony.nest().getAllRoomCells(level).contains(door), "the entrance is a room cell");
                    MatabeleEntity ant = TestIsolation.insectsOf(level, colony, MatabeleEntity.class).stream()
                            .filter(MatabeleEntity::canLoseLegs).findFirst().orElse(null);
                    helper.assertTrue(ant != null, "no Matabele worker to put a clamped head on");
                    ant.moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, ant.getYRot(), 0.0F);
                    com.antcolonies.entity.AbstractAntEntity holder = SavannaEntities.TERMITE_MAJOR_SOLDIER.get().create(level);
                    holder.moveTo(ant.getX(), ant.getY(), ant.getZ(), 0.0F, 0.0F);
                    level.addFreshEntity(holder);
                    helper.assertTrue(ant.clamp().clampOn(holder), "the soldier could not clamp on");
                    holder.kill();
                    ant.clamp().becomeHead();
                    helper.assertFalse(ant.mayGoOut(), "the worker may go out at 13:00: it would not go in to the rooms");
                    hurt[0] = ant;
                    held[1] = level.getGameTime();
                    helper.assertTrue(ant.clamp().isOn(), "no head on the worker's leg");
                })
                .thenWaitUntil(() -> helper.assertTrue(!hurt[0].isAlive() || !hurt[0].clamp().isOn(),
                        "nobody has taken the termite head off the worker at " + helper.relativePos(hurt[0].blockPosition())
                                + " (goals " + hurt[0].runningGoals() + "; carers at once at most " + mostCarers[0] + ")"))
                .thenExecute(() -> {
                    helper.assertTrue(hurt[0].isAlive() && held[0] > 0, "the head did not come off by a nestmate's care: alive "
                            + hurt[0].isAlive() + ", held still " + held[0] + " ticks, " + (level.getGameTime() - held[1]) + " ticks after it was set down");
                    SavannaMod.LOGGER.info("[care] the head came off {} ticks after the worker was set down at the entrance; held still"
                            + " {} ticks; at most {} nestmate(s) set off for it at once; now at {}", level.getGameTime() - held[1], held[0],
                            mostCarers[0], helper.relativePos(hurt[0].blockPosition()));
                    helper.assertTrue(heldWrong[0] == null, "the worker was " + heldWrong[0]);
                    helper.assertTrue(mostCarers[0] == 1, mostCarers[0] + " nestmates set off to take the head off at once");
                })
                .thenSucceed();
    }

    /**
     * Review R1-1: a Matabele queen beside a player lays. Fed a full meal by hand, she carries an egg; after the
     * incubation time it comes out in her room, a real egg. Before, only a colony living as numbers ever got eggs.
     */
    @GameTest(template = "arena", timeoutTicks = 6400, skyAccess = true)
    public static void aFedMatabeleQueenLaysHerEggWhileAPlayerIsNear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony colony = settled(helper);
        long[] fedAt = {-1};
        helper.onEachTick(() -> {
            if (fedAt[0] < 0) {
                if (!colony.queenCare().isQueenHome(level)) {
                    helper.assertTrue(helper.getTick() < 2400, "the queen never was in her room: her room's middle " + colony.nest().getFinishedRoomCenter(level)
                            + ", she " + (colony.getQueen(level) == null ? "is not loaded" : "stands at " + colony.getQueen(level).position()) + ", nest " + colony.nest().describeSite(level));
                    return;
                }
                int meal = colony.profile().queen().meal();
                for (int piece = 0; piece < meal; piece++) {
                    helper.assertTrue(colony.queenCare().feedQueen(level, false), "the queen refused piece " + (piece + 1) + " of her meal");
                }
                fedAt[0] = helper.getTick();
                return;
            }
            long waited = helper.getTick() - fedAt[0];
            int young = colony.brood().countEggs(level) + colony.brood().countLarvae(level);
            if (colony.queenCare().getEggsLaid() >= 1 && young >= 1) {
                helper.assertTrue(waited >= colony.profile().queen().incubationTicks(), "the egg came out after " + waited + " ticks, before its incubation time");
                helper.succeed();
                return;
            }
            helper.assertTrue(waited < colony.profile().queen().incubationTicks() + 100, "a fed Matabele queen in her room laid no egg near a player ("
                    + colony.queenCare().getEggsLaid() + " laid, " + young + " young in the nest)");
        });
    }

    private static Colony settled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        Colony termites = MatabeleScenes.deadMound(helper, MIDDLE, MIDDLE);
        Colony colony = MatabeleScenes.colony(helper, MIDDLE + 9, MIDDLE, 10);
        return colony;
    }

    /** The prey pile's heaps in the nest's rooms. */
    private static List<BlockPos> heaps(ServerLevel level, Colony colony) {
        List<BlockPos> heaps = new ArrayList<>();
        for (BlockPos pos : colony.nest().getAllRoomCells(level)) {
            if (level.getBlockState(pos).is(SavannaBlocks.PREY_PILE.get())) {
                heaps.add(pos);
            }
        }
        for (BlockPos pos : colony.nest().getQueenRoomCells(level)) {
            if (!heaps.contains(pos) && level.getBlockState(pos).is(SavannaBlocks.PREY_PILE.get())) {
                heaps.add(pos);
            }
        }
        return heaps;
    }
}
