package com.antcolonies.mixin;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.client.SharedRules;

import net.minecraft.client.renderer.block.model.multipart.MultiPart;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * A signed-up block's rules worked out once for all its states ({@link SharedRules}, where the why is). Not required:
 * where it cannot be put in, Minecraft works them out for every state as it did.
 */
@Mixin(MultiPart.class)
public abstract class MultiPartMixin {
    @Shadow @Final @Mutable private List<Selector> selectors;
    @Unique private SharedRules antcolonies$shared;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void antcolonies$share(StateDefinition<Block, BlockState> definition, List<Selector> rules, CallbackInfo info) {
        antcolonies$shared = SharedRules.of(definition, rules);
        if (antcolonies$shared != null) {
            selectors = antcolonies$shared.rules();
        }
    }

    @Inject(method = "getDependencies", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$pieces(CallbackInfoReturnable<Collection<ResourceLocation>> callback) {
        if (antcolonies$shared != null && antcolonies$shared.pieces() != null) {
            callback.setReturnValue(antcolonies$shared.pieces());
        }
    }

    @Inject(method = "getDependencies", at = @At("RETURN"), require = 0)
    private void antcolonies$keepPieces(CallbackInfoReturnable<Collection<ResourceLocation>> callback) {
        if (antcolonies$shared != null) {
            antcolonies$shared.keepPieces(callback.getReturnValue());
        }
    }

    @Inject(method = "resolveParents", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$parents(Function<ResourceLocation, UnbakedModel> resolver, CallbackInfo info) {
        if (antcolonies$shared != null && antcolonies$shared.parentsKnown()) {
            info.cancel();
        }
    }

    @Inject(method = "resolveParents", at = @At("RETURN"), require = 0)
    private void antcolonies$parentsFound(Function<ResourceLocation, UnbakedModel> resolver, CallbackInfo info) {
        if (antcolonies$shared != null) {
            antcolonies$shared.parentsFound();
        }
    }

    @Inject(method = "bake", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, CallbackInfoReturnable<BakedModel> callback) {
        if (antcolonies$shared != null) {
            callback.setReturnValue(antcolonies$shared.bake(baker, sprites, state));
        }
    }
}
