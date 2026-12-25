package patchbaymods.gridcontainers;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import bitwig.obf.Bh; // Bitwig's module library for one folder (.bwmodule files)
import bitwig.obf.EE; // the libraries' owner (TgI: Bitwig's own module library)
import bitwig.obf.YBi; // a virtual file (MRY: for a real folder; Ucl: its file access)
import bitwig.obf.hLr; // the row that lets Bitwig use one package
import bitwig.obf.pYi; // the packages Bitwig may use (Z1C, dnz, OzW: three tables by package id)
import bitwig.obf.xMn; // a text value of a module (vpw: get; hUR: set, undoable)
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module (QOl: its contents; cfM(String) there: a part by name)
import com.bitwig.flt.packaging.core.Wkj; // Bitwig's package registry
import com.bitwig.flt.packaging.core.WzZ; // a package kind

/**
 * The Container Grid module (package/module/Container.bwmodule, written by dev/module/build_module.py): makes it known to
 * Bitwig, so it is in the Grid's module list and projects find it again, and reads and writes the data it carries.
 */
final class ContainerModule {
    static final UUID ID = UUID.fromString("4e0c8f5a-1c57-4b0e-9b5d-6a3c2f7d90e1"); // as in build_module.py
    static final String NAME = "Container";
    private static final String DATA = "CONTAINER"; // the module's text value

    private static Bh library; // kept reachable for the session

    private ContainerModule() {}

    static File file() {
        return new File(folder(), NAME + ".bwmodule");
    }

    private static File folder() {
        return ContainerActions.MOD.resource("module").toFile().getAbsoluteFile();
    }

    /** The registry is being set up: add the Container like Bitwig's own modules. */
    static void register() {
        if (!file().isFile()) {
            ContainerActions.MOD.log("the Container module is missing: " + file());
            return;
        }
        if (Wkj.cfM(ID)) return; // known already
        Wkj.cfM(ID, NAME, WzZ.valueOf("MODULE"), "modules/" + NAME + ".bwmodule", false);
        ContainerActions.MOD.log("registered the Container module from " + file());
    }

    /** The list of usable packages is being set up: add our own module to it. */
    @SuppressWarnings("unchecked")
    static void allow(pYi packages) {
        for (Object table : List.of(packages.Z1C(), packages.dnz(), packages.OzW())) {
            ((HashMap<UUID, Object>) table).putIfAbsent(ID, new hLr(ID));
        }
    }

    /** Bitwig attached its module library: add one for our folder, so the Grid's module list shows the Container. */
    static void addLibrary(EE owner) {
        if (library != null || !file().isFile()) return;
        library = Bh.cfM(folder(), YBi.MRY(folder()).Ucl(), owner);
        // attach it to the owner in the slot of Bitwig's own module library (TgI; NQP: the slot it is attached in), as
        // Bitwig attaches its own. No type-description call, so the same code runs on 6.2, where those calls changed.
        Object slot = owner.TgI() == null ? null : owner.TgI().NQP();
        if (library != null && slot != null) library.cfM((bitwig.obf.dfb) slot, owner);
    }

    /** Calls {@code onChange} whenever the module's stored data changes, an undo or redo included. */
    static void listen(rSf module, Runnable onChange) {
        xMn value = value(module);
        if (value != null) value.cfM(event -> onChange.run()); // cfM(foz): add a change listener
    }

    private static xMn value(rSf module) {
        Object contents = module.QOl();
        return contents instanceof com.bitwig.flt.document.core.master.device.hpW c && c.cfM(DATA) instanceof xMn v ? v : null;
    }

    static boolean is(rSf module) {
        return NAME.equals(module.QOl().hUR()) && value(module) != null; // the type's name first: it rules out nearly all modules
    }

    /** The container's data as stored in the module; empty for a new one. */
    static String data(rSf module) {
        xMn value = value(module);
        String text = value == null ? null : value.vpw();
        return text == null ? "" : text;
    }

    static void setData(rSf module, String text) {
        value(module).hUR(text);
    }
}
