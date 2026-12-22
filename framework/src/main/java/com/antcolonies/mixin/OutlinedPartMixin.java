package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.antcolonies.speed.Outlines;

import net.neoforged.neoforge.entity.PartEntity;

/** A hit box knows its animal's outline ({@link Outlines}). */
@Mixin(PartEntity.class)
public abstract class OutlinedPartMixin implements Outlines.Outlined {
    @Unique
    private Outlines.Outline antcolonies$outline;

    @Override
    public Outlines.Outline antcolonies$outline() {
        return antcolonies$outline;
    }

    @Override
    public void antcolonies$outline(Outlines.Outline outline) {
        antcolonies$outline = outline;
    }
}
