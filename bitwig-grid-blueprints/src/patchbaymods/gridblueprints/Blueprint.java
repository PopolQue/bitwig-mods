package patchbaymods.gridblueprints;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One blueprint: the JSON envelope of a {@code .gridbp} file (docs/TDD.md, D1 as revised, D3, D6).
 *
 * <p>The payload is a native Bitwig preset of the whole Grid device, base64-encoded; {@code selection} names the
 * modules the user selected by grid cell and type (module UUIDs change when a preset loads). {@code preview}
 * is captured from the live graph at save time. Immutable; every field not known here survives a rewrite
 * (NFR-6). No Bitwig dependency.
 */
public final class Blueprint {
    public static final String FORMAT = "grid-blueprint";
    public static final int VERSION = 1;

    /** The Grid devices a blueprint can come from (FR-4). */
    public enum GridType {
        POLY("Poly Grid"), FX("FX Grid"), NOTE("Note Grid");

        public final String deviceName;

        GridType(String deviceName) {
            this.deviceName = deviceName;
        }

        /** The type for one of Bitwig's Grid device names, or null for any other device. */
        public static GridType fromDeviceName(String name) {
            for (GridType t : values()) if (t.deviceName.equals(name)) return t;
            return null;
        }
    }

    /** A selected module: its grid cell and its module type (e.g. "LFO"). */
    public record Cell(int x, int y, String type) {}

    /** A module as the preview draws it. */
    public record PreviewModule(String type, int x, int y, String title) {}

    /** A wire between two preview modules, by index into {@link #previewModules()}. */
    public record Wire(int from, String fromPort, int to, String toPort) {}

    /** Thrown when a file isn't a blueprint this version can read. */
    public static final class InvalidBlueprintException extends RuntimeException {
        InvalidBlueprintException(String message) {
            super(message);
        }
    }

    private final Map<String, Object> raw; // the whole envelope, unknown fields included; never mutated after build

    private Blueprint(Map<String, Object> raw) {
        this.raw = raw;
    }

    public static Blueprint create(String name, GridType gridType, String bitwigVersion, String platform, Instant created,
            List<Cell> selection, List<PreviewModule> modules, List<Wire> wires, byte[] payload) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("format", FORMAT);
        m.put("version", (long) VERSION);
        m.put("name", name);
        m.put("grid_type", gridType.name());
        m.put("bitwig_version", bitwigVersion);
        m.put("platform", platform);
        m.put("created", created.toString());
        m.put("tags", List.of());
        m.put("notes", "");
        m.put("selection", selection.stream().map(c -> cellJson(c)).toList());
        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("modules", modules.stream().map(p -> moduleJson(p)).toList());
        preview.put("wires", wires.stream().map(w -> wireJson(w)).toList());
        m.put("preview", preview);
        m.put("payload", Base64.getEncoder().encodeToString(payload));
        return new Blueprint(m);
    }

    public static Blueprint fromJson(String text) {
        Map<String, Object> m;
        try {
            m = Json.object(Json.parse(text));
        } catch (Json.JsonException e) {
            throw new InvalidBlueprintException("not a blueprint: " + e.getMessage());
        }
        if (!FORMAT.equals(m.get("format"))) throw new InvalidBlueprintException("not a blueprint (format " + m.get("format") + ")");
        if (!(m.get("version") instanceof Long v) || v < 1) throw new InvalidBlueprintException("blueprint version missing");
        if (v > VERSION) throw new InvalidBlueprintException("blueprint version " + v + " is newer than this mod (" + VERSION + ")");
        Blueprint b = new Blueprint(m);
        b.name();
        b.gridType();
        b.created();
        b.selection();
        b.payload(); // fail now, not when the user copies it
        return b;
    }

    public String toJson() {
        return Json.write(raw);
    }

    // --- fields --------------------------------------------------------------------------------

    public String name() {
        return requireString("name");
    }

    public GridType gridType() {
        try {
            return GridType.valueOf(requireString("grid_type"));
        } catch (IllegalArgumentException e) {
            throw new InvalidBlueprintException("unknown grid type " + raw.get("grid_type"));
        }
    }

    public String bitwigVersion() {
        return optString("bitwig_version");
    }

    public String platform() {
        return optString("platform");
    }

    public Instant created() {
        try {
            return Instant.parse(requireString("created"));
        } catch (DateTimeParseException e) {
            throw new InvalidBlueprintException("bad date " + raw.get("created"));
        }
    }

    public List<String> tags() {
        List<String> out = new ArrayList<>();
        for (Object o : list(raw.get("tags"))) if (o instanceof String s) out.add(s);
        return out;
    }

    public String notes() {
        return optString("notes");
    }

    /** Its category (one of the pop-up's boxes, or the user's own); empty when not given. */
    public String category() {
        return optString("category");
    }

    /** Who made it; empty when not given. */
    public String author() {
        return optString("author");
    }

    /** Tags from comma-separated text: trimmed, empty ones dropped, duplicates removed, order kept. */
    public static List<String> tagsFromText(String text) {
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        for (String t : (text == null ? "" : text).split(",")) if (!t.isBlank()) tags.add(t.strip());
        return List.copyOf(tags);
    }

    /** Tags as the comma-separated text the edit form shows. */
    public static String tagsToText(List<String> tags) {
        return String.join(", ", tags);
    }

    public List<Cell> selection() {
        List<Cell> out = new ArrayList<>();
        for (Object o : list(raw.get("selection"))) {
            Map<String, Object> c = map(o);
            out.add(new Cell(integer(c, "x"), integer(c, "y"), str(c, "type")));
        }
        if (out.isEmpty()) throw new InvalidBlueprintException("blueprint selects no modules");
        return out;
    }

    public List<PreviewModule> previewModules() {
        List<PreviewModule> out = new ArrayList<>();
        for (Object o : list(map(raw.getOrDefault("preview", Map.of())).get("modules"))) {
            Map<String, Object> p = map(o);
            out.add(new PreviewModule(str(p, "type"), integer(p, "x"), integer(p, "y"), str(p, "title")));
        }
        return out;
    }

    public List<Wire> wires() {
        List<Wire> out = new ArrayList<>();
        for (Object o : list(map(raw.getOrDefault("preview", Map.of())).get("wires"))) {
            Map<String, Object> w = map(o);
            out.add(new Wire(integer(w, "from"), str(w, "from_port"), integer(w, "to"), str(w, "to_port")));
        }
        return out;
    }

    /** The native preset bytes. */
    public byte[] payload() {
        try {
            return Base64.getDecoder().decode(requireString("payload"));
        } catch (IllegalArgumentException e) {
            throw new InvalidBlueprintException("payload is not base64");
        }
    }

    /** The distinct module types in the blueprint (selection, then preview), in first-seen order (search, details). */
    public List<String> moduleTypes() {
        LinkedHashSet<String> types = new LinkedHashSet<>();
        for (Cell c : selection()) types.add(c.type());
        for (PreviewModule p : previewModules()) types.add(p.type());
        return List.copyOf(types);
    }

    /** A warning when this blueprint was written by another Bitwig build than the running one, else empty. */
    public Optional<String> builtFor(String runningVersion, String runningPlatform) {
        if (bitwigVersion().equals(runningVersion) && platform().equals(runningPlatform)) return Optional.empty();
        return Optional.of("Saved with Bitwig " + bitwigVersion() + " (" + platform() + "); this is " + runningVersion
                + " (" + runningPlatform + "). It may not paste.");
    }

    // --- edits (FR-8): each returns a new blueprint, unknown fields kept ------------------------

    public Blueprint withName(String name) {
        return with("name", name);
    }

    public Blueprint withTags(List<String> tags) {
        return with("tags", List.copyOf(tags));
    }

    public Blueprint withCategory(String category) {
        return with("category", category);
    }

    public Blueprint withAuthor(String author) {
        return with("author", author);
    }

    public Blueprint withNotes(String notes) {
        return with("notes", notes);
    }

    private Blueprint with(String key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>(raw);
        m.put(key, value);
        return new Blueprint(m);
    }

    // --- helpers -------------------------------------------------------------------------------

    private static Map<String, Object> cellJson(Cell c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", (long) c.x());
        m.put("y", (long) c.y());
        m.put("type", c.type());
        return m;
    }

    private static Map<String, Object> moduleJson(PreviewModule p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", p.type());
        m.put("x", (long) p.x());
        m.put("y", (long) p.y());
        m.put("title", p.title());
        return m;
    }

    private static Map<String, Object> wireJson(Wire w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", (long) w.from());
        m.put("from_port", w.fromPort());
        m.put("to", (long) w.to());
        m.put("to_port", w.toPort());
        return m;
    }

    private String requireString(String key) {
        if (raw.get(key) instanceof String s) return s;
        throw new InvalidBlueprintException("missing " + key);
    }

    private String optString(String key) {
        return raw.get(key) instanceof String s ? s : "";
    }

    private static List<?> list(Object o) {
        return o instanceof List<?> l ? l : List.of();
    }

    private static Map<String, Object> map(Object o) {
        if (o instanceof Map<?, ?>) return Json.object(o);
        throw new InvalidBlueprintException("expected an object");
    }

    private static int integer(Map<String, Object> m, String key) {
        if (m.get(key) instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return (int) (long) l;
        throw new InvalidBlueprintException("missing number " + key);
    }

    private static String str(Map<String, Object> m, String key) {
        return m.get(key) instanceof String s ? s : "";
    }
}
