package com.antcolonies.speed;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The creatures and things others cannot walk through (boats, shulkers), kept in a list for each world.
 *
 * <p>Every time an animal moves, and one standing still does too, Minecraft looks for such a thing in its way among everything
 * near it and among every hit box of every big animal in the world: measured (2026-12-22, 520 animals), 0.7 ms of a tick
 * of 15.3, more with herds about, and there is hardly ever one to find. With the list at hand the answer "none" costs
 * nothing; where one is near, Minecraft's own search runs as it did.
 *
 * <p>Filled by {@code mixin/SolidOnesTrackMixin} as things come into and go out of the world, asked by {@code mixin/SolidOnesMixin}.
 * On the server's thread only (the players' own side is left as it is).
 */
public final class SolidOnes {
    /** Whether the list is asked first (false: Minecraft's own way; {@code watch/Flight} sets it to measure). */
    public static boolean on = !Boolean.getBoolean("antcolonies.solidOnesOff");
    /** More of them than this in a world and Minecraft's own search is no dearer. */
    static final int MOST = 32;

    private static final Map<Level, List<Entity>> SOLID = new WeakHashMap<>();
    private static Level lastLevel;
    private static List<Entity> last;

    /** Whether things of a class may stand in another's way: it has its own say on it (Minecraft's plain answer is no). */
    private static final ClassValue<Boolean> MAY_STAND_IN_THE_WAY = own("canBeCollidedWith");
    /** Whether a class has its own say on what stands in its way (a boat: whatever can be pushed). */
    private static final ClassValue<Boolean> OWN_SAY = own("canCollideWith", Entity.class);

    private SolidOnes() {
    }

    private static ClassValue<Boolean> own(String method, Class<?>... args) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                try {
                    return type.getMethod(method, args).getDeclaringClass() != Entity.class;
                } catch (NoSuchMethodException e) {
                    return true;
                }
            }
        };
    }

    /** Something came into this world. */
    public static void in(Level level, Entity entity) {
        List<Entity> solid = SOLID.computeIfAbsent(level, l -> new ArrayList<>());
        if (MAY_STAND_IN_THE_WAY.get(entity.getClass())) {
            solid.add(entity);
        }
        if (entity.isMultipartEntity() && entity.getParts() != null) {
            for (Entity part : entity.getParts()) {
                if (MAY_STAND_IN_THE_WAY.get(part.getClass())) {
                    solid.add(part);
                }
            }
        }
    }

    /** Something went out of it. */
    public static void out(Level level, Entity entity) {
        List<Entity> solid = SOLID.get(level);
        if (solid != null && !solid.isEmpty()) {
            solid.removeIf(e -> e == entity || e instanceof net.neoforged.neoforge.entity.PartEntity<?> part && part.getParent() == entity);
        }
    }

    /** Whether it is sure that nothing stands in the way of {@code mover} in this box (false: look the long way). */
    public static boolean none(Level level, Entity mover, AABB box) {
        if (!on || level.isClientSide) {
            return false;
        }
        if (level != lastLevel) {
            List<Entity> known = SOLID.get(level);
            if (known == null) {
                return false;
            }
            lastLevel = level;
            last = known;
        }
        List<Entity> solid = last;
        if (solid.size() > MOST || OWN_SAY.get(mover.getClass())) {
            return false;
        }
        for (int i = 0; i < solid.size(); i++) {
            if (solid.get(i).getBoundingBox().inflate(1.0).intersects(box)) {
                return false;
            }
        }
        return true;
    }

    /** The server has stopped. */
    public static void forget() {
        SOLID.clear();
        lastLevel = null;
        last = null;
    }
}
