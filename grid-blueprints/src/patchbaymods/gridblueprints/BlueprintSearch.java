package patchbaymods.gridblueprints;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import patchbaymods.gridblueprints.Blueprint.GridType;
import patchbaymods.gridblueprints.BlueprintLibrary.Entry;

/** Search, filter and sort for the blueprint browser (FR-5). No Bitwig dependency. */
public final class BlueprintSearch {
    public enum Sort { NAME, DATE }

    private BlueprintSearch() {}

    /**
     * The entries matching every word of {@code query} (case-insensitive, in name, author, category, tags, notes or module types),
     * of {@code type} if not null, sorted by name (A-Z) or date (newest first).
     */
    public static List<Entry> find(List<Entry> entries, String query, GridType type, Sort sort) {
        return find(entries, query, type, null, List.of(), sort);
    }

    /** As above, also only of {@code category} (if not null, ignoring case) and with every one of {@code tags}. */
    public static List<Entry> find(List<Entry> entries, String query, GridType type, String category, List<String> tags, Sort sort) {
        String[] words = query == null ? new String[0] : query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        Comparator<Entry> order = sort == Sort.DATE
                ? Comparator.comparing((Entry e) -> e.blueprint().created()).reversed()
                : Comparator.comparing((Entry e) -> e.blueprint().name(), String.CASE_INSENSITIVE_ORDER);
        return entries.stream()
                .filter(e -> type == null || e.blueprint().gridType() == type)
                .filter(e -> category == null || category.equalsIgnoreCase(e.blueprint().category()))
                .filter(e -> tags.stream().allMatch(t -> Vocabulary.contains(e.blueprint().tags(), t)))
                .filter(e -> matches(haystack(e.blueprint()), words))
                .sorted(order.thenComparing(e -> e.file().toString()))
                .toList();
    }

    /** The categories the entries use, sorted, one per spelling ignoring case. */
    public static List<String> usedCategories(List<Entry> entries) {
        return Vocabulary.merge(List.of(), entries.stream().map(e -> e.blueprint().category()).toList());
    }

    /** The tags the entries use, sorted, one per spelling ignoring case. */
    public static List<String> usedTags(List<Entry> entries) {
        return Vocabulary.merge(List.of(), entries.stream().flatMap(e -> e.blueprint().tags().stream()).toList());
    }

    private static String haystack(Blueprint b) {
        return String.join("\n", b.name(), b.author(), b.category(), String.join(" ", b.tags()), b.notes(), String.join(" ", b.moduleTypes()))
                .toLowerCase(Locale.ROOT);
    }

    private static boolean matches(String haystack, String[] words) {
        for (String w : words) if (!w.isEmpty() && !haystack.contains(w)) return false;
        return true;
    }
}
