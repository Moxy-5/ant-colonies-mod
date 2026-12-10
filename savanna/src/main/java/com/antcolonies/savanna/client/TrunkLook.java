package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * The trunk a two-block hole or bee hollow sits in, as its drawing reads it (the tree holes' plan, step 1): the trunk's
 * bark picture and its look (umbrella thorn, camel thorn, baobab, dead or burnt), so a tree hole and a hollow wear their
 * tree's bark at any age and change with it, dead or burnt, with no rule of their own and nothing saved. Moved here from
 * the bees' hollow ({@code bee/HiveWallModel}, which reads it too).
 *
 * <p>One trunk block is read for both halves, so the two never disagree (a lightning scar chars one column only): the
 * block over the upper block, else the block under the lower one. Only a whole solid block counts (a hole or a hive lets
 * light through, so it never does).
 */
public final class TrunkLook {
    /** A hole's paint: one folder of pictures each, {@code textures/block/tree_hole/<look>/} ({@code tools/tree_hole.py game}). */
    public enum Look {
        UMBRELLA, CAMEL, BAOBAB, DEAD, CHARRED;

        public String folder() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What was found in the trunk: its bark's picture and its look. */
    public record Trunk(TextureAtlasSprite bark, Look look) {
    }

    private TrunkLook() {
    }

    /** The trunk a two-block hole or hollow whose upper block is at {@code upper} sits in; null if there is none. */
    public static @Nullable Trunk of(BlockAndTintGetter level, BlockPos upper) {
        for (BlockPos p : new BlockPos[] {upper.above(), upper.below(2)}) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof HiveBlock) && !TreeHoleBlock.is(s) && s.isSolidRender(level, p)) {
                return new Trunk(Minecraft.getInstance().getBlockRenderer().getBlockModel(s).getParticleIcon(ModelData.EMPTY), look(s));
            }
        }
        return null;
    }

    /** A trunk block's look: burnt black, dead (the dead trunk's silver, an old dead tree's bleached wood), else its kind. */
    public static Look look(BlockState trunk) {
        String path = BuiltInRegistries.BLOCK.getKey(trunk.getBlock()).getPath();
        if (AcaciaTrunkBlock.isCharred(trunk) || path.contains("charred")) {
            return Look.CHARRED;
        }
        if (path.contains("dead") || path.contains("bleached")) {
            return Look.DEAD;
        }
        if (path.startsWith("baobab")) {
            return Look.BAOBAB;
        }
        return path.startsWith("camel_thorn") ? Look.CAMEL : Look.UMBRELLA;
    }

    /** A picture in the blocks' sheet by its name ({@code block/...} in this mod). */
    public static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS)
                .getSprite(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, name));
    }

    /**
     * The bark pictures a hole's and a hollow's models carry (the hole's the umbrella thorn's or the baobab's, Neon's
     * hollows' their own), each swapped for its trunk's bark as drawn.
     */
    private static final Set<String> MODEL_BARKS = Set.of(SavannaMod.MODID + ":block/umbrella_thorn_bark_live_0",
            SavannaMod.MODID + ":block/baobab_bark", SavannaMod.MODID + ":block/beehive_acacia_bark",
            SavannaMod.MODID + ":block/beehive_baobab_bark");
    /** Where a hole's paint lies, one folder a look ({@code tree_hole/<look>/<part>}). */
    private static final String PAINT = SavannaMod.MODID + ":block/tree_hole/";

    /**
     * A model's faces dressed for the trunk it sits in: its bark for the trunk's bark, its hole paint for the paint of the
     * trunk's look (the one place that does it, for the empty hole and for a hive in a hole).
     */
    public static List<BakedQuad> dress(List<BakedQuad> quads, Trunk trunk) {
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad q : quads) {
            String name = q.getSprite().contents().name().toString();
            if (MODEL_BARKS.contains(name)) {
                out.add(swap(q, trunk.bark()));
            } else if (name.startsWith(PAINT) && name.indexOf('/', PAINT.length()) > 0) {
                String rest = name.substring(PAINT.length());
                String part = rest.substring(rest.indexOf('/'));
                out.add(rest.startsWith(trunk.look().folder() + "/") ? q
                        : swap(q, sprite("block/tree_hole/" + trunk.look().folder() + part)));
            } else {
                out.add(q);
            }
        }
        return List.copyOf(out);
    }

    /** A face moved onto another picture, at the same place in it. */
    public static BakedQuad swap(BakedQuad quad, TextureAtlasSprite to) {
        TextureAtlasSprite from = quad.getSprite();
        if (from == to) {
            return quad;
        }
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
}
