package patchbaymods.gridblueprints;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/** The categories and tags the save pop-up offers as boxes: defaults plus what the library already uses. No Bitwig dependency. */
final class Vocabulary {
    static final List<String> DEFAULT_CATEGORIES = merge(List.of(
            "Oscillator", "Filter", "Envelope", "LFO", "Modulation", "Sequencer", "Effect", "Mixing", "Logic", "Math",
            "Utility", "Voice", "Other"), List.of());

    static final List<String> DEFAULT_TAGS = merge(List.of(
            "bass", "lead", "pad", "pluck", "keys", "drum", "percussive", "fx", "ambient", "generative", "random",
            "rhythmic", "melodic", "mono", "poly", "stereo", "experimental"), List.of());

    private Vocabulary() {}

    /** Defaults and used values together: trimmed, blanks dropped, one per spelling ignoring case (first wins), sorted. */
    static List<String> merge(List<String> defaults, List<String> used) {
        TreeMap<String, String> byKey = new TreeMap<>();
        for (List<String> source : List.of(defaults, used)) {
            for (String v : source) {
                if (v == null || v.isBlank()) continue;
                String value = v.strip();
                byKey.putIfAbsent(value.toLowerCase(Locale.ROOT), value);
            }
        }
        return List.copyOf(byKey.values());
    }

    /** The list with {@code value} added, or removed if present (ignoring case). Blank values change nothing. */
    static List<String> toggle(List<String> selected, String value) {
        if (value == null || value.isBlank()) return List.copyOf(selected);
        String v = value.strip();
        List<String> out = new ArrayList<>();
        boolean removed = false;
        for (String s : selected) {
            if (s.equalsIgnoreCase(v)) removed = true;
            else out.add(s);
        }
        if (!removed) out.add(v);
        return List.copyOf(out);
    }

    static boolean contains(List<String> values, String value) {
        for (String s : values) if (s.equalsIgnoreCase(value)) return true;
        return false;
    }
}
