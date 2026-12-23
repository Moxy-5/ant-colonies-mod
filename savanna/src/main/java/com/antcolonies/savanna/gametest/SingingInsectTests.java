package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.SmallCreatureTests.FEET;
import static com.antcolonies.savanna.gametest.SmallCreatureTests.GROUND;
import static com.antcolonies.savanna.gametest.SmallCreatureTests.creature;
import static com.antcolonies.savanna.gametest.SmallCreatureTests.field;
import static com.antcolonies.savanna.gametest.SmallCreatureTests.gone;
import static com.antcolonies.savanna.gametest.SmallCreatureTests.player;
import static com.antcolonies.savanna.gametest.SmallCreatureTests.rel;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.CicadaEntity;
import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.animal.InsectStock;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.tree.DoumShape;
import com.antcolonies.savanna.tree.FigShape;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The singing insects (2026-12-15, {@code docs/plans/singing-insects.md}): the cicada on its bark and the field cricket in its
 * grass sing in their hours, fall silent and hide from whoever comes, go off when pressed and sing again for whoever keeps
 * still; the armored ground cricket trills; and the land round a player is kept stocked with them.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SingingInsectTests {
    private static final int TRUNK_TALL = 7;

    /** A living (or dead) acacia's trunk, two blocks square, standing from these corners (relative). */
    private static void trunk(GameTestHelper helper, int x, int z, boolean dead) {
        BlockState s = (dead ? AcaciaBlocks.UMBRELLA_THORN.deadTrunk().get() : AcaciaBlocks.UMBRELLA_THORN.trunk().get()).defaultBlockState();
        for (int dx = 0; dx < 2; dx++) {
            for (int dz = 0; dz < 2; dz++) {
                for (int y = FEET; y < FEET + TRUNK_TALL; y++) {
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x + dx, y, z + dz)), s, 2);
                }
            }
        }
    }

    private static void grass(GameTestHelper helper, int x, int z) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
    }

    /** A grown male, rested, on the west face of the trunk at x, z, 1.5 blocks up. */
    private static CicadaEntity cicada(GameTestHelper helper, int x, int z) {
        CicadaEntity c = creature(helper, SavannaEntities.CICADA.get(), x - 0.1, FEET + 1.5, z + 1.0);
        c.life().setUp(false, Sex.MALE, helper.getLevel().getRandom());
        c.life().setOwnSize(1.0F);
        c.life().apply();
        c.restedForTests();
        return c;
    }

    private static FieldCricketEntity cricket(GameTestHelper helper, Sex sex, double x, double z) {
        FieldCricketEntity c = creature(helper, SavannaEntities.FIELD_CRICKET.get(), x, FEET, z);
        c.life().setUp(false, sex, helper.getLevel().getRandom());
        c.life().setOwnSize(1.0F);
        c.life().apply();
        return c;
    }

    private static void stand(GameTestHelper helper, ServerPlayer p, double x, double z) {
        Vec3 at = Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, FEET, 0))).add(x, 0, z);
        p.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
    }

    /** It is on living bark: its feet a hair off a trunk's side, the wood right behind them. */
    private static void clings(GameTestHelper helper, CicadaEntity c) {
        CicadaEntity.Bark b = c.barkForTests();
        helper.assertTrue(b != null && b.at().distanceTo(c.position()) < 0.02, "it should sit on bark: " + c.about());
        BlockPos behind = BlockPos.containing(c.position().subtract(Vec3.atLowerCornerOf(b.out().getNormal()).scale(0.1)));
        helper.assertTrue(CicadaEntity.sapWood(helper.getLevel(), behind, helper.getLevel().getBlockState(behind)), "no living wood behind its feet: " + c.about());
    }

    // --- the cicada -----------------------------------------------------------------------------------------------------

    /** Every kind of grown living tree of the savanna has bark a cicada can sit on, flat under it and clear before it; a dead one none. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void cicadasFindBarkOnEveryLivingTree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        field(helper, 0, 0, 64, 64);
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        RandomSource random = RandomSource.create(5);
        StringBuilder said = new StringBuilder();
        List<String> none = new ArrayList<>();
        for (String kind : new String[] {"umbrella_thorn_v2", "camel_thorn_v2", "baobab", "sycamore_fig", "doum_palm", "mopane", "shepherds_tree"}) {
            for (TreeStage stage : new TreeStage[] {TreeStage.LIVING, TreeStage.SNAG}) {
                if (stage != TreeStage.LIVING && !kind.endsWith("_v2")) {
                    continue;
                }
                switch (kind) {
                    case "sycamore_fig" -> FigShape.make(3, FigShape.Age.byId("grown")).states().long2ObjectEntrySet()
                            .forEach(e -> level.setBlock(foot.offset(BlockPos.of(e.getLongKey())), e.getValue(), 2 | 16));
                    case "doum_palm" -> DoumShape.make(3, DoumShape.Age.byId("grown")).placed().setDown(level, foot);
                    default -> {
                        TreePlacer.Placed tree = TreePlacer.placed(kind, seed(kind), 1.0, stage);
                        TreePlacer.place(level, tree, foot, tree.box(foot), 2);
                    }
                }
                int columns = 0, low = 0;
                for (int x = -14; x <= 14; x++) {
                    for (int z = -14; z <= 14; z++) {
                        CicadaEntity.Bark b = CicadaEntity.inColumn(level, foot.getX() + x, foot.getZ() + z, random);
                        if (b != null) {
                            columns++;
                            low += b.at().y - foot.getY() <= 9 ? 1 : 0;
                        }
                    }
                }
                said.append(kind).append(' ').append(stage).append(": ").append(columns).append(" columns, ").append(low).append(" low; ");
                if (columns > 0 != (stage == TreeStage.LIVING)) {
                    none.add(kind + " " + stage + " " + columns);
                }
                for (BlockPos p : BlockPos.betweenClosed(foot.offset(-30, 0, -30), foot.offset(30, 40, 30))) {
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                    }
                }
                field(helper, 0, 0, 64, 64);
            }
        }
        LogUtils.getLogger().info("Cicada bark: {}", said);
        helper.assertTrue(none.isEmpty(), "bark found wrongly (living none, or dead some): " + none + "; " + said);
        helper.succeed();
    }

    /** A mopane's and a shepherd's tree's number may be a dead one's: the first living. */
    private static long seed(String kind) {
        for (long s = 1; ; s++) {
            if (kind.equals("mopane") ? !com.antcolonies.savanna.tree.mopane.MopaneShape.dead(s)
                    : !kind.equals("shepherds_tree") || com.antcolonies.savanna.tree.shepherd.ShepherdPlacer.stands(s) == TreeStage.LIVING) {
                return s;
            }
        }
    }

    /** At noon a male sings on his bark; a player walking up to 3 blocks hushes him, and keeping still there hears him strike up again. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void theCicadaHushesAndSingsAgainForWhoeverKeepsStill(GameTestHelper helper) {
        TestClock.still(helper, 12);
        field(helper, 4, 4, 28, 28);
        trunk(helper, 16, 16, false);
        CicadaEntity c = cicada(helper, 16, 16);
        ServerPlayer[] p = {null};
        int[] hushed = {-1};
        helper.onEachTick(() -> {
            if (p[0] == null) {
                if (c.singing()) {
                    clings(helper, c);
                    p[0] = player(helper, 12.6, 17.0);
                }
            } else if (hushed[0] < 0 && !c.singing()) {
                hushed[0] = c.tickCount;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(p[0] != null, "he never sang: " + c.about());
            helper.assertTrue(hushed[0] >= 0, "he sang on with a player by him: " + c.about());
            helper.assertTrue(c.singing() && c.tickCount - hushed[0] > 150, "he should sing again for one who keeps still: " + c.about());
            clings(helper, c);
            gone(helper, p[0]);
        });
    }

    /** A player coming to 2 blocks of it (and shifting about, so still minded) sees it sidle round the trunk till the wood hides it, never off the bark. */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void theCicadaSidlesRoundTheTrunk(GameTestHelper helper) {
        TestClock.still(helper, 12);
        field(helper, 4, 4, 28, 28);
        trunk(helper, 16, 16, false);
        CicadaEntity c = cicada(helper, 16, 16);
        ServerPlayer p = player(helper, 13.8, 16.6);
        int[] worst = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() % 60 == 0) {
                stand(helper, p, 13.8, helper.getTick() % 120 == 0 ? 16.6 : 16.2);
            }
            if (c.tickCount > 2 && c.barkForTests() == null) {
                worst[0]++;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 20 && c.hiddenFrom(p) && c.doing() == SmallCreature.CALM, "it should be round the trunk: " + c.about());
            helper.assertTrue(worst[0] == 0 && c.barkForTests().out() != Direction.WEST, "it should have kept to the bark, on another side: " + c.about());
            clings(helper, c);
            gone(helper, p);
        });
    }

    /** Pressed, it squawks, bursts off and lands on another living trunk 12 blocks off, not on the dead one; there it clings. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void theCicadaFliesToAnotherTree(GameTestHelper helper) {
        TestClock.still(helper, 12);
        field(helper, 4, 4, 40, 28);
        trunk(helper, 16, 16, false);
        trunk(helper, 28, 16, false);
        trunk(helper, 16, 26, true);
        CicadaEntity c = cicada(helper, 16, 16);
        ServerPlayer[] p = {null};
        boolean[] squawked = {false}, flew = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() == 10) {
                clings(helper, c);
                p[0] = player(helper, 15.0, 17.0);
            }
            squawked[0] |= c.doing() == CicadaEntity.SQUAWK;
            flew[0] |= c.doing() == CicadaEntity.FLY;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(squawked[0] && flew[0] && c.doing() == SmallCreature.CALM, "squawked " + squawked[0] + ", flew " + flew[0] + ": " + c.about());
            clings(helper, c);
            helper.assertTrue(rel(helper, c.position()).x > 27, "it should be on the far living trunk: " + c.about());
            gone(helper, p[0]);
        });
    }

    /** At night it sits still and silent; its tree dead under it, it flies to a living one. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void theCicadaIsStillAtNightAndLeavesADeadTree(GameTestHelper helper) {
        TestClock.still(helper, 23);
        field(helper, 4, 4, 40, 28);
        trunk(helper, 16, 16, false);
        trunk(helper, 28, 16, false);
        CicadaEntity c = cicada(helper, 16, 16);
        Vec3[] at = {null};
        helper.onEachTick(() -> {
            if (helper.getTick() == 5) {
                at[0] = c.position();
            } else if (helper.getTick() > 5 && helper.getTick() < 300) {
                helper.assertTrue(c.doing() == SmallCreature.CALM && c.position().equals(at[0]), "at night it should sit still: " + c.about());
            } else if (helper.getTick() == 300) {
                trunk(helper, 16, 16, true);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 300 && c.doing() == SmallCreature.CALM && rel(helper, c.position()).x > 27, "it should have left the dead tree: " + c.about());
            clings(helper, c);
        });
    }

    /** Its only tree's trunk gone from under it, with the crown and a limb still over it, it drops to the ground, never left in the air. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theCicadaFallsToTheGroundUnderACrown(GameTestHelper helper) {
        TestClock.still(helper, 23);
        ServerLevel level = helper.getLevel();
        field(helper, 4, 4, 28, 28);
        trunk(helper, 16, 16, false);
        for (int x = 12; x <= 21; x++) {
            for (int z = 12; z <= 21; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + TRUNK_TALL, z)), AcaciaBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState(), 2);
            }
        }
        level.setBlock(helper.absolutePos(new BlockPos(15, FEET + TRUNK_TALL - 1, 16)), Blocks.ACACIA_LOG.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(15, FEET + TRUNK_TALL - 1, 17)), Blocks.ACACIA_LOG.defaultBlockState(), 2);
        CicadaEntity c = cicada(helper, 16, 16);
        helper.runAfterDelay(10, () -> {
            clings(helper, c);
            for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(16, FEET, 16)), helper.absolutePos(new BlockPos(17, FEET + TRUNK_TALL - 1, 17)))) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(helper.getTick() > 10 && c.isAlive() && c.barkForTests() == null
                && Math.abs(rel(helper, c.position()).y - FEET) < 0.01, "it should lie on the ground: " + rel(helper, c.position()) + ", " + c.about()));
    }

    // --- the field cricket ------------------------------------------------------------------------------------------------

    /** After dark a male calls from the edge of a plant and a female walks up to him; by day neither stirs from its plant, and he is silent. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void theFieldCricketCallsAndSheComes(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        field(helper, 4, 4, 28, 28);
        grass(helper, 12, 12);
        grass(helper, 18, 12);
        FieldCricketEntity he = cricket(helper, Sex.MALE, 12.5, 12.5), she = cricket(helper, Sex.FEMALE, 18.5, 12.5);
        helper.onEachTick(() -> {
            if (he.doing() == SmallCreature.CALM) {
                he.callNowForTests();                    // (one bout after another: a short one may end before she is there)
            }
            helper.assertTrue(!she.singing(), "a female does not sing");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(he.singing(), "he should call: " + he.about());
            helper.assertTrue(she.distanceTo(he) < 0.7, "she should come to him: " + she.distanceTo(he) + " off, " + she.about());
            double out = Math.max(Math.abs(rel(helper, he.position()).x - 12.5), Math.abs(rel(helper, he.position()).z - 12.5));
            helper.assertTrue(out > 0.2 && out < 0.6, "he should call from his plant's edge, is " + out + " from its middle");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void theFieldCricketIsSilentByDay(GameTestHelper helper) {
        TestClock.still(helper, 12);
        field(helper, 4, 4, 28, 28);
        grass(helper, 12, 12);
        FieldCricketEntity he = cricket(helper, Sex.MALE, 15.5, 12.5);
        he.callNowForTests();
        helper.onEachTick(() -> {
            helper.assertTrue(!he.singing(), "by day he is silent: " + he.about());
            if (helper.getTick() == 600) {
                helper.assertTrue(rel(helper, he.position()).distanceTo(new Vec3(12.5, FEET, 12.5)) < 0.5, "by day he should be in his plant: " + he.about());
                helper.succeed();
            }
        });
    }

    /** A player walking up to 3 blocks: silent, flat, head first into the middle of his plant; the player still, he looks out and calls again. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void theFieldCricketHidesAndCallsAgain(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        field(helper, 4, 4, 28, 28);
        grass(helper, 12, 12);
        FieldCricketEntity he = cricket(helper, Sex.MALE, 12.5, 12.5);
        he.callNowForTests();
        ServerPlayer[] p = {null};
        boolean[] seen = new boolean[FieldCricketEntity.GROOM + 4];
        double[] hidden = {9};
        helper.onEachTick(() -> {
            if (p[0] == null && he.singing()) {
                p[0] = player(helper, 15.6, 12.5);
            } else if (p[0] != null) {
                seen[he.doing()] = true;
                if (he.doing() == FieldCricketEntity.SLIP_IN) {
                    hidden[0] = rel(helper, he.position()).distanceTo(new Vec3(12.5, FEET, 12.5));
                }
                if (seen[FieldCricketEntity.PEEK] && he.doing() == SmallCreature.CALM) {
                    he.callNowForTests();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(p[0] != null && seen[FieldCricketEntity.HUSH] && seen[FieldCricketEntity.SLIP_IN], "he should hush and slip in: " + he.about());
            helper.assertTrue(hidden[0] < 0.1, "he should be in the middle of his plant, was " + hidden[0] + " from it");
            helper.assertTrue(seen[FieldCricketEntity.PEEK] && he.singing(), "he should look out and call again: " + he.about());
            gone(helper, p[0]);
        });
    }

    /** Hit, it hops off a block or more and comes down on the ground; and on a route over a step it hops up it and down again. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void theFieldCricketHops(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        field(helper, 4, 4, 28, 28);
        for (int z = 4; z <= 28; z++) {
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(20, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(21, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        FieldCricketEntity hit = cricket(helper, Sex.FEMALE, 10.5, 10.5), walker = cricket(helper, Sex.FEMALE, 18.5, 18.5);
        Vec3[] from = {null};
        boolean[] hopped = {false}, top = {false};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                from[0] = hit.position();
                hit.hurt(helper.getLevel().damageSources().generic(), 0.5F);
            }
            hopped[0] |= hit.hopping();
            Vec3 w = rel(helper, walker.position());
            top[0] |= w.y > FEET + 0.99 && walker.onGround();
            if (t >= 20 && t % 20 == 0 && !walker.hopping() && w.x < 22.5) {
                Vec3 to = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(24.5, FEET, 18.5);
                walker.getNavigation().moveTo(walker.getNavigation().createPath(BlockPos.containing(to), 0), 0.6);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(from[0] != null && hopped[0] && !hit.hopping() && hit.doing() != FieldCricketEntity.HOP, "hit, it should hop: " + hit.about());
            helper.assertTrue(hit.position().distanceTo(from[0]) > 0.7 && Math.abs(hit.getY() - from[0].y) < 0.05, "it should be a hop off, on the ground: " + hit.about());
            Vec3 w = rel(helper, walker.position());
            helper.assertTrue(top[0] && w.x > 22 && Math.abs(w.y - FEET) < 0.05, "the walker should be over the step, is at " + w + ", on top " + top[0] + ": " + walker.about());
        });
    }

    /** The armored ground cricket's male, fed among the grass, trills in the night (with nothing to eat he wanders on and on, silent). */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void theArmoredCricketTrills(GameTestHelper helper) {
        TestClock.still(helper, 20);
        field(helper, 4, 4, 28, 28);
        for (int x = 10; x <= 16; x += 2) {
            grass(helper, x, 14);
        }
        ArmoredGroundCricketEntity he = creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 12.5, FEET, 12.5);
        he.life().setUp(false, Sex.MALE, helper.getLevel().getRandom());
        helper.succeedWhen(() -> helper.assertTrue(he.singing(), "he should trill: " + he.about()));
    }

    // --- kept round a player ------------------------------------------------------------------------------------------------

    /** Round a player among trees and grass: cicadas on bark and crickets in plants, as many as wanted and no more, apart, none put before his eyes, none saved. */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void theLandIsKeptStockedWithSingers(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        field(helper, 0, 0, 64, 64);
        for (int x = 6; x <= 58; x += 4) {
            for (int z = 6; z <= 58; z += 4) {
                if (x % 12 == 6 && z % 12 == 6) {
                    trunk(helper, x, z, false);
                } else {
                    grass(helper, x, z);
                }
            }
        }
        ServerPlayer p = player(helper, 32.5, 32.5);
        List<SmallCreature> kept = new ArrayList<>();
        for (int second = 0; second < 40; second++) {
            int before = kept.size();
            InsectStock.stock(level, p, List.of(p), kept);
            for (SmallCreature c : kept.subList(before, kept.size())) {
                Vec3 to = c.position().subtract(p.getEyePosition());
                helper.assertTrue(to.length() >= 6 && (to.length() >= 20 || p.getLookAngle().dot(to.normalize()) <= 0.35), "one came before the player's eyes: " + c.about());
                helper.assertTrue(!c.shouldBeSaved(), "one kept round a player is never saved");
            }
        }
        long cicadas = kept.stream().filter(c -> c instanceof CicadaEntity).count(), crickets = kept.size() - cicadas;
        helper.assertTrue(cicadas == InsectStock.CICADAS && crickets == InsectStock.CRICKETS, cicadas + " cicadas and " + crickets + " crickets kept");
        for (SmallCreature a : kept) {
            for (SmallCreature b : kept) {
                helper.assertTrue(a == b || a.getType() != b.getType() || a.distanceTo(b) >= InsectStock.CRICKET_APART, "two of a kind too near each other");
            }
        }
        helper.runAfterDelay(20, () -> {
            for (SmallCreature c : kept) {
                if (c instanceof CicadaEntity cicada) {
                    clings(helper, cicada);
                } else {
                    BlockPos in = c.blockPosition();
                    helper.assertTrue(level.getBlockState(in).is(Blocks.SHORT_GRASS), "a cricket should sit in a plant, is in " + level.getBlockState(in));
                }
            }
            kept.forEach(SmallCreature::discard);
            gone(helper, p);
            helper.succeed();
        });
    }
}
