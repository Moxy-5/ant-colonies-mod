package com.antcolonies.savanna.driver.trail;

import com.antcolonies.savanna.SavannaMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import org.jetbrains.annotations.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Every trail of smell in this land ({@link SmellTrail}), saved with it. Nothing is done for a trail that no ant asks about. */
public final class SmellTrails extends SavedData {
    private static final String NAME = SavannaMod.MODID + "_smell_trails";

    private final Map<UUID, SmellTrail> trails = new LinkedHashMap<>();

    public static SmellTrails get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SmellTrails::new, SmellTrails::load, null), NAME);
    }

    /** A new trail that begins here, with no smell on it yet. */
    public SmellTrail begin(BlockPos home) {
        SmellTrail trail = new SmellTrail(UUID.randomUUID(), home);
        trails.put(trail.id, trail);
        setDirty();
        return trail;
    }

    public void end(UUID id) {
        trails.remove(id);
        setDirty();
    }

    /** This trail as it smells now; null if there is none such. */
    @Nullable
    public SmellTrail trail(ServerLevel level, UUID id) {
        SmellTrail trail = trails.get(id);
        if (trail != null) {
            trail.look(level, level.getGameTime());
            setDirty();
        }
        return trail;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        long now = trails.values().stream().mapToLong(SmellTrail::lookedAt).max().orElse(0L);
        trails.values().forEach(trail -> list.add(trail.save(now)));
        tag.put("trails", list);
        return tag;
    }

    /** Tests only: this trail written down and read back, as over a save. */
    @Nullable
    public static SmellTrail readBackForTests(ServerLevel level, UUID id) {
        SmellTrail trail = load(get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess()).trails.get(id);
        if (trail != null) {
            trail.look(level, level.getGameTime());
        }
        return trail;
    }

    private static SmellTrails load(CompoundTag tag, HolderLookup.Provider registries) {
        SmellTrails all = new SmellTrails();
        for (Tag one : tag.getList("trails", Tag.TAG_COMPOUND)) {
            SmellTrail trail = SmellTrail.load((CompoundTag) one);
            all.trails.put(trail.id, trail);
        }
        return all;
    }
}
