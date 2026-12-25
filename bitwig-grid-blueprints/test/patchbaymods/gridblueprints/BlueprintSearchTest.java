package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.eq;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import patchbaymods.gridblueprints.Blueprint.Cell;
import patchbaymods.gridblueprints.Blueprint.GridType;
import patchbaymods.gridblueprints.Blueprint.PreviewModule;
import patchbaymods.gridblueprints.BlueprintLibrary.Entry;
import patchbaymods.gridblueprints.BlueprintSearch.Sort;

final class BlueprintSearchTest {

    private static Entry entry(String name, GridType type, String date, List<String> tags, String notes, String... moduleTypes) {
        List<PreviewModule> modules = new java.util.ArrayList<>();
        for (int i = 0; i < moduleTypes.length; i++) modules.add(new PreviewModule(moduleTypes[i], i, 0, ""));
        Blueprint b = Blueprint.create(name, type, "6.1.4", "macos", Instant.parse(date), List.of(new Cell(0, 0, moduleTypes[0])),
                modules, List.of(), new byte[] { 1 }).withTags(tags).withNotes(notes);
        return new Entry(Path.of("/lib/" + name + ".gridbp"), b, Instant.parse(date));
    }

    private static final List<Entry> LIB = List.of(
            entry("Wobble Bass", GridType.POLY, "2026-12-01T00:00:00Z", List.of("bass"), "", "LFO", "Sine"),
            entry("Ping Delay", GridType.FX, "2026-12-03T00:00:00Z", List.of("delay", "stereo"), "short pings", "Delay+"),
            entry("arp helper", GridType.NOTE, "2026-12-02T00:00:00Z", List.of(), "steps through a scale", "Step Mod"),
            entry("Sub Bass", GridType.POLY, "2026-12-04T00:00:00Z", List.of(), "", "Sine", "ADSR"));

    private static List<String> names(List<Entry> entries) {
        return entries.stream().map(e -> e.blueprint().name()).toList();
    }

    static void testEmptyQueryListsAllSortedByName() {
        eq(List.of("arp helper", "Ping Delay", "Sub Bass", "Wobble Bass"), names(BlueprintSearch.find(LIB, "", null, Sort.NAME)));
    }

    static void testSortByDateNewestFirst() {
        eq(List.of("Sub Bass", "Ping Delay", "arp helper", "Wobble Bass"), names(BlueprintSearch.find(LIB, "", null, Sort.DATE)));
    }

    static void testFilterByGridType() {
        eq(List.of("Sub Bass", "Wobble Bass"), names(BlueprintSearch.find(LIB, "", GridType.POLY, Sort.NAME)));
    }

    static void testSearchesNameTagsNotesAndModuleTypes() {
        eq(List.of("Sub Bass", "Wobble Bass"), names(BlueprintSearch.find(LIB, "bass", null, Sort.NAME)));
        eq(List.of("Ping Delay"), names(BlueprintSearch.find(LIB, "stereo", null, Sort.NAME)));
        eq(List.of("arp helper"), names(BlueprintSearch.find(LIB, "SCALE", null, Sort.NAME)));
        eq(List.of("Sub Bass", "Wobble Bass"), names(BlueprintSearch.find(LIB, "sine", null, Sort.NAME)));
    }

    static void testSearchesAuthor() {
        List<Entry> lib = List.of(entry("Pad", GridType.POLY, "2026-12-01T00:00:00Z", List.of(), "", "LFO"));
        Entry withAuthor = new Entry(lib.get(0).file(), lib.get(0).blueprint().withAuthor("Dave Cutler"), lib.get(0).modified());
        eq(List.of("Pad"), names(BlueprintSearch.find(List.of(withAuthor), "cutler", null, Sort.NAME)));
    }

    static void testSearchesCategory() {
        Entry e = entry("Pad", GridType.POLY, "2026-12-01T00:00:00Z", List.of(), "", "LFO");
        Entry withCategory = new Entry(e.file(), e.blueprint().withCategory("Modulation"), e.modified());
        eq(List.of("Pad"), names(BlueprintSearch.find(List.of(withCategory), "modulation", null, Sort.NAME)));
    }

    private static final List<Entry> TAGGED = List.of(
            withMeta(entry("A", GridType.POLY, "2026-12-01T00:00:00Z", List.of("bass", "mono"), "", "LFO"), "LFO"),
            withMeta(entry("B", GridType.POLY, "2026-12-02T00:00:00Z", List.of("bass"), "", "Sine"), "Oscillator"),
            withMeta(entry("C", GridType.FX, "2026-12-03T00:00:00Z", List.of("mono"), "", "Delay+"), "Effect"));

    private static Entry withMeta(Entry e, String category) {
        return new Entry(e.file(), e.blueprint().withCategory(category), e.modified());
    }

    static void testFilterByCategory() {
        eq(List.of("B"), names(BlueprintSearch.find(TAGGED, "", null, "oscillator", List.of(), Sort.NAME)));
        eq(List.of("A", "B", "C"), names(BlueprintSearch.find(TAGGED, "", null, null, List.of(), Sort.NAME)));
    }

    static void testFilterByTagsNeedsAll() {
        eq(List.of("A", "B"), names(BlueprintSearch.find(TAGGED, "", null, null, List.of("bass"), Sort.NAME)));
        eq(List.of("A"), names(BlueprintSearch.find(TAGGED, "", null, null, List.of("BASS", "mono"), Sort.NAME)));
    }

    static void testUsedVocabularyComesFromTheEntries() {
        eq(List.of("Effect", "LFO", "Oscillator"), BlueprintSearch.usedCategories(TAGGED));
        eq(List.of("bass", "mono"), BlueprintSearch.usedTags(TAGGED));
    }

    static void testAllWordsMustMatch() {
        eq(List.of("Sub Bass"), names(BlueprintSearch.find(LIB, "bass adsr", null, Sort.NAME)));
        eq(List.of(), names(BlueprintSearch.find(LIB, "bass delay", null, Sort.NAME)));
    }
}
