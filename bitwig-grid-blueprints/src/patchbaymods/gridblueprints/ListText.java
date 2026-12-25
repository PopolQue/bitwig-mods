package patchbaymods.gridblueprints;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import patchbaymods.gridblueprints.Blueprint.Cell;

/** The browser list's row texts. Pure: no Bitwig classes, so it is tested directly. */
final class ListText {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);
    private static final String DOT = " \u00b7 ";

    private ListText() {}

    /** When it was saved, short: "Today 11:52", "Yesterday 23:05", "3 Dec" this year, else "2025-11-30". */
    static String when(Instant created, Instant now, ZoneId zone) {
        ZonedDateTime at = created.atZone(zone);
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate day = at.toLocalDate();
        if (day.equals(today)) return "Today " + TIME.format(at);
        if (day.equals(today.minusDays(1))) return "Yesterday " + TIME.format(at);
        if (day.getYear() == today.getYear()) return DAY_MONTH.format(at);
        return DATE.format(at);
    }

    /** True when the name already holds the save date (Bitwig-style default names), so the row needn't repeat it. */
    static boolean nameShowsDate(Blueprint b, ZoneId zone) {
        return b.name().contains(DATE.format(b.created().atZone(zone)));
    }

    /** The saved modules by type, repeats counted, in first-seen order: "2× LFO, ADSR". */
    static String modules(Blueprint b) {
        return String.join(", ", typeCounts(b));
    }

    /**
     * A name for a new blueprint from its modules: "2× LFO + ADSR + Union"; past three types, "LFO + ADSR + 3 more".
     * "Blueprint" when it has no modules.
     */
    static String suggestName(Blueprint b) {
        List<String> parts = typeCounts(b);
        if (parts.isEmpty()) return "Blueprint";
        if (parts.size() <= 3) return String.join(" + ", parts);
        return parts.get(0) + " + " + parts.get(1) + " + " + (parts.size() - 2) + " more";
    }

    private static List<String> typeCounts(Blueprint b) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Cell c : b.selection()) counts.merge(c.type(), 1, Integer::sum);
        List<String> parts = new ArrayList<>();
        counts.forEach((type, n) -> parts.add(n > 1 ? n + "\u00d7 " + type : type));
        return parts;
    }

    /**
     * The details line: Grid type (only when the list mixes types), modules, category, tags, and the author unless it
     * is the user's own name. Empty parts are left out.
     */
    static String details(Blueprint b, boolean showType, String ownAuthor) {
        List<String> parts = new ArrayList<>();
        if (showType) parts.add(b.gridType().deviceName.replace(" Grid", ""));
        String modules = modules(b);
        if (!modules.isEmpty()) parts.add(modules);
        if (!b.category().isEmpty()) parts.add(b.category());
        if (!b.tags().isEmpty()) parts.add("#" + String.join(" #", b.tags()));
        if (!b.author().isEmpty() && !b.author().equalsIgnoreCase(ownAuthor == null ? "" : ownAuthor.trim())) parts.add("by " + b.author());
        return String.join(DOT, parts);
    }
}
