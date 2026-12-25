package patchbaymods.gridblueprints;

import java.util.ArrayList;
import java.util.List;

import bitwig.obf.dAa; // a push button (hbP: with a label; Hnt: its click)
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dnF; // padding around one widget
import bitwig.obf.dqT; // Bitwig's SVG icon widget
import bitwig.obf.duY; // a one-line text label
import bitwig.obf.dve; // a widget
import bitwig.obf.dzZ; // button content style that changes nothing

/** Clickable boxes in rows, as the save pop-up and the browser's filters and preview show them. UI thread. */
final class Boxes {
    private Boxes() {}

    /** A clickable box: shows a check mark while on. {@code onClick} null makes a plain box (a preview cell). */
    static dve box(String label, boolean on, Runnable onClick) {
        dAa button = dAa.hbP(on ? "\u2713 " + label : label); // a push button with this label
        if (onClick != null) {
            button.Hnt(() -> { // its click
                try {
                    onClick.run();
                } catch (Throwable t) { // never let a failure reach Bitwig's event thread
                    BlueprintsActions.MOD.log("click failed", t);
                }
            });
        }
        return button;
    }

    /** An empty cell as wide as a box (an empty label alone has no width). */
    static dve spacer() {
        return dnF.cfM(duY.MIO(""), 38, 38, 0, 0); // padding around an empty label
    }

    /** One of Bitwig's SVG icons, by its path under Bitwig's icon folder. */
    static dve icon(String path) {
        return dqT.cfM(path);
    }

    /** A button around our own content, with no text or icon styling of its own. */
    static dve custom(dve content, String tooltip, Runnable onClick) {
        dAa button = dAa.MRY(content, dzZ.cfM()); // a push button around custom content
        button.tp2(tooltip); // its tooltip
        if (onClick != null) {
            button.Hnt(() -> { // its click
                try {
                    onClick.run();
                } catch (Throwable t) { // never let a failure reach Bitwig's event thread
                    BlueprintsActions.MOD.log("click failed", t);
                }
            });
        }
        return button;
    }

    /** Replaces the group's rows with the cells, {@code perRow} to a row; a short last row is filled with spacers. */
    static void fill(dWb group, List<dve> cells, int perRow) {
        clear(group);
        for (int i = 0; i < cells.size(); i += perRow) {
            List<dve> row = new ArrayList<>(cells.subList(i, Math.min(cells.size(), i + perRow)));
            while (row.size() < perRow) row.add(spacer());
            group.HL(dWb.cfM(3, row.toArray(new dve[0]))); // a row with Bitwig's button spacing
        }
    }

    static void clear(dWb group) {
        while (!group.jl_().isEmpty()) group.MJ((dve) group.jl_().get(0)); // jl_: the children; MJ: take one out
    }

    /** A push button that runs {@code onClick}. */
    static dve button(String label, Runnable onClick) {
        return box(label, false, onClick);
    }
}
