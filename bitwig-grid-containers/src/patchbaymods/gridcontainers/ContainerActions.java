package patchbaymods.gridcontainers;

import java.util.List;
import java.util.Objects;

import bitwig.obf.dve; // a widget
import bml.actions.ActionContext;
import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;
import bml.api.Bml;
import bml.notifications.Notifications;
import com.bitwig.flt.document.core.master.device.IcG; // a Grid's module graph
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module

/** Grid Containers' actions: Encapsulate the selected Grid modules, Unpack a container, Rename modules inside one. */
public final class ContainerActions implements ActionProvider {
    static final Bml.Mod MOD = Bml.mod("grid-containers");

    public ContainerActions() {}

    @Override
    public void declare(Actions actions) {
        actions.category("grid_containers", "Grid Containers");
        actions.action("grid_containers_encapsulate", "Encapsulate")
                .in(Menu.selection("module"))
                .category("grid_containers")
                .onRun(ContainerActions::encapsulate);
        actions.action("grid_containers_unpack", "Unpack Container")
                .in(Menu.selection("module"))
                .category("grid_containers")
                .onRun(ContainerActions::unpackSelected);
        actions.action("grid_containers_rename", "Rename Module…")
                .in(Menu.selection("module"))
                .category("grid_containers")
                .onRun(ContainerActions::renameSelected);
    }

    /** Renames the selected modules, e.g. members inside a container's window where Bitwig's own rename does not reach. */
    private static void renameSelected(ActionContext context) {
        try {
            List<rSf> picked = GridAccess.modules(context.selection());
            if (picked.isEmpty()) picked = GridAccess.modules(Hooks.lastModuleSelection());
            if (picked.isEmpty()) {
                toast("Select a module first");
                return;
            }
            List<rSf> modules = picked;
            String first = modules.get(0).Ai();
            boolean uniform = modules.stream().allMatch(m -> Objects.equals(m.Ai(), first));
            String what = modules.size() == 1 ? "Module" : modules.size() + " Modules";
            if (!(context.widget() instanceof dve)) {
                toast("Right-click a module to rename it");
                return;
            }
            RenameDialog.open(context.widget(), uniform && first != null ? first : "", what, name -> commitRename(modules, name));
        } catch (Throwable t) {
            MOD.log("could not open the rename dialog", t);
            toast("Could not rename (see the log)");
        }
    }

    private static void commitRename(List<rSf> modules, String name) {
        IcG graph = modules.get(0).sut();
        if (graph == null) return;
        graph.MRY("Rename Modules");
        try {
            for (rSf m : modules) m.iHb(name);
        } finally {
            try {
                Canvases.refresh(graph); // inside the step: what it writes is undone with it
            } finally {
                graph.tp2();
            }
        }
        MOD.log("renamed " + modules.size() + " module(s) to '" + name + "'");
    }

    private static void encapsulate(ActionContext context) {
        try {
            List<rSf> modules = GridAccess.modules(context.selection());
            if (modules.isEmpty()) modules = GridAccess.modules(Hooks.lastModuleSelection());
            if (modules.isEmpty()) {
                MOD.log("encapsulate: no module selection");
                toast("Select Grid modules first");
                return;
            }
            GridAccess.encapsulate(modules, c -> {
                if (c == null) {
                    toast("Could not encapsulate (see the log)");
                    return;
                }
                int n = c.memberNodeIds.size();
                MOD.log("encapsulated " + c.containerId + " members=" + n + " in=" + c.inputs.size() + " out=" + c.outputs.size());
                toast("Encapsulated " + n + " module" + (n == 1 ? "" : "s"));
            });
        } catch (GridAccess.ContainerException e) {
            MOD.log("encapsulate refused: " + e.getMessage());
            toast(e.getMessage());
        } catch (Throwable t) {
            MOD.log("encapsulate failed", t);
            toast("Could not encapsulate (see the log)");
        }
    }

    /** Unpacks the selected containers. */
    private static void unpackSelected(ActionContext context) {
        List<rSf> modules = GridAccess.modules(context.selection());
        if (modules.isEmpty()) modules = GridAccess.modules(Hooks.lastModuleSelection());
        int n = 0;
        for (rSf m : modules) {
            if (m.sut() == null) continue;
            for (Canvases.Live live : Canvases.containers(m.sut())) {
                if (live.module() != m) continue;
                unpack(live);
                n++;
            }
        }
        if (n == 0) toast("Select a container first");
    }

    static void open(rSf container, dve anchor) {
        try {
            if (ContainerModule.data(container).isBlank()) GridAccess.initialize(container); // new from the module list
            ContainerWindow.open(container, anchor);
        } catch (Throwable t) {
            MOD.log("could not open a container", t);
            toast("Could not open the container (see the log)");
        }
    }

    static void chooseKnobs(rSf container, dve anchor) {
        try {
            Canvases.Live live = Canvases.current(container);
            if (live == null) return;
            var all = GridAccess.knobs(live);
            if (all.isEmpty()) {
                toast("Nothing inside has a knob");
                return;
            }
            KnobDialog.open(anchor, all, GridAccess.macros(live), chosen -> {
                Canvases.Live now = Canvases.current(container); // the patch may have changed behind the dialog
                if (now != null) GridAccess.setMacros(now, chosen);
            });
        } catch (Throwable t) {
            MOD.log("could not open the knob list", t);
            toast("Could not open the knob list (see the log)");
        }
    }

    static void unpack(Canvases.Live live) {
        try {
            GridAccess.unpack(live);
            MOD.log("unpacked " + live.container().containerId + " members=" + live.members().size());
        } catch (Throwable t) {
            MOD.log("unpack failed", t);
            toast("Could not unpack (see the log)");
        }
    }

    static void toast(String text) {
        try {
            Notifications.toast("Grid Containers: " + text);
        } catch (Throwable t) {
            MOD.log("toast: " + text);
        }
    }
}
