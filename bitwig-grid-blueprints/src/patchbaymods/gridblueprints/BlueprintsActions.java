package patchbaymods.gridblueprints;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

import bml.actions.ActionContext;
import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;
import bml.api.Bml;
import bml.notifications.Notifications;

import patchbaymods.gridblueprints.BlueprintLibrary.Entry;

/** Grid Blueprints' actions: save the module selection, and copy the newest blueprint (until the browser exists). */
public final class BlueprintsActions implements ActionProvider {
    static final Bml.Mod MOD = Bml.mod("grid-blueprints");
    private static final DateTimeFormatter AUTO_NAME = DateTimeFormatter.ofPattern("'Blueprint' yyyy-MM-dd HH-mm-ss");
    private static int devSelect = -1;

    public BlueprintsActions() {}

    @Override
    public void declare(Actions actions) {
        actions.category("grid_blueprints", "Grid Blueprints");
        actions.action("grid_blueprints_save_selection", "Save Selection as Blueprint")
                .in(Menu.selection("module"))
                .category("grid_blueprints")
                .onRun(BlueprintsActions::save);
        actions.action("grid_blueprints_copy_last", "Copy Last Blueprint")
                .in(Menu.selection("module"))
                .category("grid_blueprints")
                .onRun(context -> copyLast());
        actions.action("grid_blueprints_dev_select_first", "Blueprints: Dev Select First")
                .onRun(context -> {
                    try {
                        List<Entry> all = library().scan();
                        if (all.isEmpty()) return;
                        devSelect = (devSelect + 1) % all.size();
                        BrowserView.selectAll(all.get(devSelect).file());
                    } catch (java.io.IOException e) {
                        MOD.log("dev select failed", e);
                    }
                });
    }

    static BlueprintLibrary library() {
        return new BlueprintLibrary(MOD.resource("library"));
    }

    static Path scratch() {
        return library().folder().resolve(".scratch");
    }

    private static void save(ActionContext context) {
        try {
            Object fromMenu = context.selection();
            var modules = GridAccess.modules(fromMenu);
            if (modules.isEmpty()) modules = GridAccess.modules(Hooks.lastModuleSelection()); // shortcut, Commander, or an unknown menu object
            if (modules.isEmpty()) {
                MOD.log("save: no modules (menu selection " + (fromMenu == null ? "none" : fromMenu.getClass().getName())
                        + ", remembered " + (Hooks.lastModuleSelection() == null ? "none" : Hooks.lastModuleSelection().getClass().getName()) + ")");
            }
            Blueprint b = GridAccess.capture(modules, LocalDateTime.now().format(AUTO_NAME), scratch());
            Blueprint withAuthor = b.withName(ListText.suggestName(b)).withAuthor(defaultAuthor()); // named after its modules
            boolean asked = BlueprintDialog.open(context.widget(), "Save Blueprint", withAuthor, edited -> {
                if (edited.name().isEmpty()) { toast("Give the blueprint a name"); return; }
                store(edited);
            });
            if (!asked) store(withAuthor); // no widget to show the pop-up over: save with the defaults
        } catch (GridAccess.BlueprintException e) {
            toast(e.getMessage());
        } catch (Throwable t) {
            MOD.log("save failed", t);
            toast("Could not save the blueprint (see the log)");
        }
    }

    private static final String AUTHOR_KEY = "author";

    static String defaultAuthor() {
        return MOD.settings().get(AUTHOR_KEY, "");
    }

    /** The author a new blueprint starts with next time. */
    static void rememberAuthor(String author) {
        if (author != null && !author.isEmpty()) MOD.settings().put(AUTHOR_KEY, author);
    }

    /** Writes a new blueprint to the library and refreshes open panels. */
    private static void store(Blueprint b) {
        try {
            Entry e = library().save(b);
            rememberAuthor(b.author());
            int n = b.selection().size();
            toast("Saved \u201c" + b.name() + "\u201d (" + n + " module" + (n == 1 ? "" : "s") + ")");
            BrowserView.selectAll(e.file()); // show the new blueprint in the preview
            MOD.log("saved " + e.file().getFileName() + " bitwig=" + b.bitwigVersion() + " type=" + b.gridType());
        } catch (Throwable t) {
            MOD.log("save failed", t);
            toast("Could not save the blueprint (see the log)");
        }
    }

    private static void copyLast() {
        try {
            List<Entry> all = library().scan();
            Entry newest = all.stream().max(Comparator.comparing((Entry e) -> e.blueprint().created())).orElse(null);
            if (newest == null) { toast("No blueprints saved yet"); return; }
            copy(newest.blueprint());
        } catch (Throwable t) {
            MOD.log("copy failed", t);
            toast("Could not copy the blueprint (see the log)");
        }
    }

    /** Copies a blueprint to the clipboard; the toast follows when Bitwig has loaded it. */
    static void copy(Blueprint b) {
        try {
            GridAccess.copyToClipboard(b, Hooks.lastModuleSelection(), scratch(), result -> {
                if (result instanceof Integer n) {
                    toast("Blueprint \u201c" + b.name() + "\u201d copied (" + n + " module" + (n == 1 ? "" : "s") + "). Paste in the Grid.");
                    MOD.log("copied " + b.name() + " modules=" + n);
                } else if (result instanceof GridAccess.BlueprintException e) {
                    toast(e.getMessage());
                } else {
                    MOD.log("copy failed after loading", result instanceof Throwable t ? t : null);
                    toast("Could not copy the blueprint (see the log)");
                }
            });
        } catch (GridAccess.BlueprintException e) {
            toast(e.getMessage());
        } catch (Throwable t) {
            MOD.log("copy failed", t);
            toast("Could not copy the blueprint (see the log)");
        }
    }

    static void toast(String text) {
        try {
            Notifications.toast("Grid Blueprints: " + text);
        } catch (Throwable t) {
            MOD.log("toast: " + text);
        }
    }
}
