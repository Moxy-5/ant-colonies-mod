package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.speed.SaveRound;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;

/** The search for changed chunks takes a tenth of them a tick ({@link SaveRound}). Not required: without it Minecraft's own runs. */
@Mixin(ChunkMap.class)
public abstract class SaveRoundMixin {
    @Shadow
    private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;
    @Unique
    private final SaveRound antcolonies$round = new SaveRound();

    @ModifyExpressionValue(method = "processUnloads", require = 0, at = @At(value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/objects/ObjectCollection;iterator()Lit/unimi/dsi/fastutil/objects/ObjectIterator;"))
    private ObjectIterator<ChunkHolder> antcolonies$aPart(ObjectIterator<ChunkHolder> all) {
        return antcolonies$round.part(all, visibleChunkMap.size());
    }
}
