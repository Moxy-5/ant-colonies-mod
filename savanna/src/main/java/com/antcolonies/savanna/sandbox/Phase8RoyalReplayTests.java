package com.antcolonies.savanna.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase8RoyalReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P8_ROYAL");
    private static final boolean QUEEN_FIRST = "queen".equals(System.getenv("TERMITE_P8_FIRST_LOSS"));
    private static final Path NOTE = Path.of("p8-royal-trace.txt");
    private static final long PID = ProcessHandle.current().pid();
    private static final UUID BOOT = UUID.randomUUID();
    private static List<String> prior;
    private static long savedWorldTick;

    @GameTest(template = "arena", batch = "p8_prepared_households", skyAccess = true, timeoutTicks = 220)
    public static void phase8PreparedHouseholdsDoNotOverlapOrResetForeign(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var session = TermiteSandboxSession.get(level);
        var manager = ColonyManager.get(level);
        var foreignAt = Phase8Arena.max(origin).east(2).below(18);
        UUID foreign = UUID.randomUUID();
        manager.createTrial(SavannaSpecies.MACROTERMES, foreign, UUID.randomUUID(), foreignAt, SavannaParts.TERMITE_TRIAL);
        try {
            refused(h, () -> session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_PAIR));
            h.assertTrue(session.scene() == null && level.isEmptyBlock(Phase8Arena.observation(origin).below()),
                    "An adjacent foreign nest footprint did not block creation before writes");
        } finally {
            manager.removeColony(foreign);
        }
        var scene = session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_PAIR);
        var left = session.lineageColony(level, false);
        var right = session.lineageColony(level, true);
        h.assertTrue(left != null && right != null && left != right && left.getQueen(level) != null
                && left.getKing(level) != null && right.getQueen(level) != null && right.getKing(level) != null,
                "Two actual pairs must bind to their own registered owners");
        // Keep exact UUID/class/owner but load a future stamp on each incumbent. The explicit
        // command must defer without inflicting damage or announcing a successful stimulus.
        var beforeStampTest = left.royalLineage().orElseThrow();
        for (var role : RoyalLineage.Role.values()) {
            var exact = role == RoyalLineage.Role.QUEEN ? left.getQueen(level) : left.getKing(level);
            var savedBody = new CompoundTag();
            exact.addAdditionalSaveData(savedBody);
            var future = savedBody.copy();
            future.getCompound(Phase8Trial.ROYAL_BODY_KEY).putInt("format", 999);
            exact.readAdditionalSaveData(future);
            var beforeHealth = exact.getHealth();
            h.assertTrue(level.getEntity(exact.getUUID()) == exact && left.getId().equals(exact.getColonyId())
                    && (role == RoyalLineage.Role.QUEEN ? left.getQueen(level) == null : left.getKing(level) == null),
                    "Malformed stamp must hold an otherwise identical registered body inert");
            refused(h, () -> session.challengeRoyalLoss(level, false, role));
            h.assertTrue(exact.isAlive() && exact.getHealth() == beforeHealth
                    && beforeStampTest.equals(left.royalLineage().orElseThrow()), "A held incumbent was damaged without authority");
            exact.readAdditionalSaveData(savedBody);
        }
        var save = session.save(new CompoundTag(), level.registryAccess());
        var status = session.status(level);
        var loaded = TermiteSandboxSession.load(save, level.registryAccess());
        h.assertTrue(loaded.scene().equals(scene) && loaded.lineageColony(level, true) == right
                && status.contains("departures disabled") && save.equals(session.save(new CompoundTag(), level.registryAccess())),
                "Observation changed state or the second owner failed to bind after decoding");
        // Exact recorded alates on one owner are removable, including a loaded body outside arena bounds.
        session.prepareRetainedPair(level, true);
        var ownBodies = Phase8Development.homeFeedingBodies(level, right);
        h.assertTrue(ownBodies.size() == 2, "The control did not place exactly two real retained bodies");
        var issued = ownBodies.getFirst();
        var sameNatalNotOwned = lateBody(level, UUID.randomUUID(), right.getId(), issued.sex());
        var marker = origin.south(2);
        sameNatalNotOwned.setPos(marker.getX() + .5, marker.getY(), marker.getZ() + .5);
        h.assertTrue(level.addFreshEntity(sameNatalNotOwned), "Could not place unrelated same-natal visitor");
        refused(h, () -> session.clearForReset(level));
        h.assertTrue(sameNatalNotOwned.isAlive() && session.scene() == scene,
                "A natal-only visitor was mistaken for an exact owned retained body");
        // Move outside vertically in the same X/Z chunks: registration and town membership stay real.
        // The other exact member is explicitly untracked using the normal unload removal reason;
        // this is a delayed-join fence control, not a claimed natural chunk-unload run.
        double above = scene.max().getY() + 2.5;
        sameNatalNotOwned.setPos(sameNatalNotOwned.getX(), above + 1, sameNatalNotOwned.getZ());
        issued.setPos(issued.getX(), above, issued.getZ());
        var absent = ownBodies.getLast();
        absent.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(!scene.bounds().intersects(issued.getBoundingBox()) && level.getEntity(issued.getUUID()) == issued
                && Phase8Development.ownsBody(level, issued) && level.getEntity(sameNatalNotOwned.getUUID()) == sameNatalNotOwned,
                "The outside control left actual tracking or was not an exact registered body");
        h.assertTrue(level.getEntity(absent.getUUID()) == null
                && Phase8Development.issuedHomeMembers(level, right).containsKey(absent.getUUID()),
                "The simulated unload must leave an absent body with a positive authoritative home record");
        level.setBlock(marker, Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
        refused(h, () -> session.clearForReset(level));
        h.assertTrue(level.getBlockState(marker).is(Blocks.EMERALD_BLOCK) && manager.getColony(right.getId()) == right,
                "Reset modified an unrelated block or another household");
        level.setBlock(marker, Blocks.AIR.defaultBlockState(), 3);
        session.clearForReset(level);
        h.assertTrue(manager.getColony(left.getId()) == null && manager.getColony(right.getId()) == null
                && session.isRetired(left.getId()) && session.isRetired(right.getId()), "Reset did not retire the exact owners");
        h.assertTrue(issued.isRemoved() && level.getEntity(issued.getUUID()) == null,
                "Reset left the exact outside but registered retained body behind");
        h.assertTrue(sameNatalNotOwned.isAlive() && level.getEntity(sameNatalNotOwned.getUUID()) == sameNatalNotOwned,
                "Reset removed an unrelated outside body merely because it had the same natal colony");
        sameNatalNotOwned.discard();
        var after = session.save(new CompoundTag(), level.registryAccess());
        var reloaded = TermiteSandboxSession.load(after, level.registryAccess());
        var exactLate = lateBody(level, issued.getUUID(), right.getId(), issued.sex());
        var wrongSex = issued.sex() == LineageBrood.Sex.FEMALE ? LineageBrood.Sex.MALE : LineageBrood.Sex.FEMALE;
        h.assertTrue(reloaded.rejectsRetiredEntity(exactLate)
                && reloaded.rejectsRetiredEntity(lateBody(level, absent.getUUID(), right.getId(), absent.sex()))
                && !reloaded.rejectsRetiredEntity(lateBody(level, issued.getUUID(), right.getId(), wrongSex))
                && !reloaded.rejectsRetiredEntity(lateBody(level, UUID.randomUUID(), right.getId(), issued.sex())),
                "Delayed join fence did not require exact issued member, natal owner and sex");
        SavannaMod.LOGGER.info("[p8-arena-reset] registered outside body {} removed; exact absent member {} fenced on decoded join; different member/sex preserved",
                issued.getUUID(), absent.getUUID());
        var unknown = after.copy();
        unknown.putString("futureRetirement", "must preserve this record");
        var inert = TermiteSandboxSession.load(unknown, level.registryAccess());
        h.assertTrue(!inert.rejectsRetiredEntity(exactLate)
                && unknown.equals(inert.save(new CompoundTag(), level.registryAccess())), "Future reset record was not quarantined");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "p8_prepared_succession", skyAccess = true, timeoutTicks = 800)
    public static void phase8PreparedRetainedPairRestoresSameHome(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        var colony = session.lineageColony(level, false);
        h.assertTrue(colony != null, "Missing controlled prepared home");
        var original = colony.royalLineage().orElseThrow();
        h.assertTrue(session.prepareRetainedPair(level, false).contains("Controlled route"), "No actual adult pair prepared");
        refused(h, () -> session.prepareRetainedPair(level, false));
        // These are explicit loss stimuli, not proof of natural mortality or paid adult development.
        session.challengeRoyalLoss(level, false, RoyalLineage.Role.QUEEN);
        session.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
        var exactCourt = colony.nest().getHomeChamber(level);
        h.assertTrue(exactCourt != null, "Missing the exact court before staged-promotion callback");
        var attacked = new Entity[1];
        var registered = new Entity[1];
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> interrupt = event -> {
                    if (event.getLevel() != level || attacked[0] != null
                            || !exactCourt.room().contains(event.getEntity().blockPosition())) return;
                    if (event.getEntity().getType() == SavannaEntities.TERMITE_QUEEN.get()) {
                        registered[0] = event.getEntity();
                    } else if (event.getEntity().getType() == SavannaEntities.TERMITE_KING.get()
                            && registered[0] != null && level.getEntity(registered[0].getUUID()) == registered[0]) {
                        var queen = registered[0];
                        h.assertTrue(queen.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !queen.isAlive(),
                                "Controlled join did not actually kill the unowned staged queen");
                        attacked[0] = queen;
                    }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(interrupt);
        h.onEachTick(() -> {
            var live = session.lineageColony(level, false);
            h.assertTrue(live == colony && live.getId().equals(scene.colonyId()), "A successor was detached from its home");
            var after = live.royalLineage().orElseThrow();
            if (after.generation() == original.generation()) return;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(interrupt);
            var a = after.attempt();
            h.assertTrue(attacked[0] != null && !attacked[0].getUUID().equals(after.queen())
                    && live.getQueen(level) != null && live.getQueen(level).isAlive(),
                    "Killed staged queen was promoted or the controlled callback was not observed");
            h.assertTrue(after.generation() == original.generation() + 1 && after.hasLivingPair()
                    && !after.queen().equals(original.queen()) && !after.king().equals(original.king())
                    && a != null && a.status().name().equals("RESTORED") && a.female() != null && a.male() != null
                    && live.getQueen(level) != null && live.getKing(level) != null
                    && live.getCount(com.antcolonies.colony.Caste.WORKER) > 0, "The two prepared adults did not become one real bound replacement pair");
            SavannaMod.LOGGER.info("[p8-royal-controlled] test=prepared-retained colony={} oldQueen={} oldKing={} queen={} king={} attempt={} tick={}",
                    live.getId(), original.queen(), original.king(), after.queen(), after.king(), attemptSignature(after), level.getGameTime());
            h.succeed();
        });
    }

    @SubscribeEvent
    public static void restoreSavedWorldTick(ServerStartedEvent event) throws IOException {
        boolean successResume = "success-raising".equals(STAGE) || "success-settle".equals(STAGE) || "success-again".equals(STAGE);
        if (!successResume && !("attempt".equals(STAGE) || "again".equals(STAGE))) return;
        var s = event.getServer();
        if (!(s instanceof GameTestServer)
                || !s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Phase 8 replay requires its disposable GameTest world.");
        prior = Files.readAllLines(NOTE);
        if (prior.size() != (successResume ? 15 : 11) || BOOT.toString().equals(prior.get(10)))
            throw new IllegalStateException("Phase 8 replay metadata or process boundary is invalid.");
        // The runner placed an untouched copy of the previous world checkpoint's own level.dat here.
        // GameTest may reinitialize its clock when opening a shard. Restore only the actual saved Time;
        // owner, royal, fertility and brood identity always come from their original game records.
        savedWorldTick = worldTick(Path.of("p8-previous-level.dat"));
        if (savedWorldTick != Long.parseLong(prior.get(1)))
            throw new IllegalStateException("Trace and actual world checkpoint time disagree.");
        long boot = s.getWorldData().overworldData().getGameTime();
        if (boot != savedWorldTick) s.getWorldData().overworldData().setGameTime(savedWorldTick);
        SavannaMod.LOGGER.info("[p8-royal] fresh pid={} boot={} oldPid={} oldBoot={} stage={} savedWorldTick={} bootTick={}",
                PID, BOOT, prior.getFirst(), prior.get(10), STAGE, savedWorldTick, boot);
    }

    @GameTest(template = "arena", batch = "p8_royal_replay", skyAccess = true, timeoutTicks = 2200)
    public static void phase8RoyalLineageAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        if ("loss".equals(STAGE)) {
            var origin = h.absolutePos(new BlockPos(32, 30, 24));
            session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE);
            var c = session.lineageColony(level, false);
            h.assertTrue(c != null, "No owned game trial");
            // A prepared, genuinely unfed reproductive larva (not a prepared royal or an invented meal).
            // Keeping one already-committed sex makes this a decline/no-reroll lane, not open-young selection proof.
            var nursery = c.nest().getHomeChamber(level).room().getFirst();
            var young = c.brood().spawnLarva(level, nursery.getX() + .5, nursery.getY(), nursery.getZ() + .5);
            UUID youngId = UUID.randomUUID();
            young.setCommitment(new Brood.Commitment(youngId, Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE));
            young.setMeal(LineageBrood.MEAL);
            session.challengeRoyalLoss(level, false, QUEEN_FIRST ? RoyalLineage.Role.QUEEN : RoyalLineage.Role.KING);
            h.runAfterDelay(5, () -> {
                var royal = c.royalLineage().orElseThrow();
                h.assertTrue(QUEEN_FIRST ? royal.queenDiedAt() >= 0 && royal.kingDiedAt() < 0 && !royal.canLayViable(level.getGameTime())
                        : royal.kingDiedAt() >= 0 && royal.queenDiedAt() < 0 && royal.fertilityEndsAt() > level.getGameTime(),
                        "The exact first loss did not reach the real incumbent journal");
                checkpoint(h, c, youngId);
            });
            return;
        }
        if (prior == null || !("attempt".equals(STAGE) || "again".equals(STAGE))) {
            h.fail("Use the Phase 8 three-process fixture runner.");
            return;
        }
        var c = session.lineageColony(level, false);
        var youngId = UUID.fromString(prior.get(8));
        h.assertTrue(c != null && c.getId().toString().equals(prior.get(2))
                && level.getGameTime() >= savedWorldTick, "Did not reopen the same 8A owner and clock");
        var royal = c.royalLineage().orElseThrow();
        h.assertTrue(royal.queen().toString().equals(prior.get(3)) && royal.king().toString().equals(prior.get(4))
                && royal.generation() == Long.parseLong(prior.get(5))
                && royal.fertilityEndsAt() == Long.parseLong(prior.get(6)), "A restart changed incumbents or the absolute deadline");
        if ("attempt".equals(STAGE)) {
            h.runAtTickTime(12, () -> {
                h.assertTrue(QUEEN_FIRST ? c.getKing(level) != null : c.getQueen(level) != null,
                        "The same surviving incumbent did not load");
                observedYoung(h, c, youngId);
                session.challengeRoyalLoss(level, false, QUEEN_FIRST ? RoyalLineage.Role.KING : RoyalLineage.Role.QUEEN);
            });
            h.runAtTickTime(65, () -> {
                var after = c.royalLineage().orElseThrow();
                h.assertTrue(after.bothLost() && after.attempt() != null
                        && after.attempt().generation() == after.generation()
                        && after.attempt().status() == RoyalLineage.Status.FAILED
                        && after.attempt().female() == null && after.attempt().male() == null,
                        "Second loss with a single eligible sex must fail one attempt without reserving either role");
                checkpoint(h, c, youngId);
            });
            return;
        }
        h.assertTrue(attemptSignature(royal).equals(prior.get(9)), "Reload changed the attempt key, deadline or identities");
        h.runAtTickTime(125, () -> {
            var after = c.royalLineage().orElseThrow();
            h.assertTrue(after.bothLost() && after.generation() == royal.generation()
                    && after.fertilityEndsAt() == royal.fertilityEndsAt() && level.getGameTime() > savedWorldTick + 100
                    && after.attempt() != null && after.attempt().status() == RoyalLineage.Status.FAILED
                    && attemptSignature(after).equals(prior.get(9)), "Replay renewed a lost household or rerolled the terminal attempt");
            log(level, c, observedYoung(h, c, youngId));
            h.succeed();
        });
    }

    /**
     * Controlled physical success lane, separate from the single-sex decline replay.
     * A single real prepared home adult is held with the saved NoAI flag while the native attempt starts,
     * then allowed to walk into the real chamber after reboot. No commit or royal body is synthesized here.
     */
    @GameTest(template = "arena", batch = "p8_royal_success_replay", skyAccess = true, timeoutTicks = 2200)
    public static void phase8RestoredPairAcrossRestart(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        if ("success-loss".equals(STAGE)) {
            session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
            var c = session.lineageColony(level, false);
            h.assertTrue(c != null, "Controlled household did not register");
            session.prepareRetainedPair(level, false);
            var roster = Phase8Development.issuedHomeMembers(level, c);
            h.assertTrue(roster != null && roster.size() == 2, "The controlled pair is not in the authoritative roster");
            UUID female = memberOf(roster, LineageBrood.Sex.FEMALE), male = memberOf(roster, LineageBrood.Sex.MALE);
            var workers = level.getEntitiesOfClass(TermiteWorkerEntity.class, c.nestArea(),
                    w -> w.isAlive() && c.getId().equals(w.getColonyId()));
            h.assertTrue(!workers.isEmpty(), "No exact previous worker to track");
            UUID worker = workers.getFirst().getUUID();
            session.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
            h.runAfterDelay(5, () -> {
                var royal = c.royalLineage().orElseThrow();
                h.assertTrue(royal.kingDiedAt() >= 0 && royal.queenDiedAt() < 0
                        && royal.fertilityEndsAt() > level.getGameTime() && royal.attempt() == null,
                        "Native first loss did not leave one exact incumbent and deadline");
                var retained = requireRetained(h, c, female, male);
                saveSuccess(h, c, female, male, retained.blockPosition(), worker);
            });
            return;
        }
        if (prior == null || !("success-raising".equals(STAGE) || "success-settle".equals(STAGE) || "success-again".equals(STAGE))) {
            h.fail("Use the exact success branch of the Phase 8 process runner.");
            return;
        }
        var c = session.lineageColony(level, false);
        h.assertTrue(c != null && c.getId().toString().equals(prior.get(2)) && level.getGameTime() >= savedWorldTick,
                "Different colony or backwards time after reentry");
        UUID female = UUID.fromString(prior.get(8)), male = UUID.fromString(prior.get(11)), worker = UUID.fromString(prior.get(13));
        BlockPos hold = BlockPos.of(Long.parseLong(prior.get(12)));
        Runnable releaseTickets = keepOnlyReplayHomeTicking(h, c);
        var initial = c.royalLineage().orElseThrow();
        h.assertTrue(initial.queen().toString().equals(prior.get(3)) && initial.king().toString().equals(prior.get(4))
                && initial.generation() == Long.parseLong(prior.get(5))
                && initial.fertilityEndsAt() == Long.parseLong(prior.get(6))
                && attemptSignature(initial).equals(prior.get(9)), "The actual journal changed at restart");

        if ("success-raising".equals(STAGE)) {
            h.runAtTickTime(12, () -> {
                var retained = requireRetained(h, c, female, male);
                checkWorker(h, c, worker);
                var home = c.nest().getHomeChamber(level);
                h.assertTrue(home != null, "No actual finished royal room");
                var room = home.center();
                var at = home.wayIn().stream().filter(p -> p.getY() == room.getY()
                        && (Math.abs(p.getX() - room.getX()) > 2 || Math.abs(p.getZ() - room.getZ()) > 2)
                        && level.isEmptyBlock(p) && level.getBlockState(p.below()).isSolidRender(level, p.below()))
                        .min(java.util.Comparator.comparingDouble(p -> p.distSqr(room))).orElse(null);
                h.assertTrue(at != null, "No safe native hall hold just outside the finished royal room");
                // Hold exactly the observed male on the connected hall floor; never move him after release.
                retained.setNoAi(true);
                retained.getNavigation().stop();
                retained.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
                session.challengeRoyalLoss(level, false, RoyalLineage.Role.QUEEN);
            });
            h.onEachTick(() -> {
                var pair = c.royalLineage().orElseThrow();
                if (pair.attempt() == null || pair.attempt().status() != RoyalLineage.Status.RAISING) return;
                var maleBody = requireRetained(h, c, female, male);
                h.assertTrue(pair.bothLost() && pair.attempt().female().equals(female) && pair.attempt().male().equals(male)
                        && maleBody.isNoAi() && c.nest().getHomeChamber(level).wayIn().contains(maleBody.blockPosition()),
                        "Second loss did not reserve the exact two real held/available adults");
                logNavigation(level, c, maleBody);
                releaseTickets.run();
                saveSuccess(h, c, female, male, maleBody.blockPosition(), worker);
            });
            return;
        }

        if ("success-settle".equals(STAGE)) {
            h.assertTrue(initial.attempt() != null && initial.attempt().status() == RoyalLineage.Status.RAISING,
                    "Expected native pending attempt on the saved world");
            h.runAtTickTime(12, () -> {
                var retained = requireRetained(h, c, female, male);
                checkWorker(h, c, worker);
                h.assertTrue(retained.isNoAi() && retained.blockPosition().equals(hold), "Held body lost its actual saved position or flag");
                retained.getNavigation().stop();
                retained.setNoAi(false);
                logNavigation(level, c, retained);
                SavannaMod.LOGGER.info("[p8-royal] controlled release boot={} owner={} male={} at={} tick={}",
                        BOOT, c.getId(), male, retained.blockPosition(), level.getGameTime());
            });
            h.onEachTick(() -> {
                var after = c.royalLineage().orElseThrow();
                if (after.generation() == initial.generation()) {
                    if (h.getTick() > 12 && h.getTick() % 100 == 0
                            && level.getEntity(male) instanceof TermiteAlateEntity body) logNavigation(level, c, body);
                    return;
                }
                requireRestored(h, c, female, male, worker);
                var court = c.nest().getHomeChamber(level);
                var queenAt = c.getQueen(level).blockPosition();
                var kingAt = c.getKing(level).blockPosition();
                h.assertTrue(court != null && court.room().contains(queenAt) && court.room().contains(kingAt),
                        "Promotion occurred before both replacement bodies physically reached the actual chamber");
                SavannaMod.LOGGER.info("[p8-royal] court settlement owner={} queenAt={} kingAt={} court={}",
                        c.getId(), queenAt, kingAt, court.center());
                releaseTickets.run();
                saveSuccess(h, c, female, male, hold, worker);
            });
            return;
        }

        h.runAtTickTime(12, () -> requireRestored(h, c, female, male, worker));
        h.runAtTickTime(125, () -> {
            requireRestored(h, c, female, male, worker);
            var current = c.royalLineage().orElseThrow();
            h.assertTrue(current.queen().equals(initial.queen()) && current.king().equals(initial.king())
                    && attemptSignature(current).equals(prior.get(9)) && level.getGameTime() > savedWorldTick + 100,
                    "The same promoted pair and completed attempt must not replay");
            logSuccess(level, c, female, male, hold, worker);
            releaseTickets.run();
            h.succeed();
        });
    }

    // GameTest chooses a new arena position on restart. Keep just the actual prior household's
    // original chunks ticking in this controlled fixture, then remove only the tickets we added.
    private static Runnable keepOnlyReplayHomeTicking(GameTestHelper h, Colony c) {
        var level = h.getLevel();
        var center = c.getCenter();
        var added = new java.util.ArrayList<ChunkPos>();
        for (int cx = (center.getX() - 11) >> 4; cx <= (center.getX() + 11) >> 4; cx++)
            for (int cz = (center.getZ() - 11) >> 4; cz <= (center.getZ() + 11) >> 4; cz++)
                if (level.setChunkForced(cx, cz, true)) added.add(new ChunkPos(cx, cz));
        Runnable clear = () -> {
            added.forEach(p -> level.setChunkForced(p.x, p.z, false));
            added.clear();
        };
        h.runAtTickTime(2090, clear);
        return clear;
    }

    private static void logNavigation(ServerLevel level, Colony c, TermiteAlateEntity body) {
        var path = body.getNavigation().getPath();
        SavannaMod.LOGGER.info("[p8-royal] controlled nav stage={} tick={} at={} home={} bodyTicking={} homeTicking={} here={} path={} pathReaches={} noAi={}",
                STAGE, level.getGameTime(), body.blockPosition(), c.nest().getFinishedRoomCenter(level),
                level.isPositionEntityTicking(body.blockPosition()), level.isPositionEntityTicking(c.getCenter()),
                c.away().isHere(level), path == null ? "none" : path.getTarget(), path != null && path.canReach(), body.isNoAi());
    }

    private static UUID memberOf(java.util.Map<UUID, LineageBrood.Sex> roster, LineageBrood.Sex sex) {
        return roster.entrySet().stream().filter(e -> e.getValue() == sex).map(java.util.Map.Entry::getKey).findFirst().orElseThrow();
    }

    private static TermiteAlateEntity requireRetained(GameTestHelper h, Colony c, UUID female, UUID male) {
        var level = h.getLevel();
        var f = Phase8Development.loadedHomeAdult(level, c, female, LineageBrood.Sex.FEMALE);
        var m = Phase8Development.loadedHomeAdult(level, c, male, LineageBrood.Sex.MALE);
        h.assertTrue(f != null && m != null && f != m, "Both exact retained adults must exist in home roster and as real bodies");
        return m;
    }

    private static void checkWorker(GameTestHelper h, Colony c, UUID worker) {
        h.assertTrue(h.getLevel().getEntity(worker) instanceof TermiteWorkerEntity body && body.isAlive()
                && c.getId().equals(body.getColonyId())
                && c.getCount(com.antcolonies.colony.Caste.WORKER) == Long.parseLong(prior.get(14)),
                "The previous physical worker or original worker count was lost");
    }

    private static void requireRestored(GameTestHelper h, Colony c, UUID female, UUID male, UUID worker) {
        var level = h.getLevel();
        var royal = c.royalLineage().orElseThrow();
        var issued = Phase8Development.issuedHomeMembers(level, c);
        h.assertTrue(royal.generation() == 2 && royal.hasLivingPair() && royal.queenMember().equals(female)
                && royal.kingMember().equals(male) && royal.attempt() != null && royal.attempt().status() == RoyalLineage.Status.RESTORED
                && c.getQueen(level) != null && c.getQueen(level).getUUID().equals(royal.queen())
                && c.getKing(level) != null && c.getKing(level).getUUID().equals(royal.king())
                && !royal.queen().equals(female) && !royal.king().equals(male)
                && issued != null && !issued.containsKey(female) && !issued.containsKey(male)
                && level.getEntity(female) == null && level.getEntity(male) == null,
                "A staged member or old body survived promotion, or the exact new royal bodies failed to bind");
        checkWorker(h, c, worker);
    }

    private static void saveSuccess(GameTestHelper h, Colony c, UUID female, UUID male, BlockPos hold, UUID worker) {
        try {
            Path snapshot = snapshot(h.getLevel());
            var level = h.getLevel();
            var royal = c.royalLineage().orElseThrow();
            long tick = worldTick(snapshot.resolve("level.dat"));
            if (tick != level.getGameTime()) throw new IllegalStateException("Actual world tick not saved.");
            Files.write(snapshot.resolve(NOTE), List.of(Long.toString(PID), Long.toString(tick), c.getId().toString(),
                    royal.queen().toString(), royal.king().toString(), Long.toString(royal.generation()),
                    Long.toString(royal.fertilityEndsAt()), Long.toString(royal.clockAt()), female.toString(),
                    attemptSignature(royal), BOOT.toString(), male.toString(), Long.toString(hold.asLong()),
                    worker.toString(), Integer.toString(c.getCount(com.antcolonies.colony.Caste.WORKER))));
            logSuccess(level, c, female, male, hold, worker);
            h.succeed();
        } catch (IOException e) {
            h.fail("Phase 8 success checkpoint failed: " + e.getMessage());
        }
    }

    private static void logSuccess(ServerLevel level, Colony c, UUID female, UUID male, BlockPos hold, UUID worker) {
        var royal = c.royalLineage().orElseThrow();
        SavannaMod.LOGGER.info("[p8-royal] controlled success stage={} pid={} boot={} tick={} owner={} generation={} queen={} king={} female={} male={} hold={} worker={} attempt={}",
                STAGE, PID, BOOT, level.getGameTime(), c.getId(), royal.generation(), royal.queen(), royal.king(),
                female, male, hold, worker, attemptSignature(royal));
    }

    private static Path snapshot(ServerLevel level) throws IOException {
        var s = level.getServer();
        Path world = s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path snapshot = Path.of("checkpoint").toAbsolutePath();
        if (!(s instanceof GameTestServer) || !world.equals(snapshot.resolveSibling("world")))
            throw new IllegalStateException("Expected a new disposable GameTest shard.");
        ColonyManager.get(level).markChanged();
        s.saveEverything(true, true, true);
        Files.createDirectory(snapshot);
        try (var paths = Files.walk(world)) {
            for (var src : paths.toList()) {
                if (src.equals(world) || src.getFileName().toString().equals("session.lock") || Files.isSymbolicLink(src)) continue;
                Files.copy(src, snapshot.resolve(world.relativize(src)));
            }
        }
        return snapshot;
    }

    private static void checkpoint(GameTestHelper h, Colony c, UUID young) {
        try {
            var level = h.getLevel();
            var actualYoung = observedYoung(h, c, young);
            Path snapshot = snapshot(level);
            var royal = c.royalLineage().orElseThrow();
            long actualWorldTick = worldTick(snapshot.resolve("level.dat"));
            if (actualWorldTick != level.getGameTime()) throw new IllegalStateException("Actual world tick not saved.");
            Files.write(snapshot.resolve(NOTE), List.of(Long.toString(PID), Long.toString(actualWorldTick),
                    c.getId().toString(), royal.queen().toString(), royal.king().toString(), Long.toString(royal.generation()),
                    Long.toString(royal.fertilityEndsAt()), Long.toString(royal.clockAt()), actualYoung.toString(), attemptSignature(royal), BOOT.toString()));
            log(level, c, actualYoung);
            h.succeed();
        } catch (IOException e) {
            h.fail("Phase 8 native checkpoint could not be written: " + e.getMessage());
        }
    }

    private static long worldTick(Path levelDat) throws IOException {
        var data = NbtIo.readCompressed(levelDat, NbtAccounter.unlimitedHeap()).getCompound("Data");
        if (!data.contains("Time", net.minecraft.nbt.Tag.TAG_LONG))
            throw new IllegalStateException("Saved level has no actual world Time.");
        return data.getLong("Time");
    }

    private static String attemptSignature(RoyalLineage royal) {
        var a = royal.attempt();
        return a == null ? "none" : a.generation() + ":" + a.startedAt() + ":" + a.dueAt() + ":" + a.female()
                + ":" + a.male() + ":" + a.status() + ":" + a.resolvedAt();
    }

    private static UUID observedYoung(GameTestHelper h, Colony c, UUID expected) {
        var located = c.brood().lineageYoung(h.getLevel()).stream().filter(
                y -> y.commitment().id().equals(expected) && LineageBrood.isReproductive(y.commitment())
                        && LineageBrood.sex(y.commitment()) == LineageBrood.Sex.FEMALE).toList();
        h.assertTrue(located.size() == 1 && c.brood().uniqueLineageYoung(h.getLevel(), located.getFirst().commitment()),
                "Prepared female has no unique authoritative living or counted record: " + expected);
        return located.getFirst().commitment().id();
    }

    private static void log(ServerLevel level, Colony c, UUID young) {
        var royal = c.royalLineage().orElseThrow();
        SavannaMod.LOGGER.info("[p8-royal] stage={} pid={} boot={} tick={} colony={} generation={} queen={} king={} qLoss={} kLoss={} deadline={} preparedYoung={} attempt={} status={}",
                STAGE, PID, BOOT, level.getGameTime(), c.getId(), royal.generation(), royal.queen(), royal.king(),
                royal.queenDiedAt(), royal.kingDiedAt(), royal.fertilityEndsAt(), young, attemptSignature(royal),
                royal.attempt() == null ? "none" : royal.attempt().status());
    }

    private static TermiteAlateEntity lateBody(ServerLevel level, UUID id, UUID natal, LineageBrood.Sex sex) {
        var body = java.util.Objects.requireNonNull(SavannaEntities.TERMITE_ALATE.get().create(level));
        body.bind(id, natal, sex);
        return body;
    }

    private static void refused(GameTestHelper h, Runnable action) {
        boolean refused = false;
        try { action.run(); } catch (IllegalStateException e) { refused = true; }
        h.assertTrue(refused, "Expected a safe refusal");
    }
}
