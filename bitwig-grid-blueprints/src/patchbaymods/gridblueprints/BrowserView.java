package patchbaymods.gridblueprints;

import bitwig.obf.TIq; // a Grid graph, as Bitwig's Grid widgets take it

import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.ejt; // a text style (duY.Hnt sets it)
import bitwig.obf.dnF; // padding around one widget
import bitwig.obf.duw; // a text label's truncation mode
import bitwig.obf.duY; // a one-line text label
import bitwig.obf.dve; // a widget
import bitwig.obf.ecz; // Bitwig's search field

import patchbaymods.gridblueprints.Blueprint.GridType;
import patchbaymods.gridblueprints.Blueprint.PreviewModule;
import patchbaymods.gridblueprints.BlueprintLibrary.Entry;
import patchbaymods.gridblueprints.BlueprintSearch.Sort;

/**
 * The Blueprints panel (Framework: Panels), laid out like Bitwig's preset browser: search, Grid type and sort,
 * category and tag filters (boxes from what the library uses), the matching blueprints as compact icon rows filling
 * the middle, and the selected blueprint's preview pinned to the bottom as a player strip (its modules laid out as
 * in the Grid, its wires and details, with Copy, Edit and Delete). Clicking a blueprint selects it; Copy puts it on
 * the clipboard (D4). Built with Bitwig's own widgets; runs on Bitwig's UI thread.
 */
final class BrowserView {
    static final int SHOWN = 500; // the list scrolls; this only bounds the work for a huge library
    private static final int FILTER_BOXES_PER_ROW = 3;
    private static final int PREVIEW_CELLS = 4;
    private static final int PREVIEW_GRID_ROWS = 2;
    private static final int PREVIEW_WIRE_LINES = 2;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final List<WeakReference<BrowserView>> LIVE = new CopyOnWriteArrayList<>();

    private final dWb column = new FillColumn(4); // the panel's content, top to bottom, as tall as the panel
    private final TextModel query = new TextModel(this::render);
    private final dve searchField = ecz.cfM(query); // Bitwig's search field, editing our query
    private GridType filter; // null: all types
    private String category; // null: all categories
    private List<String> tags = List.of(); // a blueprint must have all of them
    private Sort sort = Sort.DATE;
    private Path selected; // the blueprint shown in the preview
    private Path confirmDelete; // the blueprint whose Delete was clicked once

    static Object create() {
        BrowserView v = new BrowserView();
        LIVE.add(new WeakReference<>(v));
        return v.widget();
    }

    /** Re-reads the library in every open panel (after a save, edit or delete). */
    static void refreshAll() {
        for (BrowserView v : live()) v.render();
    }

    /** Selects a blueprint in every open panel (a freshly saved one). */
    static void selectAll(Path file) {
        for (BrowserView v : live()) {
            v.selected = file;
            v.render();
        }
    }

    private static List<BrowserView> live() {
        List<BrowserView> out = new ArrayList<>();
        for (WeakReference<BrowserView> ref : LIVE) {
            BrowserView v = ref.get();
            if (v == null) LIVE.remove(ref);
            else out.add(v);
        }
        return out;
    }

    private BrowserView() {
        render();
    }

    private dve widget() {
        return dnF.cfM(column, 6, 6, 6, 6); // the content with a margin
    }

    private void render() {
        try {
            Boxes.clear(column);
            BlueprintLibrary library = BlueprintsActions.library();
            List<Entry> all = library.scan();
            column.cfM(searchField, 0f); // fixed height at the top
            column.cfM(typeAndSort(), 0f);
            filters(all);
            List<Entry> found = BlueprintSearch.find(all, query.text(), filter, category, tags, sort);
            Entry chosen = all.stream().filter(e -> e.file().equals(selected)).findFirst().orElse(null);
            dWb results = dWb.UNj(2); // the result rows
            for (Entry e : found.subList(0, Math.min(SHOWN, found.size()))) results.cfM(row(e), 0f);
            column.cfM(new FillScroll(results), 1f); // a scrolling list that takes all the room left over
            String count = found.isEmpty() ? (all.isEmpty() ? "No blueprints yet. Right-click selected Grid modules: Save Selection as Blueprint."
                    : "No blueprint matches.") : found.size() > SHOWN ? "Showing " + SHOWN + " of " + found.size() + ". Refine the search."
                    : found.size() + " blueprint" + (found.size() == 1 ? "" : "s") + (found.size() < all.size() ? " of " + all.size() : "");
            column.cfM(duY.MIO(count), 0f);
            if (!library.problems().isEmpty()) column.cfM(duY.MIO(library.problems().size() + " file(s) could not be read; see the log"), 0f);
            if (chosen != null) column.cfM(preview(chosen), 0f); // the preview player strip, at the bottom of the panel
            BlueprintsActions.MOD.log("panel: query=\"" + query.text() + "\" type=" + filter + " category=" + category + " tags=" + tags
                    + " sort=" + sort + " shown=" + Math.min(SHOWN, found.size()) + " of " + found.size() + " (library " + all.size() + ")"
                    + (chosen == null ? "" : " preview=" + chosen.blueprint().name()));
        } catch (Throwable t) {
            BlueprintsActions.MOD.log("blueprints panel failed to render", t);
        }
    }

    // --- filters -------------------------------------------------------------------------------

    private dve typeAndSort() {
        List<dve> buttons = new ArrayList<>();
        buttons.add(Boxes.box("All", filter == null, () -> { filter = null; render(); }));
        for (GridType t : GridType.values()) {
            buttons.add(Boxes.box(t.deviceName.replace(" Grid", ""), filter == t, () -> { filter = filter == t ? null : t; render(); }));
        }
        buttons.add(Boxes.button(sort == Sort.DATE ? "Newest" : "A-Z", () -> { sort = sort == Sort.DATE ? Sort.NAME : Sort.DATE; render(); }));
        return dWb.cfM(3, buttons.toArray(new dve[0])); // a row with Bitwig's button spacing
    }

    private void filters(List<Entry> all) {
        List<String> categories = BlueprintSearch.usedCategories(all);
        if (!categories.isEmpty()) {
            column.cfM(duY.MIO("Category"), 0f);
            List<dve> boxes = new ArrayList<>();
            boxes.add(Boxes.box("All", category == null, () -> { category = null; render(); }));
            for (String c : categories) {
                boolean on = c.equalsIgnoreCase(category);
                boxes.add(Boxes.box(c, on, () -> { category = on ? null : c; render(); }));
            }
            dWb group = dWb.UNj(3); // the rows of boxes
            Boxes.fill(group, boxes, FILTER_BOXES_PER_ROW);
            column.cfM(group, 0f);
        }
        List<String> used = BlueprintSearch.usedTags(all);
        if (!used.isEmpty()) {
            column.cfM(duY.MIO(tags.isEmpty() ? "Tags" : "Tags (all of: " + String.join(", ", tags) + ")"), 0f);
            List<dve> boxes = new ArrayList<>();
            for (String t : used) {
                boxes.add(Boxes.box(t, Vocabulary.contains(tags, t), () -> { tags = Vocabulary.toggle(tags, t); render(); }));
            }
            dWb group = dWb.UNj(3); // the rows of boxes
            Boxes.fill(group, boxes, FILTER_BOXES_PER_ROW);
            column.cfM(group, 0f);
        }
    }

    // --- preview player -------------------------------------------------------------------------

    /**
     * The selected blueprint as a bottom player strip: icon, name, details and actions in the top row; under them the
     * Grid overview at the device panel's size (it never shares a row with text, so the column can't clip it) and
     * the wire count.
     */
    private dve preview(Entry e) {
        Blueprint b = e.blueprint();
        dWb strip = dWb.UNj(4); // top row, then the overview row
        dWb top = dWb.IwV(6); // one horizontal row: icon, name, actions (always in the same place)
        top.cfM(Boxes.icon("device/grid.svg"), 0f); // the icon keeps its own size
        top.cfM(duY.cfM(b.name(), duw.FzB, 30), 0f); // the name, cut with an ellipsis
        top.cfM(new FillColumn(0), 1f); // an empty stretch: the actions sit at the right edge
        dve[] edit = new dve[1];
        edit[0] = Boxes.button("Edit", () -> edit(e, edit[0])); // the pop-up opens over this button
        boolean confirming = e.file().equals(confirmDelete);
        dve delete = Boxes.button(confirming ? "Confirm?" : "Delete", () -> {
            if (confirming) delete(e);
            else { confirmDelete = e.file(); render(); }
        });
        top.cfM(dWb.cfM(3, new dve[] { Boxes.button("Copy", () -> BlueprintsActions.copy(b)), edit[0], delete }), 0f); // the actions
        strip.cfM(top, 0f);
        strip.cfM(duY.cfM(rowDetail(b), duw.FzB, 60), 0f); // details, modules and notes under it
        if (!b.moduleTypes().isEmpty()) strip.cfM(duY.cfM(String.join(", ", b.moduleTypes()), duw.FzB, 60), 0f);
        if (!b.notes().isEmpty()) strip.cfM(duY.cfM(b.notes(), duw.FzB, 60), 0f);

        dWb grid = dWb.IwV(6); // the overview and the wire count, side by side
        dve overview = overview(e);
        if (overview != null) {
            grid.cfM(overview, 0f); // the real Grid at the device panel's size
        } else {
            int hold = (int) ((PreviewGrid.HEIGHT - 16) / 2);
            grid.cfM(dnF.cfM(duY.MIO(""), 1, 1, hold, hold), 0f); // holds the overview's height while it loads
            grid.cfM(moduleGrid(e), 0f); // a rough layout meanwhile
        }
        int wires = PreviewLayout.wireLabels(b.previewModules(), b.wires()).size();
        grid.cfM(duY.MIO(wires + " wire" + (wires == 1 ? "" : "s")), 1f);
        strip.cfM(grid, 0f);
        return dnF.cfM(strip, 6, 4, 6, 4); // the player strip's padding
    }

    /** The blueprint's modules as a small grid (up to two rows), with the first wires listed under it. */
    private static dve moduleGrid(Entry e) {
        Blueprint b = e.blueprint();
        List<PreviewModule> modules = b.previewModules();
        dWb grid = dWb.UNj(2); // module rows, then wire lines
        int rows = 0;
        for (List<Integer> cells : PreviewLayout.rows(modules, PREVIEW_CELLS)) {
            if (rows++ == PREVIEW_GRID_ROWS) { grid.cfM(duY.MIO("\u2026"), 0f); break; } // more rows below
            List<dve> row = new ArrayList<>();
            for (int cell : cells) {
                if (cell == PreviewLayout.GAP) row.add(Boxes.spacer());
                else if (cell == PreviewLayout.MORE) row.add(duY.MIO("\u2026"));
                else row.add(Boxes.box(PreviewLayout.label(modules.get(cell)), false, null)); // a module, as a plain box
            }
            while (row.size() < PREVIEW_CELLS) row.add(Boxes.spacer()); // fixed cell width: modules keep their place
            grid.cfM(dWb.cfM(3, row.toArray(new dve[0])), 0f); // one grid row of the blueprint
        }
        List<String> wires = PreviewLayout.wireLabels(modules, b.wires());
        for (String w : wires.subList(0, Math.min(PREVIEW_WIRE_LINES, wires.size()))) grid.cfM(duY.cfM(w, duw.FzB, 60), 0f);
        if (wires.size() > PREVIEW_WIRE_LINES) grid.cfM(duY.MIO("\u2026 " + (wires.size() - PREVIEW_WIRE_LINES) + " more wires"), 0f);
        if (wires.isEmpty() && modules.size() > 1) grid.cfM(duY.MIO("(wires not recorded)"), 0f);
        return grid;
    }

    /** Off once Bitwig's overview widget has refused a graph (it needs a document-bound one): the box layout is used. */
    private static volatile boolean overviewWorks = true;

    /** Bitwig's own Grid overview of the blueprint, or null (still loading, or the overview can't show it). */
    private static dve overview(Entry e) {
        if (!overviewWorks) return null;
        try {
            TIq graph = PreviewCache.graph(e, BlueprintsActions.scratch());
            if (graph == null) return null;
            TIq view = GridAccess.blueprintView(graph, e.blueprint()); // only the blueprint's modules
            return new PreviewGrid(view != null ? view : graph); // fixed to the device panel's overview size
        } catch (Throwable t) {
            overviewWorks = false;
            BlueprintsActions.MOD.log("Grid overview unavailable, using the box preview", t);
            return null;
        }
    }

    // --- list ----------------------------------------------------------------------------------

    private dve row(Entry e) {
        Blueprint b = e.blueprint();
        boolean isSelected = e.file().equals(selected);
        ZoneId zone = ZoneId.systemDefault();
        dWb top = dWb.IwV(6); // the name, and when it was saved at the right
        duY name = duY.cfM((isSelected ? "\u2713 " : "") + b.name(), duw.FzB, 44); // cut with an ellipsis
        name.Hnt((ejt) name.PEn().MYI()); // Bitwig's bold text style (as duY.iCS makes it)
        top.cfM(name, 0f);
        top.cfM(new FillColumn(0), 1f); // an empty stretch: pushes the date to the right edge
        if (!ListText.nameShowsDate(b, zone)) top.cfM(duY.cfM(ListText.when(b.created(), Instant.now(), zone), duw.cfM), 0f); // duw.cfM: never cut
        dWb text = dWb.UNj(1); // the row's two lines, top to bottom
        text.HL(top);
        text.HL(duY.cfM(ListText.details(b, filter == null, BlueprintsActions.defaultAuthor()), duw.FzB, 72)); // what's in it
        dWb content = dWb.IwV(4); // icon and text side by side
        content.cfM(Boxes.icon("device/grid.svg"), 0f); // the icon keeps its own size
        content.cfM(text, 1f); // the text takes the rest of the row
        return Boxes.custom(content, b.name(), () -> { // a click selects it
            selected = isSelected ? null : e.file();
            confirmDelete = null;
            render();
        });
    }

    /** A result row's one details line: type, category, modules, author, tags and date, empty parts left out. */
    private static String rowDetail(Blueprint b) {
        List<String> parts = new ArrayList<>();
        parts.add(b.gridType().deviceName.replace(" Grid", ""));
        if (!b.category().isEmpty()) parts.add(b.category());
        parts.add(modules(b));
        if (!b.author().isEmpty()) parts.add("by " + b.author());
        if (!b.tags().isEmpty()) parts.add("#" + String.join(" #", b.tags()));
        parts.add(DATE.format(b.created()));
        return String.join(" \u00b7 ", parts);
    }

    // --- edit and delete ---------------------------------------------------------------------

    private void edit(Entry e, dve anchor) {
        boolean shown = BlueprintDialog.open(anchor, "Edit Blueprint", e.blueprint(), edited -> {
            if (edited.name().isEmpty()) { BlueprintsActions.toast("Give the blueprint a name"); return; }
            try {
                BlueprintsActions.library().update(e, edited);
                BlueprintsActions.rememberAuthor(edited.author());
                BlueprintsActions.toast("Updated \u201c" + edited.name() + "\u201d");
                BlueprintsActions.MOD.log("edited " + e.file().getFileName());
                refreshAll();
            } catch (Throwable t) {
                BlueprintsActions.MOD.log("edit failed", t);
                BlueprintsActions.toast("Could not save the blueprint (see the log)");
            }
        });
        if (!shown) BlueprintsActions.MOD.log("edit dialog could not open");
    }

    private void delete(Entry e) {
        try {
            BlueprintsActions.library().delete(e);
            BlueprintsActions.toast("Deleted \u201c" + e.blueprint().name() + "\u201d");
            BlueprintsActions.MOD.log("deleted " + e.file().getFileName());
            confirmDelete = null;
            selected = null;
            refreshAll();
        } catch (Throwable t) {
            BlueprintsActions.MOD.log("delete failed", t);
            BlueprintsActions.toast("Could not delete the blueprint (see the log)");
        }
    }

    private static String modules(Blueprint b) {
        int n = b.selection().size();
        return n + " module" + (n == 1 ? "" : "s");
    }
}
