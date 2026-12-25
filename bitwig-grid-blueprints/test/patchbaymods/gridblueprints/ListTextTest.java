package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.eq;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import patchbaymods.gridblueprints.Blueprint.Cell;
import patchbaymods.gridblueprints.Blueprint.GridType;

final class ListTextTest {
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final Instant NOW = Instant.parse("2026-12-17T11:30:00Z"); // 12:30 in Berlin

    private static Blueprint blueprint(String name, String... types) {
        List<Cell> cells = new java.util.ArrayList<>();
        for (int i = 0; i < types.length; i++) cells.add(new Cell(i * 3, 0, types[i]));
        return Blueprint.create(name, GridType.POLY, "6.1.4", "macos", Instant.parse("2026-12-17T10:52:46Z"), cells,
                List.of(), List.of(), new byte[] { 1 });
    }

    static void testWhenIsRelativeToToday() {
        eq("Today 11:52", ListText.when(Instant.parse("2026-12-17T10:52:00Z"), NOW, ZONE));
        eq("Yesterday 23:05", ListText.when(Instant.parse("2026-12-16T22:05:00Z"), NOW, ZONE));
        eq("3 Dec", ListText.when(Instant.parse("2026-12-03T09:00:00Z"), NOW, ZONE));
        eq("2025-11-30", ListText.when(Instant.parse("2025-11-30T09:00:00Z"), NOW, ZONE));
    }

    static void testWhenUsesTheLocalDayNotUtc() {
        // 23:30 UTC on the 16th is already the 17th in Berlin
        eq("Today 00:30", ListText.when(Instant.parse("2026-12-16T23:30:00Z"), NOW, ZONE));
    }

    static void testModulesCountsRepeatedTypesInFirstSeenOrder() {
        eq("2\u00d7 LFO, ADSR, Union", ListText.modules(blueprint("x", "LFO", "ADSR", "LFO", "Union")));
        eq("LFO", ListText.modules(blueprint("x", "LFO")));
    }

    static void testNameWithTheSaveDateHidesTheDate() {
        Blueprint b = blueprint("Blueprint 2026-12-17 11-52-46", "LFO");
        eq(true, ListText.nameShowsDate(b, ZONE));
        eq(false, ListText.nameShowsDate(blueprint("Wobble", "LFO"), ZONE));
    }

    static void testDetailsLeaveOutTheOwnAuthorAndTypeWhenFiltered() {
        Blueprint b = blueprint("Wobble", "LFO", "LFO").withCategory("Modulation").withTags(List.of("bass", "slow")).withAuthor("Dave");
        eq("Poly \u00b7 2\u00d7 LFO \u00b7 Modulation \u00b7 #bass #slow", ListText.details(b, true, "Dave"));
        eq("2\u00d7 LFO \u00b7 Modulation \u00b7 #bass #slow \u00b7 by Dave", ListText.details(b, false, "Someone"));
        eq("LFO", ListText.details(blueprint("x", "LFO"), false, ""));
    }

    static void testSuggestedNameListsTheModules() {
        eq("2\u00d7 LFO + ADSR + Union", ListText.suggestName(blueprint("x", "LFO", "ADSR", "LFO", "Union")));
        eq("LFO", ListText.suggestName(blueprint("x", "LFO")));
        eq("LFO + ADSR + 3 more", ListText.suggestName(blueprint("x", "LFO", "ADSR", "Union", "Sine", "Pitch")));
    }
}
