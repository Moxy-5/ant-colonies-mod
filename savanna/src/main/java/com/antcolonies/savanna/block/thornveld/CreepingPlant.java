package com.antcolonies.savanna.block.thornveld;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.antcolonies.savanna.block.plant.StageProperty;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One of the red thornveld's two plants that lie flat on the ground ({@code docs/plans/red-thornveld.md}, step 4; Neon's {@code
 * docs/handoff/red_thornveld_biome.md}): a row of the table {@link #ALL}, everything that tells one from the other. Each is one block
 * ({@link CreepingPlantBlock}): a sprout, its leaves, its flowers, its fruit, then its leaves again. Plants are fun first, inspired by
 * real life: the days are my picks.
 *
 * @param id     its block's name (Neon's)
 * @param stage  its stages in order: sprout, leaves, flowers, fruit
 * @param days   how long each lasts on average, in game days
 * @param picked what a pick gives, as many as are drawn
 * @param seed   what plants it
 * @param eaten  whether the grazers eat its fruit ({@code animal/Grazing})
 * @param tall   how tall it is drawn in fruit, in sixteenths of a block
 */
public record CreepingPlant(String id, StageProperty stage, Map<String, Float> days, Supplier<ItemStack> picked, Supplier<? extends Item> seed, boolean eaten, int tall) {

    /** The tsamma melon (<i>Citrullus amarus</i>), the Kalahari's wild melon: two on a vine, water and food to everything that finds them. */
    public static final CreepingPlant TSAMMA_MELON = plant("tsamma_melon", () -> new ItemStack(SavannaItems.TSAMMA_MELON.get(), 2), () -> SavannaItems.TSAMMA_MELON_SEEDS.get(),
            true, 7, "sprout", 3F, "vine", 3F, "flowering", 3F, "fruiting", 6F);
    /** The devil's claw (<i>Harpagophytum procumbens</i>): magenta trumpets, then one woody pod with hooks that ride off on an animal's foot. */
    public static final CreepingPlant DEVILS_CLAW = plant("devils_claw", () -> new ItemStack(SavannaItems.DEVILS_CLAW_POD.get()), () -> SavannaItems.DEVILS_CLAW_SEEDS.get(),
            false, 4, "sprout", 3F, "leafy", 4F, "flowering", 4F, "pod", 5F);

    public static final List<CreepingPlant> ALL = List.of(TSAMMA_MELON, DEVILS_CLAW);

    private static CreepingPlant plant(String id, Supplier<ItemStack> picked, Supplier<? extends Item> seed, boolean eaten, int tall, Object... nameDays) {
        Map<String, Float> days = new LinkedHashMap<>();
        for (int i = 0; i < nameDays.length; i += 2) {
            days.put((String) nameDays[i], (Float) nameDays[i + 1]);
        }
        return new CreepingPlant(id, new StageProperty(new ArrayList<>(days.keySet())), days, picked, seed, eaten, tall);
    }

    private String at(int i) {
        return stage.names().get(i);
    }

    public String sprout() {
        return at(0);
    }

    /** In leaf only: what it grows into first, and what it is again once its fruit is gone. */
    public String leaves() {
        return at(1);
    }

    public String flowers() {
        return at(2);
    }

    public String fruit() {
        return at(3);
    }

    /** The stage after this one; after its fruit its leaves again. */
    public String next(String now) {
        int i = stage.names().indexOf(now);
        return i + 1 < stage.names().size() ? at(i + 1) : leaves();
    }

    /** A grown one's stage in new land: each as likely as it lasts long. */
    public String anyStage(RandomSource random) {
        float all = 0;
        for (String s : stage.names().subList(1, stage.names().size())) {
            all += days.get(s);
        }
        float roll = random.nextFloat() * all;
        for (String s : stage.names().subList(1, stage.names().size())) {
            roll -= days.get(s);
            if (roll < 0) {
                return s;
            }
        }
        return fruit();
    }

    // Minecraft asks a block for its properties while it is being made, before its own fields are set (as WoodlandPlant).
    static final ThreadLocal<CreepingPlant> BUILDING = new ThreadLocal<>();

    static <P> P building(CreepingPlant plant, P properties) {
        BUILDING.set(plant);
        return properties;
    }
}
