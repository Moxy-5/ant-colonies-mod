package com.antcolonies.savanna.block;

import java.util.LinkedHashMap;
import java.util.Map;

import com.antcolonies.savanna.registry.SavannaBlockEntities;
import com.antcolonies.savanna.tree.acacia.LimbCubes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Keeps a new acacia limb block's quarter-block cubes ({@link LimbCubes}), saves them and sends them to players, and
 * hands them to the client's model ({@code client/AcaciaLimbModel}), which draws them into the chunk's picture once.
 */
public class AcaciaLimbBlockEntity extends BlockEntity {
    /** What the client's model reads. */
    public static final ModelProperty<LimbCubes> CUBES = new ModelProperty<>();

    private LimbCubes cubes = LimbCubes.EMPTY;
    private VoxelShape shape;

    public AcaciaLimbBlockEntity(BlockPos pos, BlockState state) {
        super(SavannaBlockEntities.ACACIA_LIMB.get(), pos, state);
    }

    public LimbCubes cubes() {
        return cubes;
    }

    /** Sets the cubes (a tree being placed or growing). */
    public void setCubes(LimbCubes cubes) {
        this.cubes = cubes;
        this.shape = null;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The cubes as a shape to stand on and aim at. */
    public VoxelShape shape() {
        VoxelShape s = shape;
        if (s == null) {
            s = shapeOf(cubes.all());
            shape = s;
        }
        return s;
    }

    private static final Map<Long, VoxelShape> SHAPES = new LinkedHashMap<>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, VoxelShape> eldest) {
            return size() > 4096;
        }
    };

    /** The shape of a cube mask: each row of cubes along x one box, joined (kept for the last few thousand masks). */
    public static VoxelShape shapeOf(long mask) {
        synchronized (SHAPES) {
            VoxelShape s = SHAPES.get(mask);
            if (s != null) {
                return s;
            }
        }
        VoxelShape s = Shapes.empty();
        for (int ly = 0; ly < 4; ly++) {
            for (int lz = 0; lz < 4; lz++) {
                int lx = 0;
                while (lx < 4) {
                    if ((mask & (1L << LimbCubes.bit(lx, ly, lz))) == 0) {
                        lx++;
                        continue;
                    }
                    int end = lx;
                    while (end + 1 < 4 && (mask & (1L << LimbCubes.bit(end + 1, ly, lz))) != 0) {
                        end++;
                    }
                    s = Shapes.or(s, Block.box(lx * 4, ly * 4, lz * 4, (end + 1) * 4, (ly + 1) * 4, (lz + 1) * 4));
                    lx = end + 1;
                }
            }
        }
        s = s.optimize();
        synchronized (SHAPES) {
            SHAPES.put(mask, s);
        }
        return s;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!cubes.isEmpty()) {
            tag.put("cubes", cubes.save());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cubes = tag.contains("cubes") ? LimbCubes.load(tag.getCompound("cubes")) : LimbCubes.EMPTY;
        shape = null;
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
        return ModelData.builder().with(CUBES, cubes).build();
    }
}
