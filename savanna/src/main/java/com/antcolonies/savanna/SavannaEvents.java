package com.antcolonies.savanna;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.ModEvents;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The savanna's game events (the split, step S4, out of the shared {@link ModEvents}): the termites' strength and
 * health, and the giant trees' fire, lightning, falls, days and bone meal.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class SavannaEvents {
    /** Step 5d: a fire appearing next to a giant tree chars its bark and scorches its leaves (and burns a raisin bush or a river lily). */
    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.tree.TreeFire.changed(level, event.getPos(), event.getState());
            com.antcolonies.savanna.block.bush.RaisinBushBlock.fireBeside(level, event.getPos(), event.getState());
            com.antcolonies.savanna.block.lily.RiverLilyBlock.fireBeside(level, event.getPos(), event.getState());
            com.antcolonies.savanna.block.plant.WoodlandPlants.fireBeside(level, event.getPos(), event.getState());
        }
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(SavannaEntities.TERMITE_KING.get(), TermiteKingEntity.createAttributes().build());
        event.put(SavannaEntities.TERMITE_QUEEN.get(), TermiteQueenEntity.createAttributes().build());
        event.put(SavannaEntities.TERMITE_WORKER.get(), TermiteWorkerEntity.createAttributes().build());
        event.put(SavannaEntities.TERMITE_MINOR_SOLDIER.get(), TermiteSoldierEntity.createMinorAttributes().build());
        event.put(SavannaEntities.TERMITE_MAJOR_SOLDIER.get(), TermiteSoldierEntity.createMajorAttributes().build());
        event.put(SavannaEntities.MATABELE_MAJOR.get(), com.antcolonies.savanna.entity.MatabeleEntity.createMajorAttributes().build());
        event.put(SavannaEntities.MATABELE_MINOR.get(), com.antcolonies.savanna.entity.MatabeleEntity.createMinorAttributes().build());
        event.put(SavannaEntities.MATABELE_QUEEN.get(), com.antcolonies.savanna.entity.MatabeleQueenEntity.createAttributes().build());
        event.put(SavannaEntities.TILAPIA.get(), com.antcolonies.savanna.animal.TilapiaEntity.createAttributes().build());
        event.put(SavannaEntities.CATFISH.get(), com.antcolonies.savanna.animal.CatfishEntity.createAttributes().build());
        event.put(SavannaEntities.CROCODILE.get(), com.antcolonies.savanna.animal.CrocodileEntity.createAttributes().build());
        event.put(SavannaEntities.BULL_SHARK.get(), com.antcolonies.savanna.animal.BullSharkEntity.createAttributes().build());
        event.put(SavannaEntities.MONITOR.get(), com.antcolonies.savanna.animal.MonitorEntity.createAttributes().build());
        event.put(SavannaEntities.HIPPO.get(), com.antcolonies.savanna.animal.HippoEntity.createAttributes().build());
        event.put(SavannaEntities.BUFFALO.get(), com.antcolonies.savanna.animal.BuffaloEntity.createAttributes().build());
        event.put(SavannaEntities.LION.get(), com.antcolonies.savanna.animal.LionEntity.maleAttributes().build());
        event.put(SavannaEntities.LIONESS.get(), com.antcolonies.savanna.animal.LionEntity.lionessAttributes().build());
        event.put(SavannaEntities.LION_CUB.get(), com.antcolonies.savanna.animal.LionEntity.cubAttributes().build());
        event.put(SavannaEntities.OTTER.get(), com.antcolonies.savanna.animal.OtterEntity.createAttributes().build());
        event.put(SavannaEntities.SCRUB_HARE.get(), com.antcolonies.savanna.animal.ScrubHareEntity.createAttributes().build());
        event.put(SavannaEntities.ROCK_PYTHON.get(), com.antcolonies.savanna.animal.RockPythonEntity.createAttributes().build());
        event.put(SavannaEntities.WARTHOG.get(), com.antcolonies.savanna.animal.WarthogEntity.createAttributes().build());
        event.put(SavannaEntities.LEOPARD_TORTOISE.get(), com.antcolonies.savanna.animal.LeopardTortoiseEntity.createAttributes().build());
        event.put(SavannaEntities.HONEY_BADGER.get(), com.antcolonies.savanna.animal.HoneyBadgerEntity.createAttributes().build());
        event.put(SavannaEntities.AFRICAN_ELEPHANT.get(), com.antcolonies.savanna.animal.AfricanElephantEntity.createAttributes().build());
        event.put(SavannaEntities.IMPALA.get(), com.antcolonies.savanna.animal.ImpalaEntity.createAttributes().build());
        event.put(SavannaEntities.GEMSBOK.get(), com.antcolonies.savanna.animal.GemsbokEntity.createAttributes().build());
        event.put(SavannaEntities.CHEETAH.get(), com.antcolonies.savanna.animal.CheetahEntity.createAttributes().build());
        event.put(SavannaEntities.VULTURE.get(), com.antcolonies.savanna.animal.VultureEntity.createAttributes().build());
        event.put(SavannaEntities.SPOTTED_HYENA.get(), com.antcolonies.savanna.animal.SpottedHyenaEntity.createAttributes().build());
        event.put(SavannaEntities.KING_BABOON_SPIDER.get(), com.antcolonies.savanna.animal.KingBaboonSpiderEntity.createAttributes().build());
        event.put(SavannaEntities.ARMORED_GROUND_CRICKET.get(), com.antcolonies.savanna.animal.ArmoredGroundCricketEntity.createAttributes().build());
        event.put(SavannaEntities.PICASSO_SHIELD_BUG.get(), com.antcolonies.savanna.animal.PicassoShieldBugEntity.createAttributes().build());
        event.put(SavannaEntities.SUN_BEETLE.get(), com.antcolonies.savanna.animal.SunBeetleEntity.createAttributes().build());
        event.put(SavannaEntities.SAVANNA_LOCUST.get(), com.antcolonies.savanna.animal.SavannaLocustEntity.createAttributes().build());
        event.put(SavannaEntities.RHINOCEROS_BEETLE.get(), com.antcolonies.savanna.animal.RhinocerosBeetleEntity.createAttributes().build());
        event.put(SavannaEntities.DRAGONFLY.get(), com.antcolonies.savanna.animal.DragonflyEntity.createAttributes().build());
        event.put(SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get(), com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity.createAttributes().build());
        event.put(SavannaEntities.CICADA.get(), com.antcolonies.savanna.animal.CicadaEntity.createAttributes().build());
        event.put(SavannaEntities.FIELD_CRICKET.get(), com.antcolonies.savanna.animal.FieldCricketEntity.createAttributes().build());
        event.put(SavannaEntities.GIANT_WATER_BUG.get(), com.antcolonies.savanna.animal.GiantWaterBugEntity.createAttributes().build());
        event.put(SavannaEntities.HONEY_BEE.get(), com.antcolonies.savanna.animal.HoneyBeeEntity.createAttributes().build());
        event.put(SavannaEntities.HONEY_BEE_QUEEN.get(), com.antcolonies.savanna.animal.HoneyBeeQueenEntity.createAttributes().build());
        event.put(SavannaEntities.MARTIAL_EAGLE.get(), com.antcolonies.savanna.animal.MartialEagleEntity.createAttributes().build());
        event.put(SavannaEntities.MARTIAL_EAGLE_CHICK.get(), com.antcolonies.savanna.animal.MartialEagleChickEntity.createAttributes().build());
        event.put(SavannaEntities.CRAB.get(), com.antcolonies.savanna.animal.CrabEntity.createAttributes().build());
        event.put(SavannaEntities.SNAIL.get(), com.antcolonies.savanna.animal.SnailEntity.createAttributes().build());
        event.put(SavannaEntities.BARB.get(), com.antcolonies.savanna.animal.BarbEntity.createAttributes().build());
        event.put(SavannaEntities.DISTICHODUS.get(), com.antcolonies.savanna.animal.DistichodusEntity.createAttributes().build());
        event.put(SavannaEntities.TADPOLE.get(), com.antcolonies.savanna.animal.TadpoleEntity.createAttributes().build());
        event.put(SavannaEntities.FLY_CLOUD.get(), com.antcolonies.savanna.animal.FlyCloudEntity.createAttributes().build());
        event.put(SavannaEntities.BULLFROG.get(), com.antcolonies.savanna.animal.BullfrogEntity.createAttributes().build());
    }

    /** Where the river animals may spawn (M9): the tilapia and the catfish in the savanna's rivers, pans and oxbows. */
    @SubscribeEvent
    public static void onSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        event.register(SavannaEntities.TILAPIA.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.TilapiaEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.CATFISH.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.CatfishEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.CROCODILE.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.CrocodileEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.BULL_SHARK.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.BullSharkEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.MONITOR.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.MonitorEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.OTTER.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.OtterEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.CRAB.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.CrabEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.SNAIL.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.SnailEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.BARB.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.BarbEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.DISTICHODUS.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.DistichodusEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.TADPOLE.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.TadpoleEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.BULLFROG.get(), net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.BullfrogEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.SCRUB_HARE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.ScrubHareEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.ROCK_PYTHON.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.RockPythonEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.LEOPARD_TORTOISE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.LeopardTortoiseEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.HONEY_BADGER.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.HoneyBadgerEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.GEMSBOK.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.GemsbokEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.SPOTTED_HYENA.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.SpottedHyenaEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.VULTURE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.VultureEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.CHEETAH.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.CheetahEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.FLY_CLOUD.get(), net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.FlyCloudEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // the three savanna insects (2026-12-05): inside a plant they hide in, on firm ground (PreyInsect.canSpawn)
        event.register(SavannaEntities.ARMORED_GROUND_CRICKET.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.PreyInsect::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.PICASSO_SHIELD_BUG.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.PreyInsect::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SavannaEntities.SUN_BEETLE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.PreyInsect::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // the locust (2026-12-08, docs/plans/prey-batch-2-game.md step 1): the insects' own rule, in a plant it hides in
        event.register(SavannaEntities.SAVANNA_LOCUST.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.PreyInsect::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // the rhinoceros beetle (2026-12-08, docs/plans/prey-batch-2-game.md step 2): at the ground's top by rotting wood
        event.register(SavannaEntities.RHINOCEROS_BEETLE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.RhinocerosBeetleEntity::canSpawnByWood),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // the dragonfly (2026-12-09, docs/plans/prey-batch-2-game.md step 3): any height in a column by still water, then
        // set down on a perch (DragonflyEntity.finalizeSpawn)
        event.register(SavannaEntities.DRAGONFLY.get(), net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.DragonflyEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // the death's-head hawk moth (2026-12-09, docs/plans/prey-batch-2-game.md step 4): at night in the air over dry
        // land, by day beside tree bark (DeathsHeadHawkMothEntity.canSpawn; it clings to the bark in finalizeSpawn)
        event.register(SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get(), net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // the giant water bug (2026-12-10, docs/plans/giant-water-bug-game.md step 5): any height in a column's still water
        // with a hang spot near, then set down on that spot (GiantWaterBugEntity.finalizeSpawn)
        event.register(SavannaEntities.GIANT_WATER_BUG.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, inBigSavanna(com.antcolonies.savanna.animal.GiantWaterBugEntity::canSpawn),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /**
     * The gate ({@link com.antcolonies.savanna.worldgen.BigSavanna}): the world itself spawns no river animal in a savanna
     * too small to live in; and the river zones ({@link com.antcolonies.savanna.worldgen.RiverZones}, 2026-11-21): none in
     * water shut off from the sky, and each kind only up to its share of its group's cap in its stretch of river; and the
     * lands' table ({@link com.antcolonies.savanna.animal.LandShares}): a land animal only up to its land's share. Eggs,
     * commands and buckets are not asked. (Hippos are not spawned by the world at all: new land places their pods.)
     */
    private static <T extends net.minecraft.world.entity.Entity> net.minecraft.world.entity.SpawnPlacements.SpawnPredicate<T> inBigSavanna(
            net.minecraft.world.entity.SpawnPlacements.SpawnPredicate<T> rule) {
        return (type, level, reason, pos, random) -> rule.test(type, level, reason, pos, random)
                && (reason != net.minecraft.world.entity.MobSpawnType.NATURAL && reason != net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION
                        || com.antcolonies.savanna.worldgen.BigSavanna.lives(level.getLevel(), level.getBiome(pos), pos.getX(), pos.getZ())
                                && com.antcolonies.savanna.worldgen.RiverZones.room(type, level, pos)
                                && com.antcolonies.savanna.animal.LandShares.room(type, level, pos));
    }

    /**
     * No vanilla mobs in the savanna (the user, 2026-11-21: room for the ecosystem's own animals): the spawn lists lose
     * them in {@code biome_modifier/no_vanilla_mobs.json} (chickens and armadillos stay), villages and patrols go by biome
     * tags; phantoms come from not sleeping, not from a list, so they are refused here over the savanna and its rivers.
     */
    @SubscribeEvent
    public static void onPhantoms(net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent event) {
        var land = event.getEntity().level().getBiome(event.getEntity().blockPosition());
        if (land.is(com.antcolonies.savanna.worldgen.RiverBankFeature.WATERS) || land.is(com.antcolonies.savanna.worldgen.Drylands.STEPPE_RIVER)) {
            event.setResult(net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent.Result.DENY);
        }
    }

    /**
     * An animal of ours a player puts on a lead is theirs: it is kept from then on, as one with a name tag is, also when it
     * is let off the lead in its pen (review R20-28: tied to a fence it was gone as soon as the player was 128 blocks off).
     */
    @SubscribeEvent
    public static void onDespawnCheck(net.neoforged.neoforge.event.entity.living.MobDespawnEvent event) {
        net.minecraft.world.entity.Mob mob = event.getEntity();
        if (mob.isLeashed() && !mob.isPersistenceRequired() && SavannaMod.MODID.equals(
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace())) {
            mob.setPersistenceRequired();
        }
    }

    /**
     * A falling tree left mid-fall, and lightning drawn to a big tree. (Chickens hunting termite workers, step 6c, were
     * taken out of the game by the user, 2026-11-25.)
     */
    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(com.antcolonies.savanna.tree.TreeFall.TAG)) {
            // A falling tree's display left by a stop in the middle of its fall: the tree is placed fallen instead.
            event.setCanceled(true);
            return;
        }
        if (!event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof net.minecraft.world.entity.LightningBolt bolt
                // Only the weather's own bolts (the user's call, 2026-11-26, review R7-12): a Channeling trident's bolt
                // has its thrower as its cause and strikes its mob.
                && bolt.getCause() == null
                && !level.getBlockState(bolt.blockPosition().below()).is(net.minecraft.world.level.block.Blocks.LIGHTNING_ROD)) {
            // Step 5e: a big savanna tree near the strike draws it to its top (a lightning rod still wins).
            net.minecraft.core.BlockPos to = com.antcolonies.savanna.tree.Forest.get(level).lightning(level, bolt.blockPosition());
            if (to != null) {
                bolt.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(to));
            }
        }
    }

    /** The giant trees' day (M7.5, {@code Forest}), after the colonies' clock each tick (as before the split). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLevelTick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.tree.Forest.tick(level);
            com.antcolonies.savanna.bee.HiveBook.tick(level);   // the hives' lives (the bees' plan, stage 2)
            com.antcolonies.savanna.bee.HiveDefence.tick(level); // their tempers: the warning and the eruption (stage 4)
            com.antcolonies.savanna.bee.HiveBees.tick(level);   // the real bees they send out (stage 3; stingers, stage 4)
            com.antcolonies.savanna.animal.InsectStock.tick(level); // the cicadas and field crickets kept round players
            com.antcolonies.savanna.weather.DrylandsWeather.tick(level); // the tumbleweeds and dust devils the drylands' wind sends past players
            long started = System.nanoTime();
            com.antcolonies.savanna.colony.DeadMounds.tick(level);
            long dead = System.nanoTime();
            com.antcolonies.savanna.colony.NewLandMounds.tick(level);
            long newLand = System.nanoTime();
            com.antcolonies.savanna.driver.life.WildDriverNests.tick(level);
            com.antcolonies.debug.Perf.other("new-land driver ants", System.nanoTime() - newLand);
            long view = System.nanoTime();
            com.antcolonies.savanna.command.RaidView.tick(level);
            com.antcolonies.debug.Perf.other("dead mounds", dead - started);
            com.antcolonies.debug.Perf.other("new-land mounds", newLand - dead);
            com.antcolonies.debug.Perf.other("raid view", System.nanoTime() - view);
        }
    }

    /** M8 raid rework R4: a block dug on a Matabele scent trail (or the ground under it) breaks the trail there. */
    @SubscribeEvent(priority = EventPriority.LOWEST) // (last: a break another mod or a claim stopped is no break; finding 7)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.colony.Raids.blockChangedNear(level, event.getPos());
            if (event.getState().is(com.antcolonies.savanna.registry.TreeBlocks.TREE_WOOD)) {
                if (event.getState().getBlock() instanceof com.antcolonies.savanna.block.LeadwoodLimbBlock) {
                    com.antcolonies.savanna.worldgen.DeadForestFeature.wake(level, event.getPos()); // (the dead forest's trees go into the tree book at the first chop)
                }
                com.antcolonies.savanna.tree.Forest.get(level).brokenAt(event.getPos()); // a giant tree cut through falls
            }
        }
    }

    /** A blast that takes a giant tree's wood is a chop too: the tree is looked at within a second (review R20-72; the dead forest's own is LeadwoodLimbBlock's). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlast(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.tree.Forest forest = com.antcolonies.savanna.tree.Forest.get(level);
            for (net.minecraft.core.BlockPos pos : event.getAffectedBlocks()) {
                if (level.getBlockState(pos).is(com.antcolonies.savanna.registry.TreeBlocks.TREE_WOOD)) {
                    forest.brokenAt(pos);
                }
            }
        }
    }

    /** M8 raid rework R4: a block put on a Matabele scent trail breaks the trail there. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.colony.Raids.blockChangedNear(level, event.getPos());
        }
    }

    /** The raid view forgets a player who leaves, and everyone when the server stops (the raid code review, finding 14). */
    /**
     * Held in a crocodile's jaws there is no stepping off (2026-11-15): the only way out is to hit it till it lets go,
     * or for it to let go itself. Only the held one's own step off is stopped, never a teleport or a change of game mode
     * (review R21-6, {@link com.antcolonies.savanna.animal.CrocodileEntity#stopsStepOff}).
     */
    @SubscribeEvent
    public static void onMount(net.neoforged.neoforge.event.entity.EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof com.antcolonies.savanna.animal.CrocodileEntity croc
                && croc.stopsStepOff(event.getEntityMounting())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogOut(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        com.antcolonies.savanna.command.RaidView.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        com.antcolonies.savanna.command.RaidView.clear();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (com.antcolonies.savanna.animal.BeeSwarm swarm : level.getEntities(
                    net.minecraft.world.level.entity.EntityTypeTest.forClass(com.antcolonies.savanna.animal.BeeSwarm.class), s -> true)) {
                swarm.settleNow(level);
            }
        }
    }

    /** A world closes (after its last save): the mounds of new land still on their way go into its book (review R8-11). */
    @SubscribeEvent
    public static void onLevelUnload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.colony.NewLandMounds.closing(level);
            com.antcolonies.savanna.tree.Forest.closing(level);
            com.antcolonies.savanna.bee.HiveBook.closing(level);
            com.antcolonies.savanna.driver.life.WildDriverNests.closing(level);
            com.antcolonies.savanna.tree.TreeHoles.closing(level);
        }
    }

    /** A chunk comes into the game: its giant trees the tree book does not know are written in (review R7-15). */
    @SubscribeEvent
    public static void onChunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            com.antcolonies.savanna.tree.Forest.chunkLoaded(level, event.getChunk());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        com.antcolonies.savanna.driver.nest.DriverNestCommands.clear();
        com.antcolonies.savanna.driver.hunt.Catch.clear();
        com.antcolonies.savanna.driver.hunt.BugInPieces.clear();
        com.antcolonies.savanna.driver.hunt.HelpCarryGoal.clear();
        com.antcolonies.savanna.colony.NewLandMounds.forgetAll();
        com.antcolonies.savanna.tree.Forest.forgetAll();
        com.antcolonies.savanna.worldgen.RiverSites.forgetAll();
        com.antcolonies.savanna.worldgen.BigSavanna.forget();
        com.antcolonies.savanna.worldgen.SiteBiomes.forget();
        com.antcolonies.savanna.bee.HiveBook.forgetAll();
        com.antcolonies.savanna.driver.life.WildDriverNests.forgetAll();
        com.antcolonies.savanna.tree.TreeHoles.forgetAll();
        com.antcolonies.savanna.bee.HiveBees.clear();
        com.antcolonies.savanna.bee.HiveDefence.clear();
        com.antcolonies.savanna.weather.DrylandsWeather.clear();
        com.antcolonies.savanna.animal.InsectStock.clear();
    }

    /** Bone meal on a giant savanna tree's seedling or young tree grows it a day's step (M7.5 step 4, {@code Forest}). */
    @SubscribeEvent
    public static void onUseOnBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getItemStack().is(net.minecraft.world.item.Items.BONE_MEAL)) {
            return;
        }
        if (com.antcolonies.savanna.tree.Forest.get(level).boneMeal(level, event.getPos())) {
            if (!event.getEntity().getAbilities().instabuild) {
                event.getItemStack().shrink(1);
            }
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    /** A Dry Grass item that places another look of the grass than dry (green, lush, clipped), named so it can be told apart. */
    private static ItemStack freshGrass(ItemStack stack, DryGrassBlock.Growth growth, String name) {
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(DryGrassBlock.GROWTH, growth));
        stack.set(DataComponents.ITEM_NAME, Component.translatable(name));
        return stack;
    }

    /** The savanna's rows in the creative menu, between the harvester's (their places keep today's order). */
    static void signUpCreativeTab() {
        ModEvents.addToCreativeTab(CreativeModeTabs.NATURAL_BLOCKS, 20, event -> {
            event.accept(SavannaItems.FORAGE_PILE);
            event.accept(SavannaItems.FUNGUS_COMB);
            event.accept(SavannaItems.DEAD_COMB);
            event.accept(SavannaItems.PREY_PILE);
            event.accept(SavannaItems.TERMITE_REMAINS);
            event.accept(SavannaItems.PARALYSED_TERMITE);
            event.accept(SavannaItems.TERMITE_MOUND);
            event.accept(SavannaItems.TERMITE_HOLE);
            event.accept(SavannaItems.TERMITE_SPIRE);
            event.accept(SavannaItems.TERMITE_MOUTH);
            event.accept(SavannaItems.TERMITE_RAMP);
            event.accept(SavannaItems.TERMITE_TUNNEL);
            // Dry Grass placed by hand is dry; the green ones are for watching it dry out.
            event.accept(SavannaItems.DRY_GRASS);
            event.accept(freshGrass(SavannaItems.DRY_GRASS.toStack(), DryGrassBlock.Growth.GREEN, "block.antcolonies.dry_grass.green"));
            event.accept(freshGrass(SavannaItems.DRY_GRASS.toStack(), DryGrassBlock.Growth.LUSH, "block.antcolonies.dry_grass.lush"));
            event.accept(freshGrass(SavannaItems.DRY_GRASS.toStack(), DryGrassBlock.Growth.CLIPPED, "block.antcolonies.dry_grass.clipped"));
            event.accept(SavannaItems.TALL_DRY_GRASS);
            event.accept(freshGrass(SavannaItems.TALL_DRY_GRASS.toStack(), DryGrassBlock.Growth.GREEN, "block.antcolonies.tall_dry_grass.green"));
            event.accept(freshGrass(SavannaItems.TALL_DRY_GRASS.toStack(), DryGrassBlock.Growth.LUSH, "block.antcolonies.tall_dry_grass.lush"));
            event.accept(SavannaItems.ROSE_PLUME_GRASS);
            event.accept(SavannaItems.TALL_ROSE_PLUME_GRASS);
            event.accept(SavannaItems.WINE_GRASS);
        });
        ModEvents.addToCreativeTab(CreativeModeTabs.NATURAL_BLOCKS, 40, event -> {
            event.accept(SavannaItems.RIVER_LILY_CORM);
            event.accept(SavannaItems.IMPALA_LILY_SEED);
            event.accept(SavannaItems.SODOM_APPLE_SEEDS);
            event.accept(SavannaItems.LIONS_EAR_SEEDS);
            event.accept(SavannaItems.SUN_DAISY_SEEDS);
            event.accept(SavannaItems.AFRICAN_LILY_RHIZOME);
            event.accept(SavannaItems.WOODLAND_BUSH_SEEDS);
            event.accept(SavannaItems.NATAL_PLUM_SEEDS);
            event.accept(SavannaItems.KEI_APPLE_SEEDS);
            event.accept(SavannaItems.POPCORN_CASSIA_SEEDS);
            event.accept(SavannaItems.BLACK_THORN_SEEDS);
            event.accept(SavannaItems.SICKLE_BUSH_SEEDS);
            event.accept(SavannaItems.FLAME_LILY_TUBER);
            event.accept(SavannaItems.BLUE_NILE_LOTUS_RHIZOME);
            event.accept(SavannaItems.HORNED_MELON_SEEDS);
            event.accept(SavannaItems.HORNED_MELON);
            event.accept(SavannaItems.HORNED_MELON_SLICE);
            event.accept(SavannaItems.FALLEN_BRANCH);
            event.accept(SavannaItems.DEAD_WOOD);
            event.accept(SavannaItems.MUD_CRUST);
            event.accept(SavannaItems.SILT);
            event.accept(SavannaItems.WET_SILT);
            event.accept(SavannaItems.RIVER_MUD);
            event.accept(SavannaItems.CLEAR_GLASS);
            event.accept(SavannaItems.HANGING_HIVE);
            event.accept(SavannaItems.ACACIA_CAVITY_HIVE);
            event.accept(SavannaItems.BAOBAB_CAVITY_HIVE);
            event.accept(SavannaItems.SAVANNA_MUD);
            event.accept(SavannaItems.STRAW_TURF);
            event.accept(SavannaItems.STEPPE_TURF);
            event.accept(SavannaItems.OCHRE_EARTH);
            event.accept(SavannaItems.STONY_EARTH);
            event.accept(SavannaItems.RED_EARTH);
            event.accept(SavannaItems.ROOTED_RED_EARTH);
            event.accept(SavannaItems.SAVANNA_ROOTED_DIRT);
            event.accept(SavannaItems.TREE_ROOTS);
            event.accept(SavannaItems.RED_EARTH_PEBBLE);
            event.accept(SavannaItems.RED_DUST_EARTH);
            event.accept(SavannaItems.RED_DUST_TRACKS);
            event.accept(SavannaItems.RED_DUST_DRIFT);
            event.accept(SavannaItems.DUST_EARTH);
            event.accept(SavannaItems.HARDPAN_FLAT);
            event.accept(SavannaItems.HARDPAN_CRACKED);
            event.accept(SavannaItems.PEBBLE_GRIT);
            event.accept(SavannaItems.STEPPE_GRIT);
            event.accept(SavannaItems.BEDROCK_PAVEMENT);
            event.accept(SavannaItems.WET_GRANITE);
            event.accept(SavannaItems.STEPPE_RIVERBED);
            event.accept(SavannaItems.ROCK_POOL);
            event.accept(SavannaItems.DUST_DRIFT);
            event.accept(SavannaItems.ALKALI_PAN_CLAY);
            event.accept(SavannaItems.ALKALI_PAN_TRACKS_HOOF);
            event.accept(SavannaItems.ALKALI_PAN_TRACKS_PAW);
            event.accept(SavannaItems.BUFFALO_SKULL);
            event.accept(SavannaItems.BUFFALO_RIBCAGE);
            event.accept(SavannaItems.SAVANNA_BONES_SCATTER);
            event.accept(SavannaItems.SAVANNA_STONE);
            event.accept(SavannaItems.SAVANNA_STONE_SLAB);
            event.accept(SavannaItems.SAVANNA_COBBLES);
            event.accept(SavannaItems.LEADWOOD_DEAD_WOOD);
            event.accept(SavannaItems.LEADWOOD_DEAD_STUMP);
            event.accept(SavannaItems.LEADWOOD_BARK_CURLS);
            event.accept(SavannaItems.LEADWOOD_BROKEN_BOUGH);
            event.accept(SavannaItems.SILVER_HOLLOW_LOG);
            event.accept(SavannaItems.CARRION_STARFISH);
            event.accept(SavannaItems.CARRION_STARFISH_SEEDS);
            event.accept(SavannaItems.ALKALI_SAMPHIRE);
            event.accept(SavannaItems.ALKALI_SAMPHIRE_SPRIG);
            event.accept(SavannaItems.BALLOON_MILKWEED);
            event.accept(SavannaItems.BALLOON_MILKWEED_SEEDS);
            event.accept(SavannaItems.MILKWEED_SILK);
            event.accept(SavannaItems.ALKALI_SALT_LICK);
            event.accept(SavannaItems.PAN_SALT_CHUNK);
            event.accept(SavannaItems.MUD_CRUST_PLATES);
            event.accept(SavannaItems.DESERT_ROSE);
            event.accept(SavannaItems.DESERT_ROSE_CRYSTAL);
            event.accept(SavannaItems.TSAMMA_MELON_SEEDS);
            event.accept(SavannaItems.TSAMMA_MELON);
            event.accept(SavannaItems.TSAMMA_MELON_SLICE);
            event.accept(SavannaItems.DEVILS_CLAW_SEEDS);
            event.accept(SavannaItems.DEVILS_CLAW_POD);
            event.accept(SavannaItems.KALAHARI_TRUFFLE);
            event.accept(SavannaItems.ROASTED_KALAHARI_TRUFFLE);
            event.accept(SavannaItems.SLICED_KALAHARI_TRUFFLE);
            event.accept(SavannaItems.SAVANNA_ALOE);
            event.accept(SavannaItems.SANSEVIERIA);
            event.accept(SavannaItems.RESURRECTION_BUSH);
            event.accept(SavannaItems.KOPJE_RAIN_LILY_BULB);
            event.accept(SavannaItems.KOPJE_BERRY_SHRUB);
            event.accept(SavannaItems.KOPJE_BERRY);
            event.accept(SavannaItems.SILVER_BUSHMAN_GRASS);
            event.accept(SavannaItems.GRANITE_LICHEN);
            event.accept(SavannaItems.SHEPHERDS_TREE_SEEDLING);
            event.accept(SavannaItems.SHEPHERDS_TREE_LOG);
            event.accept(SavannaItems.SHEPHERDS_TREE_DEAD_WOOD);
            event.accept(SavannaItems.SHEPHERDS_TREE_PLANKS);
            event.accept(SavannaItems.SHEPHERDS_TREE_LEAVES);
            event.accept(SavannaItems.SHEPHERDS_TREE_FALLEN_BRANCH);
            event.accept(SavannaItems.CORKWOOD_SEEDLING);
            event.accept(SavannaItems.CORKWOOD_LOG);
            event.accept(SavannaItems.CORKWOOD_DEAD_WOOD);
            event.accept(SavannaItems.CORKWOOD_PLANKS);
            event.accept(SavannaItems.CORKWOOD_LEAVES);
            event.accept(SavannaItems.CORKWOOD_FALLEN_BRANCH);
            event.accept(SavannaItems.ROCK_FIG_SEEDLING);
            event.accept(SavannaItems.ROCK_FIG_LOG);
            event.accept(SavannaItems.ROCK_FIG_DEAD_WOOD);
            event.accept(SavannaItems.ROCK_FIG_PLANKS);
            event.accept(SavannaItems.ROCK_FIG_LEAVES);
            event.accept(SavannaItems.ROCK_FIG_FALLEN_BRANCH);
            SavannaItems.RIVER_TREES.forEach(event::accept);
            event.accept(SavannaItems.WATERBERRY);
            event.accept(SavannaItems.KOPJE_ROCK_ART);
            event.accept(SavannaItems.KOPJE_ROCK_GONG);
            event.accept(SavannaItems.ROCK_FIG_CAVE_ROOT);
            event.accept(SavannaItems.GROTTO_FERN);
            event.accept(SavannaItems.GROTTO_MOSS);
            event.accept(SavannaItems.KOPJE_SALT_VEIN);
            event.accept(SavannaItems.KOPJE_MINERAL_SALT);
            event.accept(SavannaItems.TRAVERTINE_RIMSTONE);
            event.accept(SavannaItems.TRAVERTINE_RIMSTONE_SLAB);
            event.accept(SavannaItems.WET_TRAVERTINE);
            event.accept(SavannaItems.KOPJE_SALT_PILLAR);
            event.accept(SavannaItems.KOPJE_SALT_CRUST);
            event.accept(SavannaItems.CAVE_SEEP_CURTAIN);
            event.accept(SavannaItems.SEEP_CRESS);
            event.accept(SavannaItems.ROCK_FIG_FRUIT);
            event.accept(SavannaItems.MOPANE_SEEDLING);
            event.accept(SavannaItems.MOPANE_LOG);
            event.accept(SavannaItems.MOPANE_WOOD);
            event.accept(SavannaItems.MOPANE_LOG_RUBBED);
            event.accept(SavannaItems.MOPANE_DEAD_WOOD);
            event.accept(SavannaItems.MOPANE_PLANKS);
            event.accept(SavannaItems.MOPANE_LEAVES);
            event.accept(SavannaItems.MOPANE_FALLEN_BRANCH);
            event.accept(SavannaItems.MOPANE_LEAF_LITTER);
            event.accept(SavannaItems.THORNVELD_TWIGS);
            event.accept(SavannaItems.MATCHSTICK_MISTLETOE);
            event.accept(SavannaItems.ALGAE);
            event.accept(SavannaItems.REEDS);
            event.accept(SavannaItems.HIPPO_GRASS);
            event.accept(SavannaItems.HIPPO_GRASS_CLUMP);
            event.accept(SavannaItems.SCRAPS);
            event.accept(SavannaItems.CROC_DROPPINGS);
            event.accept(SavannaItems.CRAB_SHELL);
            event.accept(SavannaItems.TILAPIA_NEST);
            event.accept(SavannaItems.SNAIL_EGGS);
            event.accept(SavannaItems.CATFISH_EGGS);
            event.accept(SavannaItems.FROG_EGGS);
            event.accept(SavannaItems.CROCODILE_NEST);
            event.accept(SavannaItems.EAGLE_EYRIE);
            event.accept(SavannaItems.EAGLE_STICK);
            event.accept(SavannaItems.EAGLE_EGG);
            SavannaItems.RIVER_SAND.forEach(event::accept);
            event.accept(SavannaItems.RIVER_PEBBLES);
            // The giant savanna trees' blocks (M7.5).
            SavannaItems.TREE_ITEMS.forEach(event::accept);
            SavannaItems.WOOD_ITEMS.forEach(items -> items.all().forEach(event::accept));
        });
        ModEvents.addToCreativeTab(CreativeModeTabs.INGREDIENTS, 20, event -> {
            event.accept(SavannaItems.FORAGE);
            event.accept(SavannaItems.FUNGUS_NODULE);
            event.accept(SavannaItems.GREEN_FIG);
            event.accept(SavannaItems.GREEN_DOUM_NUT);
        });
        ModEvents.addToCreativeTab(CreativeModeTabs.FOOD_AND_DRINKS, 20, event -> {
            event.accept(SavannaItems.TERMITOMYCES);
            event.accept(SavannaItems.COOKED_TERMITOMYCES);
            event.accept(SavannaItems.FIG);
            event.accept(SavannaItems.DOUM_NUT);
            event.accept(SavannaItems.RAISIN_BERRIES);
            event.accept(SavannaItems.RAISINS);
            event.accept(SavannaItems.NATAL_PLUM);
            event.accept(SavannaItems.KEI_APPLE);
            event.accept(SavannaItems.SODOM_APPLE);
            event.accept(SavannaItems.TILAPIA);
            event.accept(SavannaItems.COOKED_TILAPIA);
            event.accept(SavannaItems.CATFISH);
            event.accept(SavannaItems.COOKED_CATFISH);
        });
        ModEvents.addToCreativeTab(CreativeModeTabs.TOOLS_AND_UTILITIES, 20, event -> event.accept(SavannaItems.TILAPIA_BUCKET));
        ModEvents.addToCreativeTab(CreativeModeTabs.SPAWN_EGGS, 20, event -> {
            event.accept(SavannaItems.TERMITE_QUEEN_SPAWN_EGG);
            event.accept(SavannaItems.TERMITE_KING_SPAWN_EGG);
            event.accept(SavannaItems.TERMITE_WORKER_SPAWN_EGG);
            event.accept(SavannaItems.TERMITE_MINOR_SOLDIER_SPAWN_EGG);
            event.accept(SavannaItems.TERMITE_MAJOR_SOLDIER_SPAWN_EGG);
            event.accept(SavannaItems.MATABELE_MAJOR_SPAWN_EGG);
            event.accept(SavannaItems.MATABELE_MINOR_SPAWN_EGG);
            event.accept(SavannaItems.MATABELE_QUEEN_SPAWN_EGG);
            event.accept(SavannaItems.TILAPIA_SPAWN_EGG);
            event.accept(SavannaItems.CATFISH_SPAWN_EGG);
            event.accept(SavannaItems.CROCODILE_SPAWN_EGG);
            event.accept(SavannaItems.BULL_SHARK_SPAWN_EGG);
            event.accept(SavannaItems.MONITOR_SPAWN_EGG);
            event.accept(SavannaItems.HIPPO_SPAWN_EGG);
            event.accept(SavannaItems.BUFFALO_SPAWN_EGG);
            event.accept(SavannaItems.LION_SPAWN_EGG);
            event.accept(SavannaItems.LIONESS_SPAWN_EGG);
            event.accept(SavannaItems.LION_CUB_SPAWN_EGG);
            event.accept(SavannaItems.OTTER_SPAWN_EGG);
            event.accept(SavannaItems.SCRUB_HARE_SPAWN_EGG);
            event.accept(SavannaItems.ROCK_PYTHON_SPAWN_EGG);
            event.accept(SavannaItems.WARTHOG_SPAWN_EGG);
            event.accept(SavannaItems.LEOPARD_TORTOISE_SPAWN_EGG);
            event.accept(SavannaItems.HONEY_BADGER_SPAWN_EGG);
            event.accept(SavannaItems.AFRICAN_ELEPHANT_SPAWN_EGG);
            event.accept(SavannaItems.IMPALA_SPAWN_EGG);
            event.accept(SavannaItems.GEMSBOK_SPAWN_EGG);
            event.accept(SavannaItems.CHEETAH_SPAWN_EGG);
            event.accept(SavannaItems.VULTURE_SPAWN_EGG);
            event.accept(SavannaItems.SPOTTED_HYENA_SPAWN_EGG);
            event.accept(SavannaItems.KING_BABOON_SPIDER_SPAWN_EGG);
            event.accept(SavannaItems.ARMORED_GROUND_CRICKET_SPAWN_EGG);
            event.accept(SavannaItems.PICASSO_SHIELD_BUG_SPAWN_EGG);
            event.accept(SavannaItems.SUN_BEETLE_SPAWN_EGG);
            event.accept(SavannaItems.SAVANNA_LOCUST_SPAWN_EGG);
            event.accept(SavannaItems.RHINOCEROS_BEETLE_SPAWN_EGG);
            event.accept(SavannaItems.DRAGONFLY_SPAWN_EGG);
            event.accept(SavannaItems.DEATHS_HEAD_HAWK_MOTH_SPAWN_EGG);
            event.accept(SavannaItems.CICADA_SPAWN_EGG);
            event.accept(SavannaItems.FIELD_CRICKET_SPAWN_EGG);
            event.accept(SavannaItems.GIANT_WATER_BUG_SPAWN_EGG);
            event.accept(SavannaItems.MARTIAL_EAGLE_SPAWN_EGG);
            event.accept(SavannaItems.MARTIAL_EAGLE_CHICK_SPAWN_EGG);
            event.accept(SavannaItems.CRAB_SPAWN_EGG);
            event.accept(SavannaItems.SNAIL_SPAWN_EGG);
            event.accept(SavannaItems.BARB_SPAWN_EGG);
            event.accept(SavannaItems.DISTICHODUS_SPAWN_EGG);
            event.accept(SavannaItems.TADPOLE_SPAWN_EGG);
            event.accept(SavannaItems.FLY_CLOUD_SPAWN_EGG);
            event.accept(SavannaItems.BULLFROG_SPAWN_EGG);
        });
    }
}
