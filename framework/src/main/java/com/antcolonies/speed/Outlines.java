package com.antcolonies.speed;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * One outline round all the hit boxes of each big animal, so that a look round for who is near does not go through every hit box in the world.
 *
 * <p>A lion, a buffalo or a python has a hit box for each piece of its body. Minecraft keeps them all in one list, and
 * every look for who is near (each animal makes one or more every tick) ends with the whole list, wherever they are. Measured
 * (2026-12-22, a copy of the user's own world with 33 lions and 32 buffalo) that was 10 of every 100 parts of the server's
 * work. Now the look first asks each big animal's outline, and only where one is touched goes through the
 * list as before: the same answer in the same order.
 *
 * <p>Switched in by {@code mixin/OutlinesMixin} (the look), {@code mixin/SolidOnesTrackMixin} (who is in the world) and
 * {@code mixin/OutlinedPartMixin}, {@code mixin/OutlineMovesMixin} (a hit box that moves makes its animal's outline be drawn
 * again when next asked). On the server's thread only.
 */
public final class Outlines {
    /** Whether the outlines are asked first (false: Minecraft's own way). */
    public static boolean on = !Boolean.getBoolean("antcolonies.outlinesOff");

    /** A hit box that knows the outline it is in. */
    public interface Outlined {
        Outline antcolonies$outline();

        void antcolonies$outline(Outline outline);
    }

    /** One animal's outline. */
    public static final class Outline {
        private final Entity animal;
        private final PartEntity<?>[] parts;
        private double x0, y0, z0, x1, y1, z1;
        /** A hit box has moved since it was drawn. */
        public boolean moved = true;

        private Outline(Entity animal, PartEntity<?>[] parts) {
            this.animal = animal;
            this.parts = parts;
        }

        private boolean touches(AABB box) {
            if (moved) {
                draw();
            }
            return x0 < box.maxX && x1 > box.minX && y0 < box.maxY && y1 > box.minY && z0 < box.maxZ && z1 > box.minZ;
        }

        private void draw() {
            moved = false;
            x0 = y0 = z0 = Double.POSITIVE_INFINITY;
            x1 = y1 = z1 = Double.NEGATIVE_INFINITY;
            for (PartEntity<?> part : parts) {
                AABB box = part.getBoundingBox();
                x0 = Math.min(x0, box.minX);
                y0 = Math.min(y0, box.minY);
                z0 = Math.min(z0, box.minZ);
                x1 = Math.max(x1, box.maxX);
                y1 = Math.max(y1, box.maxY);
                z1 = Math.max(z1, box.maxZ);
            }
        }
    }

    /** The big animals of one world, and how many hit boxes they have in all. */
    private static final class Known {
        final List<Outline> outlines = new ArrayList<>();
        int parts;
    }

    private static final Map<Level, Known> KNOWN = new WeakHashMap<>();
    private static Level lastLevel;
    private static Known last;

    private Outlines() {
    }

    /** Something came into this world. */
    public static void in(Level level, Entity entity) {
        Known known = KNOWN.computeIfAbsent(level, l -> new Known());
        if (entity.isMultipartEntity() && entity.getParts() != null && entity.getParts().length > 0) {
            Outline outline = new Outline(entity, entity.getParts().clone());
            for (PartEntity<?> part : outline.parts) {
                if (part instanceof Outlined outlined) {
                    outlined.antcolonies$outline(outline);
                } else {
                    return;                         // (not told when it moves: the count is short, and the list is gone through as before)
                }
            }
            known.outlines.add(outline);
            known.parts += outline.parts.length;
        }
    }

    /** Something went out of it. */
    public static void out(Level level, Entity entity) {
        Known known = KNOWN.get(level);
        if (known != null && entity.isMultipartEntity()) {
            for (int i = known.outlines.size() - 1; i >= 0; i--) {
                Outline outline = known.outlines.get(i);
                if (outline.animal == entity) {
                    known.outlines.remove(i);
                    known.parts -= outline.parts.length;
                    for (PartEntity<?> part : outline.parts) {
                        ((Outlined) part).antcolonies$outline(null);
                    }
                }
            }
        }
    }

    /** The hit boxes to go through for this box: {@code all} of the world's, or none where it is sure that none is in it. */
    public static Collection<PartEntity<?>> near(Level level, AABB box, Collection<PartEntity<?>> all) {
        if (!on || level.isClientSide || all.isEmpty()) {
            return all;
        }
        if (level != lastLevel) {
            Known known = KNOWN.get(level);
            if (known == null) {
                return all;
            }
            lastLevel = level;
            last = known;
        }
        Known known = last;
        if (known.parts != all.size()) {
            return all;                             // some came in another way than ours: Minecraft's own way
        }
        for (int i = 0, n = known.outlines.size(); i < n; i++) {
            if (known.outlines.get(i).touches(box)) {
                return all;
            }
        }
        return List.of();
    }

    /** The server has stopped. */
    public static void forget() {
        KNOWN.clear();
        lastLevel = null;
        last = null;
    }
}
