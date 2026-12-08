package com.antcolonies.savanna.client.bee;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveLooks;
import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * A hive block's picture: Neon's comb as baked, and the block's share of the hive's wall of bees as plain block faces
 * ({@link BeeWall}), so the chunk's own picture holds them and they cost nothing a frame (the bees' plan, stage 1;
 * measured by Fable, {@code docs/research/bee-cost.md}). Each block draws the bees whose slot lies in it, lit from its
 * own cell; the bees are turned with the block's model (the turn its state file gives, {@link HiveModels#quarterTurns}).
 *
 * <p>The faces are made when a chunk asks for them and only the last {@link #KEEP} walls are kept (a mature wall is
 * about 6.6 MB of faces); a wall asked for before the bee's model is loaded is left empty and made at the next build.
 * The bodies and legs go in the cut-out layer; the wings too, or in the see-through layer when {@link HiveLooks} says.
 *
 * <p>A hollow-tree hive wears the bark of the trunk it is in ({@link #trunkBark}): Neon's bark pictures are swapped for
 * the picture of the trunk block above or below it, so the hollow matches an umbrella thorn, a camel thorn or a baobab at
 * any bark age (the first film, 2026-12-08: Neon's acacia bark was warmer and yellower than the new acacias' and showed
 * as a patch). Standing alone, it keeps Neon's bark.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class HiveWallModel extends BakedModelWrapper<BakedModel> {
    /** How many walls' faces are kept (a block, stage, opening, wall, half, turn and wing look each). */
    static final int KEEP = 24;
    private static final Set<String> HIVES = Set.of("hanging_beehive", "cavity_beehive_acacia", "cavity_beehive_baobab");

    private record Key(Block block, HiveStage stage, boolean opened, HiveWall wall, boolean lower, int turns, boolean seeThrough) {
    }

    private record Lists(List<BakedQuad> bodies, List<BakedQuad> wings) {
    }

    private static final Lists NONE = new Lists(List.of(), List.of());
    /** The bark of the trunk a hollow is in, found as its chunk is drawn. */
    private static final ModelProperty<TextureAtlasSprite> BARK = new ModelProperty<>();
    private static final Set<String> NEON_BARKS = Set.of(SavannaMod.MODID + ":block/beehive_acacia_bark",
            SavannaMod.MODID + ":block/beehive_baobab_bark");

    private record BarkKey(BlockState state, Direction side, RenderType type, TextureAtlasSprite bark) {
    }

    private static final Map<BarkKey, List<BakedQuad>> REBARKED = new ConcurrentHashMap<>();
    private static final Map<Key, Lists> WALLS = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Lists> eldest) {
            return size() > KEEP;
        }
    };
    private static volatile TextureAtlasSprite sprite;
    private static int seenChanges;

    private HiveWallModel(BakedModel comb) {
        super(comb);
    }

    /** The bees of the whole hive this state belongs to, as its state says (stage, opening, wall). */
    static float[][] slots(HiveBlock hive, BlockState state) {
        String stage = hive.stage(state).getSerializedName();
        float[][] all = hive instanceof CavityHiveBlock ? BeeWall.cavity(stage, state.getValue(CavityHiveBlock.OPENED))
                : BeeWall.slots("hanging", stage);
        return switch (state.getValue(HiveBlock.WALL)) {
            case FULL -> all;
            case THINNED -> BeeWall.afterLaunch(all, BeeWall.launched(all.length));
            case PARTED -> BeeWall.smoked(all);
        };
    }

    private static Lists wall(BlockState state) {
        if (!(state.getBlock() instanceof HiveBlock hive)) {
            return NONE;
        }
        boolean seeThrough = HiveLooks.seeThroughWings(), lower = !HiveBlock.upper(state);
        int turns = HiveModels.quarterTurns(state);
        Key key = new Key(hive, hive.stage(state), state.hasProperty(CavityHiveBlock.OPENED) && state.getValue(CavityHiveBlock.OPENED),
                state.getValue(HiveBlock.WALL), lower, turns, seeThrough);
        synchronized (WALLS) {
            Lists known = WALLS.get(key);
            if (known != null) {
                return known;
            }
        }
        TextureAtlasSprite bee = sprite;
        if (bee == null || !BeeFaces.ready()) {
            return NONE;
        }
        float[][] mine = BeeWall.half(slots(hive, state), lower);
        Lists made = new Lists(BeeWall.quads(mine, turns, bee, true, !seeThrough),
                seeThrough ? BeeWall.quads(mine, turns, bee, false, true) : List.of());
        synchronized (WALLS) {
            WALLS.put(key, made);
        }
        return made;
    }

    /**
     * The picture of the trunk block a hollow is in: for its upper block the block above it, else the block under the
     * hollow; for the lower block the other way round. Only a whole solid block that is not a hive counts; null if none.
     */
    static TextureAtlasSprite trunkBark(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        boolean upper = HiveBlock.upper(state);
        for (BlockPos p : upper ? new BlockPos[] {pos.above(), pos.below(2)} : new BlockPos[] {pos.below(), pos.above(2)}) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof HiveBlock) && s.isSolidRender(level, p)) {
                return Minecraft.getInstance().getBlockRenderer().getBlockModel(s).getParticleIcon(ModelData.EMPTY);
            }
        }
        return null;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        data = super.getModelData(level, pos, state, data);
        if (!(state.getBlock() instanceof CavityHiveBlock)) {
            return data;
        }
        TextureAtlasSprite bark = trunkBark(level, pos, state);
        return bark == null ? data : data.derive().with(BARK, bark).build();
    }

    /** A face of Neon's bark moved onto the trunk's picture, at the same place in it. */
    private static BakedQuad rebark(BakedQuad quad, TextureAtlasSprite to) {
        TextureAtlasSprite from = quad.getSprite();
        int[] v = quad.getVertices().clone();
        int stride = v.length / 4;
        for (int i = 0; i < 4; i++) {
            int at = i * stride + 4;
            float fu = (Float.intBitsToFloat(v[at]) - from.getU0()) / (from.getU1() - from.getU0());
            float fv = (Float.intBitsToFloat(v[at + 1]) - from.getV0()) / (from.getV1() - from.getV0());
            v[at] = Float.floatToRawIntBits(to.getU0() + fu * (to.getU1() - to.getU0()));
            v[at + 1] = Float.floatToRawIntBits(to.getV0() + fv * (to.getV1() - to.getV0()));
        }
        return new BakedQuad(v, quad.getTintIndex(), quad.getDirection(), to, quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static List<BakedQuad> rebarked(List<BakedQuad> comb, BlockState state, Direction side, RenderType type, TextureAtlasSprite bark) {
        return REBARKED.computeIfAbsent(new BarkKey(state, side, type, bark), k -> {
            List<BakedQuad> out = new ArrayList<>(comb.size());
            for (BakedQuad q : comb) {
                out.add(NEON_BARKS.contains(q.getSprite().contents().name().toString()) ? rebark(q, bark) : q);
            }
            return List.copyOf(out);
        });
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType type) {
        // the comb's own faces only in its own layers (a plain baked model hands out all its faces for any layer)
        List<BakedQuad> comb = type == null || originalModel.getRenderTypes(state, rand, data).contains(type)
                ? originalModel.getQuads(state, side, rand, data, type) : List.of();
        TextureAtlasSprite bark = data.get(BARK);
        if (bark != null && !comb.isEmpty() && state != null) {
            comb = rebarked(comb, state, side, type, bark);
        }
        if (side != null || state == null || type == null) {
            return comb;
        }
        List<BakedQuad> bees = type == RenderType.cutout() ? wall(state).bodies()
                : type == RenderType.translucent() ? wall(state).wings() : List.of();
        if (bees.isEmpty()) {
            return comb;
        }
        if (comb.isEmpty()) {
            return bees;
        }
        List<BakedQuad> both = new ArrayList<>(comb.size() + bees.size());
        both.addAll(comb);
        both.addAll(bees);
        return both;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        ChunkRenderTypeSet bees = HiveLooks.seeThroughWings() ? ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent())
                : ChunkRenderTypeSet.of(RenderType.cutout());
        return ChunkRenderTypeSet.union(originalModel.getRenderTypes(state, rand, data), bees);
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        sprite = event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, BeeFaces.SPRITE));
        for (Map.Entry<ModelResourceLocation, BakedModel> model : event.getModels().entrySet()) {
            ResourceLocation id = model.getKey().id();
            if (id.getNamespace().equals(SavannaMod.MODID) && HIVES.contains(id.getPath())
                    && !model.getKey().variant().equals("inventory")) {
                model.setValue(new HiveWallModel(model.getValue()));
            }
        }
        synchronized (WALLS) {
            WALLS.clear();
        }
        REBARKED.clear();
    }

    /** The wing look changed ({@code /antcolonies hive wings}): every chunk is drawn again with the new wings. */
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        int changes = HiveLooks.changes();
        if (changes == seenChanges) {
            return;
        }
        seenChanges = changes;
        synchronized (WALLS) {
            WALLS.clear();
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.levelRenderer.allChanged();
        }
    }
}
