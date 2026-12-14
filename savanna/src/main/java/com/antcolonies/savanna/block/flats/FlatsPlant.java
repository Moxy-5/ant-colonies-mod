package com.antcolonies.savanna.block.flats;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.plant.StageProperty;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * One of the deadwood flats' three plants (Neon's {@code docs/handoff/deadwood_flats_flora_and_logs.md}): a row of the table
 * {@link #ALL}, which is everything that tells one from another. Each is one block ({@link FlatsPlantBlock}) from sprout to its
 * grown round, as Neon's block state files have it: {@code stage}, {@code form} (its drawn shapes; the last is the one that hugs a
 * wall) and {@code facing}. Plants are fun first, inspired by real life: the days are my picks.
 *
 * @param id       its block's name (Neon's)
 * @param stage    its stages in order: sprout, young, then its grown round
 * @param form     its grown shapes; the last one hugs a wall (a sprout and a young one have only shape 0)
 * @param days     how long each stage lasts on average, in game days
 * @param open     the stages with flowers the bees go to
 * @param seedy    the stages whose broken plant gives three seeds, not one
 * @param picks    the stages a hand picks something from
 * @param picked   what a pick gives
 * @param afterPick the stage it is left at
 * @param seed     what plants it
 * @param feel     how it bends when brushed
 * @param tall     how tall its grown look is drawn, in sixteenths of a block
 */
public record FlatsPlant(String id, StageProperty stage, IntegerProperty form, Map<String, Float> days, Set<String> open, Set<String> seedy,
        Set<String> picks, Supplier<List<ItemStack>> picked, String afterPick, Supplier<? extends Item> seed, SwayingPlant.Feel feel, int tall) {

    public static final String SPROUT = "sprout", YOUNG = "young";

    /** The carrion starfish flower (<i>Stapelia gigantea</i>): tucked against rocks, old logs and bones; its flower smells of carrion, so no bee goes to it. */
    public static final FlatsPlant CARRION_STARFISH = plant("carrion_starfish", 5,
            stages(SPROUT, 3F, YOUNG, 4F, "stems", 5F, "bud", 2F, "flowering", 3F, "pods", 3F), Set.of(), Set.of("pods"), Set.of(), List::of, "stems",
            () -> SavannaItems.CARRION_STARFISH_SEEDS.get(), SwayingPlant.Feel.STIFF, 10);
    /** The crimson alkali samphire (<i>Salicornia</i>): rings a dried pan, sage green going ruby; a sprig is picked from a grown one, and plants a new one. */
    public static final FlatsPlant ALKALI_SAMPHIRE = plant("alkali_samphire", 4,
            stages(SPROUT, 2F, YOUNG, 3F, "sage", 6F, "blushed", 4F, "crimson", 6F), Set.of(), Set.of(), Set.of("sage", "blushed", "crimson"),
            () -> List.of(new ItemStack(SavannaItems.ALKALI_SAMPHIRE_SPRIG.get())), YOUNG, () -> SavannaItems.ALKALI_SAMPHIRE_SPRIG.get(), SwayingPlant.Feel.STIFF, 8);
    /** The desert balloon milkweed (<i>Gomphocarpus fruticosus</i>): flowers for the bees, then balloon pods that burst into silk to pick. */
    public static final FlatsPlant BALLOON_MILKWEED = plant("balloon_milkweed", 4,
            stages(SPROUT, 2F, YOUNG, 3F, "leafy", 4F, "flowering", 3F, "pods", 3F, "burst", 2F), Set.of("flowering"), Set.of("burst"), Set.of("burst"),
            () -> List.of(new ItemStack(SavannaItems.MILKWEED_SILK.get(), 2), new ItemStack(SavannaItems.BALLOON_MILKWEED_SEEDS.get())), "leafy",
            () -> SavannaItems.BALLOON_MILKWEED_SEEDS.get(), SwayingPlant.Feel.SOFT, 16);

    public static final List<FlatsPlant> ALL = List.of(CARRION_STARFISH, ALKALI_SAMPHIRE, BALLOON_MILKWEED);

    private static Map<String, Float> stages(Object... nameDays) {
        Map<String, Float> out = new LinkedHashMap<>();
        for (int i = 0; i < nameDays.length; i += 2) {
            out.put((String) nameDays[i], (Float) nameDays[i + 1]);
        }
        return out;
    }

    private static FlatsPlant plant(String id, int forms, Map<String, Float> days, Set<String> open, Set<String> seedy, Set<String> picks,
            Supplier<List<ItemStack>> picked, String afterPick, Supplier<? extends Item> seed, SwayingPlant.Feel feel, int tall) {
        return new FlatsPlant(id, new StageProperty(new ArrayList<>(days.keySet())), IntegerProperty.create("form", 0, forms - 1), days, open, seedy, picks, picked,
                afterPick, seed, feel, tall);
    }

    /** Whether a stage is one of its grown round's (not a sprout nor a young one). */
    public boolean grown(String stage) {
        return !stage.equals(SPROUT) && !stage.equals(YOUNG);
    }

    /** Its grown round in order. */
    public List<String> round() {
        return stage.names().subList(2, stage.names().size());
    }

    /** The first stage of its grown round. */
    public String first() {
        return stage.names().get(2);
    }

    /** The stage after this one: a sprout grows young, a young one grown, and the round goes back to its start. */
    public String next(String now) {
        List<String> all = stage.names();
        int i = all.indexOf(now);
        return i + 1 < all.size() ? all.get(i + 1) : first();
    }

    /** The shape that hugs a wall: its last. */
    public int wallForm() {
        return forms() - 1;
    }

    public int forms() {
        return form.getPossibleValues().size();
    }

    // Minecraft asks a block for its properties while it is being made, before its own fields are set (as WoodlandPlant).
    static final ThreadLocal<FlatsPlant> BUILDING = new ThreadLocal<>();

    static <P> P building(FlatsPlant plant, P properties) {
        BUILDING.set(plant);
        return properties;
    }
}
