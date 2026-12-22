package com.antcolonies.savanna.block;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.registry.SavannaBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * What a new acacia's trunk block beside a cut remembers (the trunk rings, {@code docs/plans/trunk-rings.md}): which of
 * its sides had trunk wood go from beside them (a chop, a blast, termites, the trunk above its stump falling), which of
 * those breaks nobody made (left out in the weather: a dead tree's grey ends), and the rings its cut sides show
 * ({@link Rings}). Only a cut block has one ({@link AcaciaTrunkBlock#CUT}); it goes over with the block from a living
 * trunk to a dead one. Saved, sent to players and handed to the client's model, which draws the cut sides into the
 * chunk's picture once.
 */
public class AcaciaTrunkBlockEntity extends BlockEntity {
    /** What the client's model reads: the cut sides and their rings, null for none yet. */
    public static final ModelProperty<Cut> CUT = new ModelProperty<>();

    /**
     * The rings through this block: the wood's middle line (a point {@code a} on it level with the block's middle along
     * the wood, block relative, and its way {@code u}), how many rings the wood has and the heartwood's share of the
     * radius (the preview's {@code heartS}), and the wood round this block as it grew.
     * <ul>
     * <li>A standing trunk ({@link #lying} false): the trunk's slice at this height, its blocks in a 16 x 16 window round
     * this one ({@code dx}, {@code dz} from -8 to 7, bit {@code (dz + 8) * 16 + dx + 8} of {@code s0} to {@code s3}).</li>
     * <li>A piece of lying wood (step 3: a fallen log, its stubs, a dead log on the ground): the wood round this block in
     * an 8 x 8 x 8 box ({@code dx}, {@code dy}, {@code dz} from -4 to 3, bit {@code ((dy + 4) * 8 + dz + 4) * 8 + dx + 4}
     * of {@code s0} to {@code s7}), where the piece's line runs from {@code a0} to {@code a1} along {@code u} from
     * {@code a} (beyond them its broken ends) and its radius here, {@code rad}.</li>
     * </ul>
     */
    public record Rings(float ax, float ay, float az, float ux, float uy, float uz, int count, float heart,
                        long s0, long s1, long s2, long s3, float a0, float a1, float rad, long s4, long s5, long s6, long s7) {
        public static final int HALF = 8, BOX = 4;

        /** A standing trunk's rings. */
        public Rings(float ax, float ay, float az, float ux, float uy, float uz, int count, float heart, long s0, long s1, long s2, long s3) {
            this(ax, ay, az, ux, uy, uz, count, heart, s0, s1, s2, s3, 0, 0, 0, 0, 0, 0, 0);
        }

        /** A piece of lying wood's rings ({@code box}: its eight masks, {@link #box}; {@code rad} above 0). */
        public static Rings lying(float ax, float ay, float az, float ux, float uy, float uz, int count, float heart, float a0, float a1,
                float rad, long[] box) {
            return new Rings(ax, ay, az, ux, uy, uz, count, heart, box[0], box[1], box[2], box[3], a0, a1, Math.max(0.05F, rad), box[4], box[5],
                    box[6], box[7]);
        }

        /** Whether these are a piece of lying wood's rings (only those carry a radius). */
        public boolean lying() {
            return rad > 0;
        }

        /** Whether the block {@code dx}, {@code dz} from this one is in a standing trunk's slice. */
        public boolean in(int dx, int dz) {
            if (dx < -HALF || dx >= HALF || dz < -HALF || dz >= HALF) {
                return false;
            }
            return bit((dz + HALF) * 16 + dx + HALF);
        }

        /** Whether the block {@code dx}, {@code dy}, {@code dz} from this one is lying wood round it (false outside the box). */
        public boolean in(int dx, int dy, int dz) {
            if (dx < -BOX || dx >= BOX || dy < -BOX || dy >= BOX || dz < -BOX || dz >= BOX) {
                return false;
            }
            return bit(((dy + BOX) * 8 + dz + BOX) * 8 + dx + BOX);
        }

        private boolean bit(int bit) {
            long word = switch (bit >> 6) {
                case 0 -> s0;
                case 1 -> s1;
                case 2 -> s2;
                case 3 -> s3;
                case 4 -> s4;
                case 5 -> s5;
                case 6 -> s6;
                default -> s7;
            };
            return (word >>> (bit & 63) & 1) != 0;
        }

        /** The slice's masks of the blocks for which {@code in} answers, {@code dx} and {@code dz} from this block. */
        public static long[] mask(java.util.function.BiPredicate<Integer, Integer> in) {
            long[] m = new long[4];
            for (int dz = -HALF; dz < HALF; dz++) {
                for (int dx = -HALF; dx < HALF; dx++) {
                    if (in.test(dx, dz)) {
                        int bit = (dz + HALF) * 16 + dx + HALF;
                        m[bit >> 6] |= 1L << (bit & 63);
                    }
                }
            }
            return m;
        }

        /** The box's eight masks of the blocks for which {@code in} answers ({@code dx, dy, dz} from this block). */
        public static long[] box(Box in) {
            long[] m = new long[8];
            for (int dy = -BOX; dy < BOX; dy++) {
                for (int dz = -BOX; dz < BOX; dz++) {
                    for (int dx = -BOX; dx < BOX; dx++) {
                        if (in.test(dx, dy, dz)) {
                            int bit = ((dy + BOX) * 8 + dz + BOX) * 8 + dx + BOX;
                            m[bit >> 6] |= 1L << (bit & 63);
                        }
                    }
                }
            }
            return m;
        }

        /** Which blocks round one are wood. */
        public interface Box {
            boolean test(int dx, int dy, int dz);
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putFloat("ax", ax);
            t.putFloat("ay", ay);
            t.putFloat("az", az);
            t.putFloat("ux", ux);
            t.putFloat("uy", uy);
            t.putFloat("uz", uz);
            t.putByte("count", (byte) Math.min(127, count));
            t.putFloat("heart", heart);
            if (lying()) {
                t.putLongArray("box", new long[] {s0, s1, s2, s3, s4, s5, s6, s7});
                t.putFloat("a0", a0);
                t.putFloat("a1", a1);
                t.putFloat("rad", rad);
            } else {
                t.putLongArray("slice", new long[] {s0, s1, s2, s3});
            }
            return t;
        }

        public static Rings load(CompoundTag t) {
            long[] b = t.getLongArray("box");
            if (b.length == 8) {
                return lying(t.getFloat("ax"), t.getFloat("ay"), t.getFloat("az"), t.getFloat("ux"), t.getFloat("uy"), t.getFloat("uz"),
                        t.getByte("count"), t.getFloat("heart"), t.getFloat("a0"), t.getFloat("a1"), t.getFloat("rad"), b);
            }
            long[] s = t.getLongArray("slice");
            if (s.length != 4) {
                s = new long[4];
            }
            return new Rings(t.getFloat("ax"), t.getFloat("ay"), t.getFloat("az"), t.getFloat("ux"), t.getFloat("uy"), t.getFloat("uz"),
                    t.getByte("count"), t.getFloat("heart"), s[0], s[1], s[2], s[3]);
        }
    }

    /**
     * What a block of lying wood is laid with (step 3): the sides that broke ({@code faces}, bit {@link
     * Direction#get3DDataValue}, weathered; 0 for a block of the log with no broken end) and their rings. A fallen tree's
     * shape gives one for every block of its lying wood ({@code lying}: laid fresh as it lands, no cut kept from the
     * standing trunk that was there) and for its stump's broken top.
     */
    public record Laid(int faces, @Nullable Rings rings, boolean lying) {
        /** A block of lying wood with no broken end. */
        public static final Laid LYING = new Laid(0, null, true);
    }

    /**
     * The model's data: the cut sides ({@code faces}, bit {@link Direction#get3DDataValue}), those weathered, the rings
     * and the block's place (the wood's grain is laid by world pixel, so neighbouring cuts join).
     */
    public record Cut(int faces, int weathered, Rings rings, long pos) {
    }

    private int faces, weathered;
    private @Nullable Rings rings;

    public AcaciaTrunkBlockEntity(BlockPos pos, BlockState state) {
        super(SavannaBlockEntities.ACACIA_TRUNK.get(), pos, state);
    }

    public int faces() {
        return faces;
    }

    public int weathered() {
        return weathered;
    }

    public @Nullable Rings rings() {
        return rings;
    }

    /** Whether the side toward {@code d} is cut. */
    public boolean isCut(Direction d) {
        return (faces & (1 << d.get3DDataValue())) != 0;
    }

    /** Sets the rings (once, when the block is first cut). */
    public void setRings(Rings rings) {
        this.rings = rings;
        changed();
    }

    /**
     * A broken end laid with its wood ({@link Laid}): its rings if it has none yet, its broken sides cut and weathered
     * ({@code fresh}: as a log lands, only these). Whether anything changed.
     */
    public boolean lay(Laid laid, boolean fresh) {
        if (fresh) {
            boolean changed = rings != laid.rings() || faces != laid.faces() || weathered != laid.faces();
            rings = laid.rings();
            faces = weathered = laid.faces();
            if (changed) {
                changed();
            }
            return changed;
        }
        boolean changed = false;
        if (rings == null) {
            rings = laid.rings();
            changed = true;
        }
        if ((faces | laid.faces()) != faces || (weathered | laid.faces()) != weathered) {
            faces |= laid.faces();
            weathered |= laid.faces();
            changed = true;
        }
        if (changed) {
            changed();
        }
        return changed;
    }

    /** The side toward {@code d} is cut, weathered if nobody made the break (a cut by a player stays fresh). */
    public void cut(Direction d, boolean weather) {
        int bit = 1 << d.get3DDataValue();
        int f = faces | bit, w = weather ? weathered | bit : weathered & ~bit;
        if (f != faces || w != weathered) {
            faces = f;
            weathered = w;
            changed();
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByte("faces", (byte) faces);
        tag.putByte("weathered", (byte) weathered);
        if (rings != null) {
            tag.put("rings", rings.save());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        faces = tag.getByte("faces") & 63;
        weathered = tag.getByte("weathered") & 63;
        rings = tag.contains("rings") ? Rings.load(tag.getCompound("rings")) : null;
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return rings == null ? ModelData.EMPTY : ModelData.builder().with(CUT, new Cut(faces, weathered, rings, worldPosition.asLong())).build();
    }
}
