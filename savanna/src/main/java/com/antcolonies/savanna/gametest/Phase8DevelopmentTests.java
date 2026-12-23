package com.antcolonies.savanna.gametest;

import java.util.Comparator;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.LineageBrood;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.registry.ModEntities;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.entity.Entity;

import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase8DevelopmentTests {
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void phase8FutureBroodBodiesStayInert(GameTestHelper h) {
        var level = h.getLevel();
        for (boolean larva : new boolean[]{false, true}) for (boolean hasId : new boolean[]{false, true}) {
            Entity body = larva ? SavannaEntities.TERMITE_NYMPH.get().create(level) : ModEntities.ANT_EGG.get().create(level);
            var raw = body.saveWithoutId(new CompoundTag());
            raw.putString("workerPath", "LINEAGE_FUTURE_BODY");
            if (hasId) raw.putUUID("broodId", UUID.randomUUID());
            raw.putString("colony", "unknown tag form");
            if (larva) raw.putString("fed", "future servings");
            else raw.putInt("hatchAt", 37);
            body.load(raw);
            boolean inert = body instanceof AntEggEntity e ? e.inertLineage()
                    : ((AntLarvaEntity) body).inertLineage() && !((AntLarvaEntity) body).wantsFood();
            h.assertTrue(inert, "standalone young not kept inert");
            var beginning = body.position();
            body.tick();
            h.assertTrue(beginning.equals(body.position()), "inert physical body aged/moved");
            var saved = body.saveWithoutId(new CompoundTag());
            for (String key : new String[]{"workerPath", "broodId", "colony", larva ? "fed" : "hatchAt"}) {
                h.assertTrue(java.util.Objects.equals(raw.get(key), saved.get(key)), "raw physical field changed: " + key);
            }
        }
        var extensible = ModEntities.ANT_EGG.get().create(level);
        var base = extensible.saveWithoutId(new CompoundTag());
        base.putUUID("broodId", UUID.randomUUID());
        base.putUUID("colony", UUID.randomUUID());
        base.putString("workerPath", "LINEAGE_FEMALE_OPEN");
        var opaque = new CompoundTag();
        opaque.putIntArray("next", new int[]{11, 7, 10});
        base.put("phase8BroodFuture", opaque);
        extensible.load(base);
        h.assertTrue(extensible.inertLineage() && opaque.equals(extensible.saveWithoutId(new CompoundTag()).get("phase8BroodFuture")),
                "reserved opaque physical extension was dropped or activated");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8SuccessionRespectsDevelopingCap(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        BlockPos p = colony.brood().pickEggSpot(level, level.getRandom());
        h.assertTrue(p != null, "fixture has no egg cell");
        UUID first = UUID.randomUUID(), other = UUID.randomUUID(), missing = UUID.randomUUID();
        var m1 = colony.brood().spawnEgg(level, p.getX() + .5, p.getY(), p.getZ() + .5);
        var m2 = colony.brood().spawnEgg(level, p.getX() + .5, p.getY(), p.getZ() + .5);
        var f = colony.brood().spawnEgg(level, p.getX() + .5, p.getY(), p.getZ() + .5);
        m1.setCommitment(new Brood.Commitment(first, Brood.WorkerPath.LINEAGE_MALE_REPRODUCTIVE));
        m2.setCommitment(new Brood.Commitment(other, Brood.WorkerPath.LINEAGE_MALE_REPRODUCTIVE));
        var open = new Brood.Commitment(missing, Brood.WorkerPath.LINEAGE_FEMALE_OPEN);
        f.setCommitment(open);
        var view = Phase8Development.candidates(level, colony, LineageBrood.Sex.FEMALE);
        h.assertTrue(view.complete() && view.candidates().stream().anyMatch(x -> x.member().equals(missing)),
                "can't distinguish cap refusal from unknown/ineligible sex");
        h.assertTrue(!Phase8Development.canPreparePair(level, colony, missing, first)
                        && !Phase8Development.prepareCandidate(level, colony, missing, LineageBrood.Sex.FEMALE),
                "succession opened a third developing member");
        h.assertTrue(open.equals(f.commitment()) && m1.isAlive() && m2.isAlive(), "refusal rewrote or retired a candidate");
        m2.discard(); // positive removal, not unload; this frees exactly one slot in the fixture
        h.assertTrue(Phase8Development.canPreparePair(level, colony, missing, first)
                        && Phase8Development.prepareCandidate(level, colony, missing, LineageBrood.Sex.FEMALE),
                "exactly one free developing slot did not permit the needed sex");
        h.assertTrue(f.commitment().id().equals(missing) && f.commitment().path() == Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE
                && m1.commitment().id().equals(first) && m1.commitment().path() == Brood.WorkerPath.LINEAGE_MALE_REPRODUCTIVE,
                "permitted choice rewrote identity");
        h.succeed();
    }

    private static BlockPos clearAdultCell(net.minecraft.server.level.ServerLevel level, Colony colony) {
        // This is an authored test stage, not a shortcut in the physical issuance path.
        var p = colony.getCenter().above(7);
        level.setBlockAndUpdate(p.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(p.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        return p;
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8DevelopmentCompanionPreservesUnread(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        BlockPos p = clearAdultCell(level, colony);
        UUID member = UUID.randomUUID();
        h.assertTrue(p != null && Phase8Development.seedHomeAdultForTests(level, colony, member,
                LineageBrood.Sex.FEMALE, p) != null, "cannot prepare issued retained member");
        var saved = colony.save();
        h.assertTrue(Phase8Development.issuedHomeMembers(level, Colony.load(saved.copy())).containsKey(member),
                "valid home companion failed to restore authoritative identity");
        for (int variant = 0; variant < 7; variant++) {
            var wrong = saved.copy();
            var food = wrong.getCompound("foodCycleTrial");
            var development = food.getCompound("lineageDevelopment");
            switch (variant) {
                case 0 -> wrong.remove("foodCycleTrial");
                case 1 -> food.remove("lineageDevelopment");
                case 2 -> development.putString("futureRecipe", "keep exactly");
                case 3 -> development.getList("home", Tag.TAG_COMPOUND).getCompound(0).putInt("futureOwner", 14);
                case 4 -> food.putString("lineageDevelopmentCompanion", "unknown");
                case 5 -> development.putLong("clock", Long.MAX_VALUE);
                case 6 -> development.putLong("clock", level.getGameTime() + 20);
                default -> throw new IllegalStateException();
            }
            var rows = new ListTag();
            rows.add(wrong.copy());
            var wrapper = new CompoundTag();
            wrapper.put("colonies", rows);
            var manager = ColonyManager.loadForTests(wrapper, level.getGameTime());
            h.assertTrue(manager.inactiveVersion(colony.getId()) && manager.getColony(colony.getId()) == null
                            && manager.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND)
                                    .getCompound(0).equals(wrong),
                    "stripped or activated malformed development variant " + variant);
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8LateHomeBodyNeedsTerminalReceipt(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        BlockPos p = clearAdultCell(level, colony);
        UUID member = UUID.randomUUID();
        var home = Phase8Development.seedHomeAdultForTests(level, colony, member, LineageBrood.Sex.FEMALE, p);
        h.assertTrue(home != null, "cannot prepare original member");
        home.hurt(level.damageSources().generic(), 1000F);
        var terminal = colony.save().getCompound("foodCycleTrial").getCompound("lineageDevelopment")
                .getList("retired", Tag.TAG_COMPOUND);
        h.assertTrue(terminal.size() == 1 && member.equals(terminal.getCompound(0).getUUID("member")),
                "actual death failed to record exact retirement");
        var valid = Colony.load(colony.save());
        h.assertTrue(Phase8Development.issuedHomeMembers(level, valid).isEmpty(), "retired ID became live on reload");
        home.discard();
        h.runAfterDelay(2, () -> {
            var late = SavannaEntities.TERMITE_ALATE.get().create(level);
            late.bind(member, colony.getId(), LineageBrood.Sex.FEMALE);
            late.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5);
            h.assertTrue(level.addFreshEntity(late), "could not simulate late retired body");
            var unknown = SavannaEntities.TERMITE_ALATE.get().create(level);
            unknown.bind(UUID.randomUUID(), colony.getId(), LineageBrood.Sex.FEMALE);
            unknown.moveTo(p.getX() + .6, p.getY(), p.getZ() + .4);
            h.assertTrue(level.addFreshEntity(unknown), "could not simulate unresolved body");
            h.runAfterDelay(4, () -> {
                h.assertTrue(late.isRemoved() && !unknown.isRemoved() && !unknown.wantsFood()
                                && !Phase8Development.ownsBody(level, unknown),
                        "late retirement erased an unresolved body or failed to remove exact retired body");
                unknown.discard();
                h.succeed();
            });
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8CanceledBroodJoinKeepsAuthority(GameTestHelper h) {
        // The restored larva has 29 ticks of prior hunger. A new test world may be younger than that.
        h.runAfterDelay(30, () -> checkBroodCancellation(h));
    }

    private static void checkBroodCancellation(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        var brood = colony.brood();
        BlockPos p = brood.pickEggSpot(level, level.getRandom());
        var carriedId = UUID.randomUUID();
        var eggId = UUID.randomUUID();
        var larvaId = UUID.randomUUID();
        var path = Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE;
        var egg = brood.spawnEgg(level, p.getX() + .5, p.getY(), p.getZ() + .5);
        egg.setCommitment(new Brood.Commitment(carriedId, path));
        egg.setHatchAt(level.getGameTime() + 83);
        var nurse = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class).stream()
                .filter(w -> !w.hasFullMandibles()).findFirst().orElseThrow();
        h.assertTrue(brood.pickUpEgg(level, nurse, egg), "could not prepare protected carrier");
        var femaleEgg = new Brood.Young(true, 62, 0, null, new Brood.Commitment(eggId, path));
        var femaleLarva = new Brood.Young(false, 29, 3, null, new Brood.Commitment(larvaId, path));
        brood.addInsideForTests(femaleEgg);
        brood.addInsideForTests(femaleLarva);
        var before = colony.save().getList("carriedEggs", Tag.TAG_COMPOUND).copy();
        var targets = java.util.Set.of(carriedId, eggId, larvaId);
        var refused = new java.util.HashSet<UUID>();
        java.util.function.Consumer<EntityJoinLevelEvent> veto = event -> {
            if (event.getLevel() != level) return;
            var member = event.getEntity() instanceof AntEggEntity e ? e.commitment()
                    : event.getEntity() instanceof AntLarvaEntity larva ? larva.commitment() : null;
            if (member != null && targets.contains(member.id())) {
                refused.add(member.id());
                event.setCanceled(true);
            }
        };
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, veto);
        try {
            h.assertTrue(!brood.placeEgg(level, p, nurse), "cancelled placement returned success");
            brood.dropEgg(level, nurse);
            brood.comeOutForTests(level);
            h.assertTrue(refused.equals(targets), "fixture failed to intercept every protected form");
            h.assertTrue(nurse.isCarryingEgg() && brood.holdsEgg(nurse.getUUID())
                            && colony.save().getList("carriedEggs", Tag.TAG_COMPOUND).equals(before)
                            && brood.youngInsideForTests().containsAll(java.util.List.of(femaleEgg, femaleLarva)),
                    "join refusal lost an owner, custody, hatch progress or meals");
        } finally {
            bus.unregister(veto);
        }
        h.assertTrue(brood.placeEgg(level, p, nurse) && !nurse.isCarryingEgg() && brood.comeOutForTests(level),
                "positive retry failed after cancel was removed");
        h.assertTrue(brood.getEggs(level).stream().anyMatch(e -> e.commitment() != null && e.commitment().id().equals(carriedId)
                        && e.getHatchAt() == level.getGameTime() + 83)
                        && brood.getEggs(level).stream().anyMatch(e -> e.commitment() != null && e.commitment().id().equals(eggId)
                        && e.getHatchAt() == level.getGameTime() + 62)
                        && brood.getLarvae(level).stream().anyMatch(l -> l.commitment() != null && l.commitment().id().equals(larvaId)
                        && l.getFed() == 3 && l.getLastFed() == level.getGameTime() - 29)
                        && brood.youngInsideForTests().stream().noneMatch(y -> y.equals(femaleEgg) || y.equals(femaleLarva)),
                "successful retry did not transfer identities and original clocks exactly once");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8MalformedBroodStagesRemainUnread(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        var brood = colony.brood();
        var path = Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE;
        var member = UUID.randomUUID();
        brood.addInsideForTests(new Brood.Young(false, 25, 3, null, new Brood.Commitment(member, path)));
        var valid = colony.save();
        h.assertTrue(Colony.load(valid.copy()).brood().youngInsideForTests().stream()
                .anyMatch(y -> y.commitment() != null && y.commitment().id().equals(member)), "valid clock could not round-trip");
        for (int variant = 0; variant < 8; variant++) {
            var wrong = valid.copy();
            var row = wrong.getList("youngInside", Tag.TAG_COMPOUND).getCompound(0);
            switch (variant) {
                case 0 -> row.putByte("egg", (byte) 2);
                case 1 -> row.putLong("fed", 3);
                case 2 -> row.putInt("fed", 9);
                case 3 -> row.putLong("left", Long.MAX_VALUE);
                case 4 -> row.putLong("left", Long.MIN_VALUE + 1);
                case 5 -> row.putBoolean("egg", true); // egg has 3 portions
                case 6 -> row.putString("specialStage", "future");
                case 7 -> {
                    var held = new ListTag();
                    var malformedCarry = new CompoundTag();
                    malformedCarry.putUUID("carrier", UUID.randomUUID());
                    malformedCarry.putUUID("broodId", UUID.randomUUID());
                    malformedCarry.putString("workerPath", path.name());
                    malformedCarry.putInt("left", 20); // numeric value of the wrong type
                    held.add(malformedCarry);
                    wrong.put("carriedEggs", held);
                }
                default -> throw new IllegalStateException();
            }
            var rows = new ListTag();
            rows.add(wrong.copy());
            var wrapper = new CompoundTag();
            wrapper.put("colonies", rows);
            var manager = ColonyManager.loadForTests(wrapper);
            h.assertTrue(manager.inactiveVersion(colony.getId()) && manager.getColony(colony.getId()) == null
                            && manager.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND)
                                    .getCompound(0).equals(wrong),
                    "malformed protected clock or stage did not remain unread, variant=" + variant);
        }
        for (long clock : new long[] {Long.MIN_VALUE + 1, Long.MAX_VALUE, level.getGameTime() + 211}) {
            var larva = SavannaEntities.TERMITE_NYMPH.get().create(level);
            var raw = larva.saveWithoutId(new CompoundTag());
            raw.putUUID("colony", colony.getId());
            raw.putUUID("broodId", UUID.randomUUID());
            raw.putString("workerPath", path.name());
            raw.putInt("fed", 3);
            raw.putLong("lastFed", clock);
            larva.load(raw);
            h.assertTrue((larva.inertLineage() || !larva.lineageClockCompatible(level)) && !larva.wantsFood(),
                    "unsafe absolute clock participates in physical care");
            larva.tick();
            var rewrote = larva.saveWithoutId(new CompoundTag());
            h.assertTrue(rewrote.getLong("lastFed") == clock && rewrote.getInt("fed") == 3,
                    "unsafe absolute clock is flattened or consumed");
        }
        h.succeed();
    }

    /** Injects qualification data only: counts, existing care clocks and a real deposited garden tip. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase8ParentHungerPausesWithFoodInStore(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        colony.away().setNearForTests(true);
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var bed = colony.nest().getFoodStoreCells(level).stream()
                .filter(p -> level.getBlockState(p).isAir()).findFirst().orElseThrow();
        h.assertTrue(colony.food().depositCarried(level, bed, colony.food().harvestedPiece()), "prepared plant layer refused");
        garden.setAgeingSpeedForTests(100000);
        for (int i = 0; i < 10000 && garden.available(level) == 0; i++) garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        h.assertTrue(colony.nurseFood().counted(level) > 0, "fixture does not have edible counted stock");
        var king = colony.part(SavannaParts.KING_CARE).orElseThrow();
        long now = level.getGameTime();
        var minor = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.MINOR.caste();
        var major = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.MAJOR.caste();
        colony.queenCare().setQueenLastFed(now);
        king.setLastFed(now);
        colony.setCount(minor, 1);
        colony.setCount(major, 1);
        for (int workers : new int[]{149, 150, 151}) {
            colony.setCount(Caste.WORKER, workers);
            h.assertTrue(Phase8Development.fedParentsReady(level, colony) == (workers >= 150),
                    "worker threshold failed: " + workers);
        }
        colony.setCount(major, 0);
        h.assertTrue(!Phase8Development.fedParentsReady(level, colony), "missing major incorrectly eligible");
        colony.setCount(major, 1);
        colony.setCount(minor, 0);
        h.assertTrue(!Phase8Development.fedParentsReady(level, colony), "missing minor incorrectly eligible");
        colony.setCount(minor, 1);
        king.setLastFed(Colony.NOT_SET);
        h.assertTrue(!Phase8Development.fedParentsReady(level, colony) && king.getLastFed() == Colony.NOT_SET,
                "counted food bypassed a hungry king or inspector rewrote his clock");
        king.setLastFed(now);
        colony.queenCare().setQueenLastFed(now - colony.profile().worker().mealIntervalTicks());
        h.assertTrue(!Phase8Development.fedParentsReady(level, colony), "counted stock bypassed stale queen care");
        colony.queenCare().setQueenLastFed(now);
        h.assertTrue(Phase8Development.fedParentsReady(level, colony), "recent care still did not qualify");
        h.succeed();
    }

    /**
     * Prepared committed nymph and pre-grown marked garden. The nymph starts unfed;
     * all servings, wing-pad progress and final molt occur through ordinary gameplay.
     * This is a controlled commitment proof, not natural mature recruitment.
     */
    @GameTest(template = "arena", timeoutTicks = 15000, skyAccess = true)
    public static void phase8PaidRetainedAdult(GameTestHelper h) {
        var level = h.getLevel();
        Colony colony = Phase7SoldierDevelopmentTests.prepared(h);
        Phase8Trial.enable(colony, colony.getKing(level).getUUID());
        colony.setHungerOn(true);
        var queen = colony.getQueen(level);
        queen.setNoAi(true);
        queen.setNoGravity(true);
        var perch = colony.getCenter().above(8);
        queen.moveTo(perch.getX() + .5, perch.getY(), perch.getZ() + .5, queen.getYRot(), 0);
        colony.getKing(level).setNoAi(true);
        var workers = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class);
        var nurse = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.NURSE)).findFirst().orElseThrow();
        workers.forEach(w -> w.setNoAi(w != nurse));
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        level.removeBlock(garden.getCombs(level).getFirst(), false);
        colony.food().used(1);
        var beds = colony.nest().getFoodStoreCells(level).stream().filter(p -> level.getBlockState(p).isAir()).limit(11).toList();
        h.assertTrue(beds.size() == 11, "not enough prepared garden beds");
        for (var bed : beds) for (int i = 0; i < 3; i++)
            h.assertTrue(colony.food().depositCarried(level, bed, colony.food().harvestedPiece()), "prepared harvest refused");
        colony.random().setSeed(20261215L);
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        for (int n = 0; n < 10000 && garden.available(level) < 33; n++) garden.grow(level);
        h.assertTrue(garden.harvestTips() == 33 && garden.available(level) == 33, "no marked garden");
        var p = colony.nest().getNurseryCells(level).stream().filter(cell -> Brood.restingHeight(level, cell) >= 0)
                .min(Comparator.comparingDouble(cell -> cell.distSqr(nurse.blockPosition())))
                .orElseGet(() -> colony.brood().pickEggSpot(level, level.getRandom()));
        var egg = colony.brood().spawnEgg(level, p.getX() + .5, p.getY() + Brood.restingHeight(level, p), p.getZ() + .5);
        var id = UUID.randomUUID();
        egg.setCommitment(new Brood.Commitment(id, Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE));
        h.assertTrue(colony.brood().hatchEgg(level, egg), "prepared tracked egg could not hatch");
        var young = colony.brood().getLarvae(level).stream().filter(l -> l.commitment() != null && id.equals(l.commitment().id()))
                .findFirst().orElseThrow();
        int workerCount = colony.getCount(Caste.WORKER);
        var care = FoodCycle.nutrition(colony);
        h.onEachTick(new Runnable() {
            int seen;
            long lastMeal = -1;
            boolean padded;
            long matureAt = -1;
            @Override public void run() {
                if (young.isAlive() && young.getFed() > seen) {
                    h.assertTrue(young.getFed() == ++seen, "skipped a physical serving");
                    h.assertTrue(id.equals(care.firstBrood()) && care.harvestedBroodMeals() >= seen, "missing native marked receipt");
                    if (seen >= LineageBrood.WING_PAD_MEALS) padded |= young.reproductiveWingPads();
                    lastMeal = young.getLastFed();
                    SavannaMod.LOGGER.info("[p8-paid-brood] t={} member={} nurse={} fed={} wingPads={}",
                            h.getTick(), id, nurse.getUUID(), seen, young.reproductiveWingPads());
                }
                var adult = Phase8Development.loadedHomeAdult(level, colony, id, LineageBrood.Sex.FEMALE);
                if (adult == null) {
                    h.assertTrue(matureAt == -1, "tracked adult disappeared");
                    return;
                }
                h.assertTrue(padded && seen == LineageBrood.MEAL && level.getGameTime() - lastMeal >= Brood.HARDEN_TICKS,
                        "matured without all actual meals and hardening");
                h.assertTrue(!young.isAlive() && colony.getCount(Caste.WORKER) == workerCount, "birth double-counted");
                if (matureAt < 0) {
                    matureAt = h.getTick();
                    SavannaMod.LOGGER.info("[p8-paid-brood] retained t={} firstUUID={} natal={}", matureAt, adult.getUUID(), adult.natal());
                }
                if (h.getTick() - matureAt >= 100) h.succeed();
            }
        });
    }
}
