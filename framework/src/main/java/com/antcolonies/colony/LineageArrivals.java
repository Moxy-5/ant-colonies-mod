package com.antcolonies.colony;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Negative evidence only. A chunk can finish loading even when the initial disk join
 * was refused. A pending entry cannot feed, hatch, create or reserve a member. The
 * original attempt deadline still runs if that individual never returns.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class LineageArrivals {
    static final String KEY = "lineagePendingJoins";
    private static final int LIMIT = 64; // bounded even for damaged entity regions
    private record Awaited(UUID body, Brood.Commitment member, boolean egg) {}
    private final Map<UUID, Awaited> pending = new LinkedHashMap<>();
    private boolean overflow;

    private static Awaited identify(Entity entity, UUID owner) {
        if (entity instanceof AntEggEntity e && owner.equals(e.getColonyId()) && !e.inertLineage()
                && LineageBrood.isProtected(e.commitment())) return new Awaited(e.getUUID(), e.commitment(), true);
        if (entity instanceof AntLarvaEntity l && owner.equals(l.getColonyId()) && !l.inertLineage()
                && LineageBrood.isProtected(l.commitment())) return new Awaited(l.getUUID(), l.commitment(), false);
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) return;
        var entity = event.getEntity();
        UUID owner = entity instanceof AntEggEntity e ? e.getColonyId()
                : entity instanceof AntLarvaEntity l ? l.getColonyId() : null;
        if (owner == null) return;
        var entry = identify(entity, owner);
        if (entry == null) return;
        var manager = ColonyManager.get(level);
        var colony = manager.getColony(owner);
        if (colony == null || colony.royalLineage().isEmpty() || colony.away().isFoldedIn(entry.body)) return;
        var ledger = colony.brood().arrivals;
        var prior = ledger.pending.get(entry.body);
        if (prior != null ? !prior.equals(entry) : ledger.pending.size() >= LIMIT) ledger.overflow = true;
        else ledger.pending.put(entry.body, entry);
        manager.markChanged();
    }

    /** onAddedToLevel alone is insufficient: the disk loader can call it even on refusal. */
    boolean reconcile(ServerLevel level, Colony colony) {
        if (!pending.isEmpty() && pending.values().removeIf(w -> {
            if (colony.away().isFoldedIn(w.body)) return true; // tombstone, not a second living owner
            var registered = level.getEntity(w.body);
            return registered != null && registered.isAlive() && w.equals(identify(registered, colony.getId()));
        })) ColonyManager.get(level).markChanged();
        return pending.isEmpty() && !overflow;
    }

    boolean blocks(UUID member) {
        return overflow || pending.values().stream().anyMatch(w -> member.equals(w.member.id()));
    }

    void save(CompoundTag tag, UUID owner) {
        if (pending.isEmpty() && !overflow) return;
        var data = new CompoundTag();
        data.putInt("format", 1);
        data.putUUID("owner", owner);
        data.putBoolean("overflow", overflow);
        var records = new ListTag();
        pending.values().forEach(w -> {
            var entry = new CompoundTag();
            entry.putUUID("body", w.body);
            entry.putBoolean("egg", w.egg);
            Brood.Commitment.save(entry, w.member);
            records.add(entry);
        });
        data.put("records", records);
        tag.put(KEY, data);
    }

    void load(CompoundTag tag, Colony colony) {
        if (tag.getAllKeys().stream().anyMatch(key -> key.startsWith(KEY) && !key.equals(KEY)))
            throw new IllegalArgumentException("Unknown pending lineage registrations");
        if (!tag.contains(KEY)) return;
        if (colony.royalLineage().isEmpty() || !(tag.get(KEY) instanceof CompoundTag data)
                || !data.getAllKeys().equals(Set.of("format","owner","overflow","records"))
                || !data.contains("format", Tag.TAG_INT) || data.getInt("format") != 1
                || !data.hasUUID("owner") || !data.getUUID("owner").equals(colony.getId())
                || !LineageBrood.isBoolean(data, "overflow") || !(data.get("records") instanceof ListTag records)
                || records.size() > LIMIT || records.isEmpty() && !data.getBoolean("overflow")
                || !records.isEmpty() && records.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Unsupported pending lineage registrations");
        overflow = data.getBoolean("overflow");
        for (int i = 0; i < records.size(); i++) {
            var row = records.getCompound(i);
            var member = Brood.Commitment.load(row);
            if (row.size() != 4 || !row.hasUUID("body") || !LineageBrood.isBoolean(row, "egg")
                    || !LineageBrood.isProtected(member)
                    || pending.putIfAbsent(row.getUUID("body"), new Awaited(row.getUUID("body"), member, row.getBoolean("egg"))) != null)
                throw new IllegalArgumentException("Invalid pending lineage registration");
        }
    }
}
