package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.check;
import static patchbaymods.gridblueprints.TestRunner.eq;

import java.util.List;

import patchbaymods.gridblueprints.Blueprint.PreviewModule;
import patchbaymods.gridblueprints.Blueprint.Wire;

final class PreviewLayoutTest {

    private static PreviewModule m(String type, int x, int y) {
        return new PreviewModule(type, x, y, "");
    }

    static void testRowsByHeightThenLeftToRightWithGaps() {
        // Union (-2,-1) ADSR (1,-1) Out (4,-1) in one row; LFO (6,0) below; LFO (6,3) further below
        List<PreviewModule> ms = List.of(m("ADSR", 1, -1), m("Union", -2, -1), m("LFO", 6, 3), m("Audio Out", 4, -1), m("LFO", 6, 0));
        List<List<Integer>> rows = PreviewLayout.rows(ms, 8);
        // cells: module index, or -1 for an empty cell (a gap of one module width, 3 grid units)
        eq(List.of(List.of(1, 0, 3), List.of(-1, -1, 4), List.of(-1, -1, 2)), rows); // 8 units right of Union: 2 empty cells
    }

    static void testLongRowsAreCutWithAnEllipsisCell() {
        List<PreviewModule> ms = List.of(m("A", 0, 0), m("B", 3, 0), m("C", 6, 0), m("D", 9, 0));
        eq(List.of(List.of(0, 1, PreviewLayout.MORE)), PreviewLayout.rows(ms, 3));
    }

    static void testEmptyPreview() {
        eq(List.of(), PreviewLayout.rows(List.of(), 6));
    }

    static void testWireLabels() {
        List<PreviewModule> ms = List.of(m("LFO", 6, 0), new PreviewModule("LFO", 6, 3, "Wobble"));
        eq(List.of("LFO.OUT \u2192 Wobble.RATE_IN"), PreviewLayout.wireLabels(ms, List.of(new Wire(0, "OUT", 1, "RATE_IN"))));
        check(PreviewLayout.wireLabels(ms, List.of(new Wire(0, "OUT", 7, "X"))).isEmpty(), "a wire to a missing module is skipped");
    }

    static void testShortLabels() {
        eq("Union", PreviewLayout.label(m("Union", 0, 0)));
        eq("Wobble", PreviewLayout.label(new PreviewModule("LFO", 0, 0, "Wobble")));
        eq("Sallen-Key Fi\u2026", PreviewLayout.label(m("Sallen-Key Filter Bank", 0, 0)));
    }
}
