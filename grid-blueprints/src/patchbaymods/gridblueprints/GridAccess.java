package patchbaymods.gridblueprints;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import bitwig.obf.Bg1; // a selection (the objects selected in a panel)
import bitwig.obf.F2; // a device preset document
import bitwig.obf.Qvs; // a module's cell on the Grid (FzB/UNj: x/y, HL/E1b: width/height)
import bitwig.obf.TIq; // a Grid graph, as Bitwig's Grid widgets take it (kwF.Grk: its modules)
import bitwig.obf.Smw; // something with a display name
import bitwig.obf.big; // a view's selection, as a right-click menu gets it (MRY: the selection itself)
import bitwig.obf.XPA; // Bitwig's device-file loader base: turns loaded preset documents into devices
import bitwig.obf.dnf; // the UI context (display, clipboard manager)
import bitwig.obf.dpN; // the main loop (TVZ: the instance)
import bitwig.obf.eoi; // an outgoing clipboard being filled
import bitwig.obf.ivQ; // load progress listener
import bitwig.obf.qIC; // clipboard content
import bitwig.obf.xiW; // Bitwig's Grid module copy content (graph, first module, modules)
import bitwig.obf.zRo; // base of selections (FzB: the selected objects)
import com.bitwig.base.async.oRV; // an async completion callback
import com.bitwig.base.io.z2y; // a file location
import com.bitwig.flt.document.core.master.IG1; // a batch of loaded objects
import com.bitwig.flt.document.core.master.g2L; // a document (the project)
import com.bitwig.flt.document.core.master.device.IcG; // a Grid's module graph
import com.bitwig.flt.document.core.master.device.cXR; // a module's input port (Scv: the output it is wired to; ax_: its name)
import com.bitwig.flt.document.core.master.device.xOa; // a module's output port (IwV(rSf.class): its module; ax_: its name)
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.document.core.master.device.xlG; // a Grid device (zmH: its graph; qwJ: as a preset)

import patchbaymods.gridblueprints.Blueprint.Cell;
import patchbaymods.gridblueprints.Blueprint.GridType;
import patchbaymods.gridblueprints.Blueprint.PreviewModule;

/**
 * Everything Grid Blueprints does with Bitwig's own objects (docs/findings.md). Save: a module selection becomes
 * a {@link Blueprint} whose payload is Bitwig's own preset of the Grid device. Copy: the payload is loaded
 * detached and the listed modules go on the clipboard as Bitwig's own Grid copy content, so Bitwig's paste does
 * the rest. Runs on Bitwig's UI thread (actions); loading calls back on the main loop.
 */
final class GridAccess {
    private GridAccess() {}

    /** A failure the user should be told about (shown as a toast). */
    static final class BlueprintException extends Exception {
        BlueprintException(String message) {
            super(message);
        }
    }

    // --- selection -----------------------------------------------------------------------------

    /**
     * The Grid modules in a selection object: a selection menu's view selection (unwrapped), or a selection itself
     * (the last module selection seen).
     */
    static List<rSf> modules(Object selection) {
        if (selection instanceof big view) selection = view.MRY; // the selection the view holds
        List<rSf> out = new ArrayList<>();
        if (selection instanceof zRo s) {
            for (Object o : s.FzB()) if (o instanceof rSf m) out.add(m); // FzB: the selected objects
        }
        return out;
    }

    // --- save ----------------------------------------------------------------------------------

    /** Captures selected modules as a blueprint: preview from the live graph, payload = the device's preset. */
    static Blueprint capture(List<rSf> modules, String name, Path scratch) throws BlueprintException, IOException {
        if (modules.isEmpty()) throw new BlueprintException("Select one or more Grid modules first");
        IcG graph = modules.get(0).sut(); // the module's graph
        if (graph.cb_() != null) lastDocument = new java.lang.ref.WeakReference<>(graph.cb_()); // cb_: its document
        for (rSf m : modules) if (m.sut() != graph) throw new BlueprintException("Select modules from one Grid only");
        xlG device = owner(graph);
        if (device == null) throw new BlueprintException("Could not find the Grid device of the selection");
        GridType type = gridType(device);
        if (type == null) throw new BlueprintException("Blueprints work in Note Grid, FX Grid and Poly Grid only");

        List<Cell> cells = new ArrayList<>();
        List<PreviewModule> preview = new ArrayList<>();
        for (rSf m : modules) {
            String moduleType = m.QOl().hUR(); // the module's type name, e.g. "LFO"
            cells.add(new Cell(m.FzB(), m.UNj(), moduleType)); // FzB, UNj: its grid cell
            preview.add(new PreviewModule(moduleType, m.FzB(), m.UNj(), nullToEmpty(m.Ai()))); // Ai: its own name
        }
        List<Blueprint.Wire> wires = wires(modules);
        byte[] payload = presetBytes(device, scratch);
        String version = PresetHeader.applicationVersion(payload).orElse("unknown");
        return Blueprint.create(name, type, version, PresetHeader.platform(), Instant.now(), cells, preview, wires, payload);
    }

    /** The wires between the given modules, by index into the list (wires to modules outside it are left out). */
    private static List<Blueprint.Wire> wires(List<rSf> modules) {
        List<Blueprint.Wire> out = new ArrayList<>();
        for (int to = 0; to < modules.size(); to++) {
            List<?> inputs = modules.get(to).BBT().toList(); // its input ports
            for (Object port : inputs) {
                if (!(port instanceof cXR input)) continue;
                xOa source = input.Scv(); // the output it is wired to, or null
                if (source == null) continue;
                Object owner = source.IwV(rSf.class); // the module that output belongs to
                int from = indexOf(modules, owner);
                if (from >= 0) out.add(new Blueprint.Wire(from, nullToEmpty(source.ax_()), to, nullToEmpty(input.ax_()))); // ax_: port names
            }
        }
        return out;
    }

    private static int indexOf(List<rSf> modules, Object module) {
        for (int i = 0; i < modules.size(); i++) if (modules.get(i) == module) return i;
        return -1;
    }

    /** The Grid device that owns a graph (graph -> device contents -> device). */
    private static xlG owner(IcG graph) {
        Object contents = graph.J_(); // parent link
        Object device = contents instanceof com.bitwig.ramona.core.oDc c ? c.J_() : null;
        return device instanceof xlG d ? d : null;
    }

    private static GridType gridType(xlG device) {
        return device instanceof Smw named ? GridType.fromDeviceName(named.aF_()) : null; // aF_: its display name
    }

    /** The device saved as a native preset, as bytes (written through a scratch file, then deleted). */
    private static byte[] presetBytes(xlG device, Path scratch) throws IOException {
        Files.createDirectories(scratch);
        Path file = Files.createTempFile(scratch, "save-", ".bwpreset");
        try {
            F2 preset = device.qwJ(); // the device as a preset document
            preset.Lcd().MRY(preset, file.toFile()); // written with the preset's own file format
            return Files.readAllBytes(file);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    // --- copy ----------------------------------------------------------------------------------

    /**
     * Loads a blueprint's payload detached and puts its selected modules on the clipboard. {@code done} gets the
     * number of modules copied, or an exception; it runs on Bitwig's main loop.
     */
    static void copyToClipboard(Blueprint blueprint, Object anySelection, Path scratch, Consumer<Object> done) throws IOException, BlueprintException {
        loadDetached(blueprint, anySelection, scratch, loaded -> {
            if (!(loaded instanceof IcG graph)) { done.accept(loaded); return; }
            List<rSf> picked = pick(graph, blueprint.selection());
            if (picked.isEmpty()) { done.accept(new BlueprintException("The blueprint's modules were not found in its preset")); return; }
            toClipboard(new xiW(graph, picked.get(0), picked)); // Bitwig's own Grid copy content
            done.accept(picked.size());
        });
    }

    /** The document to load blueprints for: the last Grid seen in a selection or a save. */
    private static volatile java.lang.ref.WeakReference<g2L> lastDocument = new java.lang.ref.WeakReference<>(null);

    private static g2L document(Object selection) {
        g2L d = selection instanceof Bg1 s ? s.gG_() : null; // gG_: its document
        if (d != null) lastDocument = new java.lang.ref.WeakReference<>(d);
        return d != null ? d : lastDocument.get();
    }

    /** Loads a blueprint's payload detached; {@code done} gets its Grid graph, or an exception, on Bitwig's main loop. */
    private static void loadDetached(Blueprint blueprint, Object anySelection, Path scratch, Consumer<Object> done) throws IOException, BlueprintException {
        g2L document = document(anySelection);
        if (document == null) throw new BlueprintException("Select a Grid module once, then try again");
        Files.createDirectories(scratch);
        Path file = Files.createTempFile(scratch, "load-", ".bwpreset");
        Files.write(file, blueprint.payload());
        z2y[] files = { new z2y(file.toFile()) };
        document.cfM(files, new NoProgress(), new Loader(document, file, done)); // load it detached
    }

    /**
     * Loads a blueprint's Grid for the browser's preview, detached: it belongs to no document, so it never reaches
     * the project's undo history or the audio engine. {@link #blueprintView} lets Bitwig's overview draw it.
     */
    static void detachedPreviewGraph(Blueprint blueprint, Path scratch, Consumer<Object> done) throws IOException, BlueprintException {
        g2L document = document(null);
        if (document == null) document = openDocument(); // no Grid seen yet: any open project loads it
        if (document == null) throw new BlueprintException("Open a project first");
        Files.createDirectories(scratch);
        Path file = Files.createTempFile(scratch, "preview-", ".bwpreset");
        Files.write(file, blueprint.payload());
        z2y[] files = { new z2y(file.toFile()) };
        document.cfM(files, new NoProgress(), new Loader(document, file, done)); // load it detached
    }

    /** Receives the loaded preset as a device and hands its Grid graph on. */
    private static final class Loader extends XPA {
        private final Path file;
        private final Consumer<Object> done;

        Loader(g2L document, Path file, Consumer<Object> done) {
            super(document, false, new Ignore());
            this.file = file;
            this.done = done;
        }

        @Override
        public void cfM(IG1 batch, oRV finished) { // everything loaded
            Object result = new BlueprintException("The blueprint could not be loaded in this Bitwig version");
            try {
                for (Object o : batch.FzB()) { // FzB: the loaded objects
                    if (o instanceof xlG device) { result = device.zmH(); break; } // zmH: the detached device's Grid graph
                }
            } catch (Throwable t) {
                result = t;
            }
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
                // a scratch file; the next load reuses the folder
            }
            try {
                done.accept(result);
            } catch (Throwable t) {
                BlueprintsActions.MOD.log("after loading a blueprint", t);
            }
            if (finished != null) finished.cfM((Object) null);
        }
    }

    /** The graph's modules at the blueprint's cells with the blueprint's types, in the blueprint's order. */
    private static List<rSf> pick(IcG graph, List<Cell> cells) {
        List<rSf> all = graph.cg_().filter(o -> o instanceof rSf).map(o -> (rSf) o).toList(); // cg_: its modules
        List<rSf> picked = new ArrayList<>();
        for (Cell c : cells) {
            for (rSf m : all) {
                if (m.FzB() == c.x() && m.UNj() == c.y() && c.type().equals(m.QOl().hUR())) { picked.add(m); break; }
            }
        }
        return picked;
    }

    /** Any open project's document (TL: the app -> its open project views -> aBF: the document). */
    private static g2L openDocument() {
        try {
            com.bitwig.flt.app.TL app = com.bitwig.flt.app.TL.hIO();
            if (app == null) return null;
            Object views = app.Nnn().getValue();
            if (!(views instanceof java.util.List<?> list)) return null;
            for (Object v : list) {
                if (v instanceof bitwig.obf.aBF project && project.TMF() instanceof g2L g) return g;
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The editor viewport (Zje) handed to the overview for a detached graph: no value, listeners ignored. */
    private static final Object NO_VIEWPORT = java.lang.reflect.Proxy.newProxyInstance(bitwig.obf.Zje.class.getClassLoader(),
            new Class<?>[] { bitwig.obf.Zje.class }, (proxy, method, args) -> {
                Class<?> r = method.getReturnType();
                if (method.getName().equals("hashCode") && method.getParameterCount() == 0) return System.identityHashCode(proxy);
                if (method.getName().equals("equals") && method.getParameterCount() == 1) return proxy == args[0];
                if (method.getName().equals("toString") && method.getParameterCount() == 0) return "no viewport";
                return zero(r); // wGc(): no viewport; listener add/remove: nothing to do
            });

    private static Object zero(Class<?> r) {
        if (r == boolean.class) return false;
        if (r == int.class || r == long.class || r == short.class || r == byte.class || r == char.class) return 0;
        if (r == double.class || r == float.class) return 0.0;
        return null;
    }

    /**
     * The graph methods the blueprint view answers itself, learned once by calling each on a recording proxy. The
     * calls are ordinary bytecode references, which BML renames for every Bitwig version; comparing method names as
     * strings would only work in the version they were written against (6.1.4's "MIO" is "JN" in 6.2).
     */
    private static final class ViewCalls {
        static final java.lang.reflect.Method MODULES, VIEWPORT, LEFT, TOP, RIGHT, BOTTOM, ADD_LISTENER, REMOVE_LISTENER;
        static {
            java.lang.reflect.Method[] last = new java.lang.reflect.Method[1];
            TIq rec = (TIq) java.lang.reflect.Proxy.newProxyInstance(TIq.class.getClassLoader(), new Class<?>[] { TIq.class },
                    (proxy, method, args) -> { last[0] = method; return zero(method.getReturnType()); });
            rec.Grk(); MODULES = last[0];                         // kwF.Grk: the module list
            rec.MIO(); VIEWPORT = last[0];                        // TIq.MIO: the editor viewport
            rec.ODA(); LEFT = last[0];                            // kwF bounds, inclusive cells
            rec.Z1C(); TOP = last[0];
            rec.vpw(); RIGHT = last[0];
            rec.OzW(); BOTTOM = last[0];
            rec.cfM((bitwig.obf.foz) null); ADD_LISTENER = last[0];    // TIq.cfM(foz): listen to changes
            rec.MRY((bitwig.obf.foz) null); REMOVE_LISTENER = last[0]; // TIq.MRY(foz): stop listening
        }
    }

    /**
     * A read-only view of a detached preview Grid for Bitwig's overview widget. The Grid holds the whole Grid the
     * blueprint was cut from (the payload is the full preset), so the view lists only the blueprint's modules and
     * reports their bounds (the overview zooms to them). It also stands in for the editor viewport and the change
     * listeners, which a detached Grid can't provide; every other call goes to the real graph. All modules are shown
     * when the blueprint's can't be found; null when the Grid has none.
     */
    static TIq blueprintView(TIq graph, Blueprint blueprint) {
        if (!(graph instanceof IcG g)) return null;
        List<rSf> keep = pick(g, blueprint.selection());
        if (keep.isEmpty()) for (Object o : g.Grk()) if (o instanceof rSf m) keep.add(m); // not found: show them all
        if (keep.isEmpty()) return null;
        java.util.Set<Object> kept = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        kept.addAll(keep);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (rSf m : keep) { // the blueprint's own extent, in cells (Qvs: FzB/UNj x/y, HL/E1b width/height)
            minX = Math.min(minX, m.FzB());
            minY = Math.min(minY, m.UNj());
            maxX = Math.max(maxX, m.FzB() + m.HL() - 1);
            maxY = Math.max(maxY, m.UNj() + m.E1b() - 1);
        }
        int left = minX, top = minY, right = maxX, bottom = maxY;
        return (TIq) java.lang.reflect.Proxy.newProxyInstance(TIq.class.getClassLoader(), new Class<?>[] { TIq.class },
                (proxy, method, args) -> {
                    if (method.equals(ViewCalls.MODULES)) { // only the blueprint's modules
                        List<Object> shown = new ArrayList<>();
                        for (Object o : g.Grk()) if (kept.contains(o)) shown.add(o);
                        return shown;
                    }
                    // the overview fits these bounds (Bitwig keeps at least 16 x 12 cells)
                    if (method.equals(ViewCalls.LEFT)) return left;
                    if (method.equals(ViewCalls.TOP)) return top;
                    if (method.equals(ViewCalls.RIGHT)) return right;
                    if (method.equals(ViewCalls.BOTTOM)) return bottom;
                    // A detached graph has no editor and never changes: no viewport (the overview then draws no
                    // visible-area frame) and nothing to listen to. Its own viewport method would look up a document and fail.
                    if (method.equals(ViewCalls.VIEWPORT)) return NO_VIEWPORT;
                    if (method.equals(ViewCalls.ADD_LISTENER) || method.equals(ViewCalls.REMOVE_LISTENER)) return null;
                    String name = method.getName(); // Object's own methods (never renamed)
                    if (name.equals("hashCode") && method.getParameterCount() == 0) return System.identityHashCode(proxy);
                    if (name.equals("toString") && method.getParameterCount() == 0) return "blueprint view of " + g;
                    if (name.equals("equals") && method.getParameterCount() == 1) return proxy == args[0];
                    try {
                        return method.invoke(g, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    private static void deleteQuietly(Path file) {
        try {
            if (file != null) Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // a scratch file; the next load reuses the folder
        }
    }

    /** Puts content on the application clipboard the way Bitwig's own Copy does. */
    private static void toClipboard(Object content) {
        dnf ui = dpN.TVZ().sTD(); // the main loop's UI context
        eoi clip = new eoi(ui.FzB()); // a new clipboard for its display
        clip.cfM(content); // add the content
        clip.FzB(qIC.class); // mark it as clipboard content
        ui.MIO().MRY(clip); // install it as the current clipboard
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static final class Ignore implements oRV {
        @Override public void cfM(Object result) {}
        @Override public void cfM(Exception e) {}
    }

    private static final class NoProgress implements ivQ {
        @Override public void cfM(ivQ child) {}
        @Override public void cfM(ivQ child, boolean b) {}
        @Override public void cfM(z2y file, com.bitwig.flt.library.metadata.master.iyP meta) {}
    }
}
