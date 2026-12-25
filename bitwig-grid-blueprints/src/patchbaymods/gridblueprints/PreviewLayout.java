package patchbaymods.gridblueprints;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

import patchbaymods.gridblueprints.Blueprint.PreviewModule;
import patchbaymods.gridblueprints.Blueprint.Wire;

/**
 * Lays out a blueprint's modules for the panel's small preview: one row per grid height (top to bottom), modules
 * left to right, with an empty cell for each module-wide gap. No Bitwig dependency.
 */
final class PreviewLayout {
    /** An empty cell in a row. */
    static final int GAP = -1;
    /** The last cell of a row that had more modules than fit. */
    static final int MORE = -2;
    /** Grid units one module is wide in Bitwig's Grid. */
    static final int MODULE_WIDTH = 3;
    private static final int LABEL_MAX = 14;

    private PreviewLayout() {}

    /** Rows of cells: a module's index in {@code modules}, {@link #GAP}, or {@link #MORE}; at most {@code maxCells} per row. */
    static List<List<Integer>> rows(List<PreviewModule> modules, int maxCells) {
        if (modules.isEmpty()) return List.of();
        int minX = Integer.MAX_VALUE;
        TreeMap<Integer, List<Integer>> byY = new TreeMap<>();
        for (int i = 0; i < modules.size(); i++) {
            minX = Math.min(minX, modules.get(i).x());
            byY.computeIfAbsent(modules.get(i).y(), y -> new ArrayList<>()).add(i);
        }
        List<List<Integer>> rows = new ArrayList<>();
        for (List<Integer> indices : byY.values()) {
            indices.sort((a, b) -> Integer.compare(modules.get(a).x(), modules.get(b).x()));
            List<Integer> cells = new ArrayList<>();
            int cursor = minX;
            for (int i : indices) {
                int gaps = Math.max(0, (modules.get(i).x() - cursor) / MODULE_WIDTH);
                for (int g = 0; g < gaps; g++) cells.add(GAP);
                cells.add(i);
                cursor = Math.max(cursor, modules.get(i).x() + MODULE_WIDTH);
            }
            if (cells.size() > maxCells) {
                cells = new ArrayList<>(cells.subList(0, Math.max(0, maxCells - 1)));
                cells.add(MORE);
            }
            rows.add(List.copyOf(cells));
        }
        return rows;
    }

    /** A module's short label: its own name if it has one, else its type; long ones cut with an ellipsis. */
    static String label(PreviewModule m) {
        String s = m.title().isBlank() ? m.type() : m.title().strip();
        return s.length() <= LABEL_MAX ? s : s.substring(0, LABEL_MAX - 1) + "\u2026";
    }

    /** "From.PORT → To.PORT" for each wire between listed modules. */
    static List<String> wireLabels(List<PreviewModule> modules, List<Wire> wires) {
        List<String> out = new ArrayList<>();
        for (Wire w : wires) {
            if (w.from() < 0 || w.from() >= modules.size() || w.to() < 0 || w.to() >= modules.size()) continue;
            out.add(label(modules.get(w.from())) + "." + w.fromPort() + " \u2192 " + label(modules.get(w.to())) + "." + w.toPort());
        }
        return out;
    }
}
