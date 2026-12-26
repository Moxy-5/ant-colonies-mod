package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.entity.AntCorpseEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.species.InsectSizes;
import com.antcolonies.species.SpeciesBodies;

import java.util.Map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The termites' mobs: king, queen, worker, soldiers, nymph and the dead (the split, step S4). */
public class SavannaEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, SavannaMod.MODID);

    /**
     * Real sizes (2026-11-05, {@link InsectSizes}): the termites' young and dead shrink as the worker does (their boxes
     * and drawing were made the worker's size), the Matabele's as the major does. The living insects' boxes below are
     * their models' own; each insect's size factor scales them in the game ({@code BodySizes}).
     */
    public static final float TERMITE_SIZE = InsectSizes.TERMITE_WORKER.factor();

    // The body of a dead termite (the same kind of body as a dead ant, drawn pale).
    public static final DeferredHolder<EntityType<?>, EntityType<AntCorpseEntity>> TERMITE_CORPSE =
            ENTITY_TYPES.register("termite_corpse", () -> EntityType.Builder
                    .of(AntCorpseEntity::new, MobCategory.MISC)
                    .sized(0.25F * TERMITE_SIZE, 0.15F * TERMITE_SIZE)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("termite_corpse"));

    // Termite king (Macrotermes): about twice a worker's length, dark brown with eyes and wing stubs.
    public static final DeferredHolder<EntityType<?>, EntityType<TermiteKingEntity>> TERMITE_KING =
            ENTITY_TYPES.register("termite_king", () -> EntityType.Builder
                    .of(TermiteKingEntity::new, MobCategory.CREATURE)
                    .sized(0.35F, 0.25F)
                    .build("termite_king"));

    // Termite queen: starts the king's size; her hitbox grows as she swells (TermiteQueenEntity.getDefaultDimensions).
    public static final DeferredHolder<EntityType<?>, EntityType<TermiteQueenEntity>> TERMITE_QUEEN =
            ENTITY_TYPES.register("termite_queen", () -> EntityType.Builder
                    .of(TermiteQueenEntity::new, MobCategory.CREATURE)
                    .sized(0.35F, 0.25F)
                    .build("termite_queen"));

    // Termite worker: about the size of an ant worker.
    public static final DeferredHolder<EntityType<?>, EntityType<TermiteWorkerEntity>> TERMITE_WORKER =
            ENTITY_TYPES.register("termite_worker", () -> EntityType.Builder
                    .of(TermiteWorkerEntity::new, MobCategory.CREATURE)
                    .sized(0.3F, 0.2F)
                    .build("termite_worker"));

    // Termite minor soldier: about a worker's size with a bigger head (a little taller than a worker).
    public static final DeferredHolder<EntityType<?>, EntityType<TermiteSoldierEntity>> TERMITE_MINOR_SOLDIER =
            ENTITY_TYPES.register("termite_minor_soldier", () -> EntityType.Builder
                    .<TermiteSoldierEntity>of((type, level) -> new TermiteSoldierEntity(type, level, TermiteSoldierEntity.Rank.MINOR), MobCategory.CREATURE)
                    .sized(0.3F, 0.22F)
                    .build("termite_minor_soldier"));

    // Termite major soldier: about twice a worker's length, with a huge head.
    public static final DeferredHolder<EntityType<?>, EntityType<TermiteSoldierEntity>> TERMITE_MAJOR_SOLDIER =
            ENTITY_TYPES.register("termite_major_soldier", () -> EntityType.Builder
                    .<TermiteSoldierEntity>of((type, level) -> new TermiteSoldierEntity(type, level, TermiteSoldierEntity.Rank.MAJOR), MobCategory.CREATURE)
                    .sized(0.45F, 0.3F)
                    .build("termite_major_soldier"));

    // A termite nymph: what a termite egg hatches into (the same kind of young as an ant larva, drawn as a small pale termite).
    public static final DeferredHolder<EntityType<?>, EntityType<AntLarvaEntity>> TERMITE_NYMPH =
            ENTITY_TYPES.register("termite_nymph", () -> EntityType.Builder
                    .<AntLarvaEntity>of(AntLarvaEntity::new, MobCategory.MISC)
                    .sized(0.2F * TERMITE_SIZE, 0.12F * TERMITE_SIZE)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("termite_nymph"));

    // Matabele ants (M8 step 1, in the game 2026-10-23, the user): a major about 1.7 blocks long, a minor about 0.8 (the
    // model's sizes; the user picks the real ones later). The boxes are the climbing preview's (tools/matabele_climb.py).
    public static final DeferredHolder<EntityType<?>, EntityType<MatabeleEntity>> MATABELE_MAJOR =
            ENTITY_TYPES.register("matabele_major", () -> EntityType.Builder
                    .of(MatabeleEntity::new, MobCategory.CREATURE)
                    .sized(0.4F, 0.3F)
                    .build("matabele_major"));

    public static final DeferredHolder<EntityType<?>, EntityType<MatabeleEntity>> MATABELE_MINOR =
            ENTITY_TYPES.register("matabele_minor", () -> EntityType.Builder
                    .of(MatabeleEntity::new, MobCategory.CREATURE)
                    .sized(0.3F, 0.22F)
                    .build("matabele_minor"));

    // The Matabele queen (M8 step 1c, 2026-10-24): 1.2 times a major (the user's pick), her box the climbing preview's.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.entity.MatabeleQueenEntity>> MATABELE_QUEEN =
            ENTITY_TYPES.register("matabele_queen", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.entity.MatabeleQueenEntity::new, MobCategory.CREATURE)
                    .sized(0.48F, 0.36F)
                    .build("matabele_queen"));

    // The driver ants (docs/plans/driver-ants-game, part 1): the boxes a third wider than the body, legs and feelers out of
    // them, as the Matabele's; each scaled to the ant's own length (DriverAnt).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.entity.DriverAntEntity>> DRIVER_ANT_SMALL =
            ENTITY_TYPES.register("driver_ant_small", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.entity.DriverAntEntity.of(com.antcolonies.savanna.entity.DriverAntEntity.Build.SMALL), MobCategory.CREATURE)
                    .sized(0.26F, 0.18F)
                    .build("driver_ant_small"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.entity.DriverAntEntity>> DRIVER_ANT_MEDIUM =
            ENTITY_TYPES.register("driver_ant_medium", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.entity.DriverAntEntity.of(com.antcolonies.savanna.entity.DriverAntEntity.Build.MEDIUM), MobCategory.CREATURE)
                    .sized(0.3F, 0.22F)
                    .build("driver_ant_medium"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.entity.DriverAntEntity>> DRIVER_ANT_SOLDIER =
            ENTITY_TYPES.register("driver_ant_soldier", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.entity.DriverAntEntity.of(com.antcolonies.savanna.entity.DriverAntEntity.Build.SOLDIER), MobCategory.CREATURE)
                    .sized(0.32F, 0.23F)
                    .build("driver_ant_soldier"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.entity.DriverAntQueenEntity>> DRIVER_ANT_QUEEN =
            ENTITY_TYPES.register("driver_ant_queen", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.entity.DriverAntQueenEntity::new, MobCategory.CREATURE)
                    .sized(0.36F, 0.24F)
                    .build("driver_ant_queen"));

    /** The driver ants' living curtain: one entity in the middle of its room's floor ({@code curtain/LivingCurtain}). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.curtain.LivingCurtain>> LIVING_CURTAIN =
            ENTITY_TYPES.register("living_curtain", () -> EntityType.Builder
                    .<com.antcolonies.savanna.curtain.LivingCurtain>of(com.antcolonies.savanna.curtain.LivingCurtain::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .fireImmune()
                    .build("living_curtain"));

    /** A driver ant nest's loose heaps to look at: soil at the wall they dig, a crumb of food. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.driver.nest.SoilPile>> SOIL_PILE =
            ENTITY_TYPES.register("soil_pile", () -> EntityType.Builder
                    .<com.antcolonies.savanna.driver.nest.SoilPile>of(com.antcolonies.savanna.driver.nest.SoilPile::new, MobCategory.MISC)
                    .sized(0.2F, 0.1F)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .noSave()
                    .noSummon()
                    .build("soil_pile"));

    // The Nile tilapia (M9 river life, 2026-11-14): a river fish about 0.6 blocks long grown (my pick, made
    // bigger than life so it is seen, the user's ask), its box the
    // grown fish's; young and big fish are scaled through their SCALE attribute.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.TilapiaEntity>> TILAPIA =
            ENTITY_TYPES.register("tilapia", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.TilapiaEntity::new, SavannaMobCategories.riverFish())
                    .sized(0.5F, 0.3F)                  // a thin fish 0.6 long, 0.25 tall (was 0.6 x 0.4, taller and wider than drawn; 2026-11-22)
                    .eyeHeight(0.15F)
                    .clientTrackingRange(4)
                    .build("tilapia"));

    // The river barb (M9 river life, the small prey fish, 2026-11-20): drawn 0.25 blocks long (my pick); a small box
    // (my pick), each fish's own size through its SCALE attribute. Its own spawning group, river schools.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.BarbEntity>> BARB =
            ENTITY_TYPES.register("barb", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.BarbEntity::new, SavannaMobCategories.riverSchool())
                    .sized(0.3F, 0.2F)
                    .eyeHeight(0.1F)
                    .clientTrackingRange(4)
                    .build("barb"));

    // The six-banded distichodus (M9 river life, the river's big plant eater; the river food web's step 5, 2026-11-23):
    // drawn 0.8 blocks long grown, a deep flat-sided fish (my pick: the box 0.6 across, 0.35 tall), each fish's own size
    // through its SCALE attribute. Its own spawning group, the river grazers.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.DistichodusEntity>> DISTICHODUS =
            ENTITY_TYPES.register("distichodus", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.DistichodusEntity::new, SavannaMobCategories.riverGrazer())
                    .sized(0.6F, 0.35F)
                    .eyeHeight(0.18F)
                    .clientTrackingRange(4)
                    .build("distichodus"));

    // The bullfrog's tadpole (the river tie-up, 2026-11-23): drawn 0.15 blocks long (the plan's pick), a small box. Its
    // own spawning group, so its schools never fill the bullfrogs' 4 places or the barbs'.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.TadpoleEntity>> TADPOLE =
            ENTITY_TYPES.register("tadpole", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.TadpoleEntity::new, SavannaMobCategories.tadpole())
                    .sized(0.18F, 0.12F)
                    .eyeHeight(0.06F)
                    .clientTrackingRange(4)
                    .build("tadpole"));

    // A cloud of flies (fly clouds step 2, 2026-11-20): one mob for the whole cloud, its flies drawn by its renderer; a
    // small box round its middle (my pick), not collided with, not hurt by fire. Its own spawning group, fly clouds.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.FlyCloudEntity>> FLY_CLOUD =
            ENTITY_TYPES.register("fly_cloud", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.FlyCloudEntity::new, SavannaMobCategories.flyCloud())
                    .sized(0.6F, 0.6F)
                    .eyeHeight(0.3F)
                    .fireImmune()
                    .clientTrackingRange(3)
                    .build("fly_cloud"));

    // The African bullfrog (M9 river life, prey plan step 3, 2026-11-20): a male drawn 0.8 blocks long, a female 0.65 (the
    // user's sizes) through SCALE; its box a male's body (my pick), under a block wide so its routes use 1-block squares.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.BullfrogEntity>> BULLFROG =
            ENTITY_TYPES.register("bullfrog", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.BullfrogEntity::new, SavannaMobCategories.bullfrog())
                    .sized(0.6F, 0.4F)
                    .eyeHeight(0.32F)
                    .clientTrackingRange(6)
                    .build("bullfrog"));

    // The river catfish (M9 river life, the hunter, 2026-11-14): drawn 2 blocks long (the user's pick); its box shorter
    // than the drawn fish (my pick), so it can turn in narrow water; each fish's own size through its SCALE attribute.
    // Under 0.87 wide so even the biggest (1.15) stays under 1: Minecraft plans a swimmer's route in squares of its
    // width plus one, rounded down, and a 2-wide square never fits a corner or a bank (it could not reach prey there).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.CatfishEntity>> CATFISH =
            ENTITY_TYPES.register("catfish", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.CatfishEntity::new, SavannaMobCategories.riverFish())
                    .sized(0.8F, 0.45F)
                    .eyeHeight(0.25F)
                    .clientTrackingRange(6)
                    .build("catfish"));

    // The Nile crocodile (M9 river life, 2026-11-15): drawn about 5 blocks long (my pick); its box much shorter than the
    // drawn animal and under a block wide at every size (0.8 to 1.1), so its routes use 1-block squares (see the catfish).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.CrocodileEntity>> CROCODILE =
            ENTITY_TYPES.register("crocodile", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.CrocodileEntity::new, SavannaMobCategories.riverHunter())
                    .sized(0.9F, 0.6F)
                    .eyeHeight(0.5F)
                    .clientTrackingRange(8)
                    .build("crocodile"));

    // The bull shark (M9 river life, 2026-11-22): drawn 5.5 blocks long at size 1 (5.0 to 7.0 by its own size, through
    // SCALE); its box the middle of its body, 1.2 wide and 1.5 tall (my picks, measured on the v14 model: the body 1.05
    // wide, its back 1.48 over its feet), the rest of it covered by its hit chain. Water only.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.BullSharkEntity>> BULL_SHARK =
            ENTITY_TYPES.register("bull_shark", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.BullSharkEntity::new, SavannaMobCategories.bullShark())
                    .sized(1.2F, 1.5F)
                    .eyeHeight(1.0F)
                    .clientTrackingRange(10)
                    .build("bull_shark"));

    // The Nile monitor (M9 river life, 2026-11-17): drawn 4.5 blocks long nose to tail (the user, 2026-11-17; was 6),
    // most of it a thin tail; its box covers the body only, under a block wide, so its routes use 1-block squares.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.MonitorEntity>> MONITOR =
            ENTITY_TYPES.register("monitor", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.MonitorEntity::new, SavannaMobCategories.riverBank())
                    .sized(0.7F, 0.55F)
                    .eyeHeight(0.45F)
                    .clientTrackingRange(8)
                    .build("monitor"));

    // The hippopotamus (M9 savanna life, 2026-11-21): drawn 5 blocks long and 2 tall (a bull, the approved v8 model); its
    // box covers the barrel of its body, about 1.9 wide and 1.8 tall at a bull's size (its own size through SCALE), so
    // it is pushed and hit where it is drawn; its routes are two blocks wide, as the ravager's.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.HippoEntity>> HIPPO =
            ENTITY_TYPES.register("hippo", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.HippoEntity::new, SavannaMobCategories.hippoPod())
                    .sized(1.9F, 1.8F)
                    .eyeHeight(1.5F)
                    .clientTrackingRange(10)
                    .build("hippo"));

    // The Cape buffalo (M9 savanna land animals, 2026-11-25, docs/plans/buffalo.md): drawn 3.8 blocks long and 2.3 tall at
    // the hump (a bull, Neon's v12 model); its box covers the middle of its body, 1.6 wide and 1.9 tall at a bull's size
    // (its own size through SCALE), so every size walks 2 by 2 routes 2 high; its head and rump hit beads along the rest.
    // Never spawned by the world's spawner (MISC is never tried or counted): new land lays its herds beside pans.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.BuffaloEntity>> BUFFALO =
            ENTITY_TYPES.register("buffalo", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.BuffaloEntity::new, MobCategory.MISC)
                    .sized(1.6F, 1.9F)
                    .eyeHeight(1.6F)
                    .clientTrackingRange(10)
                    .build("buffalo"));

    // The African lion (M9 savanna land animals, 2026-11-25, docs/plans/lion.md): one class, three entity types, each its
    // own box (Neon's card): the male 1.45 wide and 1.85 tall (drawn 4.66 long), the lioness 1.2 by 1.55 (4.09 long), the
    // cub 0.78 by 0.95 (2.16 long); head and rump hit beads along the rest. Never spawned by the world's spawner (MISC):
    // new land lays its prides beside some pans (worldgen/LionPrides).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.LionEntity>> LION =
            ENTITY_TYPES.register("lion", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.LionEntity::new, MobCategory.MISC)
                    .sized(1.45F, 1.85F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .build("lion"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.LionEntity>> LIONESS =
            ENTITY_TYPES.register("lioness", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.LionEntity::new, MobCategory.MISC)
                    .sized(1.2F, 1.55F)
                    .eyeHeight(1.4F)
                    .clientTrackingRange(10)
                    .build("lioness"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.LionEntity>> LION_CUB =
            ENTITY_TYPES.register("lion_cub", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.LionEntity::new, MobCategory.MISC)
                    .sized(0.78F, 0.95F)
                    .eyeHeight(0.85F)
                    .clientTrackingRange(10)
                    .build("lion_cub"));

    // The African clawless otter (M9 savanna life, 2026-11-22): drawn 2.6 blocks long nose to tail tip, 1 tall at the
    // crown (the approved v6 model); its box covers the body's middle, sleek enough for one-block gaps (Neon's card),
    // its head, rump and tail hit boxes along the rest (HitChain); each otter's own size through SCALE.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.OtterEntity>> OTTER =
            ENTITY_TYPES.register("otter", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.OtterEntity::new, SavannaMobCategories.riverOtter())
                    .sized(0.75F, 0.85F)
                    .eyeHeight(0.7F)
                    .clientTrackingRange(8)
                    .build("otter"));

    // The scrub hare (M9 savanna land animals, 2026-11-28, docs/plans/scrub-hare-game.md): drawn 0.8 blocks nose to tail,
    // 0.3 wide, its ears 0.86 up (the model workshop's, real size); its box covers its body and head, 0.4 wide and 0.55 tall
    // (my picks), so it runs one-block gaps. From the spawner, kept near a player: its own group (SavannaMobCategories).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.ScrubHareEntity>> SCRUB_HARE =
            ENTITY_TYPES.register("scrub_hare", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.ScrubHareEntity::new, SavannaMobCategories.scrubHare())
                    .sized(0.4F, 0.55F)
                    .eyeHeight(0.45F)
                    .clientTrackingRange(6)
                    .build("scrub_hare"));

    // The African rock python (M9 savanna land animals, 2026-12-02, docs/plans/rock-python-game.md): Neon's model, 8 blocks
    // long at size 1 (4 young, up to 12 for an old giant). Its box is its head, 0.6 wide and 0.45 tall (my picks), the model
    // drawn behind it and its body following its head's track; hit boxes along the body (HitChain). From the spawner, kept
    // near a player: its own group (SavannaMobCategories). Tracked a little farther than small animals (its body is long).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.RockPythonEntity>> ROCK_PYTHON =
            ENTITY_TYPES.register("african_rock_python", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.RockPythonEntity::new, SavannaMobCategories.rockPython())
                    .sized(0.6F, 0.45F)
                    .eyeHeight(0.3F)
                    .clientTrackingRange(8)
                    .build("african_rock_python"));

    // The African leopard tortoise (M9 savanna land animals, 2026-12-10, docs/plans/leopard-tortoise-game.md): Neon's model
    // drawn at 0.62 of its size (LeopardTortoiseEntity.MODEL_SCALE: 1.48 blocks long, its shell 1.00 long, 0.80 wide, 0.77
    // tall). Box 0.9 wide and 0.8 tall at size 1, eyes 0.45 (my picks, square boxes fit one-block gaps). From the spawner,
    // kept near a player: its own group (SavannaMobCategories).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.LeopardTortoiseEntity>> LEOPARD_TORTOISE =
            ENTITY_TYPES.register("leopard_tortoise", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.LeopardTortoiseEntity::new, SavannaMobCategories.leopardTortoise())
                    .sized(0.9F, 0.8F)
                    .eyeHeight(0.45F)
                    .clientTrackingRange(6)
                    .build("leopard_tortoise"));

    // The honey badger (M9 savanna land animals, 2026-12-12, docs/plans/honey-badger-game.md): Neon's model at its own size
    // (1.75 blocks long, 0.63 tall, 0.47 wide). Box 0.75 wide and 0.65 tall (Neon's card), eyes 0.45. From the spawner,
    // kept near a player: its own group (SavannaMobCategories).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.HoneyBadgerEntity>> HONEY_BADGER =
            ENTITY_TYPES.register("honey_badger", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.HoneyBadgerEntity::new, SavannaMobCategories.honeyBadger())
                    .sized(0.75F, 0.65F)
                    .eyeHeight(0.45F)
                    .clientTrackingRange(8)
                    .build("honey_badger"));

    // The common warthog (M9 savanna land animals, 2026-12-03, docs/plans/warthog-game.md): Neon's three models drawn 1.7
    // times their size (WarthogEntity.MODEL_SCALE: a boar 2.5 blocks long without its tail, a sow 2.3; a newborn piglet at
    // its model's 0.9), one type for all, its look by age and sex. Box 1.3 wide and 1.4 tall at a boar's size 1 (a piglet's
    // its size of that), my picks. Laid with the land, never from the spawner (MISC, kept).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.WarthogEntity>> WARTHOG =
            ENTITY_TYPES.register("warthog", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.WarthogEntity::new, MobCategory.MISC)
                    .sized(1.3F, 1.4F)
                    .eyeHeight(1.0F)
                    .clientTrackingRange(10)
                    .build("warthog"));

    // The impala (M9 savanna land animals, 2026-12-04, docs/plans/impala-game.md): Neon's ram, ewe and fawn drawn at
    // their own size (ImpalaEntity.MODEL_SCALE 1.0, the user's call on the line-up page), one type for all, its look by
    // age and sex. Box from its look (ImpalaEntity's own: a ram 0.9 by 1.6, a ewe 0.8 by 1.5, a newborn fawn 0.5 by 0.95);
    // this is a ram's. Laid with the land later (step 2), never from the spawner (MISC, kept).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.ImpalaEntity>> IMPALA =
            ENTITY_TYPES.register("impala", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.ImpalaEntity::new, MobCategory.MISC)
                    .sized(0.9F, 1.6F)
                    .eyeHeight(1.45F)
                    .clientTrackingRange(10)
                    .build("impala"));

    // The African savanna elephant (2026-12-21, docs/plans/african-elephant.md): this is a bull's box; each look's own is in
    // AfricanElephantEntity.Look. Laid with new land, never from the spawner (MISC, kept).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.AfricanElephantEntity>> AFRICAN_ELEPHANT =
            ENTITY_TYPES.register("african_elephant", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.AfricanElephantEntity::new, MobCategory.MISC)
                    .sized(2.9F, 4.6F)
                    .eyeHeight(3.8F)
                    .clientTrackingRange(10)
                    .build("african_elephant"));

    // The Gemsbok / Southern Oryx (Oryx gazella): Bull, Cow, and Calf variants on a shared 31-bone rig at 1.0 scale.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.GemsbokEntity>> GEMSBOK =
            ENTITY_TYPES.register("gemsbok", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.GemsbokEntity::new, SavannaMobCategories.gemsbok())
                    .sized(1.15F, 1.95F)
                    .eyeHeight(1.82F)
                    .clientTrackingRange(10)
                    .build("gemsbok"));

    // The cheetah (2026-12-21, docs/plans/cheetah.md): Neon's card's box (0.85 by 1.15) at the size it is drawn at, 0.9.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.CheetahEntity>> CHEETAH =
            ENTITY_TYPES.register("cheetah", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.CheetahEntity::new, SavannaMobCategories.cheetah())
                    .sized(0.8F, 1.05F)
                    .eyeHeight(0.95F)
                    .clientTrackingRange(10)
                    .build("cheetah"));

    // The vulture (2026-12-21, docs/plans/vulture.md): Neon's card's perched box, one always (flying, its wings overhang it).
    // Seen and tracked far (it soars high), its place sent every 2 ticks (smooth flight), as the martial eagle's.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.VultureEntity>> VULTURE =
            ENTITY_TYPES.register("vulture", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.VultureEntity::new, SavannaMobCategories.vulture())
                    .sized(0.65F, 1.05F)
                    .eyeHeight(0.95F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("vulture"));

    // The spotted hyena (2026-12-21, docs/plans/spotted-hyena.md): Neon's card's box; a cub's is its life's size of it.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.SpottedHyenaEntity>> SPOTTED_HYENA =
            ENTITY_TYPES.register("spotted_hyena", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.SpottedHyenaEntity::new, SavannaMobCategories.spottedHyena())
                    .sized(0.9F, 1.15F)
                    .eyeHeight(1.05F)
                    .clientTrackingRange(10)
                    .build("spotted_hyena"));

    // The King Baboon spider and three prey insects (2026-12-03, docs/plans/tarantula-and-prey-game.md, Neon's models): each
    // at its real length on Neon's scale (the spider 0.70 blocks across its legs, the cricket 0.30 long, the shield bug 0.17,
    // the sun beetle 0.23); boxes my picks, a little smaller than their legs' reach. The spider never from the spawner
    // (MISC, kept); the three insects from the spawner in their own group since 2026-12-05 (SavannaMobCategories
    // .savannaInsect, docs/plans/spiders-in-the-world.md). The beetle's place is sent every 2 ticks (a smooth flight).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.KingBaboonSpiderEntity>> KING_BABOON_SPIDER =
            ENTITY_TYPES.register("king_baboon_spider", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.KingBaboonSpiderEntity::new, MobCategory.MISC)
                    .sized(0.65F, 0.35F)
                    .eyeHeight(0.25F)
                    .clientTrackingRange(6)
                    .build("king_baboon_spider"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.ArmoredGroundCricketEntity>> ARMORED_GROUND_CRICKET =
            ENTITY_TYPES.register("armored_ground_cricket", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.ArmoredGroundCricketEntity::new, SavannaMobCategories.savannaInsect())
                    .sized(0.32F, 0.2F)
                    .eyeHeight(0.14F)
                    .clientTrackingRange(4)
                    .build("armored_ground_cricket"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.PicassoShieldBugEntity>> PICASSO_SHIELD_BUG =
            ENTITY_TYPES.register("picasso_shield_bug", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.PicassoShieldBugEntity::new, SavannaMobCategories.savannaInsect())
                    .sized(0.24F, 0.16F)
                    .eyeHeight(0.11F)
                    .clientTrackingRange(4)
                    .build("picasso_shield_bug"));
    /** A real honey bee out of a wild hive (the bees' plan, stage 3): made only by its hive, never saved, in no spawning group. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.HoneyBeeEntity>> HONEY_BEE =
            ENTITY_TYPES.register("honey_bee", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.HoneyBeeEntity::new, MobCategory.MISC)
                    .sized(0.26F, 0.22F)
                    .eyeHeight(0.12F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .noSave()
                    .build("honey_bee"));
    /** An opened hollow's queen (the bees' plan, stage 5): made only by her hive, never saved, in no spawning group. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.HoneyBeeQueenEntity>> HONEY_BEE_QUEEN =
            ENTITY_TYPES.register("honey_bee_queen", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.HoneyBeeQueenEntity::new, MobCategory.MISC)
                    .sized(0.34F, 0.24F)
                    .eyeHeight(0.14F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .noSave()
                    .build("honey_bee_queen"));
    /** An angry hive's swarm (the bees' plan, stage 4): one light entity for the whole cloud, made only by its hive. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.AngryBeeSwarm>> ANGRY_BEE_SWARM =
            ENTITY_TYPES.register("angry_bee_swarm", () -> EntityType.Builder
                    .<com.antcolonies.savanna.animal.AngryBeeSwarm>of(com.antcolonies.savanna.animal.AngryBeeSwarm::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .noSave()
                    .noSummon()
                    .build("angry_bee_swarm"));
    /** A calm swarm on its way to a new home (the bees' plan, stage 6): one light entity for the whole cloud, made only by its hive. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.BeeSwarm>> BEE_SWARM =
            ENTITY_TYPES.register("bee_swarm", () -> EntityType.Builder
                    .<com.antcolonies.savanna.animal.BeeSwarm>of(com.antcolonies.savanna.animal.BeeSwarm::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .noSave()
                    .noSummon()
                    .build("bee_swarm"));
    /** A tumbleweed of the drylands (docs/plans/drylands-wind.md, part 3): no living thing, sent past players by {@code weather/DrylandsWeather}, never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.weather.TumbleweedEntity>> TUMBLEWEED =
            ENTITY_TYPES.register("tumbleweed", () -> EntityType.Builder
                    .<com.antcolonies.savanna.weather.TumbleweedEntity>of(com.antcolonies.savanna.weather.TumbleweedEntity::new, MobCategory.MISC)
                    .sized(0.86F, 0.86F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSave()
                    .build("tumbleweed"));
    /** A dust devil of the drylands (docs/plans/drylands-wind.md, part 4): no living thing, sent near players by {@code weather/DrylandsWeather}, never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.weather.DustDevilEntity>> DUST_DEVIL =
            ENTITY_TYPES.register("dust_devil", () -> EntityType.Builder
                    .<com.antcolonies.savanna.weather.DustDevilEntity>of(com.antcolonies.savanna.weather.DustDevilEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .fireImmune()
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSave()
                    .build("dust_devil"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.SunBeetleEntity>> SUN_BEETLE =
            ENTITY_TYPES.register("sun_beetle", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.SunBeetleEntity::new, SavannaMobCategories.savannaInsect())
                    .sized(0.28F, 0.18F)
                    .eyeHeight(0.12F)
                    .clientTrackingRange(4)
                    .updateInterval(2)
                    .build("sun_beetle"));
    // The savanna locust (Neon's prey batch 2, 2026-12-08, docs/plans/prey-batch-2-game.md step 1): 0.30 blocks long, the
    // card's box 0.34 by 0.22; in the insects' own spawn group with the cricket, the shield bug and the sun beetle.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.SavannaLocustEntity>> SAVANNA_LOCUST =
            ENTITY_TYPES.register("savanna_locust", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.SavannaLocustEntity::new, SavannaMobCategories.savannaInsect())
                    .sized(0.34F, 0.22F)
                    .eyeHeight(0.14F)
                    .clientTrackingRange(4)
                    .updateInterval(2)
                    .build("savanna_locust"));
    // The rhinoceros beetle (Neon's prey batch 2, 2026-12-08, docs/plans/prey-batch-2-game.md step 2): the male 0.40 blocks
    // long with his horn, the female 0.35; the card's box 0.42 by 0.28; its own rare spawn group (only by rotting wood).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.RhinocerosBeetleEntity>> RHINOCEROS_BEETLE =
            ENTITY_TYPES.register("rhinoceros_beetle", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.RhinocerosBeetleEntity::new, SavannaMobCategories.rhinocerosBeetle())
                    .sized(0.42F, 0.28F)
                    .eyeHeight(0.18F)
                    .clientTrackingRange(4)
                    .updateInterval(2)
                    .build("rhinoceros_beetle"));

    // The dragonfly (Neon's prey batch 2, 2026-12-09, docs/plans/prey-batch-2-game.md step 3): 0.43 blocks long and 0.58
    // across the wings; the card's box 0.42 by 0.28; placed by its own phases every tick, so its place is sent every tick
    // (as the honey bee's); its own spawn group by still water.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.DragonflyEntity>> DRAGONFLY =
            ENTITY_TYPES.register("dragonfly", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.DragonflyEntity::new, SavannaMobCategories.dragonfly())
                    .sized(0.42F, 0.28F)
                    .eyeHeight(0.18F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .build("dragonfly"));

    // The death's-head hawk moth (Neon's prey batch 2, 2026-12-09, docs/plans/prey-batch-2-game.md step 4): 0.34 blocks
    // long and 0.60 across its wings; the card's box 0.42 by 0.28; placed by its own phases every tick, so its place is sent
    // every tick (as the dragonfly's); its own spawn group, at night in the air and by day on bark.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity>> DEATHS_HEAD_HAWK_MOTH =
            ENTITY_TYPES.register("deaths_head_hawk_moth", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity::new, SavannaMobCategories.nightMoth())
                    .sized(0.42F, 0.28F)
                    .eyeHeight(0.16F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .build("deaths_head_hawk_moth"));

    // The African bark cicada (Neon's singing insects, 2026-12-15, docs/plans/singing-insects.md): 0.30 blocks long; the
    // card's box; placed by its doing every tick, so its place is sent every tick (as the hawk moth's). No spawning group: a
    // few are kept round each player in the savanna lands (animal/InsectStock), so they never fill the other insects' cap.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.CicadaEntity>> CICADA =
            ENTITY_TYPES.register("cicada", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.CicadaEntity::new, MobCategory.MISC)
                    .sized(0.30F, 0.18F)
                    .eyeHeight(0.1F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .build("cicada"));

    // The African field cricket (the same plan): 0.21 blocks long; kept round players as the cicada is.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.FieldCricketEntity>> FIELD_CRICKET =
            ENTITY_TYPES.register("field_cricket", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.FieldCricketEntity::new, MobCategory.MISC)
                    .sized(0.24F, 0.16F)
                    .eyeHeight(0.1F)
                    .clientTrackingRange(4)
                    .updateInterval(2)
                    .build("field_cricket"));

    // The giant water bug (2026-12-10, docs/plans/giant-water-bug-game.md step 1): 0.51 blocks long, 0.22 across its body; the
    // card's box 0.50 by 0.22; placed by its own phases every tick in the water, so its place is sent every tick (as the
    // dragonfly's). Its own spawn group since step 5 (SavannaMobCategories.waterBug, cap 2), at hang spots in still water.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.GiantWaterBugEntity>> GIANT_WATER_BUG =
            ENTITY_TYPES.register("giant_water_bug", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.GiantWaterBugEntity::new, SavannaMobCategories.waterBug())
                    .sized(0.5F, 0.22F)
                    .eyeHeight(0.1F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .build("giant_water_bug"));

    // The martial eagle (M9 savanna land animals, 2026-11-29, docs/plans/martial-eagle-game.md): drawn at half its model
    // (1.25 blocks tall perched, 3.3 blocks across the wings soaring); one box always, 0.7 wide and 1.1 tall (my picks, the
    // card's perched box: flying, its wings overhang it). Laid with the land at giant trees (worldgen/EagleHomes), never
    // from the spawner: MISC. Seen and tracked far (it soars high), its place sent every 2 ticks (smooth flight).
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.MartialEagleEntity>> MARTIAL_EAGLE =
            ENTITY_TYPES.register("martial_eagle", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.MartialEagleEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.1F)
                    .eyeHeight(1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("martial_eagle"));

    // A martial eagle's chick (2026-11-30, docs/plans/eagle-nest.md): hatched in its nest, never leaves it till it fledges.
    // Its box the brancher's body at its grown size (0.45 wide, 0.7 tall, my picks; the kit draws it smaller while young).
    // Laid with the land or hatched: MISC, never from the spawner.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.MartialEagleChickEntity>> MARTIAL_EAGLE_CHICK =
            ENTITY_TYPES.register("martial_eagle_chick", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.MartialEagleChickEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.7F)
                    .eyeHeight(0.55F)
                    .clientTrackingRange(8)
                    .build("martial_eagle_chick"));

    // The river crab (M9 river life, the clean-up crew, 2026-11-15): drawn about 0.8 blocks across with its legs and 0.3
    // tall; its box a little narrower than the legs' spread (my pick); each crab's own size through its SCALE attribute.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.CrabEntity>> CRAB =
            ENTITY_TYPES.register("crab", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.CrabEntity::new, SavannaMobCategories.riverBed())
                    .sized(0.6F, 0.3F)
                    .eyeHeight(0.25F)
                    .clientTrackingRange(4)
                    .build("crab"));

    // The river snail (M9 river life, the clean-up crew, 2026-11-16): the Garden spiral, drawn 0.4 blocks long and about
    // 0.3 tall with its shell; a small box (my pick); each snail's own size through its SCALE attribute.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.SnailEntity>> SNAIL =
            ENTITY_TYPES.register("snail", () -> EntityType.Builder
                    .of(com.antcolonies.savanna.animal.SnailEntity::new, SavannaMobCategories.riverBed())
                    .sized(0.3F, 0.25F)
                    .eyeHeight(0.2F)
                    .clientTrackingRange(4)
                    .build("snail"));

    // Remains of a dead fish (M9 river life, 2026-11-15): meat on the bones, lying on the bed; a small box under the drawn
    // fish (a usual catfish 2 blocks long), not a living thing.
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.animal.RemainsEntity>> REMAINS =
            ENTITY_TYPES.register("remains", () -> EntityType.Builder
                    .<com.antcolonies.savanna.animal.RemainsEntity>of(com.antcolonies.savanna.animal.RemainsEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.25F)
                    .clientTrackingRange(6)
                    .build("remains"));

    /** A bug driver ants killed, coming apart, or one part of it (docs/plans/driver-ants-behaviour.md, step 3); no living thing. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.antcolonies.savanna.driver.hunt.BugInPieces>> BUG_IN_PIECES =
            ENTITY_TYPES.register("bug_in_pieces", () -> EntityType.Builder
                    .<com.antcolonies.savanna.driver.hunt.BugInPieces>of(com.antcolonies.savanna.driver.hunt.BugInPieces::new, MobCategory.MISC)
                    .sized(0.1F, 0.06F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("bug_in_pieces"));

    // M8 step 1c: the Matabele young and dead, for the shared brood and refuse code (no nest to raise young in yet, step
    // 1d; the dead are carried home in step 5). Drawn MATABELE_DRAW_SIZE times a small ant's grub and body.
    public static final float MATABELE_DRAW_SIZE = 2.0F * InsectSizes.MATABELE_MAJOR.factor();

    public static final DeferredHolder<EntityType<?>, EntityType<AntLarvaEntity>> MATABELE_LARVA =
            ENTITY_TYPES.register("matabele_larva", () -> EntityType.Builder
                    .<AntLarvaEntity>of(AntLarvaEntity::new, MobCategory.MISC)
                    .sized(0.4F * InsectSizes.MATABELE_MAJOR.factor(), 0.24F * InsectSizes.MATABELE_MAJOR.factor())
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("matabele_larva"));

    public static final DeferredHolder<EntityType<?>, EntityType<AntCorpseEntity>> MATABELE_CORPSE =
            ENTITY_TYPES.register("matabele_corpse", () -> EntityType.Builder
                    .of(AntCorpseEntity::new, MobCategory.MISC)
                    .sized(0.5F * InsectSizes.MATABELE_MAJOR.factor(), 0.3F * InsectSizes.MATABELE_MAJOR.factor())
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("matabele_corpse"));

    /** The driver ants' young and dead for the shared brood code: a small worker's length (my pick; the drawn heaps are the curtain's). */
    public static final float DRIVER_DRAW_SIZE = 0.4F;

    public static final DeferredHolder<EntityType<?>, EntityType<AntLarvaEntity>> DRIVER_ANT_LARVA =
            ENTITY_TYPES.register("driver_ant_larva", () -> EntityType.Builder
                    .<AntLarvaEntity>of(AntLarvaEntity::new, MobCategory.MISC)
                    .sized(0.4F * DRIVER_DRAW_SIZE, 0.24F * DRIVER_DRAW_SIZE)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("driver_ant_larva"));

    public static final DeferredHolder<EntityType<?>, EntityType<AntCorpseEntity>> DRIVER_ANT_CORPSE =
            ENTITY_TYPES.register("driver_ant_corpse", () -> EntityType.Builder
                    .of(AntCorpseEntity::new, MobCategory.MISC)
                    .sized(0.5F * DRIVER_DRAW_SIZE, 0.3F * DRIVER_DRAW_SIZE)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("driver_ant_corpse"));

    // Apex step 9c: the species' bodies, for the shared brood and population code (what eggs hatch into, the dead, each
    // caste's mob); the split, S3: with the looks of its young and its dead (the dead: pale and dull, drawn by
    // tools/corpse_textures.py).
    static {
        SpeciesBodies.register(SavannaSpecies.MACROTERMES, new SpeciesBodies(TERMITE_NYMPH, TERMITE_CORPSE,
                Map.of(TermiteWorkerEntity.CASTE, TERMITE_WORKER, TermiteSoldierEntity.Rank.MINOR.caste(), TERMITE_MINOR_SOLDIER,
                        TermiteSoldierEntity.Rank.MAJOR.caste(), TERMITE_MAJOR_SOLDIER),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/termite_nymph.png"),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/termite_corpse.png"), Map.of(), TERMITE_SIZE));
        // M8 step 1c: the Matabele workers are one caste; each new one gets the major's or the minor's body as often as
        // the real size spread draws each (MatabeleEntity.pickBody).
        SpeciesBodies.register(SavannaSpecies.MATABELE, new SpeciesBodies(MATABELE_LARVA, MATABELE_CORPSE,
                Map.of(MatabeleEntity.CASTE, MATABELE_MAJOR),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/matabele_larva.png"),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/matabele_corpse.png"),
                Map.of(MatabeleEntity.CASTE, MatabeleEntity::pickBody), MATABELE_DRAW_SIZE));
        // The driver ants' small, medium and soldier are one caste too (real Dorylus: one run of sizes). Their grubs and
        // dead look like the Matabele's, small (the dead are not left lying yet).
        SpeciesBodies.eggs(SavannaSpecies.DORYLUS, 0.2F);
        SpeciesBodies.register(SavannaSpecies.DORYLUS, new SpeciesBodies(DRIVER_ANT_LARVA, DRIVER_ANT_CORPSE,
                Map.of(com.antcolonies.colony.Caste.WORKER, DRIVER_ANT_SMALL),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/matabele_larva.png"),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/matabele_corpse.png"),
                Map.of(com.antcolonies.colony.Caste.WORKER, com.antcolonies.savanna.entity.DriverAntEntity::pickBody), DRIVER_DRAW_SIZE));
    }
}
