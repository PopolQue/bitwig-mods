package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import bitwig.obf.dSx; // Bitwig's scroll view (MRY: around a widget)
import bitwig.obf.dAa; // a push button (IwV, from dzq: its text)
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dtX; // Bitwig's generic dialog (title, content widget, OK/Cancel)
import bitwig.obf.dtY; // a dialog's result: OK, CANCEL, ...
import bitwig.obf.duY; // a one-line text label
import bitwig.obf.dve; // a widget
import bitwig.obf.dwp; // a dialog's result event (Hnt: the result's position in dtY)

/** Picks the parameters that get a knob on a container: every one inside, by module, to tick on and off. UI thread. */
final class KnobDialog {
    private static final int PER_ROW = 3;

    private final Map<String, List<GridAccess.Knob>> modules;
    private final List<GridAccess.Knob> chosen;
    private final dWb list = dWb.UNj(6); // a column, built once
    private final dWb count = dWb.cfM(0, new dve[0]); // holds the "n of 8" label, which is swapped on each click
    private final Map<GridAccess.Knob, dAa> buttons = new java.util.HashMap<>();

    private KnobDialog(Map<String, List<GridAccess.Knob>> modules, List<GridAccess.Knob> chosen) {
        this.modules = modules;
        this.chosen = new ArrayList<>(chosen);
    }

    static void open(dve anchor, Map<String, List<GridAccess.Knob>> modules, List<GridAccess.Knob> chosen, Consumer<List<GridAccess.Knob>> onOk) {
        KnobDialog d = new KnobDialog(new LinkedHashMap<>(modules), chosen);
        d.fill();
        dtX dialog = dtX.ycx(); // a new dialog
        dialog.MJ("Knobs on the Container"); // its title
        dve content = dSx.MRY(d.list); // typed as a widget: dtX also has an IwV(row) build hook
        dialog.IwV(content);
        dialog.jFL(true); // as Bitwig's own chooser dialog sets it up
        dialog.BDm(true);
        dialog.jG(false);
        dialog.Nnn(event -> { // the dialog closed
            try {
                if (event instanceof dwp result && result.Hnt() == dtY.cfM.ordinal()) onOk.accept(d.chosen);
            } catch (Throwable t) { // never let a failure reach Bitwig's event thread
                ContainerActions.MOD.log("could not set the knobs", t);
                ContainerActions.toast("Could not set the knobs (see the log)");
            }
        });
        dialog.FzB(anchor); // show it over the anchor widget
    }

    private void fill() {
        list.HL(count);
        showCount();
        modules.forEach((module, knobs) -> {
            list.HL(duY.MIO(module));
            for (int i = 0; i < knobs.size(); i += PER_ROW) {
                List<dve> row = new ArrayList<>();
                for (GridAccess.Knob k : knobs.subList(i, Math.min(knobs.size(), i + PER_ROW))) {
                    dAa button = (dAa) ContainerFace.button(text(k), module, () -> toggle(k));
                    buttons.put(k, button);
                    row.add(button);
                }
                list.HL(dWb.cfM(3, row.toArray(new dve[0])));
            }
        });
    }

    private String text(GridAccess.Knob k) {
        return chosen.contains(k) ? "\u2713 " + k.label() : k.label();
    }

    private void showCount() {
        while (!count.jl_().isEmpty()) count.MJ((dve) count.jl_().get(0)); // jl_: the children; MJ: take one out
        count.HL(duY.MIO(chosen.size() + " of " + Container.MAX_MACROS + " knobs"));
    }

    private void toggle(GridAccess.Knob knob) {
        if (!chosen.remove(knob)) {
            if (chosen.size() == Container.MAX_MACROS) {
                ContainerActions.toast("A container has at most " + Container.MAX_MACROS + " knobs");
                return;
            }
            chosen.add(knob);
        }
        // Only the label changes: rebuilding the buttons left Bitwig tracking the old ones, and it ignored clicks
        buttons.get(knob).IwV(text(knob));
        showCount();
    }
}
