package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * A limb block's cubes and the faces it draws (the acacias remake, step 4): the page's rule, faces two cubes share left
 * out (within the block and across into a neighbour), the rest merged into rectangles of one tile.
 */
class LimbCubesTest {
    private static final int[] OPEN = new int[6];

    @Test
    void oneCubeDrawsSixFaces() {
        LimbCubes c = new LimbCubes.Builder().put(1, 2, 3, AcaciaTiles.UMB_BARK0).build();
        assertEquals(6, c.faces(OPEN).size());
        assertEquals(1, c.count());
    }

    @Test
    void aRowMergesIntoOneFaceASideAndHidesWhatItShares() {
        LimbCubes.Builder b = new LimbCubes.Builder();
        for (int x = 0; x < 4; x++) {
            b.put(x, 0, 0, AcaciaTiles.UMB_BARK0);
        }
        List<LimbCubes.Face> faces = b.build().faces(OPEN);
        // Four long sides merged, two ends: six faces, as for one cube.
        assertEquals(6, faces.size(), faces.toString());
    }

    @Test
    void twoTilesDoNotMerge() {
        LimbCubes c = new LimbCubes.Builder().put(0, 0, 0, AcaciaTiles.UMB_BARK0).put(1, 0, 0, AcaciaTiles.UMB_BARK1).build();
        // Each cube: its end and four sides unmerged (two tiles); the faces they share hidden.
        assertEquals(10, c.faces(OPEN).size());
        assertEquals(2, c.tiles().length);
    }

    @Test
    void aNeighboursCubesHideTheFacesTheyTouch() {
        LimbCubes c = new LimbCubes.Builder().put(3, 1, 2, AcaciaTiles.UMB_BARK0).build();
        LimbCubes east = new LimbCubes.Builder().put(0, 1, 2, AcaciaTiles.UMB_BARK0).build();
        int[] covered = new int[6];
        covered[0] = east.sidePattern(1);
        assertEquals(5, c.faces(covered).size());
        // A neighbour's cube one row off hides nothing.
        LimbCubes off = new LimbCubes.Builder().put(0, 2, 2, AcaciaTiles.UMB_BARK0).build();
        covered[0] = off.sidePattern(1);
        assertEquals(6, c.faces(covered).size());
        // A whole solid block hides the side.
        covered[0] = 0xFFFF;
        assertEquals(5, c.faces(covered).size());
    }

    @Test
    void aFullBlockWalledInDrawsNothing() {
        LimbCubes.Builder b = new LimbCubes.Builder();
        for (int i = 0; i < 64; i++) {
            b.put(i & 3, i >> 4, (i >> 2) & 3, AcaciaTiles.CAM_BARK0);
        }
        LimbCubes c = b.build();
        assertEquals(-1L, c.all());
        int[] all = { 0xFFFF, 0xFFFF, 0xFFFF, 0xFFFF, 0xFFFF, 0xFFFF };
        assertTrue(c.faces(all).isEmpty());
        assertEquals(6, c.faces(OPEN).size());
        for (int d = 0; d < 6; d++) {
            assertEquals(0xFFFF, c.sidePattern(d));
        }
    }

    @Test
    void savedAndLoadedTheSame() {
        LimbCubes c = new LimbCubes.Builder().put(0, 0, 0, 1).put(3, 3, 3, 4).put(2, 1, 0, 1).build();
        assertEquals(c, LimbCubes.load(c.save()));
        assertEquals(4, c.tileAt(LimbCubes.bit(3, 3, 3)));
        assertEquals(-1, c.tileAt(LimbCubes.bit(1, 1, 1)));
    }
}
