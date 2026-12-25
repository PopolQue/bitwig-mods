package patchbaymods.gridcontainers;

import static patchbaymods.gridcontainers.TestRunner.check;
import static patchbaymods.gridcontainers.TestRunner.eq;

import java.util.List;

import patchbaymods.gridcontainers.BoxPlacer.Cells;

/** Pure-Java tests for where a container box goes. */
public final class BoxPlacerTest {
    static void testHeightFitsTheContent() {
        eq(2, BoxPlacer.rows(0, 0, 0)); // never lower than a usual module
        eq(2, BoxPlacer.rows(6, 1, 0));
        eq(3, BoxPlacer.rows(1, 7, 0));
        eq(2, BoxPlacer.rows(1, 1, 5));
        eq(3, BoxPlacer.rows(3, 1, 8));
    }

    static void testTakesTheMembersPlaceWhenItIsFree() {
        eq(new Cells(1, -1, 3, 2), BoxPlacer.place(3, 2, List.of(new Cells(1, -1, 3, 2)),
                List.of(new Cells(-2, -1, 3, 2), new Cells(4, -1, 1, 1)))); // Union and Audio Out around the ADSR
    }

    static void testMovesAsideForVisibleModules() {
        List<Cells> visible = List.of(new Cells(6, 5, 2, 2), new Cells(0, 5, 5, 2)); // a 1x1 member squeezed between two
        Cells box = BoxPlacer.place(3, 2, List.of(new Cells(5, 5, 1, 1)), visible);
        for (Cells v : visible) check(!box.overlaps(v), box + " covers " + v);
        eq(2, Math.max(Math.abs(box.x() - 5), Math.abs(box.y() - 5))); // and stays as near as it can
    }

    static void testFreeMeansNoOverlapButTouchingIsFine() {
        List<Cells> visible = List.of(new Cells(4, 0, 2, 2));
        check(BoxPlacer.free(new Cells(1, 0, 3, 2), visible), "side by side");
        check(!BoxPlacer.free(new Cells(2, 1, 3, 2), visible), "one cell covered");
    }

    static void testMovesAGroupAsAWhole() {
        List<Cells> group = List.of(new Cells(0, 0, 3, 2), new Cells(3, 0, 1, 1));
        List<Cells> placed = BoxPlacer.place(group, List.of(new Cells(3, 0, 2, 2))); // in the way of the second one
        for (Cells c : placed) check(BoxPlacer.free(c, List.of(new Cells(3, 0, 2, 2))), c + " overlaps");
        eq(3, placed.get(1).x() - placed.get(0).x());
        eq(0, placed.get(1).y() - placed.get(0).y());
        eq(group, BoxPlacer.place(group, List.of()));
    }

    static void testFallsBackToTheMembersCorner() {
        eq(new Cells(0, 0, 3, 1), BoxPlacer.place(3, 1, List.of(new Cells(0, 0, 1, 1)), List.of(new Cells(-1000, -1000, 3000, 3000))));
    }
}
