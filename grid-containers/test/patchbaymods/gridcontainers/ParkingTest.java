package patchbaymods.gridcontainers;

import static patchbaymods.gridcontainers.TestRunner.check;
import static patchbaymods.gridcontainers.TestRunner.eq;

import java.util.ArrayList;
import java.util.List;

import patchbaymods.gridcontainers.BoxPlacer.Cells;

/** Pure-Java tests for where a container's modules are parked. */
public final class ParkingTest {
    static void testTheFirstBlockGoesToTheBandsTopLeft() {
        eq(new Cells(Parking.LEFT, Parking.TOP, 10, 4), Parking.spot(10, 4, 20, List.of()));
    }

    static void testTheBandStaysBelowATallPatch() {
        eq(400 + Membership.NEAR, Parking.spot(10, 4, 400, List.of()).y());
    }

    static void testBlocksGoSideBySide() {
        List<Cells> taken = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Cells c = Parking.spot(30, 8, 20, taken);
            eq(Parking.TOP, c.y()); // all in the first row of the band
            for (Cells t : taken) check(c.x() >= t.x() + t.columns() + Parking.GAP, c + " too close to " + t);
            taken.add(c);
        }
    }

    static void testAFullRowStartsTheNextOneBelow() {
        List<Cells> taken = new ArrayList<>();
        int width = Parking.RIGHT - Parking.LEFT;
        taken.add(Parking.spot(width, 10, 20, taken)); // fills the first row
        Cells next = Parking.spot(10, 4, 20, taken);
        eq(Parking.TOP + 10 + Parking.GAP, next.y());
        eq(Parking.LEFT, next.x());
    }

    static void testManyContainersStayWhereBitwigDrawsThem() {
        List<Cells> taken = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            Cells c = Parking.spot(20, 6, 20, taken);
            check(c.x() >= Parking.LEFT && c.x() + c.columns() <= Parking.RIGHT && c.y() + c.rows() <= Parking.BOTTOM, "block " + i + " at " + c);
            taken.add(c);
        }
    }

    static void testWhenTheBandIsFullItGoesBelowEverything() {
        Cells full = new Cells(Parking.LEFT, Parking.TOP, Parking.RIGHT - Parking.LEFT, Parking.BOTTOM - Parking.TOP);
        Cells c = Parking.spot(10, 4, 20, List.of(full));
        eq(full.y() + full.rows() + Parking.GAP, c.y());
    }

    static void testBoundsHoldsEveryBlock() {
        eq(new Cells(-2, -1, 9, 4), Parking.bounds(List.of(new Cells(-2, -1, 3, 2), new Cells(4, 1, 3, 2))));
    }
}
