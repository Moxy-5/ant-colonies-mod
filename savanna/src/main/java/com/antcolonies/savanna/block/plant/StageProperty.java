package com.antcolonies.savanna.block.plant;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import net.minecraft.world.level.block.state.properties.Property;

/**
 * A plant's {@code stage} in its block state by name, as Neon's block state files write it (each woodland plant its own
 * list, {@link WoodlandPlant}): one property for every plant, so a plant is a row of a table, not an enum of its own.
 */
public final class StageProperty extends Property<String> {
    private final List<String> names;

    public StageProperty(List<String> names) {
        this("stage", names);
    }

    /** (Where Neon's file calls it something else: the sansevieria's {@code size}, the resurrection bush's {@code state}.) */
    public StageProperty(String property, List<String> names) {
        super(property, String.class);
        this.names = List.copyOf(names);
    }

    @Override
    public Collection<String> getPossibleValues() {
        return names;
    }

    @Override
    public String getName(String value) {
        return value;
    }

    @Override
    public Optional<String> getValue(String value) {
        int i = names.indexOf(value);
        return i < 0 ? Optional.empty() : Optional.of(names.get(i));
    }

    /** The names in order. */
    public List<String> names() {
        return names;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof StageProperty s && super.equals(other) && names.equals(s.names);
    }

    @Override
    public int generateHashCode() {
        return 31 * super.generateHashCode() + names.hashCode();
    }
}
