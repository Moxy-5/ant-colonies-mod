package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.CarcassPieces;
import com.antcolonies.savanna.animal.FieldCricketEntity;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A bug the driver ants catch and cut up (docs/plans/driver-ants-behaviour.md, steps 2 to 5): where its legs are taken, and the parts it
 * comes apart in (Neon's bodies, {@code carcasses/remains_<look>.json}). Every number that is not in those files is my pick.
 */
public enum PreyBug {
    /** Its legs from the model's own (tools/field_cricket_models.py, and Neon's body for how they lie), a little short of their whole reach. */
    FIELD_CRICKET("field_cricket", FieldCricketEntity.MODEL_SCALE, new String[] {"", "_ebony"},
            pair("1", 1.874, 0.100, 0.055, 0.113, 0.055, 0.053, 0.017, 30.0), pair("2", 1.752, 0.026, 0.066, 0.031, 0.085, 0.036, 0.009, 90.0),
            pair("3", 2.766, -0.112, 0.065, -0.140, 0.114, -0.155, 0.063, 150.0));

    /** What a part is worth as food, by who can carry it (Neon's {@code small}, {@code medium}, {@code team}); a cricket is 36. */
    private static final int SMALL = 2, MEDIUM = 4, TEAM = 8;

    /**
     * One leg: its bones ({@code leg_l1} and on), how long its foot is past the last joint (model px), where the foot is taken as the bug stands
     * and where it is when she has pulled the leg straight, and where it is as the dead bug lies (each ahead of the bug's middle and out to the side, blocks), and which way she
     * stands from there (degrees from its nose, to its own side). {@code side}: 1 left, -1 right.
     */
    public record Leg(String bones, double foot, double ahead, double aside, double pulledAhead, double pulledAside, double liesAhead, double liesAside, double from, int side) {
    }

    /**
     * One part: its bit, the leg it is (-1: none), its food, how strong its carriers must be together to go at their full pace (a small one is
     * 1, a medium 2, a soldier 4), the bits that come off before it, where her jaws take it (model px), how far
     * its middle is from there and the bones it is drawn with.
     */
    public record Part(String id, int bit, int leg, int worth, int weight, int before, Vec3 grip, double reach, List<String> bones) {
    }

    public final String look;
    public final float modelScale;
    /** Its coats' last names, as its living kind has them. */
    public final String[] coats;
    public final List<Leg> legs;
    @Nullable
    private List<Part> parts;

    PreyBug(String look, float modelScale, String[] coats, Leg[]... legs) {
        this.look = look;
        this.modelScale = modelScale;
        this.coats = coats;
        List<Leg> all = new ArrayList<>();
        for (Leg[] two : legs) {
            all.addAll(List.of(two));
        }
        this.legs = List.copyOf(all);
    }

    private static Leg[] pair(String number, double foot, double ahead, double aside, double pulledAhead, double pulledAside, double liesAhead, double liesAside, double from) {
        return new Leg[] {new Leg("leg_l" + number, foot, ahead, aside, pulledAhead, pulledAside, liesAhead, liesAside, from, 1),
                new Leg("leg_r" + number, foot, ahead, aside, pulledAhead, pulledAside, liesAhead, liesAside, from, -1)};
    }

    /** The bug with this look ({@code field_cricket_female}: a field cricket); null: none that comes apart. */
    @Nullable
    public static PreyBug of(String look) {
        for (PreyBug bug : values()) {
            if (look.startsWith(bug.look)) {
                return bug;
            }
        }
        return null;
    }

    /** Its parts, by their bits. (Its looks come apart alike.) */
    public synchronized List<Part> parts() {
        if (parts == null) {
            CarcassPieces pieces = CarcassPieces.of("remains_" + look);
            int chest = pieces.pieces().stream().filter(p -> p.id().equals("piece_chest") || p.id().equals("piece_front_body")).mapToInt(p -> 1 << p.bit()).sum();
            List<Part> all = new ArrayList<>();
            for (CarcassPieces.Piece p : pieces.pieces()) {
                int leg = -1;
                for (int i = 0; i < legs.size(); i++) {
                    leg = p.bones().contains("piece_" + legs.get(i).bones()) ? i : leg;
                }
                Vec3 grip = p.grip();
                if (p.id().equals("piece_head")) { // (its face: whoever stands before it takes it there, not at the neck)
                    grip = new Vec3(p.middle().x, grip.y, p.middle().z + 0.6 * (p.middle().z - grip.z));
                }
                int[] of = switch (p.carriers()) {
                    case "small" -> new int[] {SMALL, 1};
                    case "medium" -> new int[] {MEDIUM, 2};
                    default -> new int[] {TEAM, 4};
                };
                // (the belly after the chest: only then is its front free to take hold of)
                all.add(new Part(p.id(), p.bit(), leg, of[0], of[1], p.before() | (p.id().equals("piece_belly") ? chest : 0), grip,
                        Math.hypot(p.middle().x - grip.x, p.middle().z - grip.z), p.bones()));
            }
            all.sort(java.util.Comparator.comparingInt(Part::bit));
            parts = List.copyOf(all);
        }
        return parts;
    }

    public int all() {
        return (1 << parts().size()) - 1;
    }

    /** The part that is this leg; null if it has none such. */
    @Nullable
    public Part legPart(int leg) {
        return parts().stream().filter(part -> part.leg() == leg).findFirst().orElse(null);
    }

    // --- where things are round a bug that stands or lies somewhere, looking some way ---

    /** So far ahead and to the left from there, for one who looks along {@code yaw}, turned {@code left} degrees to the left. */
    static Vec3 from(Vec3 point, float yaw, double left, double ahead, double aside) {
        double way = Math.toRadians(yaw - left), sin = Math.sin(way), cos = Math.cos(way);
        return point.add(-sin * ahead + cos * aside, 0.0, cos * ahead + sin * aside);
    }

    /** Where that foot is, pulled out so far (0: as it stands, 1: the leg straight). */
    Vec3 foot(int leg, Vec3 middle, float yaw, double size, double pulled) {
        Leg of = legs.get(leg);
        return from(middle, yaw, 0.0, (of.ahead + (of.pulledAhead - of.ahead) * pulled) * size, of.side * (of.aside + (of.pulledAside - of.aside) * pulled) * size);
    }

    /** Where her jaws have this part of a body that lies there: a leg by its foot, pulled out so far (1: straight), anything else from before it. */
    Vec3 hold(Part part, Vec3 middle, float yaw, double size, double pulled) {
        if (part.leg() < 0) {
            double px = modelScale * size / 16.0;
            return from(middle, yaw, 0.0, -part.grip().z * px, part.grip().x * px);
        }
        Leg of = legs.get(part.leg());
        return from(middle, yaw, 0.0, (of.liesAhead + (of.pulledAhead - of.liesAhead) * pulled) * size, of.side * (of.liesAside + (of.pulledAside - of.liesAside) * pulled) * size);
    }

    /** Which way from there she stands (degrees to the left of its nose). */
    double standsFrom(Part part) {
        return part.leg() >= 0 ? legs.get(part.leg()).side * legs.get(part.leg()).from : 0.0;
    }
}
