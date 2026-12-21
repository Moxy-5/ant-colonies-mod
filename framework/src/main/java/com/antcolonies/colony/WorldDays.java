package com.antcolonies.colony;

import com.antcolonies.ColonyFrameworkMod;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The world's days counted on, never back (review R20-3, 26, 27, 59, 75 to 78). {@code /time set day} puts Minecraft's own
 * count back to the first day, and everything that keeps a day's number then broke: trees waited for the old day to come
 * round again before they lived on, dead ones turned green, and an animal set back to the same day each evening never did
 * its once-a-day things again. Here a clock set back is the same hour of the <i>next</i> day, as if the player had slept.
 * <p>
 * The hour is always Minecraft's; only whole days are added. Every animal, tree, hive and fruit asks it
 * ({@link Colony#dayTimeAt}); the colonies keep to Minecraft's own ({@link Colony#timeOfDay}).
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class WorldDays extends SavedData {
    private static final String NAME = "colonyframework_days";
    private static final long DAY = 24000L;
    /**
     * Set back by less than this (an hour), the clock is only put back: a command block that holds the sun at noon does it
     * every tick, and each time would else be a day more.
     */
    static final long SMALL = 1000L;

    /** The time added now (whole days; read by any thread, world making's too). */
    private static volatile long added;
    /** The clock as last read, days added. */
    private static volatile long seen = Long.MIN_VALUE;

    private long ahead;
    /** The clock as last seen, days added. */
    private long last = Long.MIN_VALUE;

    /** The day time now ({@link Level#getDayTime}'s scale: 0 is 6:00, 24,000 a day), which never loses a day. A player's own side: Minecraft's. */
    public static long clock(Level level) {
        if (level.isClientSide) {
            return level.getDayTime();
        }
        if (level.getDayTime() + added + SMALL < seen && level instanceof ServerLevel server && server.getServer().isSameThread()) {
            read(server.getServer());                    // (set back inside this very tick, by a command block or a data pack)
        }
        return level.getDayTime() + added;
    }

    /** The time to add from here on, the clock last read as {@code last} and now showing {@code raw}. */
    static long aheadAt(long raw, long ahead, long last) {
        long back = last == Long.MIN_VALUE ? 0 : last - (raw + ahead);
        return back < SMALL ? ahead : ahead + -Math.floorDiv(-back, DAY) * DAY;
    }

    private void read(long raw) {
        ahead = aheadAt(raw, ahead, last);
        added = ahead;
        if (last != raw + ahead) {
            last = raw + ahead;
            setDirty();
        }
        seen = last;
    }

    private static void read(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(WorldDays::new, WorldDays::load, null), NAME).read(level.getDayTime());
    }

    /** Before the world's animals load. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            read(level.getServer());
        }
    }

    /** Before anything lives its tick: a {@code /time set} was typed between two. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTick(ServerTickEvent.Pre event) {
        read(event.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        added = 0;
        seen = Long.MIN_VALUE;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("ahead", ahead);
        tag.putLong("last", last);
        return tag;
    }

    private static WorldDays load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldDays days = new WorldDays();
        days.ahead = tag.getLong("ahead");
        days.last = tag.getLong("last");
        return days;
    }
}
