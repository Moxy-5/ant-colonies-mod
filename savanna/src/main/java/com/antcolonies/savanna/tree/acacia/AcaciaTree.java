package com.antcolonies.savanna.tree.acacia;

import static com.antcolonies.savanna.tree.acacia.JsMath.*;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.tree.acacia.AcaciaSkeleton.Branch;
import com.antcolonies.savanna.tree.acacia.AcaciaSkeleton.Junction;
import com.antcolonies.savanna.tree.acacia.AcaciaSkeleton.LeafNode;
import com.antcolonies.savanna.tree.acacia.AcaciaSkeleton.SapTwig;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * One new acacia (Neon's V2, the user's approved look of 2026-12-01) at one age: ported line for line from the page's
 * {@code treeShape(species, form, seedNum, age, opts)} ({@code references/workshop/acacias/acacia_9_stages_viewer.html},
 * docs/plans/acacia-remake.md, step 3). {@code AcaciaPortTest} checks it against the page's own output cube for cube
 * on every game day and every way of dying; change the page first and port the change, never the other way.
 *
 * <p>Coordinates are relative to the trunk's foot. The trunk, roots and leaves are whole blocks; the limbs are cubes of
 * a quarter block ({@code ix, iy, iz} in quarters, block = {@code floorDiv(i, 4)}). {@code dropped} is the wood this
 * age has shed (the sapling's pruned twigs, the ancient tree's dead bough's end, a shedding snag's boughs): the game
 * drops it as fallen branches.
 */
public final class AcaciaTree {
    public enum Dead {
        NONE, SNAG, SHED, FALLEN
    }

    public enum Hang {
        THORNS, WISP, PODS
    }

    /** A whole block of trunk, root wood or fallen log. */
    public record Wood(int x, int y, int z, int tile) {
    }

    /** A quarter-block cube of limb. */
    public record Cube(int ix, int iy, int iz, int tier, int tile) {
    }

    /** A leaf cell: a whole block, or the umbrella thorn's rim, the upper half of a block ({@code rim}). */
    public record Leaf(int x, int y, int z, boolean rim, int tile, double distFrac) {
    }

    /** A root step on the ground beside the trunk (step 1 tallest, 3 lowest). */
    public record Root(int x, int z, int step) {
    }

    /** A wisp, thorns or pods hanging in the cell under a leaf. */
    public record Hanging(int x, int y, int z, Hang kind) {
    }

    /** A dropped quarter cube. */
    public record Drop(int ix, int iy, int iz) {
    }

    public final List<Wood> trunk;
    public final List<Cube> limbs;
    public final List<Leaf> leaves;
    public final List<Root> roots;
    public final List<Hanging> hanging;
    public final List<Drop> dropped;
    /** The eagle's nest anchor (x, y, z), or null below the age 0.70. */
    public final double[] nestAnchor;
    /**
     * A fallen tree's lie: the way its log lies ({@code fallAz}, radians, x = cos, z = sin) and how far from the foot its
     * stump reaches (the page's {@code rcStump}); NaN on a standing tree. The game lays the log on uneven ground by it
     * (the remake's step 6; the page lies on flat ground).
     */
    public final double fallAz, stumpReach;

    private AcaciaTree(List<Wood> trunk, List<Cube> limbs, List<Leaf> leaves, List<Root> roots, List<Hanging> hanging,
            List<Drop> dropped, double[] nestAnchor) {
        this(trunk, limbs, leaves, roots, hanging, dropped, nestAnchor, Double.NaN, Double.NaN);
    }

    private AcaciaTree(List<Wood> trunk, List<Cube> limbs, List<Leaf> leaves, List<Root> roots, List<Hanging> hanging,
            List<Drop> dropped, double[] nestAnchor, double fallAz, double stumpReach) {
        this.trunk = trunk;
        this.limbs = limbs;
        this.leaves = leaves;
        this.roots = roots;
        this.hanging = hanging;
        this.dropped = dropped;
        this.nestAnchor = nestAnchor;
        this.fallAz = fallAz;
        this.stumpReach = stumpReach;
    }

    /** A living tree at {@code age} (0.06 a seedling's end, 1.0 grown, 1.25 ancient). */
    public static AcaciaTree living(boolean umbrella, char form, int seed, double age) {
        return make(umbrella, form, seed, age, Dead.NONE, Double.NaN, Double.NaN);
    }

    /** A dead tree that died at {@code deadAt}; {@code shedT} (0 to 1) how far a shedding tree has shed its boughs. */
    public static AcaciaTree dead(boolean umbrella, char form, int seed, Dead how, double deadAt, double shedT) {
        return make(umbrella, form, seed, deadAt, how, deadAt, shedT);
    }

    static long key(int x, int y, int z) {
        return ((long) (x + 0x100000) << 42) | ((long) (y + 0x100000) << 21) | (long) (z + 0x100000);
    }

    @FunctionalInterface
    interface Emit {
        void put(int ix, int iy, int iz, int tier, int tile);
    }

    /** The page's {@code makeBarkPicker}: which bark a cube has. */
    static final class Bark {
        private final boolean isUmb, isDead;
        private final double old, greyThresh;
        private final int bark0, bark1, barkAnc, twigT;

        Bark(boolean isUmb, boolean isDead, double old) {
            this.isUmb = isUmb;
            this.isDead = isDead;
            this.old = old;
            bark0 = isDead ? AcaciaTiles.DEAD_SILVER : (isUmb ? AcaciaTiles.UMB_BARK0 : AcaciaTiles.CAM_BARK0);
            bark1 = isDead ? AcaciaTiles.DEAD_PEEL : (isUmb ? AcaciaTiles.UMB_BARK1 : AcaciaTiles.CAM_BARK1);
            barkAnc = isUmb ? AcaciaTiles.UMB_ANCIENT : AcaciaTiles.CAM_ANCIENT;
            twigT = isDead ? AcaciaTiles.DEAD_SILVER : (isUmb ? AcaciaTiles.UMB_TWIG : AcaciaTiles.CAM_TWIG_RED);
            greyThresh = old > 0 ? lerp(1.0, 0.62, old) : 2.0;
        }

        int pick(double x, double y, double z, int tier, boolean deadLimb) {
            int bx = floor(x), by = floor(y), bz = floor(z);
            if (isDead || deadLimb) {
                return hash3(bx, floor(by * 0.5), bz, 33) < 0.22 ? AcaciaTiles.DEAD_PEEL : AcaciaTiles.DEAD_SILVER;
            }
            if (old > 0 && tier <= 1 && vnoise3(bx * 0.32, by * 0.28, bz * 0.32, 99) > greyThresh) {
                return barkAnc;
            }
            if (tier >= 2) {
                return twigT;
            }
            if (!isUmb && tier == 1 && hash3(bx, by, bz, 41) < 0.35) {
                return twigT;
            }
            return vnoise3(bx * 0.36, by * 0.26, bz * 0.36, 17) > 0.50 ? bark0 : bark1;
        }
    }

    static double primReachAt(double age) {
        if (age <= 0.32) {
            return 0;
        }
        if (age <= 0.44) {
            return lerp(0, 0.44, (age - 0.32) / 0.12);
        }
        if (age <= 0.74) {
            return lerp(0.44, 0.78, (age - 0.44) / 0.30);
        }
        if (age <= 0.88) {
            return lerp(0.78, 1.0, (age - 0.74) / 0.14);
        }
        return 1.0;
    }

    static double ageForPrimReach(double targetT) {
        if (targetT <= 0) {
            return 0.32;
        }
        if (targetT <= 0.44) {
            return lerp(0.32, 0.44, targetT / 0.44);
        }
        if (targetT <= 0.78) {
            return lerp(0.44, 0.74, (targetT - 0.44) / 0.34);
        }
        if (targetT <= 1.0) {
            return lerp(0.74, 0.88, (targetT - 0.78) / 0.22);
        }
        return 0.88;
    }

    static double forkReachAt(double age, double parentT) {
        double startAge = ageForPrimReach(parentT);
        if (age <= startAge) {
            return 0;
        }
        double endAge = lerp(0.92, 1.00, clamp((parentT - 0.44) / 0.56, 0, 1));
        return clamp((age - startAge) / Math.max(0.06, endAge - startAge), 0, 1);
    }

    static double canopyScaleAt(double age) {
        if (age <= 0.32) {
            return 0.28;
        }
        if (age <= 0.44) {
            return lerp(0.28, 0.46, (age - 0.32) / 0.12);
        }
        if (age <= 0.74) {
            return lerp(0.46, 0.80, (age - 0.44) / 0.30);
        }
        if (age <= 1.00) {
            return lerp(0.80, 1.00, (age - 0.74) / 0.26);
        }
        return lerp(1.00, 1.06, clamp((age - 1.00) / 0.25, 0, 1));
    }

    static double girthAt(double g, double old) {
        return lerp(0.54, 1.0, pow(g, 0.72)) + 0.16 * old;
    }

    static double trunkTopT(AcaciaSkeleton sk, double age) {
        return age <= 0.16 ? sk.sapT : lerp(sk.sapT, 1.0, clamp((age - 0.16) / 0.16, 0, 1));
    }

    private static void bridge6(int ax, int ay, int az, int bx, int by, int bz, Emit fn, int tier, int tile) {
        int x = ax, y = ay, z = az;
        while (x != bx) {
            x += x < bx ? 1 : -1;
            fn.put(x, y, z, tier, tile);
        }
        while (y != by) {
            y += y < by ? 1 : -1;
            fn.put(x, y, z, tier, tile);
        }
        while (z != bz) {
            z += z < bz ? 1 : -1;
            fn.put(x, y, z, tier, tile);
        }
    }

    private static void putTrunk(Long2ObjectLinkedOpenHashMap<Wood> trunkMap, Bark pickBark, int x, int y, int z) {
        if (y < 0) {
            return;
        }
        long k = key(x, y, z);
        if (!trunkMap.containsKey(k)) {
            trunkMap.put(k, new Wood(x, y, z, pickBark.pick(x, y, z, 0, false)));
        }
    }

    /** The page's {@code buildTrunkInto}: the whole-block trunk and, when asked, the 8 px stem inside it. */
    static void buildTrunkInto(AcaciaSkeleton sk, double age, Bark pickBark, Long2ObjectLinkedOpenHashMap<Wood> trunkMap,
            Emit stemOut) {
        final int n = 4, trunkSteps = 44;
        double g = clamp(age, 0, 1);
        double old = clamp((age - 1) / 0.25, 0, 1);
        double girthF = girthAt(g, old);
        double trunkTopT = trunkTopT(sk, age);
        double blockTrunkTopT = age <= 0.20 ? 0 : clamp((age - 0.20) / 0.12, 0, 1);
        int forkTop = ceil(sk.forkY);

        // 1) The whole-block trunk round the stem, from the age 0.20 up.
        if (blockTrunkTopT > 0) {
            int maxBI = floor(trunkSteps * blockTrunkTopT);
            boolean first = true;
            int prevBx = 0, prevBy = 0, prevBz = 0;
            for (int i = 0; i <= maxBI; i++) {
                double t = (double) i / trunkSteps;
                double[] pt = bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, t);
                int iyStem = Math.min(forkTop * n + 2, round(pt[1] * n));
                int bx = round(pt[0]), by = Math.min(forkTop, Math.floorDiv(iyStem, n)), bz = round(pt[2]);
                putTrunk(trunkMap, pickBark, bx, by, bz);
                if (!first) {
                    bridge6(prevBx, prevBy, prevBz, bx, by, bz, (x, y, z, tier, tile) -> putTrunk(trunkMap, pickBark, x, y, z),
                            0, 0);
                }
                first = false;
                prevBx = bx;
                prevBy = by;
                prevBz = bz;

                double flare = pt[1] < 2.4
                        ? exp(-Math.max(0, pt[1]) / 1.4) * (sk.rBase - sk.rMid) * smoothStep(0.35, 0.85, g)
                        : 0;
                double topNeck = pow(clamp((t - 0.72) / 0.28, 0, 1), 1.5) * (sk.rTop - sk.rMid);
                double rad = Math.max(0.55, (sk.rMid + flare + topNeck) * girthF);
                int rc = ceil(rad);
                for (int dx = -rc; dx <= rc; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -rc; dz <= rc; dz++) {
                            int vx = round(pt[0]) + dx, vy = round(pt[1]) + dy, vz = round(pt[2]) + dz;
                            if (vy >= 0 && vy <= forkTop && hypot(vx - pt[0], vz - pt[2]) <= rad) {
                                putTrunk(trunkMap, pickBark, vx, vy, vz);
                            }
                        }
                    }
                }
            }
            if (g >= 0.65) {
                for (double az : sk.rootAz) {
                    putTrunk(trunkMap, pickBark, round(cos(az) * (sk.isUmb ? 1.5 : 2.0)), 0,
                            round(sin(az) * (sk.isUmb ? 1.5 : 2.0)));
                }
            }
        }

        // 2) The 8 px stem inside the middle blocks (covered once the whole blocks reach its height).
        if (stemOut != null) {
            int maxSI = floor(trunkSteps * trunkTopT);
            boolean first = true;
            int prevIx = 0, prevIy = 0, prevIz = 0;
            for (int i = 0; i <= maxSI; i++) {
                double t = (double) i / trunkSteps;
                double[] pt = bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, t);
                int bx = round(pt[0]), bz = round(pt[2]);
                int ix = bx * n + 1, iz = bz * n + 1;
                int iy = Math.min(forkTop * n + 2, round(pt[1] * n));
                put2x2InBlock(pickBark, stemOut, ix, iy, iz);
                if (!first) {
                    bridge6(prevIx, prevIy, prevIz, ix, iy, iz,
                            (x, y, z, tier, tile) -> stemOut.put(x, y, z, 0, pickBark.pick(x / 4.0, y / 4.0, z / 4.0, 0, false)),
                            0, 0);
                }
                first = false;
                prevIx = ix;
                prevIy = iy;
                prevIz = iz;
            }
        }
    }

    private static void put2x2InBlock(Bark pickBark, Emit stemOut, int ix, int iy, int iz) {
        int bx = Math.floorDiv(ix, 4), bz = Math.floorDiv(iz, 4);
        int lx = ix - bx * 4, lz = iz - bz * 4;
        int tile = pickBark.pick(ix / 4.0, iy / 4.0, iz / 4.0, 0, false);
        stemOut.put(ix, iy, iz, 0, tile);
        if (lx < 3) {
            stemOut.put(ix + 1, iy, iz, 0, tile);
        }
        if (lz < 3) {
            stemOut.put(ix, iy, iz + 1, 0, tile);
        }
        if (lx < 3 && lz < 3) {
            stemOut.put(ix + 1, iy, iz + 1, 0, tile);
        }
        if (iy <= 1 && bx == 0 && bz == 0) {
            for (int fx = 0; fx < 4; fx++) {
                for (int fz = 0; fz < 4; fz++) {
                    if ((fx == 0 || fx == 3) && (fz == 0 || fz == 3)) {
                        continue;
                    }
                    stemOut.put(fx, iy, fz, 0, tile);
                }
            }
        }
    }

    /** The page's {@code findTrunkNestCell}: over the last trunk layer that is still one piece. */
    static int[] findTrunkNestCell(Long2ObjectLinkedOpenHashMap<Wood> trunkMap) {
        int top = 0;
        for (Wood c : trunkMap.values()) {
            top = Math.max(top, c.y());
        }
        double cx = 0, cz = 0;
        int fork = -1;
        for (int y = 1; y <= top; y++) {
            List<int[]> layer = new ArrayList<>();
            for (int x = floor(cx - 4.5); x <= ceil(cx + 4.5); x++) {
                for (int z = floor(cz - 4.5); z <= ceil(cz + 4.5); z++) {
                    if ((x - cx) * (x - cx) + (z - cz) * (z - cz) <= 20.25 && trunkMap.containsKey(key(x, y, z))) {
                        layer.add(new int[] { x, z });
                    }
                }
            }
            if (layer.size() < 2) {
                break;
            }
            LongOpenHashSet left = new LongOpenHashSet();
            for (int[] c : layer) {
                left.add(key(c[0], 0, c[1]));
            }
            int comps = 0;
            while (!left.isEmpty()) {
                comps++;
                long f = left.iterator().nextLong();
                left.remove(f);
                LongArrayList st = new LongArrayList();
                st.add(f);
                while (!st.isEmpty()) {
                    long cur = st.popLong();
                    int px = (int) ((cur >>> 42) & 0x1FFFFF) - 0x100000, pz = (int) (cur & 0x1FFFFF) - 0x100000;
                    for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                        long q = key(px + d[0], 0, pz + d[1]);
                        if (left.remove(q)) {
                            st.add(q);
                        }
                    }
                }
            }
            if (comps > 1) {
                break;
            }
            int sx = 0, sz = 0;
            for (int[] c : layer) {
                sx += c[0];
                sz += c[1];
            }
            cx = (double) sx / layer.size();
            cz = (double) sz / layer.size();
            fork = y;
        }
        int rcx = round(cx), rcz = round(cz);
        int[] best = { rcx, fork + 1, rcz };
        double bestD = 1e9;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = rcx + dx, z = rcz + dz;
                if (!trunkMap.containsKey(key(x, fork, z))) {
                    continue;
                }
                double d = (x - cx) * (x - cx) + (z - cz) * (z - cz);
                if (d < bestD) {
                    bestD = d;
                    best = new int[] { x, fork + 1, z };
                }
            }
        }
        return best;
    }

    private static void setLeaf(Long2ObjectLinkedOpenHashMap<Leaf> leafMap, Long2IntOpenHashMap colTopY, Leaf lf) {
        leafMap.put(key(lf.x(), lf.y(), lf.z()), lf);
        long ck = key(lf.x(), 0, lf.z());
        colTopY.put(ck, Math.max(colTopY.containsKey(ck) ? colTopY.get(ck) : -99, lf.y()));
    }

    /** The page's {@code buildCanopyInto}: the crown's leaf cells; returns the lowest leaf layer. */
    static int buildCanopyInto(AcaciaSkeleton sk, double age, int deadPrimaryId, Long2ObjectLinkedOpenHashMap<Wood> trunkMap,
            Long2ObjectLinkedOpenHashMap<Leaf> leafMap, Long2IntOpenHashMap colTopY) {
        boolean isUmb = sk.isUmb;
        int lTop = isUmb ? AcaciaTiles.UMB_L_TOP : AcaciaTiles.CAM_L_TOP;
        int lMid = isUmb ? AcaciaTiles.UMB_L_MID : AcaciaTiles.CAM_L_MID;
        int lShade = isUmb ? AcaciaTiles.UMB_L_SHADE : AcaciaTiles.CAM_L_SHADE;
        int lFringe = isUmb ? AcaciaTiles.UMB_L_FRINGE : AcaciaTiles.CAM_L_FRINGE;
        int nx = sk.nestCell[0], ny = sk.nestCell[1], nz = sk.nestCell[2];
        int lowestCanopyY = 999;

        // The sapling's little crown (younger than 0.32).
        if (age < 0.32) {
            double growF = clamp((age - 0.06) / 0.10, 0.35, 1.0);
            double liftY = age <= 0.16 ? 0 : lerp(0, 1.6, (age - 0.16) / 0.16);
            double[] sf = sk.sapFork;
            if (isUmb) {
                double rx = 2.85 * growF, rz = 2.55 * growF;
                for (int x = floor(sf[0] - 4); x <= ceil(sf[0] + 4); x++) {
                    for (int z = floor(sf[2] - 4); z <= ceil(sf[2] + 4); z++) {
                        double dx = x - sf[0], dz = z - sf[2];
                        double ang = atan2(dz, dx);
                        double lobe = 0.88 + 0.16 * sin(ang * 3 + sk.seedNum);
                        double nd = hypot(dx / (rx * lobe), dz / (rz * lobe));
                        if (nd > 1.02) {
                            continue;
                        }
                        boolean isRim = nd > 0.74;
                        int yBase = round(3 + liftY);
                        int yMin = yBase, yMax = isRim ? yBase : yBase + 1;
                        for (int y = yMin; y <= yMax; y++) {
                            if (trunkMap.containsKey(key(x, y, z))) {
                                continue;
                            }
                            if (y == yMax && !isRim && nd > 0.62 && hash3(x, y, z, 19) > 0.55) {
                                continue;
                            }
                            int tile = isRim ? lFringe : (y == yMax ? lTop : lMid);
                            setLeaf(leafMap, colTopY, new Leaf(x, y, z, isRim, tile, nd));
                            lowestCanopyY = Math.min(lowestCanopyY, y);
                        }
                    }
                }
            } else {
                List<double[]> nodes = new ArrayList<>();
                for (SapTwig tw : sk.sapTwigs) {
                    nodes.add(new double[] { lerp(sf[0], tw.p3[0], growF), lerp(sf[1], tw.p3[1], growF) + liftY,
                            lerp(sf[2], tw.p3[2], growF) });
                }
                nodes.add(new double[] { sf[0], 3.8 + liftY, sf[2] });
                for (double[] nd : nodes) {
                    double rx = 1.65 * lerp(0.65, 1.0, growF), ry = 1.15 * lerp(0.65, 1.0, growF);
                    for (int x = floor(nd[0] - 2); x <= ceil(nd[0] + 2); x++) {
                        for (int y = Math.max(2, floor(nd[1] - 1)); y <= ceil(nd[1] + 1); y++) {
                            for (int z = floor(nd[2] - 2); z <= ceil(nd[2] + 2); z++) {
                                long k = key(x, y, z);
                                if (trunkMap.containsKey(k) || leafMap.containsKey(k)) {
                                    continue;
                                }
                                double e = pow((x - nd[0]) / rx, 2) + pow((z - nd[2]) / rx, 2)
                                        + pow((y - (nd[1] + 0.25)) / ry, 2);
                                if (e > 1.0) {
                                    continue;
                                }
                                if (e > 0.74 && hash3(x, y, z, 11) > 0.58) {
                                    continue;
                                }
                                int tile = y >= floor(nd[1] + 0.7) ? lTop : (y <= 2 ? lShade : lMid);
                                setLeaf(leafMap, colTopY,
                                        new Leaf(x, y, z, false, tile, clamp(hypot(x - sf[0], z - sf[2]) / 2.6, 0, 1)));
                                lowestCanopyY = Math.min(lowestCanopyY, y);
                            }
                        }
                    }
                }
            }
            return lowestCanopyY;
        }

        double old = clamp((age - 1) / 0.25, 0, 1);
        double canopyScale = canopyScaleAt(age);
        double canopyLift = 0.55 * old;
        double limbProg = primReachAt(age);

        if (isUmb) {
            AcaciaSkeleton.Deck dk = sk.tableDeck;
            double rx = dk.rx() * canopyScale, rz = dk.rz() * canopyScale;
            // Top and underside wrap the limb tips at every age.
            double maxLimbY = sk.forkY + 1.2;
            for (Branch br : sk.branches) {
                if (br.tier != 0 || br.clipStep < 0) {
                    continue;
                }
                double mt = Math.min(limbProg, (double) br.clipStep / br.stepsAll);
                double[] p = bez3(br.p0, br.p1, br.p2, br.p3, mt);
                if (p[1] > maxLimbY) {
                    maxLimbY = p[1];
                }
            }
            double baseTopY = age <= 0.44
                    ? lerp(sk.forkY + 2.2, Math.max(sk.forkY + 3.4, maxLimbY + 1.5), (age - 0.32) / 0.12)
                    : age <= 0.74
                            ? lerp(Math.max(sk.forkY + 3.4, maxLimbY + 1.5), sk.height - 1.0, (age - 0.44) / 0.30)
                            : lerp(sk.height - 1.0, sk.height, clamp((age - 0.74) / 0.26, 0, 1));
            double topY = Math.max(baseTopY, maxLimbY + 1.45) + canopyLift;
            double thick = lerp(2.1, 2.6, smoothStep(0.44, 0.74, age));
            double underY = topY - thick;
            double cx0 = lerp(sk.forkPt[0], dk.cx(), canopyScale), cz0 = lerp(sk.forkPt[2], dk.cz(), canopyScale);
            double cr = cos(-dk.rot()), sr = sin(-dk.rot());
            double deadAz = 0;
            for (Branch b : sk.branches) {
                if (b.primaryId == 0 && b.tier == 0) {
                    deadAz = b.az;
                    break;
                }
            }

            for (int x = floor(cx0 - rx - 2); x <= ceil(cx0 + rx + 2); x++) {
                for (int z = floor(cz0 - rx - 2); z <= ceil(cz0 + rx + 2); z++) {
                    double dx = x - cx0, dz = z - cz0;
                    double lx = dx * cr - dz * sr, lz = dx * sr + dz * cr;
                    double ang = atan2(lz, lx);
                    if (deadPrimaryId == 0) {
                        double da = atan2(dz, dx) - deadAz;
                        while (da > Math.PI) {
                            da -= Math.PI * 2;
                        }
                        while (da < -Math.PI) {
                            da += Math.PI * 2;
                        }
                        if (Math.abs(da) < 0.42 && hypot(dx, dz) > rx * 0.42) {
                            continue;
                        }
                    }
                    double lobe = 0.88 + 0.14 * sin(ang * 3 + sk.seedNum * 2.1) + 0.08 * cos(ang * 5 - 0.7)
                            + 0.08 * (vnoise3(x * 0.18, 0, z * 0.18, 44) - 0.5);
                    double normD = hypot(lx / (rx * lobe), lz / (rz * lobe));
                    if (normD > 1.02) {
                        continue;
                    }
                    double gapN = vnoise3(x * 0.34, sk.height * 0.2, z * 0.34, 83);
                    if (normD > 0.22 && normD < 0.88 && gapN < 0.23) {
                        continue;
                    }
                    double topH = topY - dk.dome() * normD * normD + (vnoise3(x * 0.22, 1.0, z * 0.22, 55) - 0.5) * 1.0;
                    double lowH = underY + pow(clamp(normD, 0, 1), 2.2) * 0.85
                            + (vnoise3(x * 0.28, 2.0, z * 0.28, 66) - 0.5) * 0.55;
                    int yMin = floor(lowH), yMax = floor(topH);
                    boolean isRim = normD > 0.86 && age >= 0.58;
                    lowestCanopyY = Math.min(lowestCanopyY, yMin);
                    for (int y = yMin; y <= yMax; y++) {
                        long k = key(x, y, z);
                        if (trunkMap.containsKey(k)
                                || (Math.abs(x - nx) <= 1 && Math.abs(z - nz) <= 1 && y >= ny && y <= ny + 2)) {
                            continue;
                        }
                        if (isRim && y > yMin && hash3(x, y, z, 19) > 0.45) {
                            continue;
                        }
                        int tile = isRim ? lFringe : (y == yMax ? lTop : (y == yMin ? lShade : lMid));
                        Leaf ex = leafMap.get(k);
                        if (ex == null || (ex.rim() && !isRim)) {
                            setLeaf(leafMap, colTopY, new Leaf(x, y, z, isRim, tile, normD));
                        }
                    }
                }
            }
        } else {
            // The camel thorn: cushions riding out on the reached limb tips, blending into the full leaf nodes.
            List<double[]> activeNodes = new ArrayList<>();
            double youngBlend = smoothStep(0.44, 0.78, age);
            if (youngBlend < 1.0) {
                double w = 1.0 - youngBlend;
                for (Branch b : sk.branches) {
                    if (b.tier != 0 || b.primaryId == deadPrimaryId) {
                        continue;
                    }
                    double tTip = clamp(limbProg, 0.15, 0.65);
                    double[] p = bez3(b.p0, b.p1, b.p2, b.p3, tTip);
                    activeNodes.add(new double[] { p[0], p[1] + 0.35, p[2],
                            lerp(2.2, 3.4, clamp((age - 0.32) / 0.12, 0, 1)) * lerp(0.85, 1.0, w) });
                }
                activeNodes.add(new double[] { sk.forkPt[0], sk.forkY + lerp(2.4, 3.3, clamp((age - 0.32) / 0.12, 0, 1)),
                        sk.forkPt[2], lerp(2.6, 3.6, clamp((age - 0.32) / 0.12, 0, 1)) });
            }
            if (age >= 0.48) {
                double matureAppear = smoothStep(0.48, 0.74, age);
                for (LeafNode nd : sk.leafNodes) {
                    if (nd.primaryId() == deadPrimaryId) {
                        continue;
                    }
                    activeNodes.add(new double[] { lerp(sk.forkPt[0], nd.x(), canopyScale),
                            lerp(sk.forkY + 1.5, nd.y(), canopyScale) + canopyLift, lerp(sk.forkPt[2], nd.z(), canopyScale),
                            nd.r() * lerp(0.60, 1.04, canopyScale) * lerp(0.65, 1.0, matureAppear) });
                }
            }
            double maxNodeY = sk.forkY + 4;
            for (double[] nd : activeNodes) {
                maxNodeY = Math.max(maxNodeY, nd[1]);
            }
            double roofYoung = maxNodeY + 2.4;
            double roofFull = lerp(sk.height - 0.6, sk.height, smoothStep(0.74, 1.00, age)) + canopyLift;
            double globalTop = lerp(roofYoung, roofFull, smoothStep(0.44, 0.74, age));

            for (double[] nd : activeNodes) {
                double ndx = nd[0], ndy = nd[1], ndz = nd[2], ndr = nd[3];
                double rx = ndr * 1.06, ry = ndr * 0.56, cy = ndy + ry * 0.40;
                for (int x = floor(ndx - rx - 1); x <= ceil(ndx + rx + 1); x++) {
                    for (int y = floor(cy - ry); y <= ceil(cy + ry); y++) {
                        for (int z = floor(ndz - rx - 1); z <= ceil(ndz + rx + 1); z++) {
                            long k = key(x, y, z);
                            if (leafMap.containsKey(k) || trunkMap.containsKey(k)
                                    || (Math.abs(x - nx) <= 1 && Math.abs(z - nz) <= 1 && y >= ny && y <= ny + 2)) {
                                continue;
                            }
                            double e = pow((x - ndx) / rx, 2) + pow((z - ndz) / rx, 2) + pow((y - cy) / ry, 2);
                            if (e > 1.02) {
                                continue;
                            }
                            double hd = hypot(x - sk.forkPt[0], z - sk.forkPt[2]);
                            double roofCap = globalTop - pow(clamp(hd / (sk.crownR * canopyScale * 1.15), 0, 1.1), 2) * 3.2
                                    + (vnoise3(x * 0.25, 0, z * 0.25, 42) - 0.5) * 1.4;
                            if (y > roofCap) {
                                continue;
                            }
                            double nn = vnoise3(x * 0.32, y * 0.42, z * 0.32, 71);
                            if (e > 0.72 && nn < 0.40) {
                                continue;
                            }
                            double hFrac = clamp((y - (cy - ry)) / Math.max(0.5, ry * 2), 0, 1);
                            double sun = hFrac * 0.72 + nn * 0.28;
                            int tile = sun > 0.64 ? lTop : sun > 0.32 ? lMid : lShade;
                            lowestCanopyY = Math.min(lowestCanopyY, y);
                            setLeaf(leafMap, colTopY,
                                    new Leaf(x, y, z, false, tile, clamp(hd / (sk.crownR * canopyScale), 0, 1.1)));
                        }
                    }
                }
            }
        }
        return lowestCanopyY;
    }

    /** The quarter-cube limb grid: a cube keeps the lowest tier put on it (and the first tile of that tier). */
    private static final class QuarterGrid {
        final Long2ObjectLinkedOpenHashMap<Cube> cells = new Long2ObjectLinkedOpenHashMap<>();

        void put(int ix, int iy, int iz, int tier, int tile) {
            if (iy < 0) {
                return;
            }
            long k = key(ix, iy, iz);
            Cube prev = cells.get(k);
            if (prev == null || tier < prev.tier()) {
                cells.put(k, new Cube(ix, iy, iz, tier, tile));
            }
        }
    }

    private static AcaciaTree make(boolean isUmb, char form, int seedNum, double age, Dead deadMode, double deadAt,
            double shedTIn) {
        AcaciaSkeleton sk = AcaciaSkeleton.of(isUmb, form, seedNum);
        boolean isDead = deadMode != Dead.NONE;
        boolean isShed = deadMode == Dead.SHED;
        boolean isFallen = deadMode == Dead.FALLEN;
        double effAge = (isDead && !Double.isNaN(deadAt)) ? deadAt : age;
        double shedT = isShed ? clamp(!Double.isNaN(shedTIn) ? shedTIn : 1, 0, 1) : 0;

        if (!isDead && effAge < 0.06) {
            return new AcaciaTree(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
        }

        final int n = 4;
        double g = clamp(effAge, 0, 1);
        double old = clamp((effAge - 1) / 0.25, 0, 1);
        double girthF = girthAt(g, old);
        boolean deadBoughActive = old >= 0.5;
        int deadPrimaryId = deadBoughActive ? 0 : -99;
        Bark pickBark = new Bark(isUmb, isDead, isDead ? 0 : old);

        Long2ObjectLinkedOpenHashMap<Wood> trunkMap = new Long2ObjectLinkedOpenHashMap<>();
        QuarterGrid qg = new QuarterGrid();
        Long2ObjectLinkedOpenHashMap<Drop> droppedMap = new Long2ObjectLinkedOpenHashMap<>();
        Emit putDropped = (ix, iy, iz, tier, tile) -> {
            if (iy < 0) {
                return;
            }
            long k = key(ix, iy, iz);
            if (!droppedMap.containsKey(k)) {
                droppedMap.put(k, new Drop(ix, iy, iz));
            }
        };
        int nx = sk.nestCell[0], ny = sk.nestCell[1], nz = sk.nestCell[2];
        Emit putLimb = (ix, iy, iz, tier, tile) -> {
            if (iy < 0 || inNestWood(nx, ny, nz, ix, iy, iz)) {
                return;
            }
            qg.put(ix, iy, iz, tier, tile);
        };

        // The fallen tree: a solid stump, the lying log and the shed stubs, from the trunk at the age it died.
        if (isFallen) {
            Fallen f = fallen(sk, effAge);
            double fAz = sk.fallAz;
            double stumpH = f.stumpH(), rBaseEff = f.rBase(), rMidEff = f.rMid();

            int rcStump = ceil(rBaseEff + 0.5);
            for (int dx = -rcStump; dx <= rcStump; dx++) {
                for (int dz = -rcStump; dz <= rcStump; dz++) {
                    double d = hypot(dx, dz);
                    double splinter = pow(hash3(dx, 0, dz, 41), 2) * Math.min(1.8, stumpH * 0.85);
                    int colH = floor(stumpH + splinter);
                    for (int y = 0; y <= colH; y++) {
                        double rad = y <= 1 ? rBaseEff : rMidEff;
                        if (d > rad) {
                            break;
                        }
                        putTrunk(trunkMap, pickBark, dx, y, dz);
                    }
                }
            }
            putTrunk(trunkMap, pickBark, 0, 0, 0);

            for (Piece p : f.lying()) {
                laySolidLog(trunkMap, pickBark, p.ax(), p.az(), p.bx(), p.bz(), p.ra(), p.rb());
            }

            // Only wood joined face to face to the ground stays.
            LongOpenHashSet grounded = new LongOpenHashSet();
            LongArrayList q = new LongArrayList();
            for (Wood c : trunkMap.values()) {
                if (c.y() == 0) {
                    long k = key(c.x(), 0, c.z());
                    grounded.add(k);
                    q.add(k);
                }
            }
            floodFaces(q, grounded, trunkMap::containsKey);
            trunkMap.keySet().removeIf(k -> !grounded.contains(k));

            return new AcaciaTree(List.copyOf(trunkMap.values()), List.of(), List.of(), computeRoots(sk, g, trunkMap),
                    List.of(), List.of(), null, fAz, rcStump);
        }

        // The standing tree (sapling to ancient, snag, shedding).
        buildTrunkInto(sk, effAge, pickBark, trunkMap, putLimb);

        // The sapling's four low twigs, dropped when the trunk outgrows them.
        double sapTwigReach = clamp((effAge - 0.06) / 0.10, 0.35, 1.0);
        for (SapTwig tw : sk.sapTwigs) {
            boolean isPruned = effAge >= tw.dropAge;
            int targetStep = isPruned ? tw.clipStep : floor(tw.clipStep * sapTwigReach);
            int prevIx = sk.sapStemIx, prevIy = sk.sapStemIy, prevIz = sk.sapStemIz;
            Emit emitTwigCube = isPruned ? putDropped : putLimb;
            for (int i = 0; i <= targetStep; i++) {
                double t = (double) i / tw.stepsAll;
                double[] pt = bez3(tw.p0, tw.p1, tw.p2, tw.p3, t);
                int ix = round(pt[0] * n), iy = round(pt[1] * n), iz = round(pt[2] * n);
                int tier = t < 0.35 ? 1 : 2;
                int tile = pickBark.pick(pt[0], pt[1], pt[2], tier, false);
                emitTwigCube.put(ix, iy, iz, tier, tile);
                bridge6(prevIx, prevIy, prevIz, ix, iy, iz, emitTwigCube, tier, tile);
                if (t < 0.28) {
                    emitTwigCube.put(ix, iy - 1, iz, 1, pickBark.pick(pt[0], pt[1], pt[2], 0, false));
                }
                prevIx = ix;
                prevIy = iy;
                prevIz = iz;
            }
        }

        // The boughs and forks, in quarter cubes (fixed steps, so a branch only grows; shed and dead-bough wood drops).
        double primProg = primReachAt(effAge);
        java.util.Set<Integer> brokenPrimaries = new java.util.HashSet<>();
        if (isShed) {
            int nBreak = floor(shedT * sk.shedOrder.length + 1e-9);
            for (int k = 0; k < nBreak; k++) {
                brokenPrimaries.add(sk.shedOrder[k]);
            }
        }
        Emit dropEmit = (ix, iy, iz, tier, tile) -> {
            if (!inNestWood(nx, ny, nz, ix, iy, iz)) {
                putDropped.put(ix, iy, iz, tier, tile);
            }
        };
        double deadBoughGirthF = lerp(0.54, 1.0, 1.0) + 0.16 * 0.5;
        java.util.Map<Integer, Integer> primaryEmittedStep = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> primaryLivingStep = new java.util.HashMap<>();
        Raster raster = new Raster(sk, pickBark);

        if (primProg > 0) {
            for (int bIdx = 0; bIdx < sk.branches.size(); bIdx++) {
                Branch br = sk.branches.get(bIdx);
                if (br.tier != 0 || br.clipStep < 0) {
                    continue;
                }
                boolean isDeadLimb = isDead || br.primaryId == deadPrimaryId;
                int fullLivingStep = Math.min(br.clipStep, floor(br.stepsAll * primProg));
                primaryLivingStep.put(bIdx, fullLivingStep);

                int keepStep = fullLivingStep;
                if (deadBoughActive && br.primaryId == 0) {
                    int ancCap = Math.min(br.clipStep, floor(br.stepsAll * 0.85));
                    if (ancCap < keepStep) {
                        raster.branch(br, ancCap + 1, fullLivingStep, deadBoughGirthF, true, dropEmit, false);
                        keepStep = ancCap;
                    }
                }
                if (brokenPrimaries.contains(br.primaryId)) {
                    int shedCap = Math.min(keepStep, floor(br.stepsAll * br.brk));
                    if (shedCap < keepStep) {
                        raster.branch(br, shedCap + 1, keepStep, girthF, true, dropEmit, false);
                        keepStep = shedCap;
                    }
                }
                primaryEmittedStep.put(bIdx, keepStep);
                raster.branch(br, 0, keepStep, girthF, isDeadLimb, putLimb, true);
            }

            for (Branch br : sk.branches) {
                if (br.tier < 1 || br.clipStep < 0) {
                    continue;
                }
                int pLiving = primaryLivingStep.getOrDefault(br.parentIdx, -1);
                if (pLiving < br.parentStep) {
                    continue;
                }
                double fReach = forkReachAt(effAge, br.parentT);
                if (fReach <= 0) {
                    continue;
                }
                int fullStep = Math.min(br.clipStep, floor(br.stepsAll * fReach));
                boolean isDeadLimb = isDead || br.primaryId == deadPrimaryId;
                if (deadBoughActive && br.primaryId == 0 && br.parentT > 0.85) {
                    raster.branch(br, 0, fullStep, deadBoughGirthF, true, dropEmit, false);
                    continue;
                }
                if (brokenPrimaries.contains(br.primaryId)) {
                    raster.branch(br, 0, fullStep, girthF, true, dropEmit, false);
                    continue;
                }
                int pEmitted = primaryEmittedStep.getOrDefault(br.parentIdx, -1);
                if (pEmitted < br.parentStep) {
                    continue;
                }
                raster.branch(br, 0, fullStep, girthF, isDeadLimb, putLimb, false);
            }

            for (Junction jn : sk.junctions) {
                if (jn.clipped) {
                    continue;
                }
                int pLiving = primaryLivingStep.getOrDefault(jn.parentIdx, -1);
                if (pLiving < jn.parentStep) {
                    continue;
                }
                double fReach = forkReachAt(effAge, jn.parentT);
                if (fReach <= 0) {
                    continue;
                }
                boolean isDeadLimb = isDead || jn.primaryId == deadPrimaryId;
                if (deadBoughActive && jn.primaryId == 0 && jn.parentT > 0.85) {
                    raster.collar(jn, deadBoughGirthF, true, dropEmit);
                    continue;
                }
                if (brokenPrimaries.contains(jn.primaryId)) {
                    raster.collar(jn, girthF, true, dropEmit);
                    continue;
                }
                int pEmitted = primaryEmittedStep.getOrDefault(jn.parentIdx, -1);
                if (pEmitted < jn.parentStep) {
                    continue;
                }
                raster.collar(jn, girthF, isDeadLimb, putLimb);
            }
        }

        // Limb cubes inside whole trunk blocks are left out.
        List<Cube> limbsOut = new ArrayList<>();
        for (Cube c : qg.cells.values()) {
            if (trunkMap.containsKey(key(Math.floorDiv(c.ix(), n), Math.floorDiv(c.iy(), n), Math.floorDiv(c.iz(), n)))) {
                continue;
            }
            limbsOut.add(c);
        }

        // The living crown; leaf cells not joined face to face to the tree are left out.
        Long2ObjectLinkedOpenHashMap<Leaf> leafMap = new Long2ObjectLinkedOpenHashMap<>();
        Long2IntOpenHashMap colTopY = new Long2IntOpenHashMap();
        List<Hanging> hanging = new ArrayList<>();
        if (!isDead) {
            buildCanopyInto(sk, effAge, deadPrimaryId, trunkMap, leafMap, colTopY);

            LongOpenHashSet allBlocks = new LongOpenHashSet(trunkMap.keySet());
            allBlocks.addAll(leafMap.keySet());
            for (Cube c : limbsOut) {
                allBlocks.add(key(Math.floorDiv(c.ix(), n), Math.floorDiv(c.iy(), n), Math.floorDiv(c.iz(), n)));
            }
            LongOpenHashSet seen = new LongOpenHashSet();
            LongArrayList stack = new LongArrayList();
            for (long k : allBlocks) {
                int y = (int) ((k >>> 21) & 0x1FFFFF) - 0x100000;
                if (y <= 0) {
                    seen.add(k);
                    stack.add(k);
                }
            }
            floodFaces(stack, seen, allBlocks::contains);
            leafMap.keySet().removeIf(k -> !seen.contains(k));

            // Wisps, thorns and pods in the cell under a leaf with open air below.
            for (Leaf lf : leafMap.values()) {
                long belowK = key(lf.x(), lf.y() - 1, lf.z());
                if (lf.y() <= 1 || leafMap.containsKey(belowK) || trunkMap.containsKey(belowK)) {
                    continue;
                }
                double h = hash3(lf.x(), lf.y(), lf.z(), 92);
                if (effAge < 0.58) {
                    if (lf.distFrac() > 0.5 && h < 0.14) {
                        hanging.add(new Hanging(lf.x(), lf.y() - 1, lf.z(), Hang.THORNS));
                    }
                } else {
                    if (lf.distFrac() > 0.66 && h < 0.08) {
                        hanging.add(new Hanging(lf.x(), lf.y() - 1, lf.z(), Hang.WISP));
                    } else if (lf.distFrac() > 0.46 && h >= 0.08 && h < (isUmb ? 0.14 : 0.20)) {
                        hanging.add(new Hanging(lf.x(), lf.y() - 1, lf.z(), isUmb ? Hang.THORNS : Hang.PODS));
                    }
                }
            }
        }

        List<Drop> droppedOut = new ArrayList<>();
        for (var e : droppedMap.long2ObjectEntrySet()) {
            Drop c = e.getValue();
            if (trunkMap.containsKey(key(Math.floorDiv(c.ix(), n), Math.floorDiv(c.iy(), n), Math.floorDiv(c.iz(), n)))
                    || qg.cells.containsKey(e.getLongKey())) {
                continue;
            }
            droppedOut.add(c);
        }

        return new AcaciaTree(List.copyOf(trunkMap.values()), limbsOut, List.copyOf(leafMap.values()),
                computeRoots(sk, g, trunkMap), hanging, droppedOut, effAge >= 0.70 ? sk.eyrieAnchor.clone() : null);
    }

    private static boolean inNestWood(int nx, int ny, int nz, int ix, int iy, int iz) {
        int bx = Math.floorDiv(ix, 4), by = Math.floorDiv(iy, 4), bz = Math.floorDiv(iz, 4);
        return bx == nx && bz == nz && by >= ny && by <= ny + 2;
    }

    private static void floodFaces(LongArrayList stack, LongOpenHashSet seen, java.util.function.LongPredicate in) {
        final long one = 1L, oneY = 1L << 21, oneX = 1L << 42;
        while (!stack.isEmpty()) {
            long cur = stack.popLong();
            for (long d : new long[] { oneX, -oneX, oneY, -oneY, one, -one }) {
                long q = cur + d;
                if (in.test(q) && seen.add(q)) {
                    stack.add(q);
                }
            }
        }
    }

    /** The page's {@code computeRoots}: the root steps on the ground, more as the tree grows. */
    private static List<Root> computeRoots(AcaciaSkeleton sk, double g, Long2ObjectLinkedOpenHashMap<Wood> trunkMap) {
        List<Root> out = new ArrayList<>();
        if (g < 0.60) {
            return out;
        }
        int maxS = g < 0.70 ? 1 : (g < 0.85 ? 2 : (sk.isUmb ? 3 : 4));
        LongOpenHashSet seen = new LongOpenHashSet();
        for (double az : sk.rootAz) {
            for (int s = 1; s <= maxS; s++) {
                double dist = (sk.isUmb ? 1.1 : 1.4) + s * 0.80;
                int rx = round(cos(az) * dist), rz = round(sin(az) * dist);
                long rk = key(rx, 0, rz);
                if (trunkMap.containsKey(rk) || seen.contains(rk)) {
                    continue;
                }
                seen.add(rk);
                out.add(new Root(rx, rz, Math.min(s, 3)));
            }
        }
        return out;
    }

    /**
     * A lying piece of a fallen tree, laid by {@code laySolidLog}: its middle line on the ground from {@code a} to {@code b}
     * (cells from the foot), its radius at each end; the log ({@code stub} false) or a stub broken off at its end.
     */
    public record Piece(boolean stub, double ax, double az, double bx, double bz, double ra, double rb) {
        /** How high its middle line runs over the cells it lies on, at radius {@code r} (laySolidLog's {@code cy}). */
        public static double middle(double r) {
            return Math.max(0.45, r - 0.30);
        }
    }

    /** A fallen tree's wood: the stump's height and radii (at its foot, above), the log and its stubs. */
    public record Fallen(double stumpH, double rBase, double rMid, List<Piece> lying) {
    }

    /**
     * A tree fallen at the age it died, {@code effAge}: its stump and lying pieces, the one place the shape and the trunk
     * rings (step 3, {@code TrunkRings}) read them from.
     */
    public static Fallen fallen(AcaciaSkeleton sk, double effAge) {
        double g = clamp(effAge, 0, 1);
        double old = clamp((effAge - 1) / 0.25, 0, 1);
        double girthF = girthAt(g, old);
        boolean isUmb = sk.isUmb;
        double fAz = sk.fallAz, ca = cos(fAz), sa = sin(fAz);
        double[] topPt = bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, trunkTopT(sk, effAge));
        double standH = Math.max(2.0, topPt[1]);
        double rMidEff = Math.max(0.55, sk.rMid * girthF);
        double rTopEff = Math.max(0.55, sk.rTop * girthF);
        double rBaseEff = Math.max(0.65, (sk.rMid + (sk.rBase - sk.rMid) * smoothStep(0.35, 0.85, g)) * girthF);
        double stumpH = Math.min(2.2, standH * 0.30);

        double logLen = Math.max(2.5, standH - stumpH + 0.5);
        double logStart = Math.max(1.8, rBaseEff + 1.5);
        double tx0 = ca * logStart, tz0 = sa * logStart;
        double tx1 = ca * (logStart + logLen), tz1 = sa * (logStart + logLen);
        List<Piece> lying = new ArrayList<>();
        lying.add(new Piece(false, tx0, tz0, tx1, tz1, rMidEff * 0.96, rTopEff * 0.92));

        double lp = primReachAt(effAge);
        if (lp > 0.15) {
            double stubLen = Math.min(3.2, (isUmb ? 2.6 : 2.8) * lp);
            double stubR0 = Math.max(0.52, rTopEff * 0.62);
            double stubR1 = Math.max(0.42, rTopEff * 0.48);
            for (int side : new int[] { -1, 1 }) {
                double la = fAz + side * 0.55;
                lying.add(new Piece(true, tx1, tz1, tx1 + cos(la) * stubLen, tz1 + sin(la) * stubLen, stubR0, stubR1));
            }
        }
        return new Fallen(stumpH, rBaseEff, rMidEff, List.copyOf(lying));
    }

    /** The page's {@code laySolidLog}: a lying log, solid, on a face-joined spine along the ground. */
    private static void laySolidLog(Long2ObjectLinkedOpenHashMap<Wood> trunkMap, Bark pickBark, double ax, double az,
            double bx, double bz, double ra, double rb) {
        double len = hypot(bx - ax, bz - az);
        if (len < 0.25) {
            return;
        }
        double ux = (bx - ax) / len, uz = (bz - az) / len;
        double px = -uz, pz = ux;
        double maxR = Math.max(ra, rb);
        int spineSteps = Math.max(4, ceil(len * 3));
        boolean first = true;
        int prevSx = 0, prevSz = 0;
        for (int i = 0; i <= spineSteps; i++) {
            double t = (double) i / spineSteps;
            int sx = round(lerp(ax, bx, t)), sz = round(lerp(az, bz, t));
            putTrunk(trunkMap, pickBark, sx, 0, sz);
            if (!first) {
                bridge6(prevSx, 0, prevSz, sx, 0, sz, (x, y, z, tier, tile) -> putTrunk(trunkMap, pickBark, x, y, z), 0, 0);
            }
            first = false;
            prevSx = sx;
            prevSz = sz;
        }
        int minX = floor(Math.min(ax, bx) - maxR - 1), maxX = ceil(Math.max(ax, bx) + maxR + 1);
        int minZ = floor(Math.min(az, bz) - maxR - 1), maxZ = ceil(Math.max(az, bz) + maxR + 1);
        int maxY = ceil(maxR * 2 + 1);
        for (int wx = minX; wx <= maxX; wx++) {
            for (int wz = minZ; wz <= maxZ; wz++) {
                double along = (wx - ax) * ux + (wz - az) * uz;
                if (along < -0.35 || along > len + 0.35) {
                    continue;
                }
                double t = clamp(along / len, 0, 1);
                double rad = lerp(ra, rb, t);
                double cy = Math.max(0.45, rad - 0.30);
                double side = (wx - ax) * px + (wz - az) * pz;
                if (Math.abs(side) > rad) {
                    continue;
                }
                for (int y = 0; y <= maxY; y++) {
                    double dist = hypot(side, y - cy);
                    if (dist <= rad) {
                        putTrunk(trunkMap, pickBark, wx, y, wz);
                    }
                }
            }
        }
    }

    /** The page's {@code rasterBranchRange} and {@code rasterCollar}: a branch's steps and a collar as quarter cubes. */
    private record Raster(AcaciaSkeleton sk, Bark pickBark) {
        void branch(Branch br, int fromStep, int toStep, double gf, boolean isDeadLimb, Emit emitFn, boolean connectFromTrunk) {
            if (toStep < fromStep || br.clipStep < 0) {
                return;
            }
            final int n = 4;
            boolean havePrev = false;
            int prevIx = 0, prevIy = 0, prevIz = 0;
            if (connectFromTrunk && fromStep == 0) {
                prevIx = round(sk.forkPt[0]) * n + 1;
                prevIy = Math.min(ceil(sk.forkY) * n + 2, round(br.p0[1] * n));
                prevIz = round(sk.forkPt[2]) * n + 1;
                havePrev = true;
            } else if (fromStep > 0) {
                double[] pPrev = bez3(br.p0, br.p1, br.p2, br.p3, (double) (fromStep - 1) / br.stepsAll);
                prevIx = round(pPrev[0] * n);
                prevIy = round(pPrev[1] * n);
                prevIz = round(pPrev[2] * n);
                havePrev = true;
            }
            for (int i = fromStep; i <= toStep; i++) {
                double t = (double) i / br.stepsAll;
                double[] pt = bez3(br.p0, br.p1, br.p2, br.p3, t);
                double cx = pt[0] * n, cy = pt[1] * n, cz = pt[2] * n;
                int ix = round(cx), iy = round(cy), iz = round(cz);
                int cTile = pickBark.pick(pt[0], pt[1], pt[2], br.tier, isDeadLimb);
                emitFn.put(ix, iy, iz, br.tier, cTile);
                if (havePrev) {
                    bridge6(prevIx, prevIy, prevIz, ix, iy, iz, emitFn, br.tier, cTile);
                }
                havePrev = true;
                prevIx = ix;
                prevIy = iy;
                prevIz = iz;

                double rad = Math.max(0.13, lerp(br.r0, br.r1, t) * gf);
                double rv = rad * n;
                if (rv >= 0.72) {
                    double half = Math.max(0.5, rv * 0.82);
                    int rc = ceil(half);
                    for (int dx = -rc; dx <= rc; dx++) {
                        for (int dy = -rc; dy <= rc; dy++) {
                            for (int dz = -rc; dz <= rc; dz++) {
                                int vx = ix + dx, vy = iy + dy, vz = iz + dz;
                                if (Math.max(Math.max(Math.abs(vx - cx), Math.abs(vy - cy)), Math.abs(vz - cz)) <= half) {
                                    emitFn.put(vx, vy, vz, br.tier,
                                            pickBark.pick(vx / 4.0, vy / 4.0, vz / 4.0, br.tier, isDeadLimb));
                                }
                            }
                        }
                    }
                }
            }
        }

        void collar(Junction jn, double gf, boolean isDeadLimb, Emit emitFn) {
            final int n = 4;
            double cx = jn.pt[0] * n, cy = jn.pt[1] * n, cz = jn.pt[2] * n;
            double rv = jn.r * gf * n * 1.08;
            int rc = ceil(rv);
            for (int dx = -rc; dx <= rc; dx++) {
                for (int dy = -rc; dy <= rc; dy++) {
                    for (int dz = -rc; dz <= rc; dz++) {
                        int vx = round(cx) + dx, vy = round(cy) + dy, vz = round(cz) + dz;
                        if (hypot(vx - cx, vy - cy, vz - cz) <= rv) {
                            emitFn.put(vx, vy, vz, Math.max(0, jn.tier - 1),
                                    pickBark.pick(vx / 4.0, vy / 4.0, vz / 4.0, jn.tier - 1, isDeadLimb));
                        }
                    }
                }
            }
        }
    }
}
