package com.antcolonies.colony;

import java.util.UUID;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Narrow provenance for controlled reset, not authority to join, eat, reproduce or tick. Ordinary saves and
 * daughters get no extra data. Written at the native creation/issue sites, never by setColonyId or a load.
 * Match the original type and UUID as well as parent: copying only an owner or another actor's tag is not enough.
 */
public final class LineageIssue {
    private static final String KEY = "antcolonies:lineageIssue";
    private LineageIssue() {}

    private static CompoundTag receipt(UUID parent, Entity body) {
        var tag = new CompoundTag();
        tag.putInt("version", 1);
        tag.putUUID("parent", parent);
        tag.putUUID("body", body.getUUID());
        tag.putString("type", BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
        return tag;
    }

    public static void mark(Colony colony, Entity body) {
        UUID parent = colony.getId();
        if (parent.version() != 8 || !parent.equals(ColonyManager.colonyOf(body))
                || !colony.royalLineage().map(r -> r.birth() == null).orElse(false)
                || !(body.level() instanceof ServerLevel level) || ColonyManager.get(level).getColony(parent) != colony
                || !colony.lineageBirthAllowed(level) || body.getPersistentData().contains(KEY)) return;
        body.getPersistentData().put(KEY, receipt(parent, body));
    }

    public static boolean matches(UUID parent, Entity body) {
        return parent.equals(ColonyManager.colonyOf(body)) && receipt(parent, body).equals(body.getPersistentData().get(KEY));
    }
}
