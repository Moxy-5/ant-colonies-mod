package com.antcolonies.entity.body;

import com.antcolonies.colony.LandReady;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * Two animals playing one move together (the play-wrestling duets, Neon's plan {@code docs/handoff/play-duets.md}, step 4,
 * 2026-11-28): an animal's duet table, {@code assets/<mod>/duets/<animal>.json}, written by {@code tools/duets.py} from its
 * body plan's {@code "duets"} and the two clips' stage notes, never by hand. Each duet has two parts, A's clip and B's, and
 * where each animal stands every tick on one shared stage (sixteenths of a block at the sizes it was made for: x to the
 * stage's left, z toward its back, so 0 degrees faces -z; a heading + to the left). The offline checker
 * ({@code tools/clip_check.py --duet}) proved the two clips together on that stage: no body inside the other, every touch
 * reaching, planted feet still.
 * <p>
 * The game plays a duet the way it plays a block move ({@link BlockMoves}): each partner keeps the same synced
 * {@link Show} (the duet, its stage in the world, its start in game time), so the server and every screen work out the
 * same place, heading and clip moment for both from the same clock, and the two never drift apart.
 * <ul>
 * <li><b>The server</b> sets each one on its stage spot every tick ({@link Placement}): nothing pushes it, its walk's
 * leftovers are cleared, its height is the ground's (the arena is flat).</li>
 * <li><b>A screen</b> sets each one where its stage puts it at its tick of that screen's clock ({@link MoveClock}, which
 * never follows the server setting the time back), heading included, and plays its clip at that same moment through the
 * clip player's own clock ({@link SteadyController#clock}).</li>
 * <li><b>The start</b>: each walks to its first spot itself (its own legs), and the duet eases it from where it stands
 * onto that spot over the clips' blend ({@link Duet#lead}), as its clip player blends from its idle into the duet's first
 * frame (both the idle's pose: the checker's seams).</li>
 * <li><b>A flier's start</b> (2026-11-29, the martial eagle's stoop on a hare): a partner whose duet clip holds its
 * height in its root ({@link Duet#lift}, the table's {@code lift_a}) flies in. Its own flight brings it to its fly-in point
 * ({@link Stage#flyIn}: the lead's worth of the clips' first step short of its first spot, at its first spot's height plus
 * the lift plus the lead's worth of the root's first drop), going the clips' own speed ({@link Stage#flyInVelocity}); over
 * the lead the duet moves it on straight to its first spot at that even speed, its height down to the stage's at the
 * same even rate as its clip player blends its root up to the lift, so the bird drawn flies on one straight line; from
 * then its clip's root carries its height. Off the ground over the lead (and the tick after) is no cut.</li>
 * <li><b>A cut</b> ({@link Player#cut}): either one hurt, its partner gone or out of the duet, the ground gone from under
 * it. It stands where its last spot put it (every spot is on the arena's open, flat ground, so never in a block) and its
 * clip player blends into whatever it does next.</li>
 * <li><b>B eaten whole</b> (2026-12-10, the rock python's duets, {@code docs/plans/python-hunt.md}; the table's
 * {@code consume_b} and {@code consume_tick}): at that clip tick A's player takes B out of the world (no death, no drops)
 * and A plays on alone to its clips' end ({@link Player#ate}).</li>
 * <li><b>A box that is not the model's root</b> ({@link Player#boxAhead}, 2026-12-10): a stage's rows say where each
 * model's root is; an animal whose box lies ahead of its root (the python, whose box is its head) is placed that far
 * ahead along its heading, and eased from its root, so its model is drawn just where the stage puts it.</li>
 * </ul>
 * Not riding (Neon's handoff had B ride A, as the lion rides its prey): both are placed from the one synced clock on every
 * side, which needs no mount or dismount, never leaves one stuck on the other, and keeps both exactly in step.
 * <p>
 * Species-neutral: the lion cubs' and the otters' duets first; any animal with a duet table and a {@link Player}.
 */
public final class Duets {
    private static final Map<String, Duets> LOADED = new ConcurrentHashMap<>();

    /** Near enough its first spot to start (blocks at size 1) and turned near enough its first heading (degrees; my picks). */
    public static final double READY = 0.2;
    public static final float READY_YAW = 15.0F;
    /** Two partners' sizes may differ this much (a share) from the sizes the duet was made for (Neon's pick). */
    public static final double SIZE_SPREAD = 0.12;
    /** A square of a duet's covered ground is this wide (px; {@code GROUND_CELL} of {@code tools/duets.py}). */
    static final double GROUND_CELL = 8.0;

    /** A named moment of a duet (a touch, a flop): the clips' tick it comes at. */
    public record Beat(int tick, String name) {
    }

    /** One duet as its table has it. */
    public static final class Duet {
        private final int index;
        /** The table it is of (its file's path). */
        private final String table;
        private final String name, partner, clipA, clipB;
        private final double sizeA, sizeB, arenaRadius, startGap, endGap, liftA, liftB, dropA, dropB;
        private final int ticks, lead, consumeTick;
        private final boolean waterOk, consumeB;
        /** Each partner's rows, one a tick from the clips' start to their end (ticks + 1 rows): x, z (px), heading (degrees + left). */
        private final float[][] a, b;
        private final List<Beat> beats;
        /** The squares of ground its bodies cover ({@link #GROUND_CELL} px each, i and j in turn), when no more than those must be flat; null: its whole arena. */
        @Nullable
        private final int[] ground;

        Duet(String table, int index, String name, JsonObject d) {
            this.table = table;
            this.index = index;
            this.name = name;
            partner = d.get("partner").getAsString();
            clipA = d.get("clip_a").getAsString();
            clipB = d.get("clip_b").getAsString();
            sizeA = d.get("size_a").getAsDouble();
            sizeB = d.get("size_b").getAsDouble();
            ticks = d.get("ticks").getAsInt();
            lead = Math.max(d.get("blend_a").getAsInt(), d.get("blend_b").getAsInt());
            arenaRadius = d.get("arena_radius").getAsDouble();
            waterOk = d.get("water_ok").getAsBoolean();
            startGap = d.get("start_gap").getAsDouble();
            endGap = d.get("end_gap").getAsDouble();
            liftA = d.has("lift_a") ? d.get("lift_a").getAsDouble() : 0.0;
            liftB = d.has("lift_b") ? d.get("lift_b").getAsDouble() : 0.0;
            dropA = d.has("drop_a") ? d.get("drop_a").getAsDouble() : 0.0;
            dropB = d.has("drop_b") ? d.get("drop_b").getAsDouble() : 0.0;
            consumeB = d.has("consume_b") && d.get("consume_b").getAsBoolean();
            consumeTick = consumeB && d.has("consume_tick") ? d.get("consume_tick").getAsInt() : -1;
            a = rows(d.getAsJsonArray("a"));
            b = rows(d.getAsJsonArray("b"));
            List<Beat> list = new ArrayList<>();
            for (JsonElement e : d.getAsJsonArray("beats")) {
                JsonObject beat = e.getAsJsonObject();
                list.add(new Beat(beat.get("tick").getAsInt(), beat.get("name").getAsString()));
            }
            beats = List.copyOf(list);
            JsonArray squares = d.getAsJsonArray("ground");
            ground = squares == null ? null : new int[squares.size()];
            for (int i = 0; squares != null && i < squares.size(); i++) {
                ground[i] = squares.get(i).getAsInt();
            }
            if (a.length == 0 || b.length == 0) {
                throw new IllegalStateException("duet " + name + " has no stage rows");
            }
        }

        private static float[][] rows(JsonArray rows) {
            float[][] out = new float[rows.size()][3];
            for (int i = 0; i < out.length; i++) {
                JsonArray r = rows.get(i).getAsJsonArray();
                for (int k = 0; k < 3; k++) {
                    out[i][k] = r.get(k).getAsFloat();
                }
            }
            return out;
        }

        public int index() {
            return index;
        }

        public String name() {
            return name;
        }

        /** The partner's animal (its model's name; the same animal for every duet so far). */
        public String partner() {
            return partner;
        }

        public String clip(boolean asB) {
            return asB ? clipB : clipA;
        }

        /** The clips' length (ticks). */
        public int ticks() {
            return ticks;
        }

        /** The blend into the clips (ticks): the duet's start eases each one onto its first spot over it. */
        public int lead() {
            return lead;
        }

        /** The whole duet in game ticks: the lead, then the clips. */
        public int length() {
            return lead + ticks;
        }

        public double arenaRadius() {
            return arenaRadius;
        }

        /** Whether it may be played in water a block deep (on the bed). */
        public boolean waterOk() {
            return waterOk;
        }

        /** How far apart the two start and end (px at the sizes it was made for, middle to middle). */
        public double startGap() {
            return startGap;
        }

        public double endGap() {
            return endGap;
        }

        public List<Beat> beats() {
            return beats;
        }

        /** Whether A eats B whole: at {@link #consumeTick} B is taken out of the world and A plays on alone. */
        public boolean consumesB() {
            return consumeB;
        }

        /** The clips' tick B is gone at (-1: never). */
        public int consumeTick() {
            return consumeTick;
        }

        /**
         * A partner that flies in: its height over the stage when the clips start, carried by its clip's root (px at the
         * sizes it was made for; 0: it walks in).
         */
        public double lift(boolean asB) {
            return asB ? liftB : liftA;
        }

        public boolean fliesIn(boolean asB) {
            return lift(asB) > 0.0;
        }

        /** How far a flier's clip root comes down over the clips' first tick (px at the sizes it was made for). */
        public double drop(boolean asB) {
            return asB ? dropB : dropA;
        }

        /** The beat at this tick of the clips, or null. */
        @Nullable
        public Beat beat(int clipTick) {
            for (Beat beat : beats) {
                if (beat.tick() == clipTick) {
                    return beat;
                }
            }
            return null;
        }

        /**
         * Whether it is an ambush (Neon's play duets v6, 2026-11-29): B starts not squared up to A (its first heading not
         * about A's turned round) but busy and unaware, so it is played where B stands, as it stands ({@link Stage#onB}),
         * and only A comes to its spot. A face-to-face duet ({@code otter_rear_spar}) has both walk up.
         */
        public boolean ambush() {
            return Math.abs(Mth.wrapDegrees(b[0][2] - a[0][2] - 180.0F)) > 10.0F;
        }

        /** Whether two animals this size (each its drawn size) can play it: their sizes in the duet's own proportion. */
        public boolean fitsSizes(double sizeOfA, double sizeOfB) {
            return sizeMiss(sizeOfA, sizeOfB) <= SIZE_SPREAD;
        }

        /**
         * How far two animals this size are from the proportion it was made for (0: just it): of a duet made at several
         * proportions (the spider's catches, 2026-12-04), the one they miss least is played.
         */
        public double sizeMiss(double sizeOfA, double sizeOfB) {
            return Math.abs((sizeOfA / sizeA) / (sizeOfB / sizeB) - 1.0);
        }

        /** The stage's size for two animals this size: how many times the sizes it was made for, the two's middle. */
        public double stageSize(double sizeOfA, double sizeOfB) {
            return 0.5 * (sizeOfA / sizeA + sizeOfB / sizeB);
        }

        /** A partner's place on the stage at this many ticks into the clips (between two rows: on the line between them). */
        float[] at(boolean asB, double clipTicks) {
            float[][] rows = asB ? b : a;
            double c = Mth.clamp(clipTicks, 0.0, rows.length - 1);
            int i = Math.min((int) Math.floor(c), rows.length - 1);
            int j = Math.min(i + 1, rows.length - 1);
            float f = (float) (c - i);
            float[] r = rows[i], s = rows[j];
            return new float[] {Mth.lerp(f, r[0], s[0]), Mth.lerp(f, r[1], s[1]), r[2] + Mth.wrapDegrees(s[2] - r[2]) * f};
        }

        float[] first(boolean asB) {
            return (asB ? b : a)[0];
        }
    }

    private final Class<?> owner;
    private final String path;
    // not final: reloadAll() swaps in the table read again
    private volatile List<Duet> list = new ArrayList<>();
    private volatile Map<String, Duet> byName = new HashMap<>();

    private Duets(Class<?> owner, String path) {
        this.owner = owner;
        this.path = path;
        try (InputStream in = owner.getResourceAsStream(path)) {
            if (in == null) {
                com.antcolonies.ColonyFrameworkMod.LOGGER.warn("[duets] no duet table {} for {}: no duets", path, owner.getSimpleName());
                return;
            }
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!json.has("format") || json.get("format").getAsInt() != 1) {
                throw new IllegalStateException("format " + json.get("format") + ", this game reads format 1");
            }
            List<Duet> read = new ArrayList<>();
            Map<String, Duet> names = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("duets").entrySet()) {
                Duet d = new Duet(path, read.size(), e.getKey(), e.getValue().getAsJsonObject());
                read.add(d);
                names.put(d.name(), d);
            }
            list = List.copyOf(read);
            byName = Map.copyOf(names);
        } catch (Exception e) {
            throw new IllegalStateException("cannot read the duet table " + path, e);
        }
    }

    /**
     * An animal's duet table, read once from its mod's own files.
     *
     * @param owner a class of the animal's own mod (its jar is where the file is read from)
     */
    public static Duets of(Class<?> owner, String modId, String animal) {
        String path = "/assets/" + modId + "/duets/" + animal + ".json";
        return LOADED.computeIfAbsent(path, p -> new Duets(owner, p));
    }

    /** Reads every duet table again from its file (the film camera's watch mode), into the same objects. */
    public static void reloadAll() {
        for (Duets old : LOADED.values()) {
            Duets fresh = new Duets(old.owner, old.path);
            old.list = fresh.list;
            old.byName = fresh.byName;
        }
    }

    /** Its duets, in the table's order. */
    public List<Duet> all() {
        return list;
    }

    @Nullable
    public Duet duet(String name) {
        return byName.get(name);
    }

    @Nullable
    public Duet duet(int index) {
        List<Duet> l = list;
        return index >= 0 && index < l.size() ? l.get(index) : null;
    }

    // --- the stage -----------------------------------------------------------------------------------------------------

    /**
     * Where a duet's stage is in the world: its middle (blocks; its height the ground's the two stand on), its heading
     * (Minecraft's yaw: the way the stage's forward, -z, faces) and its size (how many times the sizes it was made for).
     * The same sums as the offline tools' ({@code motion_kit.stage_to_world}) and {@link Spots#world}.
     */
    public record Stage(double x, double y, double z, float yaw, double size) {
        /**
         * The stage that fits two animals where they stand now: turned so the line from A's first spot to B's lies along
         * the line between them, its middle between their first spots on the middle between them, so each walks as little
         * as it can to its spot.
         */
        public static Stage between(Duet d, Vec3 a, Vec3 b, double size) {
            float[] a0 = d.first(false), b0 = d.first(true);
            double vx = b0[0] - a0[0], vz = b0[1] - a0[1];
            double wx = b.x - a.x, wz = b.z - a.z;
            if (wx * wx + wz * wz < 1.0E-6) {
                wx = 1.0;                                   // (one on top of the other: any way round)
                wz = 0.0;
            }
            // the stage turns its x, z into the world's as a mirror at half its heading does (stage x is its left, the
            // world's x east), so a stage line at angle a lies at heading - a in the world
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(wz, wx) + Math.atan2(vz, vx)));
            Stage at0 = new Stage(0.0, 0.0, 0.0, yaw, size);
            Vec3 mid = at0.offset(0.5 * (a0[0] + b0[0]), 0.5 * (a0[1] + b0[1]));
            return new Stage(0.5 * (a.x + b.x) - mid.x, Math.min(a.y, b.y), 0.5 * (a.z + b.z) - mid.z, yaw, size);
        }

        /**
         * An ambush's stage ({@link Duet#ambush}), set on B where it stands: turned so B's first heading is the way it faces
         * now (bYaw, Minecraft's), its middle placed so B's first spot is where it stands (its height B's), so B neither
         * steps nor turns into the duet (Neon's anchor-on-B rule, play duets v6).
         */
        public static Stage onB(Duet d, Vec3 b, float bYaw, double size) {
            return on(d.first(true), b, bYaw, size);
        }

        /**
         * The same set on A where it lies (2026-12-10, the rock python's ambush: it lies in wait and its prey comes to it):
         * turned so A's first heading is the way it faces now, A's first spot where its model's root is (its height A's).
         */
        public static Stage onA(Duet d, Vec3 aRoot, float aYaw, double size) {
            return on(d.first(false), aRoot, aYaw, size);
        }

        private static Stage on(float[] first, Vec3 at, float atYaw, double size) {
            float yaw = Mth.wrapDegrees(atYaw + first[2]);
            Vec3 o = new Stage(0.0, 0.0, 0.0, yaw, size).offset(first[0], first[1]);
            return new Stage(at.x - o.x, at.y, at.z - o.z, yaw, size);
        }

        /** This stage moved over the ground (blocks). */
        public Stage moved(double dx, double dz) {
            return new Stage(x + dx, y, z + dz, yaw, size);
        }

        /** A stage point (px) as a step in the world from the stage's middle (blocks). */
        Vec3 offset(double px, double pz) {
            double r = yaw * Mth.DEG_TO_RAD;
            double fx = -Math.sin(r), fz = Math.cos(r), lx = Math.cos(r), lz = Math.sin(r);
            double ahead = -pz * size / 16.0, side = px * size / 16.0;
            return new Vec3(fx * ahead + lx * side, 0.0, fz * ahead + lz * side);
        }

        /** A stage point (px) in the world (its height the stage's). */
        public Vec3 at(double px, double pz) {
            Vec3 o = offset(px, pz);
            return new Vec3(x + o.x, y, z + o.z);
        }

        /** A partner's heading in the world (Minecraft's yaw) from its heading on the stage (degrees + left). */
        public float facing(double stageYaw) {
            return Mth.wrapDegrees(yaw - (float) stageYaw);
        }

        /**
         * Where a partner that flies in must be when the duet begins ({@link Duet#fliesIn}): the lead's worth of the clips'
         * first step short of its first spot, its height the stage's plus its lift plus the lead's worth of its root's
         * first drop (the bird's height: its clip's root is its entry clip's then, at 0).
         */
        public Vec3 flyIn(Duet d, boolean asB) {
            Vec3 at = spot(d, asB), step = flyInVelocity(d, asB);
            return new Vec3(at.x - step.x * d.lead(), y + d.lift(asB) * size / 16.0 - step.y * d.lead(), at.z - step.z * d.lead());
        }

        /** How fast (blocks a tick) and which way a partner that flies in goes there: the clips' first step, and its drop. */
        public Vec3 flyInVelocity(Duet d, boolean asB) {
            float[] r0 = (asB ? d.b : d.a)[0], r1 = (asB ? d.b : d.a)[Math.min(1, (asB ? d.b : d.a).length - 1)];
            Vec3 p0 = at(r0[0], r0[1]), p1 = at(r1[0], r1[1]);
            return new Vec3(p1.x - p0.x, -d.drop(asB) * size / 16.0, p1.z - p0.z);
        }

        /** A partner's first spot and heading. */
        public Vec3 spot(Duet d, boolean asB) {
            float[] r = d.first(asB);
            return at(r[0], r[1]);
        }

        public float firstFacing(Duet d, boolean asB) {
            return facing(d.first(asB)[2]);
        }

        /** Whether an animal stands on its first spot, turned its first way (near enough to be eased on). */
        public boolean ready(Duet d, boolean asB, Entity e) {
            Vec3 at = spot(d, asB);
            double dx = e.getX() - at.x, dz = e.getZ() - at.z, near = READY * size;
            float turned = e instanceof LivingEntity l ? l.yBodyRot : e.getYRot();
            return dx * dx + dz * dz <= near * near && Math.abs(Mth.wrapDegrees(turned - firstFacing(d, asB))) <= READY_YAW;
        }

        /** The arena's reach from the stage's middle (blocks). */
        public double reach(Duet d) {
            return d.arenaRadius() * size / 16.0;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", x);
            t.putDouble("y", y);
            t.putDouble("z", z);
            t.putFloat("yaw", yaw);
            t.putDouble("size", size);
            return t;
        }

        static Stage of(CompoundTag t) {
            return new Stage(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yaw"), t.getDouble("size"));
        }
    }

    /**
     * Whether a stage can hold its duet for these two: every block column the arena's ring touches (or, for a duet whose
     * table says so, only those its two bodies cover, {@link Duet#ground}) has a full block top
     * at the stage's height, the two blocks over it open (nothing to stand in or bump), and no water there, or, for a duet
     * that may be played in the shallows, water at most a block deep over that bed; and no other animal in the ring at
     * least half as wide as the smaller of the two (a lioness lying in her bed by the cubs' spot, a third otter: the two
     * would wrestle through its body; an ant or a fish underfoot does not count; nor a spectator, 2026-12-05: the film's
     * camera, a spectator a block off, kept a spider from its catch for a minute). Not loaded: no.
     */
    public static boolean fits(Duet d, Stage st, Mob a, Mob b) {
        return fits(d, st, a, b, e -> false);
    }

    /**
     * {@link #fits(Duet, Stage, Mob, Mob)}, where an animal that makes room is not in the way: one the duet's player
     * clears off the stage as it begins ({@link #inRing}), as a hunter's pounce sends a third insect running (BUGS 582,
     * 2026-12-08: a spider crept up to a beetle asleep beside another and never struck).
     */
    public static boolean fits(Duet d, Stage st, Mob a, Mob b, java.util.function.Predicate<LivingEntity> makesRoom) {
        return misfit(d, st, a, b, makesRoom) == null;
    }

    /** Why {@link #fits} says no (for logs): the animal in the way, the ground not flat or a column not open; null when it fits. */
    @Nullable
    public static String misfit(Duet d, Stage st, Mob a, Mob b, java.util.function.Predicate<LivingEntity> makesRoom) {
        Level level = a.level();
        double reach = st.reach(d);
        double smallest = 0.5 * Math.min(a.getBbWidth(), b.getBbWidth());
        net.minecraft.world.phys.AABB ring = new net.minecraft.world.phys.AABB(st.x() - reach, st.y(), st.z() - reach,
                st.x() + reach, st.y() + 2.0, st.z() + reach);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, ring, e -> e != a && e != b && e.isAlive()
                && !e.isSpectator() && e.getBbWidth() >= smallest && !makesRoom.test(e))) {
            if (inReach(st, reach, e)) {
                return "in the way: " + e.getName().getString() + " at " + e.blockPosition().toShortString();
            }
        }
        int floor = Mth.floor(st.y() + 0.01);
        // (one standing in the shallows floats a little over the bed: there the bed under its water block is the ground;
        // 2026-11-29, the otters' spar in the shallows never fitted)
        boolean wet = d.waterOk() && level.getFluidState(BlockPos.containing(st.x(), st.y() + 0.01, st.z())).is(FluidTags.WATER);
        if (!wet && Math.abs(st.y() - floor) > 0.07) {
            return "not on block ground: y " + st.y();     // (stood on a slab or a path: not flat block ground)
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        if (d.ground != null) {
            it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            for (int i = 0; i + 1 < d.ground.length; i += 2) {
                for (int corner = 0; corner < 4; corner++) {
                    Vec3 at = st.at((d.ground[i] + (corner & 1)) * GROUND_CELL, (d.ground[i + 1] + (corner >> 1)) * GROUND_CELL);
                    int cx = Mth.floor(at.x), cz = Mth.floor(at.z);
                    String why = seen.add(BlockPos.asLong(cx, 0, cz)) ? notFlat(level, p, cx, floor, cz, d.waterOk()) : null;
                    if (why != null) {
                        return why;
                    }
                }
            }
            return null;
        }
        int x0 = Mth.floor(st.x() - reach), x1 = Mth.floor(st.x() + reach);
        int z0 = Mth.floor(st.z() - reach), z1 = Mth.floor(st.z() + reach);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                double nx = Mth.clamp(st.x(), cx, cx + 1.0) - st.x(), nz = Mth.clamp(st.z(), cz, cz + 1.0) - st.z();
                if (nx * nx + nz * nz > reach * reach) {
                    continue;                               // (this column lies outside the ring)
                }
                String why = notFlat(level, p, cx, floor, cz, d.waterOk());
                if (why != null) {
                    return why;
                }
            }
        }
        return null;
    }

    /** Why this column is no flat, open ground at this floor, or null when it is. */
    @Nullable
    private static String notFlat(Level level, BlockPos.MutableBlockPos p, int cx, int floor, int cz, boolean waterOk) {
        if (!LandReady.at(level, p.set(cx, floor, cz))) {
            return "not loaded: " + p.toShortString();
        }
        if (!open(level, p.set(cx, floor, cz), waterOk) || !open(level, p.set(cx, floor + 1, cz), false)
                || !level.getBlockState(p.set(cx, floor - 1, cz)).isFaceSturdy(level, p, Direction.UP)) {
            return "not flat and open at " + cx + " " + floor + " " + cz + " (" + level.getBlockState(p.set(cx, floor - 1, cz)).getBlock()
                    + " under " + level.getBlockState(p.set(cx, floor, cz)).getBlock() + ")";
        }
        return null;
    }

    /** The other animals of this kind (not the two) whose boxes come into the stage's ring: what its player clears off. */
    public static <T extends LivingEntity> List<T> inRing(Duet d, Stage st, Mob a, Mob b, Class<T> kind) {
        double reach = st.reach(d);
        net.minecraft.world.phys.AABB ring = new net.minecraft.world.phys.AABB(st.x() - reach, st.y(), st.z() - reach,
                st.x() + reach, st.y() + 2.0, st.z() + reach);
        return a.level().getEntitiesOfClass(kind, ring, e -> e != a && e != b && e.isAlive() && inReach(st, reach, e));
    }

    /** Whether this one's box comes within this reach of the stage's middle (over the ground). */
    private static boolean inReach(Stage st, double reach, Entity e) {
        net.minecraft.world.phys.AABB box = e.getBoundingBox();
        double nx = Mth.clamp(st.x(), box.minX, box.maxX) - st.x(), nz = Mth.clamp(st.z(), box.minZ, box.maxZ) - st.z();
        return nx * nx + nz * nz <= reach * reach;
    }

    /** Nothing to bump at this block, and no fluid but water (where water is allowed). */
    private static boolean open(Level level, BlockPos p, boolean water) {
        if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
            return false;
        }
        FluidState f = level.getFluidState(p);
        return f.isEmpty() || water && f.is(FluidTags.WATER);
    }

    // --- a duet played -------------------------------------------------------------------------------------------------

    /**
     * A duet played, as each partner keeps it in its synced data: which duet, this one's part (B or A), the stage, the
     * game time it started at, where it stood and faced then (it is eased from there onto its first spot), and its
     * partner (the entity's id). The duet's table is kept too (2026-12-21): an animal may have duets of its own and be the
     * partner in another's (the impala rams' spars, and the cheetah's hunts), and a duet's number says nothing without its table.
     */
    public record Show(String table, int duet, boolean asB, Stage stage, long start, double fromX, double fromY, double fromZ, float fromYaw, int partner) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("table", table);
            t.putInt("duet", duet);
            t.putBoolean("b", asB);
            t.put("stage", stage.save());
            t.putLong("start", start);
            t.putDouble("fx", fromX);
            t.putDouble("fy", fromY);
            t.putDouble("fz", fromZ);
            t.putFloat("fyaw", fromYaw);
            t.putInt("partner", partner);
            return t;
        }

        @Nullable
        static Show of(CompoundTag t) {
            return t.isEmpty() ? null : new Show(t.getString("table"), t.getInt("duet"), t.getBoolean("b"), Stage.of(t.getCompound("stage")),
                    t.getLong("start"), t.getDouble("fx"), t.getDouble("fy"), t.getDouble("fz"), t.getFloat("fyaw"), t.getInt("partner"));
        }

        /**
         * Whether this show (its owner's id myId) and that one (its owner's id otherId) are the two halves of one duet: each
         * names the other's owner as its partner.
         */
        boolean partOf(Show other, int otherId, int myId) {
            return other.duet == duet && other.table.equals(table) && other.start == start && other.asB != asB && other.partner == myId && partner == otherId;
        }

        /**
         * Where it is (x, z blocks) and faces (Minecraft's yaw) this many game ticks after the start, and its height (NaN:
         * the game's own): eased from where it stood onto its first spot over the lead, then the stage's rows. One that
         * flies in goes on at an even speed over the lead, its height set, down to the stage's at the lead's end.
         */
        double[] pose(Duet d, double since) {
            return pose(d, since, fromX, fromZ, fromYaw, 0.0);
        }

        /**
         * The same, its ease onto its first spot starting from this place and heading at this many ticks after the start
         * (a screen eases from where it drew the animal itself: {@code Player.draw}).
         */
        double[] pose(Duet d, double since, double x, double z, float yaw, double from) {
            if (since < d.lead()) {
                float[] r = d.first(asB);
                Vec3 to = stage.at(r[0], r[1]);
                float toYaw = stage.facing(r[2]);
                double f = Mth.clamp((since - from) / Math.max(1.0, d.lead() - from), 0.0, 1.0);
                boolean flies = d.fliesIn(asB);
                if (!flies) {
                    f = f * f * (3.0 - 2.0 * f);
                }
                return new double[] {Mth.lerp(f, x, to.x), Mth.lerp(f, z, to.z), yaw + Mth.wrapDegrees(toYaw - yaw) * f,
                        flies ? Mth.lerp(f, fromY, stage.y()) : Double.NaN};
            }
            float[] r = d.at(asB, since - d.lead());
            Vec3 at = stage.at(r[0], r[1]);
            return new double[] {at.x, at.z, stage.facing(r[2]), d.fliesIn(asB) && since <= d.lead() + 1 ? stage.y() : Double.NaN};
        }
    }

    /** An animal that plays duets: its own {@link Player}. */
    public interface Dancer {
        Player duet();
    }

    /** What a partner's duet did this tick. */
    public enum Step {
        /** No duet. */
        NONE,
        /** It goes on. */
        ON,
        /** Played to its end this tick. */
        DONE,
        /** Cut short this tick. */
        CUT
    }

    /**
     * Each animal's duet player (one an animal, made with its duet table, its synced slot and its {@link Placement}). Its
     * {@link #tick} is called once a tick, on both sides, after the game's own tick and before {@link Placement#afterTick}.
     */
    public static final class Player {
        private final Mob mob;
        private final Duets table;
        private final EntityDataAccessor<CompoundTag> data;
        private final Placement placement;
        private CompoundTag read;
        @Nullable
        private Show show;
        /** Drawing: the clock, and the show's ticks (since its start) at the last two ticks this screen set it on its spot. */
        private final MoveClock clock = new MoveClock();
        private double drawnPrev, drawnNow;
        private boolean drawn;
        /** Drawing: how much bigger than itself it was last drawn ({@link #fit}). */
        private float fitted;
        /**
         * Drawing: the show this screen eases in, and where it drew the animal when that show came (its place, heading and
         * the show's ticks then). A screen draws a turn in place slower than the server makes it (Minecraft's body follows
         * its heading over a few ticks): eased from the server's place it snapped up to 70 degrees in a tick.
         */
        @Nullable
        private Show eased;
        private double easedX, easedZ, easedSince;
        private float easedYaw;
        /** The server: the beat at this tick, if one. */
        @Nullable
        private Beat beatNow;
        /** How far its box lies ahead of its model's root along its heading (blocks; 0 for most animals). */
        private java.util.function.DoubleSupplier boxAhead = () -> 0.0;

        public Player(Mob mob, Duets table, EntityDataAccessor<CompoundTag> data, Placement placement) {
            this.mob = mob;
            this.table = table;
            this.data = data;
            this.placement = placement;
        }

        public static void define(SynchedEntityData.Builder builder, EntityDataAccessor<CompoundTag> data) {
            builder.define(data, new CompoundTag());
        }

        /**
         * Its box lies this far ahead of its model's root along its heading (blocks, asked each tick: it grows): the
         * stage's rows put its root, and its box goes that far ahead (the rock python, whose box is its head).
         */
        public Player boxAhead(java.util.function.DoubleSupplier blocks) {
            this.boxAhead = blocks;
            return this;
        }

        private double[] box(double rootX, double rootZ, float yaw) {
            return ahead(rootX, rootZ, yaw, boxAhead.getAsDouble());
        }

        private double[] root(double boxX, double boxZ, float yaw) {
            return ahead(boxX, boxZ, yaw, -boxAhead.getAsDouble());
        }

        public Duets table() {
            return table;
        }

        /** The duet of this show: from the table it names (its own, or its partner's), or null. */
        @Nullable
        private static Duet of(@Nullable Show s) {
            Duets t = s == null ? null : LOADED.get(s.table());
            return t == null ? null : t.duet(s.duet());
        }

        /** Whether the duet it plays now is one of this table's (both sides). */
        public boolean playing(Duets of) {
            Show s = show();
            return s != null && s.table().equals(of.path);
        }

        /** Its duet now, or null (both sides). */
        @Nullable
        public Show show() {
            CompoundTag tag = mob.getEntityData().get(data);
            if (tag != read) {
                read = tag;
                show = Show.of(tag);
            }
            return show;
        }

        /** Whether it is in a duet now (both sides). */
        public boolean on() {
            return show() != null;
        }

        @Nullable
        public Duet duet() {
            return of(show());
        }

        /** Its part's clip now, or null (both sides). */
        @Nullable
        public String clip() {
            Show s = show();
            Duet d = of(s);
            return d == null ? null : d.clip(s.asB());
        }

        /** The server: the beat of the clips at this tick, or null. */
        @Nullable
        public Beat beat() {
            return beatNow;
        }

        /** The server: how many ticks into the clips it is (below 0 while it is eased onto its first spot); -1 with none. */
        public int clipTick() {
            Show s = show();
            Duet d = of(s);
            return d == null ? -1 : (int) (mob.level().getGameTime() - s.start()) - d.lead();
        }

        /** Where its duet puts it (its box) at this game time (x, z blocks, heading: Minecraft's yaw), or null with none (tests, films). */
        @Nullable
        public double[] placeAt(double gameTime) {
            Show s = show();
            Duet d = of(s);
            if (d == null) {
                return null;
            }
            double[] p = s.pose(d, gameTime - s.start());
            double[] at = box(p[0], p[1], (float) p[2]);
            return new double[] {at[0], at[1], p[2], p[3]};
        }

        /** The server, A's half: whether its partner has been eaten (its duet eats B whole and the clips are past that tick). */
        public boolean ate() {
            Show s = show();
            Duet d = of(s);
            return d != null && !s.asB() && d.consumesB() && clipTick() >= d.consumeTick();
        }


        /** Starts its part (the server; {@link Duets#begin} starts both). */
        void begin(Duet d, Stage stage, boolean asB, long start, Entity partner) {
            float yaw = mob.yBodyRot;
            double[] from = root(mob.getX(), mob.getZ(), yaw);
            mob.getEntityData().set(data, new Show(d.table, d.index(), asB, stage, start, from[0], mob.getY(), from[1], yaw, partner.getId()).save());
        }

        /** Cuts its duet short (the server): it stands where it is; its clip player blends into what comes next. */
        public void cut() {
            if (show() != null) {
                mob.getEntityData().set(data, new CompoundTag());
            }
        }

        /**
         * Once a tick, both sides. The server: on its spot for this tick (or the duet over, or cut: hurt, its partner gone
         * or out of it, nothing under its feet). A screen: set on its spot and heading at this screen's clock.
         */
        public Step tick() {
            beatNow = null;
            Show s = show();
            Duet d = of(s);
            if (s == null || d == null) {
                drawn = false;
                fitted = Math.abs(fitted) < 0.002F ? 0.0F : fitted * 0.75F;
                if (s != null && !mob.level().isClientSide) {
                    cut();                                  // (a duet the table no longer has: a film's watch mode read it again)
                }
                return Step.NONE;
            }
            if (mob.level().isClientSide) {
                draw(s, d);
                return Step.ON;
            }
            long since = mob.level().getGameTime() - s.start();
            if (since > d.length()) {
                mob.getEntityData().set(data, new CompoundTag());
                return Step.DONE;
            }
            // (the world's time is the same for every animal within a server tick, so the two end on the same tick: one
            // whose partner's show is gone before its own end was cut)
            Entity other = mob.level().getEntity(s.partner());
            Show theirs = other instanceof Dancer dancer && other.isAlive() && !other.isRemoved() ? dancer.duet().show() : null;
            boolean partnered = theirs != null && s.partOf(theirs, other.getId(), mob.getId());   // (mine, theirs: BUGS 514)
            int clipNow = (int) since - d.lead();
            if (!s.asB() && d.consumesB() && clipNow >= d.consumeTick()) {
                if (partnered) {
                    // swallowed whole: out of the world, no death and no drops (its own tick never runs again)
                    com.antcolonies.ColonyFrameworkMod.LOGGER.info("[duet] {} ate {} at tick {} of {}", mob.getName().getString(),
                            other.getName().getString(), clipNow, d.name());
                    other.discard();
                } else if (clipNow > d.consumeTick()) {
                    partnered = true;                       // (alone from here: its partner is inside it)
                }
            }
            // (one that flies in is in the air over the lead: on the ground from the tick after)
            long grounded = d.fliesIn(s.asB()) ? d.lead() + 1 : 0;
            if (mob.hurtTime > 0 || !partnered || since > grounded && !Placement.onFloor(mob) && !mob.isInWater() || mob.isPassenger()) {
                com.antcolonies.ColonyFrameworkMod.LOGGER.info("[duet] {} cut at tick {} of {}: {}", mob.getName().getString(), since,
                        d.name(), mob.hurtTime > 0 ? "hurt" : !partnered ? "its partner " + (theirs == null ? "gone or out" : "in another")
                        : mob.isPassenger() ? "riding" : "off the ground at " + String.format("%.2f", mob.getY()));
                cut();
                return Step.CUT;
            }
            double[] p = s.pose(d, since);
            double[] at = box(p[0], p[1], (float) p[2]);
            placement.place(at[0], p[3], at[1], (float) p[2]);
            Beat beat = d.beat((int) since - d.lead());
            beatNow = since >= d.lead() ? beat : null;
            return Step.ON;
        }

        /** A screen: on its spot at this screen's clock (the server's position packets are lerped to, then this wins). */
        private void draw(Show s, Duet d) {
            double since = clock.at(s, mob.level().getGameTime()) - s.start();
            drawnPrev = drawn ? drawnNow : since;
            drawnNow = since;
            drawn = true;
            if (!s.equals(eased)) {
                eased = s;
                double[] from = root(mob.getX(), mob.getZ(), mob.yBodyRot);
                easedX = from[0];
                easedZ = from[1];
                easedYaw = mob.yBodyRot;
                easedSince = since;
            }
            // (one that flies in keeps the server's way in: its flight is worked out from there)
            double[] p = d.fliesIn(s.asB()) ? s.pose(d, since) : s.pose(d, since, easedX, easedZ, easedYaw, easedSince);
            double[] at = box(p[0], p[1], (float) p[2]);
            mob.setPos(at[0], Double.isNaN(p[3]) ? mob.getY() : p[3], at[1]);
            // (kept next to its last heading, never round the other side of the circle: a plain blend of the two reads right)
            float yaw = mob.yBodyRot + Mth.wrapDegrees((float) p[2] - mob.yBodyRot);
            mob.setYRot(yaw);
            mob.yBodyRot = yaw;
            mob.yHeadRot = yaw;
        }

        /**
         * Drawing: how many times its own size it is drawn at, so that it is just as big as its part was made for and what the
         * two do to each other fits (a cub that has grown a little still stands on her back, not over it): eased to as the
         * two are eased on, and back in the ticks after it, played out or cut. 1 with no duet.
         */
        public float fit(float partialTick) {
            Show s = show();
            Duet d = of(s);
            if (d == null || !drawn) {
                return 1.0F + fitted;
            }
            double since = Mth.lerp(partialTick, drawnPrev, drawnNow);
            double on = Mth.clamp(since / Math.max(1, d.lead()), 0.0, 1.0);
            double made = s.stage().size() * (s.asB() ? d.sizeB : d.sizeA) / mob.getScale();
            fitted = (float) (on * on * (3.0 - 2.0 * on) * (made - 1.0));
            return 1.0F + fitted;
        }

        /**
         * The body clip player's clock ({@link SteadyController.Clock}): its duet clip plays at the moment it is drawn at
         * (between the last two ticks' spots, as its place is drawn), held on its first frame while it is eased on.
         */
        public double clock(String clip, double tick) {
            if (!drawn || !clip.equals(clip())) {
                return -1.0;
            }
            Duet d = duet();
            if (d == null) {
                return -1.0;
            }
            double f = tick - Math.floor(tick);
            double since = Mth.lerp(f, drawnPrev, drawnNow);
            return Mth.clamp(since - d.lead(), 0.0, d.ticks());
        }
    }

    /** A place (x, z) moved this far ahead along a heading (Minecraft's yaw; blocks, behind if below 0). */
    static double[] ahead(double x, double z, float yaw, double blocks) {
        float r = yaw * Mth.DEG_TO_RAD;
        return new double[] {x - Mth.sin(r) * blocks, z + Mth.cos(r) * blocks};
    }

    /**
     * Starts a duet for two (the server, the same tick for both): each from where it stands (near its first spot,
     * {@link Stage#ready}), A's part to {@code a}.
     */
    public static <A extends Mob & Dancer, B extends Mob & Dancer> void begin(Duet d, Stage stage, A a, B b) {
        long start = a.level().getGameTime();
        a.duet().begin(d, stage, false, start, b);
        b.duet().begin(d, stage, true, start, a);
    }
}
