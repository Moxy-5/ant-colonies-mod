package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.client.OutOfSight;

import net.minecraft.client.multiplayer.ClientLevel;

/** Every change of a block in the player's world is told to {@link OutOfSight}, so that an insect whose wall is gone is drawn at once. */
@Mixin(ClientLevel.class)
public abstract class BlocksChangedMixin {
    @Inject(method = "setBlocksDirty", at = @At("HEAD"), require = 0)
    private void antcolonies$blockChanged(CallbackInfo info) {
        OutOfSight.blockChanged();
    }
}
