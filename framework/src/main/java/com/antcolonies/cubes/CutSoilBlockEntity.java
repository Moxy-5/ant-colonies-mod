package com.antcolonies.cubes;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What a cut block remembers: which soil it is and which of its 64 cubes are left. Read and changed only through {@link CutSoils}. */
public final class CutSoilBlockEntity extends BlockEntity {
    /** One thing that never changes, so the threads that draw the land always see a soil and cubes that belong together. */
    public record Cut(BlockState soil, long cubes) {
        /** What a cut block with no data is: whole dirt, never a hole. */
        static final Cut NONE = new Cut(Blocks.DIRT.defaultBlockState(), CubeMask.FULL);
    }

    private record Shaped(long cubes, VoxelShape shape) {
    }

    private volatile Cut cut = Cut.NONE;
    /** The shape things bump into, made when first asked for and kept until the cubes change. */
    @Nullable
    private volatile Shaped shaped;
    /** A soil this game does not know (its mod is gone): kept as it was read and saved again, so it comes back with the mod. */
    @Nullable
    private CompoundTag unknownSoil;

    public CutSoilBlockEntity(BlockPos pos, BlockState state) {
        super(CutSoils.ENTITY.get(), pos, state);
    }

    Cut cut() {
        return cut;
    }

    /** New cubes, or a new soil: to be saved and sent to the players who see it (at the end of the tick, however many bites). */
    void set(Cut next) {
        if (next.soil() != cut.soil()) {
            unknownSoil = null;
        }
        cut = next;
        if (level instanceof ServerLevel server) {
            server.blockEntityChanged(worldPosition); // (not setChanged: that also asks the neighbours about comparators)
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    VoxelShape shape() {
        long cubes = cut.cubes();
        Shaped now = shaped;
        if (now == null || now.cubes() != cubes) {
            now = new Shaped(cubes, shapeOf(cubes));
            shaped = now;
        }
        return now.shape();
    }

    static VoxelShape shapeOf(long cubes) {
        BitSetDiscreteVoxelShape filled = new BitSetDiscreteVoxelShape(CubeMask.SIDE, CubeMask.SIDE, CubeMask.SIDE);
        for (long left = cubes; left != 0; left &= left - 1) {
            int cube = Long.numberOfTrailingZeros(left);
            filled.fill(CubeMask.x(cube), CubeMask.y(cube), CubeMask.z(cube));
        }
        return new CubeVoxelShape(filled);
    }

    // --- saving and sending (one form for both: a break the server takes back is restored from the saved form) ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("cubes", cut.cubes());
        tag.put("soil", unknownSoil != null ? unknownSoil.copy() : NbtUtils.writeBlockState(cut.soil()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag saved = tag.getCompound("soil");
        BlockState soil = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), saved);
        boolean known = CutSoils.canBeSoil(soil);
        unknownSoil = known || saved.isEmpty() ? null : saved.copy();
        cut = new Cut(known ? soil : Cut.NONE.soil(), tag.contains("cubes") ? tag.getLong("cubes") : CubeMask.FULL);
        settleSoon();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        settleSoon();
    }

    private void settleSoon() {
        if (level instanceof ServerLevel server && !CutSoilBlock.fits(getBlockState(), cut.cubes())) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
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

    /** The client: most bites change no block state, so nothing else would draw the block again. */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }
}
