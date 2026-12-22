package com.antcolonies.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import org.apache.commons.lang3.tuple.Pair;

import net.minecraft.client.renderer.block.model.multipart.Condition;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * A block built of parts ("multipart": a list of rules, each "when the state is so, add this piece") with its rules worked
 * out once and not once for every state, as the game starts and at F3+T (2026-12-22). A block of 252 rules and 4,608
 * states had Minecraft make 1.2 million rules, twice, and keep them all: seconds of the start and hundreds of megabytes.
 * Here ({@code mixin/MultiPartMixin}):
 * <ul>
 * <li>a rule's test is made the first time it is asked for, and the same one given out after ({@link Once});</li>
 * <li>the pieces a block needs are listed, and their parents looked up, for the first state only;</li>
 * <li>every state's finished model holds the same list of (test, finished piece). The models themselves are never shared:
 * each keeps a table of its own that the land-drawing threads fill.</li>
 * </ul>
 * What is drawn is the same, piece for piece. Only the blocks a mod signs up; every other block goes Minecraft's own way.
 */
public final class SharedRules {
    private static final List<Predicate<Block>> WANTED = new CopyOnWriteArrayList<>();

    private final StateDefinition<Block, BlockState> definition;
    private final List<Selector> rules;
    // (volatile: Minecraft does this all on one thread at a time, but a mod may bake models on several)
    @Nullable
    private volatile Collection<ResourceLocation> pieces;
    private volatile boolean parentsKnown;
    @Nullable
    private volatile Baked baked;

    private SharedRules(StateDefinition<Block, BlockState> definition, List<Selector> rules) {
        this.definition = definition;
        this.rules = new ArrayList<>(rules.size());
        for (Selector rule : rules) {
            this.rules.add(new Selector(new Once(definition, rule), rule.getVariant()));
        }
    }

    /** Signs up blocks; before the game's block model files are read (the event for geometry loaders is a good time). */
    public static void signUp(Predicate<Block> blocks) {
        WANTED.add(blocks);
    }

    /** The shared rules of a block that was signed up, or null. */
    @Nullable
    public static SharedRules of(StateDefinition<Block, BlockState> definition, List<Selector> rules) {
        for (Predicate<Block> blocks : WANTED) {
            if (blocks.test(definition.getOwner())) {
                return new SharedRules(definition, rules);
            }
        }
        return null;
    }

    public List<Selector> rules() {
        return rules;
    }

    /** The model files of the block's pieces, or null before they were first listed. */
    @Nullable
    public Collection<ResourceLocation> pieces() {
        return pieces;
    }

    public void keepPieces(Collection<ResourceLocation> listed) {
        pieces = listed;
    }

    /** Whether the pieces' parents were looked up before (a piece keeps its parent once found, so once is enough). */
    public boolean parentsKnown() {
        return parentsKnown;
    }

    public void parentsFound() {
        parentsKnown = true;
    }

    /** One state's finished model, as {@code MultiPart.bake} makes it, but round the one list. */
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        Baked kept = baked;
        if (kept == null || kept.state != state || !stillTheBakers(kept, baker, sprites)) {
            List<Pair<Predicate<BlockState>, BakedModel>> list = new ArrayList<>(rules.size());
            for (Selector rule : rules) {
                BakedModel piece = rule.getVariant().bake(baker, sprites, state);
                if (piece != null) {
                    list.add(Pair.of(rule.getPredicate(definition), piece));
                }
            }
            baked = kept = new Baked(state, list);  // (only a whole list is kept: a piece that cannot be made fails each state, as before)
        }
        return new MultiPartBakedModel(kept.pieces);
    }

    /**
     * Whether the baker still gives the piece the kept list starts with (Minecraft's gives each piece once made again and
     * again): a baker of another's making, or a new round of baking, gets a list of its own. A block whose first rule has
     * pieces picked by chance is made anew each time and never shared.
     */
    private boolean stillTheBakers(Baked kept, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites) {
        return !kept.pieces.isEmpty() && rules.getFirst().getVariant().bake(baker, sprites, kept.state) == kept.pieces.getFirst().getRight();
    }

    /** The one list, and the turn it was made for. */
    private record Baked(ModelState state, List<Pair<Predicate<BlockState>, BakedModel>> pieces) {
    }

    /** A rule's condition that makes its test once for its own block. */
    private static final class Once implements Condition {
        private final StateDefinition<Block, BlockState> definition;
        private final Selector rule;
        @Nullable
        private volatile Predicate<BlockState> test;

        private Once(StateDefinition<Block, BlockState> definition, Selector rule) {
            this.definition = definition;
            this.rule = rule;
        }

        @Override
        public Predicate<BlockState> getPredicate(StateDefinition<Block, BlockState> asked) {
            if (asked != definition) {
                return rule.getPredicate(asked);
            }
            Predicate<BlockState> made = test;
            if (made == null) {
                test = made = rule.getPredicate(definition);
            }
            return made;
        }
    }
}
