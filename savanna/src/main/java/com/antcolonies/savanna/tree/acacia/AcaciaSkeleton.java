package com.antcolonies.savanna.tree.acacia;

import static com.antcolonies.savanna.tree.acacia.JsMath.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;

/**
 * One acacia's skeleton, ported line for line from Neon's page ({@code buildSkeleton}): the trunk's curve, the boughs
 * and their forks, the leaf nodes, the sapling's twigs, the roots, the shedding order and the eagle's nest cell. It is
 * the same for every age of one tree (species, form and seed), so the tree grows and dies on one skeleton.
 */
public final class AcaciaSkeleton {
    /** A bough (tier 0) or a fork off one (tier 1). */
    public static final class Branch {
        final int primaryId, tier;
        final double[] p0, p1, p2, p3;
        final double r0, r1, az, brk, parentT;
        final int parentIdx, stepsAll;
        int parentStep = 0, clipStep;

        Branch(int primaryId, int tier, double[] p0, double[] p1, double[] p2, double[] p3, double r0, double r1,
                double az, double brk, double parentT, int parentIdx, int stepsAll) {
            this.primaryId = primaryId;
            this.tier = tier;
            this.p0 = p0;
            this.p1 = p1;
            this.p2 = p2;
            this.p3 = p3;
            this.r0 = r0;
            this.r1 = r1;
            this.az = az;
            this.brk = brk;
            this.parentT = parentT;
            this.parentIdx = parentIdx;
            this.stepsAll = stepsAll;
            this.clipStep = stepsAll;
        }
    }

    /** A collar where a fork leaves its bough. */
    static final class Junction {
        final int primaryId, tier, parentIdx, parentStep;
        final double[] pt;
        final double r, parentT;
        boolean clipped;

        Junction(int primaryId, double[] pt, double r, int tier, double parentT, int parentIdx, int parentStep) {
            this.primaryId = primaryId;
            this.pt = pt;
            this.r = r;
            this.tier = tier;
            this.parentT = parentT;
            this.parentIdx = parentIdx;
            this.parentStep = parentStep;
        }
    }

    record LeafNode(int primaryId, double x, double y, double z, double r) {
    }

    /** One of the sapling's four low twigs. */
    static final class SapTwig {
        final double[] p0, p1, p2, p3;
        final int stepsAll = 16;
        int clipStep = 16;
        final double dropAge;

        SapTwig(double[] p0, double[] p1, double[] p2, double[] p3, double dropAge) {
            this.p0 = p0;
            this.p1 = p1;
            this.p2 = p2;
            this.p3 = p3;
            this.dropAge = dropAge;
        }
    }

    record Deck(double cx, double cz, double rx, double rz, double topY, double underY, double dome, double rot) {
    }

    final boolean isUmb;
    final char form;
    final int seedNum;
    double height, crownR, forkY, rBase, rMid, rTop;
    double[] tP0, tP1, tP2, tP3, forkPt;
    double sapT;
    double[] sapFork;
    final List<SapTwig> sapTwigs = new ArrayList<>();
    int sapStemIx, sapStemIy, sapStemIz;
    int[] nestCell;
    double[] eyrieAnchor;
    final List<Branch> branches = new ArrayList<>();
    final List<Junction> junctions = new ArrayList<>();
    final List<LeafNode> leafNodes = new ArrayList<>();
    Deck tableDeck;
    double[] rootAz;
    double windAz, fallAz;
    int limbCount;
    int[] shedOrder;

    private AcaciaSkeleton(boolean isUmb, char form, int seedNum) {
        this.isUmb = isUmb;
        this.form = form;
        this.seedNum = seedNum;
    }

    /** The eagle's nest cell (block x, y, z): the lowest cell over the mature trunk's last whole layer. */
    public int[] nestCell() {
        return nestCell.clone();
    }

    private static final int CACHE = 256;
    private static final Map<String, AcaciaSkeleton> SKELETONS = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, AcaciaSkeleton> eldest) {
            return size() > CACHE;
        }
    };

    /** The skeleton of one tree, kept for the last few hundred trees asked for (it is the same at every age). */
    public static AcaciaSkeleton of(boolean umbrella, char form, int seed) {
        String key = (umbrella ? "u" : "c") + form + seed;
        synchronized (SKELETONS) {
            AcaciaSkeleton sk = SKELETONS.get(key);
            if (sk != null) {
                return sk;
            }
        }
        AcaciaSkeleton sk = build(umbrella, form, seed);
        synchronized (SKELETONS) {
            SKELETONS.put(key, sk);
        }
        return sk;
    }

    private static AcaciaSkeleton build(boolean isUmb, char form, int seedNum) {
        AcaciaSkeleton sk = new AcaciaSkeleton(isUmb, form, seedNum);
        Mulberry32 r = new Mulberry32((isUmb ? 8123 : 21317) + (form == 'A' ? 0 : 5113) + seedNum * 9973);
        double windAz = 0.4 + r.next() * Math.PI * 2;

        double height, crownR, forkY, rBase, rMid, rTop, leanD;
        if (isUmb) {
            if (form == 'A') {
                height = 16.6 + r.next() * 0.9; crownR = 17.4 + r.next() * 1.3; forkY = height * 0.42;
                rBase = 1.38; rMid = 0.92; rTop = 1.12; leanD = 1.55 + r.next() * 0.65;
            } else {
                height = 19.2 + r.next() * 1.0; crownR = 16.4 + r.next() * 1.2; forkY = height * 0.52;
                rBase = 1.44; rMid = 0.96; rTop = 1.14; leanD = 0.70 + r.next() * 0.45;
            }
        } else {
            if (form == 'A') {
                height = 16.0 + r.next() * 1.0; crownR = 13.6 + r.next() * 1.2; forkY = height * 0.34;
                rBase = 1.95; rMid = 1.38; rTop = 1.54; leanD = 1.20 + r.next() * 0.55;
            } else {
                height = 19.6 + r.next() * 1.2; crownR = 12.8 + r.next() * 1.1; forkY = height * 0.42;
                rBase = 2.02; rMid = 1.36; rTop = 1.52; leanD = 0.65 + r.next() * 0.45;
            }
        }
        sk.height = height;
        sk.crownR = crownR;
        sk.forkY = forkY;
        sk.rBase = rBase;
        sk.rMid = rMid;
        sk.rTop = rTop;

        double[] forkPt = { cos(windAz) * leanD, forkY, sin(windAz) * leanD };
        double[] tP0 = { 0, 0, 0 };
        double[] tP1 = { forkPt[0] * 0.36 - sin(windAz) * 0.45, forkY * 0.36, forkPt[2] * 0.36 + cos(windAz) * 0.45 };
        double[] tP2 = { forkPt[0] * 0.76 + sin(windAz) * 0.25, forkY * 0.74, forkPt[2] * 0.76 - cos(windAz) * 0.25 };
        double[] tP3 = forkPt;
        sk.forkPt = forkPt;
        sk.tP0 = tP0;
        sk.tP1 = tP1;
        sk.tP2 = tP2;
        sk.tP3 = tP3;

        // The sapling's stem fork on the trunk's own curve.
        double targetSapY = isUmb ? 1.9 : 1.4;
        double loT = 0.05, hiT = 0.55;
        for (int it = 0; it < 16; it++) {
            double mid = (loT + hiT) * 0.5;
            if (bez3(tP0, tP1, tP2, tP3, mid)[1] < targetSapY) {
                loT = mid;
            } else {
                hiT = mid;
            }
        }
        double sapT = Math.round(((loT + hiT) * 0.5) * 44) / 44.0;
        double[] sapForkRaw = bez3(tP0, tP1, tP2, tP3, sapT);
        int sapStemIx = round(sapForkRaw[0]) * 4 + 1;
        int sapStemIy = round(sapForkRaw[1] * 4);
        int sapStemIz = round(sapForkRaw[2]) * 4 + 1;
        double[] sapFork = { sapStemIx / 4.0, sapStemIy / 4.0, sapStemIz / 4.0 };
        sk.sapT = sapT;
        sk.sapStemIx = sapStemIx;
        sk.sapStemIy = sapStemIy;
        sk.sapStemIz = sapStemIz;
        sk.sapFork = sapFork;

        // The boughs' bearings, uneven.
        int limbCount = isUmb ? 5 : (form == 'A' ? 6 : 5);
        double[] weights = new double[limbCount];
        for (int i = 0; i < limbCount; i++) {
            weights[i] = 0.68 + r.next() * 0.78;
        }
        double wSum = 0;
        for (double w : weights) {
            wSum += w;
        }
        double[] azs = new double[limbCount];
        double acc = windAz + 0.35;
        for (int i = 0; i < limbCount; i++) {
            azs[i] = acc + (r.next() - 0.5) * 0.14;
            acc += (weights[i] / wSum) * Math.PI * 2;
        }
        sk.limbCount = limbCount;

        double tableUnder = height - 2.6;
        sk.tableDeck = isUmb ? new Deck(forkPt[0] + cos(windAz) * 1.4, forkPt[2] + sin(windAz) * 1.4, crownR,
                crownR * 0.90, height, tableUnder, 1.1, windAz) : null;

        Limbs limbs = new Limbs(sk, r);
        for (int i = 0; i < limbCount; i++) {
            double az = azs[i];
            double stY = forkY - 0.55 + (i % 3) * 0.55;
            if (isUmb) {
                double wb = 1.0 + 0.15 * cos(az - windAz);
                double reach = crownR * 0.58 * wb * (0.90 + r.next() * 0.16);
                limbs.add(i, new double[] { forkPt[0] + cos(az) * 0.55, stY, forkPt[2] + sin(az) * 0.55 }, az, reach,
                        tableUnder + 0.25 + (r.next() - 0.5) * 0.4, 0.54 + r.next() * 0.05, 0.26, 0, false, 0, -1);
            } else {
                boolean isLow = form == 'A' && i % 3 == 2;
                double reach = crownR * (isLow ? 0.56 : 0.62) * (0.90 + r.next() * 0.16);
                double endY = height - (isLow ? 4.3 : 2.9) - (form == 'B' ? (i % 2) * 1.5 : 0) + (r.next() - 0.5) * 0.8;
                limbs.add(i, new double[] { forkPt[0] + cos(az) * 0.65, stY, forkPt[2] + sin(az) * 0.65 }, az, reach,
                        endY, 0.64 + r.next() * 0.04, 0.31, 0, true, 0, -1);
            }
        }
        if (!isUmb) {
            sk.leafNodes.add(new LeafNode(-1, forkPt[0], height - 2.2, forkPt[2], 5.1));
        }

        // Roots on the ground.
        int rootCount = isUmb ? 5 : 6;
        double rootPhase = r.next() * Math.PI * 2;
        sk.rootAz = new double[rootCount];
        for (int i = 0; i < rootCount; i++) {
            sk.rootAz[i] = rootPhase + ((double) i / rootCount) * Math.PI * 2 + (r.next() - 0.5) * 0.40;
        }

        // The sapling's four low twigs (they self-prune into dropped wood as the trunk outgrows them).
        Mulberry32 rSap = new Mulberry32(seedNum * 1301 + (isUmb ? 17 : 89));
        double sPhase = windAz + 0.4;
        for (int s = 0; s < 4; s++) {
            double az = sPhase + s * (Math.PI * 0.5) + (rSap.next() - 0.5) * 0.48;
            double ca = cos(az), sa = sin(az);
            double reach = isUmb ? (2.1 + rSap.next() * 0.7) : (1.5 + rSap.next() * 0.6);
            double tipY = isUmb ? (3.5 + rSap.next() * 0.4) : (3.3 + rSap.next() * 0.8);
            double kink = isUmb ? 0.18 : 0.36;
            double[] p0 = sapFork;
            double[] p1 = { sapFork[0] + ca * (reach * 0.42) - sa * kink, lerp(sapFork[1], tipY, 0.45),
                    sapFork[2] + sa * (reach * 0.42) + ca * kink };
            double[] p2 = { sapFork[0] + ca * (reach * 0.78) + sa * kink * 0.8, lerp(sapFork[1], tipY, 0.82),
                    sapFork[2] + sa * (reach * 0.78) - ca * kink * 0.8 };
            double[] p3 = { sapFork[0] + ca * reach, tipY, sapFork[2] + sa * reach };
            sk.sapTwigs.add(new SapTwig(p0, p1, p2, p3, 0.25 + s * 0.03));
        }

        // The shedding order: the boughs by their break point, then their number.
        sk.shedOrder = sk.branches.stream().filter(b -> b.tier == 0)
                .sorted(Comparator.<Branch>comparingDouble(b -> b.brk).thenComparingInt(b -> b.primaryId))
                .mapToInt(b -> b.primaryId).toArray();

        sk.windAz = windAz;
        sk.fallAz = windAz;
        sk.nestCell = new int[] { round(forkPt[0]), ceil(forkY) + 1, round(forkPt[2]) };

        // The game's nest cell, found on the mature trunk's fork layer.
        Long2ObjectLinkedOpenHashMap<AcaciaTree.Wood> matTrunk = new Long2ObjectLinkedOpenHashMap<>();
        AcaciaTree.buildTrunkInto(sk, 0.74, new AcaciaTree.Bark(isUmb, false, 0), matTrunk, null);
        sk.nestCell = AcaciaTree.findTrunkNestCell(matTrunk);
        sk.eyrieAnchor = new double[] { sk.nestCell[0] + 0.5, sk.nestCell[1], sk.nestCell[2] + 0.5 };

        // The sapling's twigs clipped once against the sapling's little crown.
        Long2ObjectLinkedOpenHashMap<AcaciaTree.Leaf> sapLeaves = new Long2ObjectLinkedOpenHashMap<>();
        Long2IntOpenHashMap sapColTop = new Long2IntOpenHashMap();
        AcaciaTree.buildCanopyInto(sk, 0.16, -99, new Long2ObjectLinkedOpenHashMap<>(), sapLeaves, sapColTop);
        for (SapTwig tw : sk.sapTwigs) {
            int clip = tw.stepsAll;
            for (int i = 1; i <= tw.stepsAll; i++) {
                double[] pt = bez3(tw.p0, tw.p1, tw.p2, tw.p3, (double) i / tw.stepsAll);
                if (pt[1] >= 2.8) {
                    long ck = AcaciaTree.key(floor(pt[0]), 0, floor(pt[2]));
                    if (!sapColTop.containsKey(ck) || pt[1] + 0.15 > sapColTop.get(ck) - 0.10) {
                        clip = i - 1;
                        break;
                    }
                }
            }
            tw.clipStep = Math.max(2, clip);
        }

        // Every branch clipped once against the grown crown (so no branch is cut mid-way at any age).
        Long2ObjectLinkedOpenHashMap<AcaciaTree.Wood> grownTrunk = new Long2ObjectLinkedOpenHashMap<>();
        Long2ObjectLinkedOpenHashMap<AcaciaTree.Leaf> grownLeaves = new Long2ObjectLinkedOpenHashMap<>();
        Long2IntOpenHashMap grownColTop = new Long2IntOpenHashMap();
        AcaciaTree.buildTrunkInto(sk, 1.0, new AcaciaTree.Bark(isUmb, false, 0), grownTrunk, null);
        int grownLowestY = AcaciaTree.buildCanopyInto(sk, 1.0, -99, grownTrunk, grownLeaves, grownColTop);
        for (Branch br : sk.branches) {
            if (br.tier == 0) {
                br.clipStep = Math.max(0, clipAgainst(sk, br, 1, grownLowestY, grownColTop));
            }
        }
        for (Branch br : sk.branches) {
            if (br.tier >= 1) {
                Branch parent = sk.branches.get(br.parentIdx);
                br.parentStep = round(br.parentT * parent.stepsAll);
                if (br.parentStep > parent.clipStep) {
                    br.clipStep = -1;
                    continue;
                }
                br.clipStep = clipAgainst(sk, br, 0, grownLowestY, grownColTop);
            }
        }
        for (Junction jn : sk.junctions) {
            Branch parent = sk.branches.get(jn.parentIdx);
            if (jn.parentStep > parent.clipStep) {
                jn.clipped = true;
            }
        }
        return sk;
    }

    /** The last step of a branch before it runs into the nest's wood cells or out of the grown crown's top. */
    private static int clipAgainst(AcaciaSkeleton sk, Branch br, int from, int grownLowestY, Long2IntOpenHashMap colTop) {
        int[] nc = sk.nestCell;
        int clip = br.stepsAll;
        for (int i = from; i <= br.stepsAll; i++) {
            double[] pt = bez3(br.p0, br.p1, br.p2, br.p3, (double) i / br.stepsAll);
            int bx = Math.floorDiv(round(pt[0] * 4), 4), by = Math.floorDiv(round(pt[1] * 4), 4),
                    bz = Math.floorDiv(round(pt[2] * 4), 4);
            if (bx == nc[0] && bz == nc[2] && by >= nc[1] && by <= nc[1] + 2) {
                clip = i - 1;
                break;
            }
            if (pt[1] >= grownLowestY - 0.25) {
                long ck = AcaciaTree.key(floor(pt[0]), 0, floor(pt[2]));
                double margin = sk.isUmb ? 0.10 : 0.55;
                if (!colTop.containsKey(ck) || pt[1] + 0.18 > colTop.get(ck) - margin) {
                    clip = i - 1;
                    break;
                }
            }
        }
        return clip;
    }

    /** The page's {@code addLimb}: a bough and, for a bough, its four forks and three collars. */
    private record Limbs(AcaciaSkeleton sk, Mulberry32 r) {
        void add(int primaryId, double[] origin, double az, double reach, double targetY, double rStart, double rEnd,
                int tier, boolean zigzag, double parentT, int parentIdx) {
            boolean isUmb = sk.isUmb;
            double ca = cos(az), sa = sin(az);
            double px = -sa, pz = ca;
            int tw = r.next() < 0.5 ? 1 : -1;
            double gn = (isUmb ? 0.52 : 0.72) * (tier == 0 ? 1.0 : 0.62);
            double[] p0 = origin, p1, p2, p3;
            if (zigzag && tier >= 1) {
                double z1 = (r.next() < 0.5 ? 1 : -1) * (0.45 + r.next() * 0.4);
                p1 = new double[] { origin[0] + ca * (reach * 0.36) + px * z1,
                        lerp(origin[1], targetY, 0.32) + (r.next() - 0.3) * 0.7, origin[2] + sa * (reach * 0.36) + pz * z1 };
                p2 = new double[] { origin[0] + ca * (reach * 0.70) - px * z1 * 0.9,
                        lerp(origin[1], targetY, 0.74) + (r.next() - 0.4) * 0.6,
                        origin[2] + sa * (reach * 0.70) - pz * z1 * 0.9 };
                p3 = new double[] { origin[0] + ca * reach, targetY, origin[2] + sa * reach };
            } else {
                double l1 = isUmb ? lerp(origin[1], targetY, tier == 0 ? 0.42 : 0.55) + 0.25
                        : lerp(origin[1], targetY, 0.52) + (tier == 0 ? 1.3 : 0.55);
                double l2 = isUmb ? lerp(origin[1], targetY, 0.86) - (tier == 0 ? 0.32 : 0.1)
                        : lerp(origin[1], targetY, 0.84) + 0.45;
                p1 = new double[] { origin[0] + ca * (reach * 0.34) + px * tw * gn, l1,
                        origin[2] + sa * (reach * 0.34) + pz * tw * gn };
                p2 = new double[] { origin[0] + ca * (reach * 0.70) - px * tw * gn * 0.65, l2,
                        origin[2] + sa * (reach * 0.70) - pz * tw * gn * 0.65 };
                p3 = new double[] { origin[0] + ca * reach, targetY, origin[2] + sa * reach };
            }
            double brk = 0.36 + r.next() * 0.24;
            int stepsAll = Math.max(6, ceil(hypot(p3[0] - p0[0], p3[1] - p0[1], p3[2] - p0[2]) * 10));
            int myIdx = sk.branches.size();
            sk.branches.add(new Branch(primaryId, tier, p0, p1, p2, p3, rStart, rEnd, az, brk, parentT, parentIdx, stepsAll));

            if (tier >= 1) {
                sk.leafNodes.add(new LeafNode(primaryId, p3[0], p3[1], p3[2], isUmb ? 4.5 : 4.4));
                double[] mp = bez3(p0, p1, p2, p3, 0.65);
                sk.leafNodes.add(new LeafNode(primaryId, mp[0], mp[1] + 0.5, mp[2], isUmb ? 4.0 : 3.8));
            } else {
                sk.leafNodes.add(new LeafNode(primaryId, p3[0], p3[1] + (isUmb ? 0.5 : 1.0), p3[2], isUmb ? 5.2 : 4.8));
            }

            if (tier == 0) {
                double tMid = 0.44 + r.next() * 0.12;
                int sg = r.next() < 0.5 ? 1 : -1;
                int mStep = round(tMid * stepsAll);
                double mT = (double) mStep / stepsAll;
                double[] mPt = bez3(p0, p1, p2, p3, mT);
                double mR = lerp(rStart, rEnd, mT);
                sk.junctions.add(new Junction(primaryId, mPt, mR * 0.96, 1, mT, myIdx, mStep));
                add(primaryId, mPt, az + sg * (0.52 + r.next() * 0.22), reach * (0.44 + r.next() * 0.10),
                        targetY - (isUmb ? 0.15 : 0.35), mR * 0.78, 0.13, 1, zigzag, mT, myIdx);

                double tFar = 0.68 + r.next() * 0.10;
                int fStep = round(tFar * stepsAll);
                double fT = (double) fStep / stepsAll;
                double[] fPt = bez3(p0, p1, p2, p3, fT);
                double fR = lerp(rStart, rEnd, fT);
                sk.junctions.add(new Junction(primaryId, fPt, fR * 0.96, 1, fT, myIdx, fStep));
                add(primaryId, fPt, az - sg * (0.46 + r.next() * 0.20), reach * (0.38 + r.next() * 0.10),
                        targetY - (isUmb ? 0.10 : 0.35), fR * 0.76, 0.13, 1, zigzag, fT, myIdx);

                sk.junctions.add(new Junction(primaryId, p3, rEnd * 1.00, 1, 1.0, myIdx, stepsAll));
                add(primaryId, p3, az + (0.36 + r.next() * 0.18), reach * (isUmb ? 0.32 : 0.26),
                        targetY + (isUmb ? 0.05 : 0.35), rEnd * 0.82, 0.12, 1, zigzag, 1.0, myIdx);
                add(primaryId, p3, az - (0.42 + r.next() * 0.18), reach * (isUmb ? 0.28 : 0.22),
                        targetY + (isUmb ? 0.0 : 0.20), rEnd * 0.74, 0.12, 1, zigzag, 1.0, myIdx);
            }
        }
    }
}
