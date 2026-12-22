package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.worldgen.QuickSections;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;

/**
 * A saved chunk's blocks are made ready the quick way ({@link QuickSections}, where the why is). Not required: where it
 * cannot be put in, or this turns out to be another codec than the blocks', Minecraft's own way runs.
 */
@Mixin(ChunkSerializer.class)
public abstract class QuickSectionsMixin {
    @Shadow @Final private static Codec<PalettedContainer<BlockState>> BLOCK_STATE_CODEC;

    /** (The third thing {@code write} encodes: old land's blending, land below zero, the blocks, the biomes.) */
    @SuppressWarnings("unchecked")
    @WrapOperation(method = "write", require = 0, at = @At(value = "INVOKE", ordinal = 2,
            target = "Lcom/mojang/serialization/Codec;encodeStart(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"))
    private static DataResult<Tag> antcolonies$quickly(Codec<?> codec, DynamicOps<Tag> ops, Object section, Operation<DataResult<Tag>> minecraft) {
        if (codec == BLOCK_STATE_CODEC && ops == NbtOps.INSTANCE && section != null && section.getClass() == PalettedContainer.class) {
            DataResult<Tag> quick = QuickSections.encode(BLOCK_STATE_CODEC, (PalettedContainer<BlockState>) section);
            if (quick != null) {
                return quick;
            }
        }
        return minecraft.call(codec, ops, section);
    }
}
