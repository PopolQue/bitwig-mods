package patchbaymods.gridblueprints;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import bitwig.obf.dAa; // a push button (hbP: with a label; Hnt: its click)
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.duY; // a one-line text label
import bitwig.obf.dve; // a widget
import bitwig.obf.dtX; // Bitwig's generic dialog (title, content widget, OK/Cancel)
import bitwig.obf.dtY; // a dialog's result: OK, CANCEL, ...
import bitwig.obf.dwp; // a dialog's result event (Hnt: the result's position in dtY)
import bitwig.obf.ecz; // Bitwig's search-style text field (repaints as it is typed in)

import patchbaymods.gridblueprints.BlueprintLibrary.Entry;

/**
 * The pop-up for a blueprint's details, as Bitwig's preset dialog asks for them: name, author, a category and tags
 * as clickable boxes (with a field to add a new one), and notes, in Bitwig's generic dialog with OK and Cancel. Used
 * when saving a new blueprint and when editing one. UI thread.
 */
final class BlueprintDialog {
    private static final int BOXES_PER_ROW = 4;

    private final Blueprint blueprint;
    private final TextModel name, author, notes;
    private final List<String> categories, tagChoices;
    private String category;
    private List<String> tags;
    private final dWb categoryBoxes = dWb.UNj(3); // the category boxes, rebuilt on each click
    private final dWb tagBoxes = dWb.UNj(3); // the tag boxes, rebuilt on each click

    private BlueprintDialog(Blueprint b, List<Entry> library) {
        blueprint = b;
        name = new TextModel(b.name());
        author = new TextModel(b.author());
        notes = new TextModel(b.notes());
        category = b.category();
        tags = b.tags();
        List<String> usedCategories = new ArrayList<>(), usedTags = new ArrayList<>(b.tags());
        if (!category.isEmpty()) usedCategories.add(category);
        for (Entry e : library) {
            usedCategories.add(e.blueprint().category());
            usedTags.addAll(e.blueprint().tags());
        }
        categories = new ArrayList<>(Vocabulary.merge(Vocabulary.DEFAULT_CATEGORIES, usedCategories));
        tagChoices = new ArrayList<>(Vocabulary.merge(Vocabulary.DEFAULT_TAGS, usedTags));
    }

    /**
     * Opens the dialog over {@code parent} (one of Bitwig's widgets). {@code onOk} gets the edited blueprint when the
     * user confirms; nothing happens on Cancel. False if {@code parent} isn't a widget (the caller falls back).
     */
    static boolean open(Object parent, String title, Blueprint b, Consumer<Blueprint> onOk) {
        if (!(parent instanceof dve anchor)) return false;
        List<Entry> library;
        try {
            library = BlueprintsActions.library().scan();
        } catch (Exception e) {
            library = List.of();
        }
        BlueprintDialog d = new BlueprintDialog(b, library);

        dtX dialog = dtX.ycx(); // a new dialog
        dialog.MJ(title); // its title
        dve content = d.form(); // typed as a widget: dtX also has an IwV(row) build hook
        dialog.IwV(content); // its content
        dialog.jFL(true); // as Bitwig's own chooser dialog sets it up
        dialog.BDm(true);
        dialog.jG(false);
        dialog.Nnn(event -> { // the dialog closed
            try {
                if (event instanceof dwp result && result.Hnt() == dtY.cfM.ordinal()) onOk.accept(d.result()); // OK
            } catch (Throwable t) { // never let a failure reach Bitwig's event thread
                BlueprintsActions.MOD.log("blueprint dialog failed", t);
                BlueprintsActions.toast("Could not save the blueprint (see the log)");
            }
        });
        dialog.FzB(anchor); // show it over the anchor widget
        return true;
    }

    private Blueprint result() {
        return blueprint.withName(name.text().strip()).withAuthor(author.text().strip()).withCategory(category)
                .withTags(tags).withNotes(notes.text().strip());
    }

    private dWb form() {
        dWb form = dWb.UNj(4); // a column
        Blueprint b = blueprint;
        form.HL(duY.MIO(b.gridType().deviceName + " \u00b7 " + b.selection().size() + " module" + (b.selection().size() == 1 ? "" : "s")
                + " \u00b7 " + String.join(", ", b.moduleTypes())));
        field(form, "Name", name);
        field(form, "Author", author);
        form.HL(duY.MIO("Category"));
        form.HL(categoryBoxes);
        form.HL(duY.MIO("Tags"));
        form.HL(tagBoxes);
        field(form, "Notes", notes);
        renderCategories();
        renderTags();
        return form;
    }

    private void renderCategories() {
        List<dve> boxes = new ArrayList<>();
        for (String c : categories) {
            boolean on = c.equalsIgnoreCase(category);
            boxes.add(box(c, on, () -> {
                category = on ? "" : c; // a second click clears it
                renderCategories();
            }));
        }
        fill(categoryBoxes, boxes);
        TextModel typed = new TextModel(""); // a new, empty field each time: the field keeps its own text otherwise
        categoryBoxes.HL(addRow(typed, "Add category", () -> {
            String c = typed.text().strip();
            if (c.isEmpty()) return;
            if (!Vocabulary.contains(categories, c)) categories.add(c);
            category = c;
            renderCategories();
        }));
    }

    private void renderTags() {
        List<dve> boxes = new ArrayList<>();
        for (String t : tagChoices) {
            boxes.add(box(t, Vocabulary.contains(tags, t), () -> {
                tags = Vocabulary.toggle(tags, t);
                renderTags();
            }));
        }
        fill(tagBoxes, boxes);
        TextModel typed = new TextModel(""); // a new, empty field each time: the field keeps its own text otherwise
        tagBoxes.HL(addRow(typed, "Add tag", () -> {
            for (String t : Blueprint.tagsFromText(typed.text())) { // "a, b" adds two
                if (!Vocabulary.contains(tagChoices, t)) tagChoices.add(t);
                if (!Vocabulary.contains(tags, t)) tags = Vocabulary.toggle(tags, t);
            }
            renderTags();
        }));
    }

    private static void fill(dWb group, List<dve> boxes) {
        Boxes.fill(group, boxes, BOXES_PER_ROW);
    }

    private static dve box(String label, boolean on, Runnable onClick) {
        return Boxes.box(label, on, onClick);
    }

    private static dve addRow(TextModel model, String label, Runnable onAdd) {
        dAa add = dAa.hbP(label); // a push button with this label
        add.Hnt(onAdd); // its click
        return dWb.cfM(3, new dve[] { ecz.cfM(model), add }); // a text field and the button, side by side
    }

    private static void field(dWb form, String label, TextModel model) {
        form.HL(duY.MIO(label));
        form.HL(ecz.cfM(model)); // a text field editing this value
    }
}
