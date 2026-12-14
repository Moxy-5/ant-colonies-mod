package com.antcolonies.savanna.block.plant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One of Neon's woodland plants ({@code docs/handoff/woodland_flowers.md}, {@code docs/handoff/woodland_plants.md};
 * {@code docs/plans/woodland-color.md}, step 2), or of the red thornveld's ({@code docs/plans/red-thornveld.md}, step 3:
 * the black thorn, the sickle bush and the flame lily): a row of the table {@link #ALL}, which is everything that tells one
 * plant from another. The flowers are {@link WoodlandFlowerBlock}s (five forms, nectar in their open flowers, the
 * lilies' sway and wall-leaning forms), the bushes {@link WoodlandBushBlock}s (three forms, walls to routes, burned by a
 * fire and sprouting again). Plants are fun first, inspired by real life: the days are my picks, rounds of about 10 to
 * 12 days as the lilies' and the raisin bush's.
 *
 * @param id       its block's name and its data and model folder (Neon's)
 * @param bush     a bush (else a flower)
 * @param stage    its stages in its round's order (a bush's {@code burned} last, outside the round)
 * @param days     how long each stage lasts on average, in game days
 * @param open     the stages with flowers open (nectar for the bees later; a flower's sip filled each morning)
 * @param fruit    the stages with fruit to pick, and how many items picking them gives
 * @param seedy    the stages whose broken plant gives three seeds (ripe seed heads and pods), not one
 * @param fruitItem its fruit, or null
 * @param seed     what plants it (its seed or rhizome)
 * @param smallDays how long its sprout grows before it is young; {@code youngDays} before it is grown
 * @param soft     the river lily's soft sway (else the impala lily's stiff one; bushes do not sway)
 * @param petal    its petals' colour (the dust a brush shakes from an open flower)
 * @param drag     how fast a body walks on inside a bush, of its speed outside (the black thorn's hooks hold it back more)
 */
public record WoodlandPlant(String id, boolean bush, StageProperty stage, Map<String, Float> days, Set<String> open,
        Map<String, Integer> fruit, Set<String> seedy, @Nullable Supplier<? extends Item> fruitItem, Supplier<? extends Item> seed,
        float smallDays, float youngDays, boolean soft, int petal, double drag) {

    /** A bush's stage after a fire: its top dead, its root crown alive. */
    public static final String BURNED = "burned";

    /** The flowers (Neon's woodland flowers pack). */
    public static final WoodlandPlant SODOM_APPLE = flower("sodom_apple", stages("leafy", 4F, "buds", 1F, "flowering", 3F, "fruiting", 3F),
            Set.of("flowering", "fruiting"), Map.of("fruiting", 3), Set.of(), () -> SavannaItems.SODOM_APPLE.get(),
            () -> SavannaItems.SODOM_APPLE_SEEDS.get(), 3F, 4F, false, 0x8C3FC0);
    public static final WoodlandPlant LIONS_EAR = flower("lions_ear", stages("leafy", 4F, "buds", 1F, "early", 2F, "full", 3F, "seed", 2F),
            Set.of("early", "full"), Map.of(), Set.of("seed"), null, () -> SavannaItems.LIONS_EAR_SEEDS.get(), 2F, 3F, true, 0xF2731A);
    public static final WoodlandPlant SUN_DAISY = flower("sun_daisy", stages("leafy", 3F, "buds", 1F, "flowering", 4F, "seed", 2F),
            Set.of("flowering"), Map.of(), Set.of("seed"), null, () -> SavannaItems.SUN_DAISY_SEEDS.get(), 2F, 3F, true, 0xF56A73);
    public static final WoodlandPlant AFRICAN_LILY = flower("african_lily", stages("leafy", 4F, "buds", 1F, "flowering", 4F, "pods", 2F),
            Set.of("flowering"), Map.of(), Set.of("pods"), null, () -> SavannaItems.AFRICAN_LILY_RHIZOME.get(), 2F, 3F, true, 0x4066E6);

    /** The bushes (Neon's woodland bushes pack). */
    public static final WoodlandPlant WOODLAND_BUSH = bush("woodland_bush", stages("leafy", 6F, "flowers", 3F, BURNED, 8F),
            Set.of("flowers"), Map.of(), Set.of(), null, () -> SavannaItems.WOODLAND_BUSH_SEEDS.get());
    public static final WoodlandPlant NATAL_PLUM = bush("natal_plum",
            stages("leafy", 3F, "flowers", 2F, "green", 2F, "ripe", 2F, "ripe_half", 1F, BURNED, 8F), Set.of("flowers"),
            Map.of("ripe", 4, "ripe_half", 2), Set.of(), () -> SavannaItems.NATAL_PLUM.get(), () -> SavannaItems.NATAL_PLUM_SEEDS.get());
    public static final WoodlandPlant KEI_APPLE = bush("kei_apple",
            stages("leafy", 3F, "flowers", 2F, "green", 2F, "ripe", 2F, "ripe_half", 1F, BURNED, 8F), Set.of("flowers"),
            Map.of("ripe", 4, "ripe_half", 2), Set.of(), () -> SavannaItems.KEI_APPLE.get(), () -> SavannaItems.KEI_APPLE_SEEDS.get());
    public static final WoodlandPlant POPCORN_CASSIA = bush("popcorn_cassia",
            stages("leafy", 4F, "buds", 1F, "flowering", 3F, "pods", 2F, BURNED, 8F), Set.of("flowering"), Map.of(), Set.of("pods"),
            null, () -> SavannaItems.POPCORN_CASSIA_SEEDS.get());

    /**
     * The red thornveld's (my picks). The black thorn, white with flowers a third of its time, its hooks holding whoever
     * walks into it ("wait-a-bit" is a real name of it) and hurting nobody; the sickle bush, its pink lanterns and then its
     * curled pods; the flame lily, climbing a bush it grows by ({@code LilyRoom}) and dying back to its tuber in the dry
     * season ({@link #diesBack}).
     */
    public static final WoodlandPlant BLACK_THORN = bush("black_thorn", stages("leafy", 6F, "flowering", 3F, BURNED, 8F),
            Set.of("flowering"), Map.of(), Set.of(), null, () -> SavannaItems.BLACK_THORN_SEEDS.get(), 0.45);
    public static final WoodlandPlant SICKLE_BUSH = bush("sickle_bush", stages("leafy", 4F, "flowering", 3F, "pods", 3F, BURNED, 8F),
            Set.of("flowering"), Map.of(), Set.of("pods"), null, () -> SavannaItems.SICKLE_BUSH_SEEDS.get());
    public static final WoodlandPlant FLAME_LILY = flower("flame_lily", stages("leafy", 4F, "buds", 1F, "flowering", 4F, "pods", 2F),
            Set.of("flowering"), Map.of(), Set.of("pods"), null, () -> SavannaItems.FLAME_LILY_TUBER.get(), 2F, 3F, true, 0xE0401C);

    /** Every plant of the table, the woodland's first. */
    public static final List<WoodlandPlant> ALL = List.of(SODOM_APPLE, LIONS_EAR, SUN_DAISY, AFRICAN_LILY, WOODLAND_BUSH, NATAL_PLUM,
            KEI_APPLE, POPCORN_CASSIA, BLACK_THORN, SICKLE_BUSH, FLAME_LILY);

    /** The plant whose id this is, or null. */
    public static @Nullable WoodlandPlant byId(String id) {
        for (WoodlandPlant p : ALL) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    private static Map<String, Float> stages(Object... nameDays) {
        Map<String, Float> out = new LinkedHashMap<>();
        for (int i = 0; i < nameDays.length; i += 2) {
            out.put((String) nameDays[i], (Float) nameDays[i + 1]);
        }
        return out;
    }

    private static WoodlandPlant flower(String id, Map<String, Float> days, Set<String> open, Map<String, Integer> fruit,
            Set<String> seedy, @Nullable Supplier<? extends Item> fruitItem, Supplier<? extends Item> seed, float smallDays,
            float youngDays, boolean soft, int petal) {
        return new WoodlandPlant(id, false, new StageProperty(new ArrayList<>(days.keySet())), days, open, fruit, seedy, fruitItem,
                seed, smallDays, youngDays, soft, petal, 1.0);
    }

    /** A bush grows as the raisin bush (my picks): a sprout young in about 3 days, grown in about 6 more. */
    private static WoodlandPlant bush(String id, Map<String, Float> days, Set<String> open, Map<String, Integer> fruit,
            Set<String> seedy, @Nullable Supplier<? extends Item> fruitItem, Supplier<? extends Item> seed) {
        return bush(id, days, open, fruit, seedy, fruitItem, seed, 0.8);
    }

    private static WoodlandPlant bush(String id, Map<String, Float> days, Set<String> open, Map<String, Integer> fruit,
            Set<String> seedy, @Nullable Supplier<? extends Item> fruitItem, Supplier<? extends Item> seed, double drag) {
        return new WoodlandPlant(id, true, new StageProperty(new ArrayList<>(days.keySet())), days, open, fruit, seedy, fruitItem,
                seed, 3F, 6F, false, 0xFFFFFF, drag);
    }

    // ---- its round ----

    /** Its round's stages in order (a bush's burned stage is not one). */
    public List<String> round() {
        return stage.names().stream().filter(s -> !s.equals(BURNED)).toList();
    }

    /** Its first stage (leafy). */
    public String first() {
        return stage.names().get(0);
    }

    /** Whether the hawk moth drinks at its flowers (the thornveld's three; my pick, {@link Blooming#feedsMoths}). */
    public boolean feedsMoths() {
        return this == BLACK_THORN || this == SICKLE_BUSH || this == FLAME_LILY;
    }

    /** Whether it dies back to its sprout in the dry season, its tuber waiting in the ground (the flame lily's). */
    public boolean diesBack() {
        return this == FLAME_LILY;
    }

    /** The stage after this one in its round (the last goes back to the first). */
    public String next(String now) {
        List<String> round = round();
        int i = round.indexOf(now);
        return round.get((i + 1) % round.size());
    }

    /** How long a stage lasts on average, in game days. */
    public float daysOf(String stage) {
        return days.getOrDefault(stage, 4F);
    }

    /** All its stage names (its grown look's). */
    public List<String> stages() {
        return stage.names();
    }

    // ---- while it is being made ----

    /**
     * The plant a block is being made for: Minecraft asks a block for its block state's properties while it is being made,
     * before its own fields are set, so its constructor hands its plant over here first ({@link #building}).
     */
    static final ThreadLocal<WoodlandPlant> BUILDING = new ThreadLocal<>();

    /** Says which plant the block about to be made with these properties is for; gives the properties back. */
    static <P> P building(WoodlandPlant plant, P properties) {
        BUILDING.set(plant);
        return properties;
    }

    /** The plant the block being made is for. */
    static WoodlandPlant built() {
        WoodlandPlant p = BUILDING.get();
        if (p == null) {
            throw new IllegalStateException("a woodland plant block made without its plant");
        }
        return p;
    }

    // ---- picking ----

    /**
     * Items picked from a plant come off where it was clicked, a little toward the picker (as the raisin bush's), with the
     * berry bush's sound.
     */
    public static void dropPicked(Level level, BlockPos pos, Player player, BlockHitResult hit, ItemStack picked) {
        Vec3 at = hit.getLocation();
        Vec3 toward = player.getEyePosition().subtract(at);
        if (toward.lengthSqr() > 1.0E-4) {
            at = at.add(toward.normalize().scale(0.3));
        }
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, picked);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 0.8F + level.random.nextFloat() * 0.4F);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, level.getBlockState(pos)));
    }

    /** What picking a stage's fruit gives (nothing out of fruit). */
    public ItemStack picked(String stage) {
        int n = fruit.getOrDefault(stage, 0);
        return n <= 0 || fruitItem == null ? ItemStack.EMPTY : new ItemStack(fruitItem.get(), n);
    }

    /** How many seeds a broken grown plant at this stage gives. */
    public int seedsAt(String stage) {
        return seedy.contains(stage) ? 3 : 1;
    }
}
