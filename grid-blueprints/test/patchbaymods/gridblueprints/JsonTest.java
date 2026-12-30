package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.check;
import static patchbaymods.gridblueprints.TestRunner.eq;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class JsonTest {

    static void testParsesScalarsObjectsAndArrays() {
        Object v = Json.parse(" {\"a\": 1, \"b\": -2.5e1, \"c\": true, \"d\": null, \"e\": [\"x\", false], \"f\": {}} ");
        Map<?, ?> m = (Map<?, ?>) v;
        eq(1L, m.get("a"));
        eq(-25.0, m.get("b"));
        eq(Boolean.TRUE, m.get("c"));
        check(m.containsKey("d") && m.get("d") == null, "null kept");
        eq(List.of("x", false), m.get("e"));
        eq(Map.of(), m.get("f"));
    }

    static void testKeepsKeyOrder() {
        Map<?, ?> m = (Map<?, ?>) Json.parse("{\"z\":1,\"a\":2,\"m\":3}");
        eq(List.of("z", "a", "m"), List.copyOf(m.keySet()));
    }

    static void testStringEscapesRoundTrip() {
        String s = "quote \" backslash \\ slash / tab \t newline \n unicode é \u0001 astral \uD834\uDD1E";
        eq(s, Json.parse(Json.write(s)));
        eq("é", Json.parse("\"\\u00e9\""));
        eq("\uD834\uDD1E", Json.parse("\"\\ud834\\udd1e\""));
    }

    static void testWriteIsStableAndReparses() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "Pad");
        m.put("n", 3L);
        m.put("x", 0.5);
        m.put("list", List.of(1L, "two", Map.of("k", true)));
        String text = Json.write(m);
        eq(m, Json.parse(text));
        eq(text, Json.write(Json.parse(text)));
    }

    static void testRejectsMalformedInput() {
        for (String bad : List.of("", "{", "{\"a\":}", "[1,]", "{\"a\" 1}", "tru", "\"unterminated", "{} x", "01", "\"\\x\"")) {
            try {
                Json.parse(bad);
                throw new AssertionError("accepted: " + bad);
            } catch (Json.JsonException expected) {
                // ok
            }
        }
    }

    static void testDeepNestingIsRefusedNotStackOverflow() {
        String deep = "[".repeat(5000) + "]".repeat(5000);
        try {
            Json.parse(deep);
            throw new AssertionError("accepted 5000 levels");
        } catch (Json.JsonException expected) {
            // ok
        }
    }
}
