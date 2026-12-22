package com.antcolonies.savanna.colony;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.ColonyNews;
import com.antcolonies.colony.ColonyPart;
import com.antcolonies.colony.ColonyParts;
import com.antcolonies.colony.ColonyQuestions;
import com.antcolonies.colony.Population;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.antcolonies.colony.ColonyParts.Type;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The savanna's colony parts (the split, step S3, {@code docs/plans/mod-split.md}): the termites' galleries, mound,
 * fungus garden, soldiers, alarm and the rest, signed up in the shared parts registry ({@link ColonyParts#register})
 * after the shared parts, in today's order. A species file lists the ones its colonies have under {@code "parts"}.
 */
public final class SavannaParts {
    /** The split, step S2: termites underground, the web of galleries round the nest (was held by the nest; same ticks, same save). */
    public static final Type<Galleries> GALLERIES = listed("galleries", Galleries::new, part -> part
            .ticks(90, Galleries::tick)
            .ticksAway(20, Galleries::tickAway)
            .plugs(ColonyHooks.UNDERGROUND, 10, galleries -> galleries) // asked only while switched on (Colony#underground)
            .plugs(ColonyHooks.FEEDING_WAYS, 10, galleries -> FeedingGallery.WAYS) // (switched on or not, as before)
            .plugs(ColonyHooks.LIST_HOLES, 10, galleries -> galleries::describe)
            .hears(ColonyNews.COLONY_ENDED, 30, (galleries, level, news) -> // M8 1a part 3: its holes, mud and galleries weather
                    DeadWorks.colonyEnded(level, galleries.colony, news.center()))
            .saves(Galleries::save, Galleries::load));
    public static final Type<KingCare> KING_CARE = listed("king_care", KingCare::new, part -> part
            .ticks(25, KingCare::tickSuccession).ticksAway(25, KingCare::tickSuccessionAway)
            .plugs(ColonyHooks.CO_FOUNDERS, 10, king -> new ColonyHooks.CoFounders() { // he digs beside the queen and seals them in
                @Override
                public int count() {
                    return king.isAlive() ? 1 : 0;
                }

                @Override
                public boolean isOne(com.antcolonies.entity.AbstractAntEntity insect) {
                    return insect instanceof com.antcolonies.savanna.entity.TermiteKingEntity;
                }

                @Override
                public String caste() {
                    return com.antcolonies.savanna.entity.TermiteKingEntity.CASTE;
                }
            })
            .plugs(ColonyHooks.AWAY_BESIDE_QUEEN, 10, king -> king::liveAway) // his hunger clock runs on while away
            .plugs(ColonyHooks.NURSE_FEEDS, 10, king -> king::fedAway) // the nurses feed him while away, after the queen
            .saves(KingCare::save, KingCare::load));
    public static final Type<Mound> MOUND = listed("mound", Mound::new, part -> part
            .ticks(30, Mound::tick)
            .ticksAway(5, Mound::keepShapes) // (its plan asked for before the player is there)
            .hears(ColonyNews.BLOCK_DUG, 10, (mound, level, news) -> mound.blockDug(level, news.where()))
            .hears(ColonyNews.COLONY_ENDED, 10, (mound, level, news) -> // M8 1a: it stays, dead, and wears down
                    DeadMounds.get(level).addMound(level, news.colony(), news.center(), mound.partsNow(level)))
            .plugs(ColonyHooks.AWAY_BUILDER, 20, MoundAwayBuilding::new) // the dug soil and the mound built up, on return
            .plugs(ColonyHooks.DUG_SOIL, 10, mound -> new ColonyHooks.DugSoil() { // one pellet per layer of a mound block from each dug block
                @Override
                public boolean takesPellet(ServerLevel level, BlockPos target, java.util.UUID digger) {
                    return mound.numbers() != null && mound.takePellet(level, target, digger);
                }

                @Override
                public net.minecraft.world.level.block.state.BlockState pellet(net.minecraft.world.level.block.state.BlockState dug) {
                    return dug.getBlock() instanceof com.antcolonies.savanna.block.TermiteMoundBlock || dug.getBlock() instanceof com.antcolonies.savanna.block.TermiteHoleBlock
                            || dug.getBlock() instanceof com.antcolonies.savanna.block.MudCrustBlock
                            ? com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_MOUND.get().defaultBlockState() : dug;
                }
            })
            .answers(ColonyQuestions.BUILDS_OVER_NEST, 10, (mound, level, nothing) -> mound.numbers() != null)
            .answers(ColonyQuestions.BUILDING_OVER_NEST, 10, (mound, level, nothing) -> mound.isActive())
            .answers(ColonyQuestions.CLEAR_JOB, 10, Mound::isClearJob) // its own soil where it must be hollow
            .answers(ColonyQuestions.STRUCTURE_TUNNEL, 10, (mound, level, pos) -> mound.getGalleries(level).contains(pos))
            .plugs(ColonyHooks.LIST_BUILDING, 10, mound -> mound::describe)
            .plugs(ColonyHooks.CRUST, 10, mound -> com.antcolonies.savanna.registry.SavannaBlocks.MUD_CRUST.get())
            .plugs(ColonyHooks.STRUCTURE, 10, mound -> new ColonyHooks.Structure() {
                @Override
                public boolean placeGardenBed(Level level, BlockPos bed, net.minecraft.world.level.block.state.BlockState heap) {
                    return com.antcolonies.savanna.sandbox.TermiteSandboxSession.press(level, mound.colony(), bed, heap);
                }

                @Override
                public boolean placeForagingPlug(Level level, BlockPos hole, net.minecraft.world.level.block.state.BlockState soil) {
                    return com.antcolonies.savanna.sandbox.TermiteSandboxSession.press(level, mound.colony(), hole, soil);
                }

                @Override
                public Map<BlockPos, MoundPlan.Part> parts(Level level) {
                    return mound.getParts(level);
                }

                @Override
                public void addInside(Level level, Set<BlockPos> cells, Set<BlockPos> channels) {
                    mound.addInside(level, cells, channels);
                }

                @Override
                public float mouthTripChance() {
                    return mound.numbers() == null ? 1.0F : mound.numbers().chimneyTripChance(); // the mound's own numbers (T1)
                }

                @Override
                public boolean isChannel(net.minecraft.world.level.block.state.BlockState state) {
                    return MoundReach.channelKind(state) != null;
                }

                @Override
                public List<BlockPos> tunnels(Level level) {
                    return Phase8HomeRoute.structureTunnels(level, mound.colony(), mound.getGalleries(level));
                }

                @Override
                public BlockPos digTarget(Level level, java.util.UUID digger) {
                    return mound.findDigTarget(level, digger);
                }
            })
            .saves(Mound::save, Mound::load)
            .sample(Mound::fillForTests));
    public static final Type<ClosedHoles> CLOSED_HOLES = listed("closed_holes", ClosedHoles::new, part -> part
            .ticks(180, ClosedHoles::tick)
            .answers(ColonyQuestions.KEEP_OFF, 20, ClosedHoles::keepsOff) // where members were attacked
            .answers(ColonyQuestions.HOLE_KEPT_SHUT, 10, ClosedHoles::isClosed) // closed for danger or left for good
            .answers(ColonyQuestions.ANY_HOLE_KEPT_SHUT, 10, (closed, level, nothing) -> closed.anyClosed(level))
            .answers(ColonyQuestions.NO_GALLERY_THROUGH, 10, ClosedHoles::keepsGalleriesOff) // not toward an attack
            .plugs(ColonyHooks.LIST_DANGER, 10, closed -> closed::describe)
            .saves(ClosedHoles::save, ClosedHoles::load)
            .sample(ClosedHoles::fillForTests));
    public static final Type<HiddenTrips> HIDDEN_TRIPS = listed("hidden_trips", HiddenTrips::new, part -> part
            .plugs(ColonyHooks.HIDDEN_AWAY, 10, trips -> new ColonyHooks.HiddenAway() {
                @Override
                public void checkInterruptions(ServerLevel level) {
                    trips.checkInterruptions(level);
                }

                @Override
                public int travelling(String caste) {
                    return trips.travelling(caste);
                }

                @Override
                public boolean anyWalksThrough(Set<BlockPos> cells) {
                    return trips.anyWalksThrough(cells);
                }

                @Override
                public com.antcolonies.nav.HiddenWays ways(ServerLevel level) {
                    return trips.ways(level);
                }
            })
            .plugs(ColonyHooks.LIST_HOLES, 20, trips -> level -> trips.describe())
            .ticks(100, HiddenTrips::tick)
            .ticksAway(10, HiddenTrips::tickAway)
            .saves(HiddenTrips::save, HiddenTrips::load)
            .sample(HiddenTrips::fillForTests));
    public static final Type<FoodCycle> FOOD_CYCLE = listed("food_cycle", FoodCycle::new,
            part -> part.ticks(22, FoodCycle::tickDevelopment).ticksAway(22, FoodCycle::tickDevelopmentAway)
                    .plugs(ColonyHooks.NURSE_CARE, 10, FoodCycle::nutrition)
                    .answers(ColonyQuestions.TRIAL_COVERED_SURVEY, 10, (cycle, level, none) -> cycle.defenseSurvey())
                    .saves(FoodCycle::save, FoodCycle::load));

    public static final Type<FungusGarden> FUNGUS_GARDEN = listed("fungus_garden", FungusGarden::new, part -> part
            .ticks(20, FungusGarden::grow)
            .hears(ColonyNews.HEAP_GONE, 10, (garden, level, news) -> garden.loseNodules(news.nodules())) // a comb eaten right down: its nodules go with it
            .hears(ColonyNews.COLONY_ENDED, 20, (garden, level, news) -> // M8 1a: Xylaria takes the dead garden
                    DeadMounds.get(level).addCombs(level, news.colony(), news.center(), garden.combsAtEnd(level)))
            .plugs(ColonyHooks.AWAY_AFTER_NURSES, 10, garden -> new GardenAway(garden)::grow) // nodules grow and the comb ages while away
            .plugs(ColonyHooks.LOOK_ON_LEAVING, 10, garden -> garden::look) // the comb counted as the colony goes away far (BUGS 146)
            .answers(ColonyQuestions.NOTHING_TO_EAT_IN_STORE, 10, (garden, level, nothing) -> garden.oldKnown() <= 0) // no old layer as far as the brain knows
            .plugs(ColonyHooks.NURSE_FOOD, 10, garden -> garden) // fungus nodules
            .plugs(com.antcolonies.colony.FoodStore.PROCESSING, 10, garden -> garden)
            .plugs(ColonyHooks.GARDEN, 10, garden -> new ColonyHooks.Garden() {
                @Override
                public List<BlockPos> beds(Level level) {
                    return garden.getCombs(level);
                }

                @Override
                public ColonyHooks.Ages age(ServerLevel level, List<net.minecraft.world.phys.Vec3> eyes, ColonyHooks.Ages owed, int most) {
                    return garden.age(level, eyes, owed, most);
                }
            })
            .plugs(ColonyHooks.LIST_FOOD, 10, garden -> garden::describe)
            .saves(FungusGarden::save, FungusGarden::load)
            .sample(FungusGarden::fillForTests));
    public static final Type<Mushrooms> MUSHROOMS = listed("mushrooms", Mushrooms::new, part -> part
            .ticks(50, Mushrooms::tick)
            .notSaved("only the weather at the last look and the last flush, for the colony list"));
    public static final Type<Soldiers> SOLDIERS = listed("soldiers", Soldiers::new, part -> part
            .plugs(ColonyHooks.CASTES, 10, soldiers -> new ColonyHooks.Castes() {
                @Override
                public Brood.WorkerPath foundingWorker(Colony colony, int ordinal, boolean recovery) {
                    if (colony.version() != TERMITE_TRIAL) return null;
                    // One of each first. Choose the other male's slot once per colony, independent of losses.
                    int otherMale = 3 + Math.floorMod(colony.getId().hashCode(), 3);
                    return ordinal == 2 || (!recovery && ordinal == otherMale)
                            ? Brood.WorkerPath.MALE_SECOND : Brood.WorkerPath.FEMALE_FIRST;
                }

                @Override
                public boolean firstSoldierTrial() {
                    return soldiers.firstSoldierTrial();
                }

                @Override
                public Brood.WorkerPath streamEggPath(int ordinal) {
                    return soldiers.streamEggPath(ordinal);
                }

                @Override
                public Brood.WorkerPath trialSoldierPath(String caste) {
                    return soldiers.trialSoldierPath(caste);
                }

                @Override
                public boolean strictTrialBodyCap() {
                    return soldiers.strictTrialBodyCap();
                }

                @Override
                public List<String> castes() {
                    return List.of(com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.MINOR.caste(), com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.MAJOR.caste());
                }

                @Override
                public int mealFor(String caste) {
                    return soldiers.mealFor(com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.byCaste(caste));
                }

                @Override
                public int mealIntervalTicks(String caste) {
                    return soldiers.numbers() == null ? 0 : soldiers.numbers().mealIntervalTicks(); // the soldiers' own numbers (T1)
                }

                @Override
                public String wanted(Level level) {
                    com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank rank = soldiers.rankForNewNymph(level);
                    return rank == null ? null : rank.caste();
                }

                @Override
                public String savedAs(String caste) {
                    com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank rank = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.byCaste(caste);
                    return rank == null ? null : rank.name(); // "MINOR", "MAJOR", as saved before step 9c
                }

                @Override
                public String fromSaved(String word) {
                    for (com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank rank : com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.values()) {
                        if (rank.name().equals(word)) {
                            return rank.caste();
                        }
                    }
                    return null;
                }

                @Override
                public byte numberOf(String caste) {
                    com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank rank = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.byCaste(caste);
                    return rank == null ? 0 : rank.id(); // 1 minor, 2 major, as synced and saved before step 10
                }

                @Override
                public String casteOf(int number) {
                    com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank rank = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.byId(number);
                    return rank == null ? null : rank.caste();
                }

                @Override
                public int wantReal(ServerLevel level, boolean watched, int cap, java.util.Map<String, Integer> wanted) {
                    return soldiers.wantReal(level, watched, cap, wanted);
                }

                @Override
                public String inside(Population population) {
                    return soldiers.inside(population);
                }

                @Override
                public Brood.LineageCare lineageCare() {
                    return FoodCycle.development(soldiers.colony());
                }

                @Override
                public List<? extends net.minecraft.world.entity.Entity> fedByNurses(Level level) {
                    var defenders = soldiers.getSoldiers(level);
                    if (!(level instanceof ServerLevel server) || !Phase8Trial.active(soldiers.colony())) return defenders;
                    List<net.minecraft.world.entity.Entity> recipients = new java.util.ArrayList<>(defenders);
                    recipients.addAll(Phase8Development.homeFeedingBodies(server, soldiers.colony()));
                    return recipients;
                }

                @Override
                public String addFor(int workers, long now) {
                    return soldiers.addFor(workers, now);
                }
            })
            .plugs(ColonyHooks.LIST_BROOD, 10, soldiers -> soldiers::describe)
            .notSaved("the soldiers simply take their posts again after a load"));
    public static final Type<Alarm> ALARM = listed("alarm", Alarm::new, part -> part
            .ticks(60, Alarm::tick)
            .hears(ColonyNews.MEMBER_HURT, 10, (alarm, level, news) -> alarm.memberHurt(level, news.by())) // a foe where the attacker is
            .plugs(ColonyHooks.LIST_BROOD, 20, alarm -> alarm::describe)
            // The rework, step 3: the alarm is local. Where a foe or a breach is felt the members go in and do not groom
            // or nap and no food is fetched; nowhere else. (It plugs no hole itself: an attacked hole is plugged by the
            // danger memory, the closed holes, which hear the same news.)
            .answers(ColonyQuestions.ALARMED, 10, Alarm::keepsIn)
            // (Review R5-65: it no longer answers "keep off" as well. That question means the lasting reasons, an attack
            // remembered, a spot shut; a raid asked it and read a trouble of a few seconds as "they have given this spot
            // up": no termite there, the feeders not brought out. The foragers' pick asks "alarmed" itself.)
            .hears(ColonyNews.PLAYER_STAMPED, 10, (alarm, level, news) -> alarm.footsteps(level, news.player())) // something felt
            .hears(ColonyNews.BLOCK_BROKEN, 10, (alarm, level, news) -> alarm.blockBroken(level, news.where(), news.breaker())) // a breach
            .notSaved("a trouble lasts a minute or two: after a load the colony is calm"));
    /**
     * M8 step 2f: a raid breaking into a gallery: the soldiers near drum, the workers go deeper and pack the gallery shut
     * behind the soldiers, who are let back in at night ({@link RaidDefence}).
     */
    public static final Type<RaidDefence> RAID_DEFENCE = listed("raid_defence", RaidDefence::new, part -> part
            .ticks(65, RaidDefence::tick)
            .hears(ColonyNews.BROKEN_OPEN, 10, (defence, level, news) -> defence.brokenOpen(level, news.where(), news.by()))
            .plugs(ColonyHooks.LIST_BROOD, 25, defence -> defence::describe)
            .answers(ColonyQuestions.MEMBER_KEPT_REAL, 10, (defence, level, id) -> defence.keepsPhysical(id, level.getGameTime()))
            .saves(RaidDefence::save, RaidDefence::load)
            .sample(RaidDefence::fillForTests));
    /**
     * The split, step S3: eaten grass growing back and the bare patches round the holes (was held by the food store; same
     * tick place, same save).
     */
    public static final Type<BarePatches> BARE_PATCHES = listed("bare_patches", BarePatches::new, part -> part
            .ticks(110, BarePatches::tick)
            .hears(ColonyNews.PLANT_EATEN, 10, (patches, level, news) -> patches.eatenAway(level, news.where(), news.eaten(), news.eatenAt()))
            .hears(ColonyNews.COLONY_ENDED, 40, (patches, level, news) -> patches.colonyEnded(level, news.center())) // R5-20 (after the galleries' 30)
            .plugs(ColonyHooks.LIST_HOLES, 30, patches -> level -> patches.colony().profile().section(SavannaNumbers.REGROWTH).isPresent() ? ", " + patches.describe() : "")
            .saves(BarePatches::save, BarePatches::load)
            .sample(BarePatches::fillForTests));

    /**
     * M8 step 1e: the Matabele prey pile, stung termites heaped in the queen's room, the workers', the queen's and the
     * larvae's food; rotting in a day, the rotten layers and the leftovers carried out to a heap by the entrance.
     */
    public static final Type<PreyPile> PREY_PILE = listed("prey_pile", PreyPile::new, part -> part
            .ticks(115, PreyPile::tick)
            .ticksAway(85, PreyPile::tickAway)
            .plugs(ColonyHooks.NURSE_FOOD, 30, pile -> pile) // the paralysed termites
            .plugs(ColonyHooks.LIST_STORE, 20, pile -> pile::describe)
            .hears(ColonyNews.SCRAPS_LEFT, 10, (pile, level, news) -> pile.scrapsLeft(news.pieces())) // M8 2c: heads off legs
            .saves(PreyPile::save, PreyPile::load)
            .sample(PreyPile::fillForTests));

    /**
     * M8 step 3: the Matabele raids. Step 3a, the scouts: who is out scouting, the good spots found with their scent lines
     * home, the slices searched empty lately and how far out they search ({@link Raids}).
     */
    public static final Type<Raids> RAIDS = listed("raids", Raids::new, part -> part
            .ticks(117, Raids::tick).ticksAway(87, Raids::tickAway) // (M8 step 3f: raids out of sight)
            .plugs(ColonyHooks.LIST_SEARCH, 40, raids -> raids::describe).plugs(ColonyHooks.REACH, 10, raids -> raids::reach)
            .plugs(ColonyHooks.OUT_THERE, 10, raids -> raids::outThere) // (a watcher near the raid or the scouts watches the colony)
            .plugs(ColonyHooks.HIDDEN_AWAY, 20, raids -> new ColonyHooks.HiddenAway() { // (raiders out as numbers are not at home)
                @Override
                public int travelling(String caste) {
                    return com.antcolonies.colony.Caste.WORKER.equals(caste) ? raids.away().outAsNumbers() : 0;
                }

                @Override
                public boolean anyWalksThrough(Set<BlockPos> cells) {
                    return false;
                }

                @Override
                public com.antcolonies.nav.HiddenWays ways(ServerLevel level) {
                    return null;
                }
            })
            .answers(ColonyQuestions.KEEP_FROM_DEFENCE, 10, Raids::keptFromDefence) // (scouts out, raiders on their own fight)
            .saves(Raids::save, Raids::load)
            .sample(Raids::fillForTests));

    private SavannaParts() {
    }

    public static final int TERMITE_TRIAL = 1;

    /** Signs the parts above up in the parts registry (called once at start; the first use of the class does it). */
    public static void signUp() {
        Colony.registerTrialVersion(com.antcolonies.savanna.SavannaSpecies.MACROTERMES, TERMITE_TRIAL);
        Colony.registerRoyalLineageTrial(com.antcolonies.savanna.SavannaSpecies.MACROTERMES, FoodCycle::active);
        Colony.registerRoyalParentWitness(com.antcolonies.savanna.SavannaSpecies.MACROTERMES,
                (level, parent) -> parent.getId().version() != 8
                        || com.antcolonies.savanna.sandbox.TermiteSandboxSession.get(level).matchesParent(level, parent));
        Colony.registerRoyalBirthWitness(com.antcolonies.savanna.SavannaSpecies.MACROTERMES,
                (level, birth) -> com.antcolonies.savanna.sandbox.TermiteSandboxSession.get(level).matchesBirthAnchor(level, birth));
    }

    private static <T> Type<T> listed(String name, Function<Colony, T> make, UnaryOperator<ColonyPart<T>> rows) {
        return ColonyParts.register(name, false, make, rows);
    }
}
