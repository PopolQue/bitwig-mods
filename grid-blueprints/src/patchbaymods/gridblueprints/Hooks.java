package patchbaymods.gridblueprints;

import java.lang.ref.WeakReference;

import bitwig.obf.Bg1; // a selection (the objects selected in a panel)
import bitwig.obf.yxm; // the "module" selection kind: builds the Inspector proxy for a Grid module selection
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;

/** The mod's only hook: remembers the latest Grid module selection, for actions run from a shortcut or the Commander. */
public final class Hooks {
    private static volatile WeakReference<Bg1> lastModuleSelection = new WeakReference<>(null);

    private Hooks() {}

    /** Bitwig builds the Inspector for a Grid module selection. */
    @Hook(target = yxm.class, method = "Hnt(LBg1;Lcom/bitwig/flt/document/core/master/g2L;)LvNj;", at = At.ENTRY, id = "remember-module-selection")
    public static void rememberModuleSelection(@Arg(0) Bg1 selection) {
        lastModuleSelection = new WeakReference<>(selection);
    }

    static Object lastModuleSelection() {
        return lastModuleSelection.get();
    }
}
