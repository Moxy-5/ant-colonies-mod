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
     * The rings through this block: the trunk's middle line (a point {@code a} on it at the block's mid height, block
     * relative, and its way {@code u}), how many rings the tree has and the heartwood's share of the radius (the
     * preview's {@code heartS}), and the trunk's slice at this height as it grew: its blocks in a 16 x 16 window round
     * this one ({@code dx}, {@code dz} from -8 to 7, bit {@code (dz + 8) * 16 + dx + 8} of the four masks).
     */
    public record Rings(float ax, float ay, float az, float ux, float uy, float uz, int count, float heart,
                        long s0, long s1, long s2, long s3) {
        public static final int HALF = 8;

        /** Whether the block {@code dx}, {@code dz} from this one is in the slice. */
        public boolean in(int dx, int dz) {
            if (dx < -HALF || dx >= HALF || dz < -HALF || dz >= HALF) {
                return false;
            }
            int bit = (dz + HALF) * 16 + dx + HALF;
            long word = switch (bit >> 6) {
                case 0 -> s0;
                case 1 -> s1;
                case 2 -> s2;
                default -> s3;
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

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putFloat("ax", ax);
            t.putFloat("ay", ay);
            t.putFloat("az", az);
            t.putFloat("ux", ux);
            t.putFloat("uy", uy);
            t.putFloat("uz", uz);
            t.putByte("count", (byte) Math.min(127, count));
            t.putFloat("heart", heart);
            t.putLongArray("slice", new long[] {s0, s1, s2, s3});
            return t;
        }

        static Rings load(CompoundTag t) {
            long[] s = t.getLongArray("slice");
            if (s.length != 4) {
                s = new long[4];
            }
            return new Rings(t.getFloat("ax"), t.getFloat("ay"), t.getFloat("az"), t.getFloat("ux"), t.getFloat("uy"), t.getFloat("uz"),
                    t.getByte("count"), t.getFloat("heart"), s[0], s[1], s[2], s[3]);
        }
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
