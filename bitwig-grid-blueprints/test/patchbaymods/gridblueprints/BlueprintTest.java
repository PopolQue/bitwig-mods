package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.check;
import static patchbaymods.gridblueprints.TestRunner.eq;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import patchbaymods.gridblueprints.Blueprint.Cell;
import patchbaymods.gridblueprints.Blueprint.GridType;
import patchbaymods.gridblueprints.Blueprint.PreviewModule;
import patchbaymods.gridblueprints.Blueprint.Wire;

final class BlueprintTest {

    static Blueprint sample() {
        return Blueprint.create("Wobble Bass", GridType.POLY, "6.1.4", "macos", Instant.parse("2026-12-17T10:15:30Z"),
                List.of(new Cell(6, 0, "LFO"), new Cell(6, 3, "LFO")),
                List.of(new PreviewModule("LFO", 6, 0, ""), new PreviewModule("LFO", 6, 3, "Wobble")),
                List.of(new Wire(0, "OUT", 1, "RATE_IN")),
                new byte[] { 'B', 't', 'W', 'g', 0, 1, 2, (byte) 0xff });
    }

    static void testRoundTripThroughJson() {
        Blueprint b = sample().withTags(List.of("bass", "lfo")).withNotes("two LFOs, one wobbles the other");
        Blueprint back = Blueprint.fromJson(b.toJson());
        eq("Wobble Bass", back.name());
        eq(GridType.POLY, back.gridType());
        eq("6.1.4", back.bitwigVersion());
        eq("macos", back.platform());
        eq(Instant.parse("2026-12-17T10:15:30Z"), back.created());
        eq(List.of("bass", "lfo"), back.tags());
        eq("two LFOs, one wobbles the other", back.notes());
        eq(b.selection(), back.selection());
        eq(b.previewModules(), back.previewModules());
        eq(b.wires(), back.wires());
        check(java.util.Arrays.equals(b.payload(), back.payload()), "payload bytes survive base64");
        eq(List.of("LFO"), back.moduleTypes());
    }

    static void testAuthorRoundTripsAndDefaultsToEmpty() {
        eq("", BlueprintTest.sample().author());
        Blueprint b = Blueprint.fromJson(sample().withAuthor("Dave").toJson());
        eq("Dave", b.author());
    }

    static void testTagsFromTextAreTrimmedAndDeduplicated() {
        eq(List.of("bass", "lfo", "wobble"), Blueprint.tagsFromText(" bass, lfo ,,wobble, bass "));
        eq(List.of(), Blueprint.tagsFromText("  "));
        eq("bass, lfo", Blueprint.tagsToText(List.of("bass", "lfo")));
    }

    static void testUnknownFieldsSurviveARewrite() {
        String json = sample().toJson();
        Map<String, Object> raw = Json.object(Json.parse(json));
        raw.put("x_future_field", Map.of("kept", true));
        ((Map<String, Object>) raw.get("preview")).put("x_layout", "grid");
        Blueprint b = Blueprint.fromJson(Json.write(raw)).withName("Renamed");
        Map<String, Object> again = Json.object(Json.parse(b.toJson()));
        eq(Map.of("kept", true), again.get("x_future_field"));
        eq("grid", ((Map<?, ?>) again.get("preview")).get("x_layout"));
        eq("Renamed", again.get("name"));
    }

    static void testRejectsOtherFormatsAndNewerVersions() {
        List<String> bad = List.of("{}", "[]", "not json",
                "{\"format\":\"other\",\"version\":1}",
                "{\"format\":\"grid-blueprint\",\"version\":99}");
        for (String text : bad) {
            try {
                Blueprint.fromJson(text);
                throw new AssertionError("accepted: " + text);
            } catch (Blueprint.InvalidBlueprintException expected) {
                // ok
            }
        }
    }

    static void testMissingOptionalFieldsHaveDefaults() {
        Map<String, Object> raw = Json.object(Json.parse(sample().toJson()));
        raw.remove("tags");
        raw.remove("notes");
        raw.remove("preview");
        Blueprint b = Blueprint.fromJson(Json.write(raw));
        eq(List.of(), b.tags());
        eq("", b.notes());
        eq(List.of(), b.previewModules());
        eq(List.of(), b.wires());
    }

    static void testBuildMismatchIsReported() {
        check(!sample().builtFor("6.1.4", "macos").isPresent(), "same build: no warning");
        check(sample().builtFor("6.1.7", "macos").isPresent(), "other version: warning");
        check(sample().builtFor("6.1.4", "windows").isPresent(), "other platform: warning");
    }

    static void testGridTypeFromBitwigName() {
        eq(GridType.POLY, GridType.fromDeviceName("Poly Grid"));
        eq(GridType.FX, GridType.fromDeviceName("FX Grid"));
        eq(GridType.NOTE, GridType.fromDeviceName("Note Grid"));
        eq(null, GridType.fromDeviceName("Polymer"));
    }
}
