package com.antcolonies.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.worldgen.LandTree;

/** Opens the branches of the tree of lands to {@link LandTree}. Changes nothing. */
@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree$SubTree")
public abstract class LandBranchMixin implements LandTree.Node {
    @Unique private Object[] antcolonies$off;

    @Inject(method = "<init>(Ljava/util/List;Ljava/util/List;)V", at = @At("RETURN"), require = 0)
    private void antcolonies$note(List<?> ranges, List<?> branches, CallbackInfo callback) {
        antcolonies$off = branches.toArray();
    }

    @Override
    public Object[] antcolonies$branches() {
        return antcolonies$off;
    }
}
