package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.animal.BuffaloEntity;
import com.antcolonies.savanna.animal.BuffaloGoals;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.LionHunt;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Lion and buffalo scenes shared by the game tests and the in-game camera (the Motion Studio, phase 0, 2026-11-25,
 * {@code docs/plans/motion-studio.md}): the same animals set up the same way, so a film shows what a test checks. Places
 * are given from the scene's corner (x and z as the tests write them); the field's grass is one block above the corner,
 * the animals' feet two.
 */
public final class LionScenes {
    static final int GROUND = 1, FEET = 2;

    private LionScenes() {
    }

    /** The camera's scenes, signed up at start (development use only; nothing is built unless the camera asks). */
    public static void signUpFilms() {
        com.antcolonies.debug.FilmStages.signUp("lion_hunt", (level, corner) -> {
            DuskHunt hunt = duskHunt(level, corner);
            hunt.cow().setCustomName(Component.literal("film-cow"));
            hunt.calf().setCustomName(Component.literal("film-calf"));
            hunt.lookout().setCustomName(Component.literal("film-cow-2"));
            String[] names = {"film-elder", "film-lioness-2", "film-lioness-3", "film-male", "film-cub"};
            for (int i = 0; i < hunt.pride().size(); i++) {
                hunt.pride().get(i).setCustomName(Component.literal(names[i]));
            }
            return hunt::tick;
        });
        // the feast bench (the Motion Studio, the new phase 2, step 8): one carcass and two lions, nothing else
        com.antcolonies.debug.FilmStages.signUp("lion_feast", (level, corner) -> {
            Feast feast = feast(level, corner);
            feast.carcass().setCustomName(Component.literal("film-carcass"));
            feast.lioness().setCustomName(Component.literal("film-lioness"));
            feast.male().setCustomName(Component.literal("film-male"));
            return null;
        });
        // the cubs' duets (Neon's play-duets plan, step 4, 2026-11-28): a lioness and two cubs at their den at midday, the
        // cubs' next play a potter out, and the ambush its sibling plays on it the pounce and tumble (their tag; the film
        // changes it for the next take)
        com.antcolonies.debug.FilmStages.signUp("cub_duets", (level, corner) -> {
            field(level, corner, 0, 0, 32, 32);
            BlockPos den = corner.offset(16, GROUND, 26);
            LionEntity mother = lion(level, corner, SavannaEntities.LIONESS.get(), 16.5, 22.5, den, 0);
            mother.setElder(true);
            mother.setCustomName(Component.literal("film-lioness"));
            String[] names = {"film-cub-a", "film-cub-b"};
            for (int i = 0; i < 2; i++) {
                LionEntity cub = lion(level, corner, SavannaEntities.LION_CUB.get(), 14.5 + 4 * i, 18.5, den, 0);
                cub.setCustomName(Component.literal(names[i]));
                cub.addTag("play.duet.cub_pounce_tumble");
            }
            return null;
        });
        // Neon's lion batch 1 in the game (2026-11-29, tools/film/lion_clips.film): a lioness grips a standing cow at its
        // haunch (cling) as after a strike, the cow pulls away and her bull comes and horns her (hit_recoil); a second
        // lioness lies out in the midday sun (pant). The scene of LionHuntTests.aHeldCowPullsAwayNeverAtHerHolderAndHerBullComes.
        com.antcolonies.debug.FilmStages.signUp("lion_clips", (level, corner) -> {
            field(level, corner, 0, 0, 48, 48);
            BlockPos home = corner.offset(24, GROUND, 24);
            BuffaloEntity bull = buffalo(level, corner, 16.5, 34.5, 0, Sex.MALE, false, home);
            BuffaloEntity cow = buffalo(level, corner, 24.5, 24.5, 0, Sex.FEMALE, false, home);
            cow.led = true;
            bull.led = true;
            cow.setCustomName(Component.literal("film-cow"));
            bull.setCustomName(Component.literal("film-bull"));
            BlockPos den = corner.offset(4, GROUND, 4);
            LionEntity holder = lion(level, corner, SavannaEntities.LIONESS.get(), 24.5, 21.0, den, 0);
            holder.setCustomName(Component.literal("film-holder"));
            LionEntity sunning = lion(level, corner, SavannaEntities.LIONESS.get(), 8.5, 40.5, den, 0);
            sunning.setCustomName(Component.literal("film-sunning"));
            sunning.led = true;
            int[] tick = {0};
            return () -> {
                if (++tick[0] == 2) {
                    LionHunt.gripForTests(holder, cow);
                    LionHunt.poseForTests(sunning, LionEntity.REST);
                }
            };
        });
        // Neon's buffalo batch 2 in the game (2026-11-29, tools/film/buffalo_batch2.film), three herds of their own on one
        // field at 8:00, everyone kept where it is (led): a bull a lioness walks past 4 blocks off (threat_stomp); a cow
        // grazing (graze_down, graze_loop, graze_up) with her newborn calf (the calf's own model), whom a second lioness
        // takes when the film tags her "film.go" (the cow charges, tosses her horns over a butt that lands, and with the
        // calf dead trots off looking back: retreat_lookback; the calf's carcass on the calf's model); and a cow a third
        // lioness gallops at when tagged (flee).
        com.antcolonies.debug.FilmStages.signUp("buffalo_batch2", (level, corner) -> {
            field(level, corner, 0, 0, 64, 64);
            BuffaloEntity bull = buffalo(level, corner, 16.5, 16.5, 0.0F, Sex.MALE, false, corner.offset(16, GROUND, 8));
            BuffaloEntity cow = buffalo(level, corner, 40.5, 40.5, 90.0F, Sex.FEMALE, false, corner.offset(48, GROUND, 40));
            BuffaloEntity calf = buffalo(level, corner, 40.5, 42.5, 90.0F, Sex.FEMALE, true, corner.offset(48, GROUND, 40));
            cow.adopt(calf);
            BuffaloEntity runner = buffalo(level, corner, 16.5, 58.5, -90.0F, Sex.FEMALE, false, corner.offset(8, GROUND, 58));
            for (BuffaloEntity b : List.of(bull, cow, calf, runner)) {
                b.led = true;
            }
            bull.setCustomName(Component.literal("film-bull"));
            cow.setCustomName(Component.literal("film-cow"));
            calf.setCustomName(Component.literal("film-calf"));
            runner.setCustomName(Component.literal("film-runner"));
            BlockPos den = corner.offset(4, GROUND, 4);
            LionEntity passer = lion(level, corner, SavannaEntities.LIONESS.get(), 0.5, 20.5, den, 0);
            LionEntity hunter = lion(level, corner, SavannaEntities.LIONESS.get(), 41.5, 45.0, den, 0);
            LionEntity sprinter = lion(level, corner, SavannaEntities.LIONESS.get(), 0.5, 58.5, den, 0);
            for (LionEntity l : List.of(passer, hunter, sprinter)) {
                l.led = true;
            }
            passer.setCustomName(Component.literal("film-passer"));
            hunter.setCustomName(Component.literal("film-hunter"));
            sprinter.setCustomName(Component.literal("film-sprinter"));
            Vec3 past = Vec3.atLowerCornerOf(corner).add(44.5, FEET, 20.5);
            int[] tick = {0}, took = {-1}, ran = {-1};
            return () -> {
                tick[0]++;
                if (tick[0] == 2) {
                    passer.getNavigation().moveTo(past.x, past.y, past.z, LionEntity.WALK);
                }
                if (cow.isAlive() && calf.isAlive() && cow.doing() == BuffaloEntity.CALM && cow.temper() == BuffaloGoals.Temper.NONE) {
                    cow.startGraze(1);                  // grazing while calm and untroubled
                }
                if (took[0] < 0 && hunter.getTags().contains("film.go") && calf.isAlive()) {
                    took[0] = tick[0];
                    LionHunt.gripForTests(hunter, calf);
                    hunter.startRiding(calf, true);
                }
                if (took[0] > 0 && tick[0] == took[0] + 40 && calf.isAlive()) {
                    calf.kill();                        // the calf dies under her: its mother's fight ends in a retreat
                }
                if (ran[0] < 0 && sprinter.getTags().contains("film.go")) {
                    ran[0] = tick[0];
                }
                if (ran[0] > 0 && tick[0] < ran[0] + 60) {
                    sprinter.getMoveControl().setWantedPosition(runner.getX(), runner.getY(), runner.getZ(), LionEntity.GALLOP);
                }
            };
        });
    }

    /**
     * The feast bench (the Motion Studio, the new phase 2, step 8): a 32 by 24 field, a cow's carcass at (12, 12) (killed
     * by the pride of the den at its west edge), a hungry lioness 5 blocks west of it and the male 19 blocks east. She
     * goes to the first spot of the feast order, lies down and feeds; he comes about 8 seconds later and, a male first
     * at a kill, takes that spot: she gets up with a growl and lies down at the next, beside him (each filmed from the
     * tick it lies down): the feast's clip changes, its order and its crowding at two spots next to each other
     * (BUGS 467) with nothing else in the way. (From 10 blocks he came as she lay down, and turned her back.)
     */
    public record Feast(RemainsEntity carcass, LionEntity lioness, LionEntity male) {
    }

    public static Feast feast(ServerLevel level, BlockPos corner) {
        field(level, corner, 0, 0, 32, 24);
        BlockPos den = corner.offset(2, GROUND, 12);
        RemainsEntity carcass = RemainsEntity.leave(level, RemainsEntity.Kind.BUFFALO,
                Vec3.atLowerCornerOf(corner).add(12.5, FEET, 12.5), 0.0F, 0.9F);
        carcass.setKilledBy(den);
        LionEntity lioness = lion(level, corner, SavannaEntities.LIONESS.get(), 7.5, 12.5, den, LionHunt.HUNGRY);
        LionEntity male = lion(level, corner, SavannaEntities.LION.get(), 30.5, 18.5, den, LionHunt.HUNGRY);
        return new Feast(carcass, lioness, male);
    }

    /**
     * The dusk hunt ({@code LionHuntTests.atDuskAHungryPrideTakesACalfAndFeeds}): a 65 by 65 field, a cow and her calf in
     * its middle facing west and a second cow 7 blocks north facing east (the cows kept where they are, grazing whenever
     * calm), and a hungry pride at its west side by its den: three lionesses (the first the elder), the male and a cub.
     * Run at 20:00.
     */
    public record DuskHunt(BuffaloEntity cow, BuffaloEntity calf, BuffaloEntity lookout, List<LionEntity> pride) {
        /** Each tick: the cows graze while they are calm and untroubled (their heads down: a stalk can creep up). */
        public void tick() {
            for (BuffaloEntity b : new BuffaloEntity[] {cow, lookout}) {
                if (b.isAlive() && b.doing() == BuffaloEntity.CALM && b.temper() == BuffaloGoals.Temper.NONE) {
                    b.startGraze(1);
                }
            }
        }
    }

    public static DuskHunt duskHunt(ServerLevel level, BlockPos corner) {
        field(level, corner, 0, 0, 64, 64);
        BlockPos den = corner.offset(6, GROUND, 32);
        BlockPos home = corner.offset(38, GROUND, 32);
        // the herd in the field's middle, facing the den: the lionesses go round to come at it from behind (the hunt rework,
        // 2026-11-28), 20 blocks out, all on the field
        BuffaloEntity cow = buffalo(level, corner, 34.5, 32.5, 90, Sex.FEMALE, false, home);
        BuffaloEntity calf = buffalo(level, corner, 34.5, 34.5, 90, Sex.FEMALE, true, home);
        cow.adopt(calf);
        cow.led = true;                                     // she grazes where she stands (her day would take her off the field)
        // a second cow 7 blocks north, facing east: the herd faces both ways, so the lionesses come from behind the calf (east)
        // into her view, freezing while her head is up
        BuffaloEntity lookout = buffalo(level, corner, 34.5, 27.5, -90, Sex.FEMALE, false, home);
        lookout.led = true;
        List<LionEntity> pride = new ArrayList<>();
        pride.add(lion(level, corner, SavannaEntities.LIONESS.get(), 8.5, 28.5, den, LionHunt.HUNGRY));
        pride.get(0).setElder(true);
        pride.add(lion(level, corner, SavannaEntities.LIONESS.get(), 8.5, 31.5, den, LionHunt.HUNGRY));
        pride.add(lion(level, corner, SavannaEntities.LIONESS.get(), 8.5, 34.5, den, LionHunt.HUNGRY));
        pride.add(lion(level, corner, SavannaEntities.LION.get(), 5.5, 38.5, den, LionHunt.HUNGRY));
        pride.add(lion(level, corner, SavannaEntities.LION_CUB.get(), 4.5, 26.5, den, LionHunt.HUNGRY));
        return new DuskHunt(cow, calf, lookout, pride);
    }

    /** Stone under grass from (x0, z0) to (x1, z1). */
    static void field(ServerLevel level, BlockPos corner, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(corner.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(corner.offset(x, GROUND, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /** A buffalo standing at (x, z) from the corner, facing yaw: grown or a newborn calf, of the herd with that home. */
    static BuffaloEntity buffalo(ServerLevel level, BlockPos corner, double x, double z, float yaw, Sex sex, boolean young, BlockPos home) {
        BuffaloEntity b = spawn(level, SavannaEntities.BUFFALO.get(), Vec3.atLowerCornerOf(corner).add(x, FEET, z));
        b.life().setUp(young, sex, RandomSource.create((long) (x * 31 + z)));
        if (young) {
            b.life().setAge(0);
        }
        b.life().apply();
        b.fitHealth();
        b.setHealth(b.getMaxHealth());
        b.setHome(home, 0);
        b.setYRot(yaw);
        b.yBodyRot = yaw;
        b.yHeadRot = yaw;
        return b;
    }

    /** A grown lion of that kind standing at (x, z) from the corner, facing west, of the pride with that den, this hungry. */
    static LionEntity lion(ServerLevel level, BlockPos corner, EntityType<LionEntity> type, double x, double z, BlockPos den, int sinceMeal) {
        LionEntity l = spawn(level, type, Vec3.atLowerCornerOf(corner).add(x, FEET, z));
        Sex sex = type == SavannaEntities.LION.get() ? Sex.MALE : type == SavannaEntities.LIONESS.get() ? Sex.FEMALE : null;
        l.life().setUp(false, sex, RandomSource.create((long) (x * 31 + z)));
        l.life().apply();
        l.setDen(den, -90.0F, null, 0);
        l.setSinceMeal(sinceMeal);
        l.setYRot(-90.0F);
        l.yBodyRot = -90.0F;
        l.yHeadRot = -90.0F;
        return l;
    }

    /** As a game test's {@code helper.spawn}: made, kept (never despawns), put there and added. */
    static <E extends Entity> E spawn(ServerLevel level, EntityType<E> type, Vec3 at) {
        E e = type.create(level);
        if (e == null) {
            throw new IllegalStateException("cannot make " + type);
        }
        if (e instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        e.moveTo(at.x, at.y, at.z, e.getYRot(), e.getXRot());
        level.addFreshEntity(e);
        return e;
    }
}
