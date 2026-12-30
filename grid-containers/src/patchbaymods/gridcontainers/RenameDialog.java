package patchbaymods.gridcontainers;

import java.util.function.Consumer;

import bitwig.obf.dSx; // Bitwig's scroll view (MRY: around a widget)
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dtX; // Bitwig's generic dialog (title, content widget, OK/Cancel)
import bitwig.obf.dtY; // a dialog's result: OK, CANCEL, ...
import bitwig.obf.dve; // a widget
import bitwig.obf.dwp; // a dialog's result event (Hnt: the result's position in dtY)
import bitwig.obf.ecz; // Bitwig's search-style text field (repaints as it is typed in)

/** Asks for a module's new name. UI thread. */
final class RenameDialog {
    private final TextModel name;

    private RenameDialog(String current) {
        name = new TextModel(current);
    }

    static void open(Object parent, String current, String what, Consumer<String> onOk) {
        if (!(parent instanceof dve anchor)) return;
        RenameDialog d = new RenameDialog(current);
        dtX dialog = dtX.ycx(); // a new dialog
        dialog.MJ("Rename " + what); // its title
        dve content = dSx.MRY(d.form()); // typed as a widget: dtX also has an IwV(row) build hook
        dialog.IwV(content);
        dialog.jFL(true); // as Bitwig's own chooser dialog sets it up
        dialog.BDm(true);
        dialog.jG(false);
        dialog.Nnn(event -> { // the dialog closed
            try {
                if (event instanceof dwp result && result.Hnt() == dtY.cfM.ordinal()) onOk.accept(d.name.text().strip());
            } catch (Throwable t) { // never let a failure reach Bitwig's event thread
                ContainerActions.MOD.log("could not rename", t);
                ContainerActions.toast("Could not rename (see the log)");
            }
        });
        dialog.FzB(anchor); // show it over the anchor widget
    }

    private dve form() {
        dWb form = dWb.UNj(4); // a column
        form.HL(ecz.cfM(name)); // a text field editing the name
        return form;
    }
}
