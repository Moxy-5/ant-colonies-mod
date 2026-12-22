package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A trial chamber's vaults and trial spawners do not reach into land still being made (BUGS 183). Each time one changes,
 * Minecraft tells the blocks beside it (one block off, two through a full block), so a comparator there reads it again;
 * at a chunk's edge that read froze the server until the next chunk was made, in nearly every session over new land (up
 * to 2.3 s). While that land is not made the step is left out; nothing is lost: neither block gives a comparator any
 * signal in 1.21.1, and its own change is already marked for saving. (Left as it is: one that opens or wakes, which takes
 * a player beside it, still tells its neighbours; no log shows that waiting.) Every other block (chests, hoppers, redstone) and
 * these two once the land is there run Minecraft's own code. Not required: where it cannot be put in, the game runs as
 * it did.
 */
@Mixin(BlockEntity.class)
public abstract class TrialChamberEdgeMixin {
    @Inject(method = "setChanged(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;updateNeighbourForOutputSignal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V"),
            cancellable = true, require = 0)
    private static void antcolonies$notIntoUnmadeLand(Level level, BlockPos pos, BlockState state, CallbackInfo callback) {
        if ((state.getBlock() instanceof VaultBlock || state.getBlock() instanceof TrialSpawnerBlock)
                && !(LandReady.box(level, pos.getX() - 2, pos.getZ(), pos.getX() + 2, pos.getZ())
                        && LandReady.box(level, pos.getX(), pos.getZ() - 2, pos.getX(), pos.getZ() + 2))) {
            callback.cancel();
        }
    }
}
