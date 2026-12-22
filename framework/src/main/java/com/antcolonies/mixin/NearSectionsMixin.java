package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.speed.NearSections;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;

/** Who is in a box is asked of the cubes of land near it only ({@link NearSections}). */
@Mixin(EntitySectionStorage.class)
public abstract class NearSectionsMixin<T extends EntityAccess> {
    @Shadow
    @Final
    private Long2ObjectMap<EntitySection<T>> sections;

    @Inject(method = "forEachAccessibleNonEmptySection", at = @At("HEAD"), require = 0, cancellable = true)
    private void antcolonies$nearOnly(AABB box, AbortableIterationConsumer<EntitySection<T>> consumer, CallbackInfo callback) {
        if (NearSections.on && NearSections.each(box, at -> {
            EntitySection<T> section = sections.get(at);
            return section != null && !section.isEmpty() && section.getStatus().isAccessible() && consumer.accept(section).shouldAbort();
        })) {
            callback.cancel();
        }
    }
}
