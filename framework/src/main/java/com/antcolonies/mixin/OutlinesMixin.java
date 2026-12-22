package com.antcolonies.mixin;

import java.util.Collection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.speed.Outlines;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;

/** A look for who is near goes through the world's hit boxes only where an animal's outline is touched ({@link Outlines}). */
@Mixin(Level.class)
public abstract class OutlinesMixin {
    @ModifyExpressionValue(method = {
            "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V"},
            require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getPartEntities()Ljava/util/Collection;"))
    private Collection<PartEntity<?>> antcolonies$near(Collection<PartEntity<?>> all, @Local(argsOnly = true) AABB box) {
        return Outlines.near((Level) (Object) this, box, all);
    }
}
