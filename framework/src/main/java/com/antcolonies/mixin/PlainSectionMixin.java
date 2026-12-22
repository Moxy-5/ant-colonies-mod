package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.speed.PlainSection;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * What a section remembers of its blocks ({@link PlainSection}). Forgotten whenever its blocks are read in anew or such a
 * block is set. These must all go in (the config is not required, so the game runs without them all the same,
 * but never with a memory that is not kept up).
 */
@Mixin(LevelChunkSection.class)
public abstract class PlainSectionMixin implements PlainSection {
    @Shadow
    @Final
    private PalettedContainer<BlockState> states;
    /** 0: not looked up; 1: none reaches out; 2: one may. */
    @Unique
    private byte antcolonies$reach;

    @Override
    public boolean antcolonies$mayReachOut() {
        if (antcolonies$reach == 0) {
            antcolonies$reach = (byte) (states.maybeHas(PlainSection::reachesOut) ? 2 : 1);
        }
        return antcolonies$reach == 2;
    }

    /** The same for a block that is or holds a fluid. */
    @Unique
    private byte antcolonies$wet;

    @Override
    public boolean antcolonies$mayBeWet() {
        if (antcolonies$wet == 0) {
            antcolonies$wet = (byte) (states.maybeHas(PlainSection::wet) ? 2 : 1);
        }
        return antcolonies$wet == 2;
    }

    @ModifyVariable(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"), argsOnly = true, require = 1)
    private BlockState antcolonies$set(BlockState state) {
        if (antcolonies$reach == 1 && PlainSection.reachesOut(state)) {
            antcolonies$reach = 0;
        }
        if (antcolonies$wet == 1 && PlainSection.wet(state)) {
            antcolonies$wet = 0;
        }
        return state;
    }

    @Inject(method = {"recalcBlockCounts", "read"}, at = @At("TAIL"), require = 2)
    private void antcolonies$readAnew(CallbackInfo callback) {
        antcolonies$reach = 0;
        antcolonies$wet = 0;
    }
}
