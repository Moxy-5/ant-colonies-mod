package com.antcolonies.savanna.registry;

import net.minecraft.world.entity.MobCategory;

/**
 * Spawning groups of our own (M9 river life, 2026-11-14). Minecraft limits each group of mobs round a player; its
 * water fish group (cod, salmon, tropical fish) allows 20, which left the savanna rivers with specks of fish. River
 * fish get their own group, added to Minecraft's list through NeoForge's enum extension
 * ({@code META-INF/enumextensions.json}): cap 45 round a player (60 until the user lowered it, 2026-11-20, to make room
 * for the barbs), friendly, spawned every tick like water mobs, removed past 128 blocks.
 */
public final class SavannaMobCategories {
    private SavannaMobCategories() {}

    private static MobCategory riverFish, riverHunter, riverBed, riverBank, riverSchool, riverGrazer, flyCloud, bullfrog, hippoPod, riverOtter;

    /**
     * The hippos' group (2026-11-21): its own, with no spawn list since the same day (the user: pods placed with new land
     * and kept for good, {@code worldgen/HippoPodFeature}; BUGS 271), so the world's spawner never adds a hippo; kept so
     * hippos count apart from every other kind.
     */
    public static MobCategory hippoPod() {
        if (hippoPod == null) {
            hippoPod = MobCategory.valueOf("ANTCOLONIES_HIPPO_POD");
        }
        return hippoPod;
    }

    /**
     * The otters' group (2026-11-22, the spawning check list): its own, so neither the fish nor the bank's monitors fill
     * its places, cap 2 round a player (one otter alone or a pair, often a mother and her pup: real clawless otters live
     * mostly alone; was cap 6 in families of 2 to 4 until the user found too many, 2026-11-22, "they would destroy the
     * ecosystem"), friendly, removed past 128 blocks (my picks).
     */
    public static MobCategory riverOtter() {
        if (riverOtter == null) {
            riverOtter = MobCategory.valueOf("ANTCOLONIES_RIVER_OTTER");
        }
        return riverOtter;
    }

    /**
     * The bullfrogs' group (prey plan step 3, 2026-11-20, the spawning check list): its own, cap 4 round a player
     * (2026-11-20, the user found too many: was 12, the plan's), friendly, removed past 128 blocks.
     */
    public static MobCategory bullfrog() {
        if (bullfrog == null) {
            bullfrog = MobCategory.valueOf("ANTCOLONIES_BULLFROG");
        }
        return bullfrog;
    }

    /**
     * The fly clouds' group (fly clouds step 2, 2026-11-20, the spawning check list): its own, so neither the fish nor
     * anything else fills its places. Cap 6 round a player (my pick), friendly, removed past 128 blocks.
     */
    public static MobCategory flyCloud() {
        if (flyCloud == null) {
            flyCloud = MobCategory.valueOf("ANTCOLONIES_FLY_CLOUD");
        }
        return flyCloud;
    }

    /**
     * The small schooling fish's group (the barb, 2026-11-20, the spawning check list): a common fish kept near the
     * player, so never in a group with a rarer kind. Cap 40 round a player (my pick), friendly, removed past 128 blocks.
     */
    public static MobCategory riverSchool() {
        if (riverSchool == null) {
            riverSchool = MobCategory.valueOf("ANTCOLONIES_RIVER_SCHOOL");
        }
        return riverSchool;
    }

    /**
     * The big plant-eating fish's group (the distichodus, 2026-11-23, the spawning check list): a fish in groups of 2 to
     * 4, kept near the player, never sharing a cap with the common tilapia or barbs. Cap 8 round a player (the plan's),
     * friendly, removed past 128 blocks.
     */
    public static MobCategory riverGrazer() {
        if (riverGrazer == null) {
            riverGrazer = MobCategory.valueOf("ANTCOLONIES_RIVER_GRAZER");
        }
        return riverGrazer;
    }

    /** The river fish group (tilapia and catfish). */
    public static MobCategory riverFish() {
        if (riverFish == null) {
            riverFish = MobCategory.valueOf("ANTCOLONIES_RIVER_FISH");
        }
        return riverFish;
    }

    /**
     * The river hunters' group (the crocodile, 2026-11-15, the user's ask that crocodiles spawn by themselves): in the
     * river fish group they stood 1 pick in 19 against the tilapia and found the group's 60 places full, so hardly any
     * came. Their own group, cap 5 round a player (6 until the user asked for slightly fewer, 2026-11-17), each spawned alone and at least
     * {@code CrocodileEntity.SPAWN_APART} blocks from another crocodile, so they are mostly solitary.
     */
    public static MobCategory riverHunter() {
        if (riverHunter == null) {
            riverHunter = MobCategory.valueOf("ANTCOLONIES_RIVER_HUNTER");
        }
        return riverHunter;
    }

    private static MobCategory scrubHare;

    /**
     * The scrub hares' group (2026-11-28, the spawning check list): its own, so no river kind fills its places and it fills
     * none of theirs. Cap 8 round a player (a common animal on the land plan's ladder, though each lies alone and hidden
     * by day; drawn out to 48 blocks), each spawned alone, friendly, removed past 128 blocks (my picks).
     */
    public static MobCategory scrubHare() {
        if (scrubHare == null) {
            scrubHare = MobCategory.valueOf("ANTCOLONIES_SCRUB_HARE");
        }
        return scrubHare;
    }

    private static MobCategory rockPython;

    /**
     * The rock pythons' group (2026-12-02, the spawning check list): its own, so no common kind fills its places. Cap 1
     * round a player (a big, rare hunter: an 8-block snake), each spawned alone and never within 48 blocks of another
     * ({@code RockPythonEntity.SPAWN_APART}), friendly, removed past 128 blocks (my picks).
     */
    public static MobCategory rockPython() {
        if (rockPython == null) {
            rockPython = MobCategory.valueOf("ANTCOLONIES_ROCK_PYTHON");
        }
        return rockPython;
    }

    private static MobCategory savannaInsect;

    /**
     * The savanna insects' group (2026-12-05, {@code docs/plans/spiders-in-the-world.md} step 1, the spawning check list):
     * the armored ground cricket, the Picasso shield bug and the sun beetle together (the same kind of thing, all come and
     * go, none rare beside a kept one), so no other kind fills their places. Cap 40 round a player (about 20 crickets, 12
     * shield bugs and 8 beetles), friendly, spawned every tick; gone past 64 blocks, not 128 (my picks), so the spawner puts
     * them only 24 to 64 blocks from a player, where they are seen and the spiders hunt, never spread thin out to 128.
     */
    public static MobCategory savannaInsect() {
        if (savannaInsect == null) {
            savannaInsect = MobCategory.valueOf("ANTCOLONIES_SAVANNA_INSECT");
        }
        return savannaInsect;
    }

    private static MobCategory rhinocerosBeetle;

    /**
     * The rhinoceros beetles' group (2026-12-08, {@code docs/plans/prey-batch-2-game.md} step 2, the spawning check list):
     * its own, a rare kind never sharing a cap with the common insects. Cap 4 round a player (a few at the rotting wood
     * near you), friendly, spawned every tick; gone past 64 blocks like the other insects (their one number,
     * {@code PreyInsect.KEEP_NEAR}), my picks.
     */
    public static MobCategory rhinocerosBeetle() {
        if (rhinocerosBeetle == null) {
            rhinocerosBeetle = MobCategory.valueOf("ANTCOLONIES_RHINOCEROS_BEETLE");
        }
        return rhinocerosBeetle;
    }

    private static MobCategory dragonfly;

    /**
     * The dragonflies' group (2026-12-09, {@code docs/plans/prey-batch-2-game.md} step 3, the spawning check list): its
     * own, by still water only, never sharing a cap with the insects of the grass. A solo hunter met now and then (the user,
     * 2026-12-09: "a cool solo hunter you see once in a while"; was cap 6 spawned every tick, always about 6 round a
     * player by any water): cap 1 round a player, friendly, tried only every 20 seconds as Minecraft's land animals are
     * (the group is "persistent" to Minecraft, which changes only how often it is tried); one at a spot
     * ({@code DragonflyEntity.getMaxSpawnClusterSize}); gone past 64 blocks like the insects ({@code PreyInsect.KEEP_NEAR}).
     */
    public static MobCategory dragonfly() {
        if (dragonfly == null) {
            dragonfly = MobCategory.valueOf("ANTCOLONIES_DRAGONFLY");
        }
        return dragonfly;
    }

    private static MobCategory nightMoth;

    /**
     * The night moths' group (2026-12-09, {@code docs/plans/prey-batch-2-game.md} step 4, the spawning check list): its own,
     * never sharing a cap with the insects of the grass or the dragonflies of the water. Cap 4 round a player (a big moth is
     * met now and then, not in swarms), friendly, spawned every tick; gone past 64 blocks like the insects
     * ({@code PreyInsect.KEEP_NEAR}), my picks.
     */
    public static MobCategory nightMoth() {
        if (nightMoth == null) {
            nightMoth = MobCategory.valueOf("ANTCOLONIES_NIGHT_MOTH");
        }
        return nightMoth;
    }

    private static MobCategory waterBug;

    /**
     * The giant water bugs' group (2026-12-10, {@code docs/plans/giant-water-bug-game.md} step 5, the spawning check list):
     * its own, so neither the river's fish nor the dragonflies fill its places. Cap 2 round a player (the plan's: about 2
     * bugs by any water a player stands at, each up to about 4 meals a game day against the tadpoles' 16 and the barbs'
     * 40), friendly, tried every tick as the moths are; one at a spot ({@code GiantWaterBugEntity.getMaxSpawnClusterSize});
     * gone past 64 blocks like the insects ({@code PreyInsect.KEEP_NEAR}). My picks.
     */
    public static MobCategory waterBug() {
        if (waterBug == null) {
            waterBug = MobCategory.valueOf("ANTCOLONIES_WATER_BUG");
        }
        return waterBug;
    }

    private static MobCategory leopardTortoise;

    /**
     * The leopard tortoises' group (2026-12-10, {@code docs/plans/leopard-tortoise-game.md}, the spawning check list): its
     * own, so no common kind fills its places and it fills none of theirs. Cap 2 round a player (the land plan's
     * "sometimes" step: a slow, solitary animal met now and then), each spawned alone, friendly, removed past 128 blocks
     * (kept within 96, {@code LeopardTortoiseEntity.KEEP_NEAR}); my picks.
     */
    public static MobCategory leopardTortoise() {
        if (leopardTortoise == null) {
            leopardTortoise = MobCategory.valueOf("ANTCOLONIES_LEOPARD_TORTOISE");
        }
        return leopardTortoise;
    }

    private static MobCategory gemsbok;

    /**
     * The gemsboks' group: its own, so no other kind fills its places. Cap 6 round a player (one small herd in sight),
     * spawned in twos to fours, friendly, removed past 128 blocks (kept within 96, {@code GemsbokEntity.KEEP_NEAR}).
     * Only the deadwood flats' spawn list holds it (the user, 2026-12-19).
     */
    public static MobCategory gemsbok() {
        if (gemsbok == null) {
            gemsbok = MobCategory.valueOf("ANTCOLONIES_GEMSBOK");
        }
        return gemsbok;
    }

    private static MobCategory spottedHyena;

    /**
     * The spotted hyenas' group: its own, friendly, removed past 128 blocks (kept within 96, {@code
     * SpottedHyenaEntity.KEEP_NEAR}). The world sends one hyena and it brings its clan ({@code SpottedHyenaEntity.bringClan},
     * 3 to 5 grown and up to 2 cubs), so its cap of 2 round a player means: a new clan only when one or none is left.
     */
    public static MobCategory spottedHyena() {
        if (spottedHyena == null) {
            spottedHyena = MobCategory.valueOf("ANTCOLONIES_SPOTTED_HYENA");
        }
        return spottedHyena;
    }

    private static MobCategory vulture;

    /**
     * The vultures' group: its own, friendly, removed past 128 blocks (kept within 112, {@code VultureEntity.KEEP_NEAR}).
     * They come in flocks of 2 to 4; the cap of 2 round a player means a new flock only when one bird or none is left.
     */
    public static MobCategory vulture() {
        if (vulture == null) {
            vulture = MobCategory.valueOf("ANTCOLONIES_VULTURE");
        }
        return vulture;
    }

    private static MobCategory cheetah;

    /**
     * The cheetah's group: its own, one round a player, friendly, removed past 128 blocks (kept within 96, {@code
     * CheetahEntity.KEEP_NEAR}): a second hunter would take more impala than the herds bear ({@code docs/plans/cheetah.md}).
     */
    public static MobCategory cheetah() {
        if (cheetah == null) {
            cheetah = MobCategory.valueOf("ANTCOLONIES_CHEETAH");
        }
        return cheetah;
    }

    private static MobCategory honeyBadger;

    /**
     * The honey badgers' group (2026-12-12, {@code docs/plans/honey-badger-game.md}, the spawning check list): its own, so
     * no common kind fills its place. Cap 1 round a player (a lone, wide-ranging animal: the land plan's "rare" step),
     * spawned alone, friendly, removed past 128 blocks (kept within 96, {@code HoneyBadgerEntity.KEEP_NEAR}); my picks.
     */
    public static MobCategory honeyBadger() {
        if (honeyBadger == null) {
            honeyBadger = MobCategory.valueOf("ANTCOLONIES_HONEY_BADGER");
        }
        return honeyBadger;
    }

    private static MobCategory tadpole;

    /**
     * The tadpoles' group (the river tie-up, 2026-11-23, the spawning check list): its own, so its schools (6 to 10)
     * never fill the bullfrogs' 4 places or the barbs' 40. Cap 16 round a player (about two schools in the shallows;
     * my pick), friendly, removed past 128 blocks.
     */
    public static MobCategory tadpole() {
        if (tadpole == null) {
            tadpole = MobCategory.valueOf("ANTCOLONIES_TADPOLE");
        }
        return tadpole;
    }

    private static MobCategory bullShark;

    /**
     * The bull shark's group (2026-11-22, the spawning check list): its own, so no common river fish or crocodile fills
     * its places. Cap 2 round a player (the river zones keep one at most in a near-inland stretch), each spawned alone
     * and at least {@code BullSharkEntity.SPAWN_APART} blocks from another, removed past 128 blocks.
     */
    public static MobCategory bullShark() {
        if (bullShark == null) {
            bullShark = MobCategory.valueOf("ANTCOLONIES_BULL_SHARK");
        }
        return bullShark;
    }

    /**
     * The bed dwellers' group (the crab and the snail, 2026-11-16, BUGS 224: in the river fish group the tilapia, kept
     * near a player, filled the 60 places and took about 9 spawns in 10, so crabs and snails were hardly ever seen). Cap
     * 24 round a player (my pick), friendly, removed past 128 blocks like the fish.
     */
    public static MobCategory riverBed() {
        if (riverBed == null) {
            riverBed = MobCategory.valueOf("ANTCOLONIES_RIVER_BED");
        }
        return riverBed;
    }

    /**
     * The bank dwellers' group (the Nile monitor, 2026-11-17, the user's "between uncommon and rare, nearer uncommon"):
     * a group of its own so neither the fish nor the crocodiles fill its places, cap 2 round a player (4 until the user asked for rarer, 2026-11-17), each
     * spawned alone and at least {@code MonitorEntity.SPAWN_APART} blocks from another monitor, removed past 128 blocks.
     */
    public static MobCategory riverBank() {
        if (riverBank == null) {
            riverBank = MobCategory.valueOf("ANTCOLONIES_RIVER_BANK");
        }
        return riverBank;
    }
}
