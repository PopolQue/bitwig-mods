package patchbaymods.gridcontainers;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import bitwig.obf.MN1; // a Grid port
import bitwig.obf.TIq; // a Grid graph, as Bitwig's Grid widgets take it (MIO: its viewport)
import bitwig.obf.Zje; // an editor's scroll position, zoom and selection
import bitwig.obf.TEG; // a list listener with one call per item
import bitwig.obf.bj; // a list that filters another list by a predicate (cfM: set it)
import bitwig.obf.dpN; // the main loop (TVZ: the instance)
import bitwig.obf.dtI; // makes one child widget per list entry (MRY: the parent; cfM: set the list)
import bitwig.obf.goy; // a Grid input port
import bitwig.obf.pCi; // a predicate
import bitwig.obf.pPb; // an observable list (cfM(beB): add a listener)
import com.bitwig.base.geom.OLR; // a position
import com.bitwig.flt.document.core.master.device.IcG; // a Grid's module graph (hUR: its observable module list)
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.widget.core.device.Ar; // the canvas's cable layer (jbi: repaint)
import com.bitwig.flt.widget.core.device.LCG; // a jack
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor canvas (MJs: its graph; nfq: its selection)

/**
 * Shows containers in the open Grid editors: hides the modules inside, and fills the Container modules' faces. What belongs
 * to a container is read from the graph each time, so undo, paste and reopened projects need no special care.
 */
final class Canvases {
    private Canvases() {}

    /** A Container module with its data and the members found in the graph. */
    record Live(rSf module, Container container, Map<String, rSf> members) {}

    private static final class Graph {
        List<Live> containers = List.of();
        Set<Object> hidden = Set.of();
        boolean scanned;
        boolean refreshing;
        boolean settle; // the scheduled refresh may write (see schedule)
        Watcher watcher;
    }

    private static final class Canvas {
        final WeakReference<kUM> widget;
        final WeakReference<bj> modules;
        final WeakReference<rSf> scope; // the container whose window this is; null for a normal editor
        final List<BoundaryBox> boxes = new ArrayList<>(); // its edges, in a container's window
        String boxState = "";

        Canvas(kUM widget, bj modules, rSf scope) {
            this.scope = scope == null ? null : new WeakReference<>(scope);
            this.widget = new WeakReference<>(widget);
            this.modules = new WeakReference<>(modules);
        }
    }

    private static final Map<IcG, Graph> GRAPHS = new WeakHashMap<>();
    private static final List<Canvas> CANVASES = new ArrayList<>();
    private static final Map<rSf, List<WeakReference<ContainerFace>>> FACES = new WeakHashMap<>();
    private static final Map<String, Container> PARSED = new HashMap<>(); // stored text -> container
    private static final Set<rSf> LISTENED = java.util.Collections.newSetFromMap(new WeakHashMap<>()); // containers whose data we watch

    /** While a container window's editor is being built: the container. */
    private static final ThreadLocal<rSf> BUILDING = new ThreadLocal<>();

    /** Builds a Grid editor that shows only what is inside the container. */
    static <T> T scoped(rSf container, Supplier<T> build) {
        BUILDING.set(container);
        try {
            return build.get();
        } finally {
            BUILDING.remove();
        }
    }

    /**
     * An editor asks for its scroll position, zoom and selection: a container's window has its own, by name. The name
     * has the container's place in it: when a container moves (into another one, out of one, or dragged), its contents
     * move with it, and a view kept from before would show the empty cells where they were. A new view starts on them.
     */
    static Zje viewport(TIq graph) {
        rSf container = BUILDING.get();
        if (container == null || !(graph instanceof IcG g)) return graph.MIO();
        String name = "grid-containers/" + container.ax_() + "@" + container.FzB() + "," + container.UNj();
        return g.Hnt(name) instanceof Zje own ? own : graph.MIO();
    }

    /** The cells to scroll over in a container's window (min x, min y, max x, max y), or null for a normal editor. */
    static int[] scrollArea(kUM widget) {
        for (Canvas c : CANVASES) {
            if (c.scope == null || c.widget.get() != widget) continue;
            int[] area = null;
            for (rSf m : members(c.scope.get())) area = union(area, m.FzB(), m.UNj(), m.HL(), m.E1b());
            for (BoundaryBox b : c.boxes) area = union(area, b.cells().x(), b.cells().y(), b.cells().columns(), b.cells().rows());
            return area;
        }
        return null;
    }

    private static int[] union(int[] area, int x, int y, int columns, int rows) {
        int right = x + columns - 1, below = y + rows - 1;
        return area == null ? new int[] { x, y, right, below } : new int[] { Math.min(area[0], x), Math.min(area[1], y),
                Math.max(area[2], right), Math.max(area[3], below) };
    }

    private static Live live(rSf container) {
        if (container != null && container.sut() != null) {
            for (Live l : containers(container.sut())) if (l.module == container) return l;
        }
        return null;
    }

    /** The container as it is now, or null. */
    static Live current(rSf module) {
        return live(module);
    }

    /** Puts the Inputs and Outputs boxes left and right of the modules in a container's window, where they changed. */
    private static void showEdges(Canvas canvas) {
        kUM widget = canvas.widget.get();
        Live live = canvas.scope == null ? null : live(canvas.scope.get());
        if (widget == null || live == null) return;
        Container.Parked home = live.container.area();
        int[] area = null;
        for (rSf m : live.members.values()) area = union(area, m.FzB(), m.UNj(), m.HL(), m.E1b());
        if (area == null) area = union(null, live.module.FzB() + (home == null ? 0 : home.dx()), live.module.UNj() + (home == null ? 0 : home.dy()), 6, 2);
        List<GridAccess.Port> inputs = GridAccess.inputs(live), outputs = GridAccess.outputs(live);
        BoxPlacer.Cells left = new BoxPlacer.Cells(area[0] - BoundaryBox.COLUMNS - 1, area[1], BoundaryBox.COLUMNS, BoundaryBox.rows(inputs.size()));
        BoxPlacer.Cells right = new BoxPlacer.Cells(area[2] + 2, area[1], BoundaryBox.COLUMNS, BoundaryBox.rows(outputs.size()));
        StringBuilder state = new StringBuilder(state(inputs, outputs)).append(left).append(right);
        for (GridAccess.Port p : inputs) state.append(System.identityHashCode(p.outside())).append(',');
        for (GridAccess.Port p : outputs) state.append(System.identityHashCode(p.outside())).append(',');
        if (state.toString().equals(canvas.boxState)) return;
        canvas.boxState = state.toString();
        for (BoundaryBox old : canvas.boxes) widget.MJ(old);
        canvas.boxes.clear();
        canvas.boxes.add(new BoundaryBox(live.module, true, left, inputs));
        canvas.boxes.add(new BoundaryBox(live.module, false, right, outputs));
        for (BoundaryBox box : canvas.boxes) widget.HL(box);
    }

    /**
     * A cable drag ended at a point of the cable layer. On an edge of a container's window, the port at the cable's other
     * end gets a jack there.
     */
    static void dropped(Ar cables, MN1 port, double x, double y) {
        boolean input = port instanceof goy;
        for (Canvas c : CANVASES) {
            kUM widget = c.widget.get();
            if (c.scope == null || widget == null || widget.TMF(Ar.class) != cables) continue;
            Live live = live(c.scope.get());
            for (BoundaryBox box : c.boxes) {
                OLR at = box.ODA(cables); // where the box is on the cable layer (FzB: x, hUR: y)
                if (live == null || box.inputs != input || x < at.FzB() || y < at.hUR() || x >= at.FzB() + box.Sxo() || y >= at.hUR() + box.yiX()) continue;
                GridAccess.expose(live, port, input);
                return;
            }
        }
    }

    private static Collection<rSf> members(rSf container) {
        Live live = live(container);
        return live == null ? List.of() : live.members.values();
    }

    /** A Grid editor binds its module widgets: binds them to the modules that are in no container instead. */
    static void bind(dtI widgets, pPb modules) {
        if (!(widgets.MRY() instanceof kUM widget) || !(widget.MJs() instanceof IcG graph)) {
            widgets.cfM(modules);
            return;
        }
        changed(graph);
        for (Live l : containers(graph)) GridAccess.tagMembers(l); // any that were recognised by their place
        bj visible = new bj(modules);
        rSf scope = BUILDING.get();
        visible.cfM(new Visible(graph, scope));
        CANVASES.removeIf(c -> c.widget.get() == null);
        Canvas canvas = new Canvas(widget, visible, scope);
        CANVASES.add(canvas);
        widgets.cfM(visible);
        showEdges(canvas);
    }

    private static synchronized Graph watch(IcG graph) {
        Graph g = GRAPHS.computeIfAbsent(graph, k -> new Graph());
        if (g.watcher == null) {
            g.watcher = new Watcher(graph);
            graph.hUR().cfM(g.watcher);
        }
        return g;
    }

    /** The graph's containers as they are now. */
    static List<Live> containers(IcG graph) {
        return scan(graph).containers;
    }

    /** The modules in containers. Cheap to ask for again: the graph is read once after each change. */
    static Set<Object> hidden(IcG graph) {
        return scan(graph).hidden;
    }

    private static synchronized Graph scan(IcG graph) { // Bitwig may load a project on another thread
        Graph g = watch(graph);
        if (g.scanned) return g;
        List<rSf> modules = new ArrayList<>(), containers = new ArrayList<>();
        List<Container> data = new ArrayList<>();
        for (Object o : graph.cg_().toList()) {
            if (!(o instanceof rSf m)) continue;
            modules.add(m);
            if (!ContainerModule.is(m)) continue;
            if (LISTENED.add(m)) { // undo and redo change the stored data without adding or removing a module
                java.lang.ref.WeakReference<IcG> weak = new java.lang.ref.WeakReference<>(graph);
                dpN.TVZ().runAsNextEvent(() -> ContainerModule.listen(m, () -> {
                    IcG now = weak.get();
                    if (now != null) schedule(now, false);
                }));
            }
            Container c = parse(ContainerModule.data(m));
            if (c == null) continue;
            containers.add(m);
            data.add(c);
        }
        List<Map<String, rSf>> members = Membership.resolve(data, containers.stream().map(GridAccess::spot).toList(), modules,
                GridAccess::tag, GridAccess::spot);
        List<Live> live = new ArrayList<>();
        Set<Object> hidden = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < data.size(); i++) {
            live.add(new Live(containers.get(i), data.get(i), members.get(i)));
            hidden.addAll(members.get(i).values());
        }
        g.containers = live;
        g.hidden = hidden;
        g.scanned = true;
        return g;
    }

    /** The container stored as this text; null for a new Container module or text we can't read. */
    private static Container parse(String text) {
        if (text.isBlank()) return null;
        return PARSED.computeIfAbsent(text, t -> {
            try {
                return Container.fromJson(t);
            } catch (RuntimeException e) {
                ContainerActions.MOD.log("unreadable container data, its modules are shown", e);
                return null;
            }
        });
    }

    /** Accepts the modules that are in no container, or only those in one (its window). A new instance per change: Bitwig's list ignores an equal filter. */
    private static final class Visible implements pCi {
        private final WeakReference<IcG> graph;
        private final WeakReference<rSf> scope;

        Visible(IcG graph, rSf scope) {
            this.graph = new WeakReference<>(graph);
            this.scope = scope == null ? null : new WeakReference<>(scope);
        }

        @Override
        public boolean accepts(Object module) {
            if (scope != null) return members(scope.get()).contains(module);
            IcG g = graph.get();
            return g == null || !hidden(g).contains(module);
        }
    }

    /** The visible modules, for measuring the patch. Read afresh: while a project loads, modules get their data step by step. */
    static List<Object> measured(IcG graph) {
        changed(graph);
        return visible(graph, graph.Grk());
    }

    /** The modules without those in containers, for Bitwig code that draws the patch. */
    static List<Object> visible(Object graph, List<?> modules) {
        if (!(graph instanceof IcG g)) return new ArrayList<>(modules);
        Set<Object> hidden = hidden(g);
        List<Object> out = new ArrayList<>();
        for (Object m : modules) if (!hidden.contains(m)) out.add(m);
        return out;
    }

    /** The modules, plus the contents of every container among them, at any depth. The same list when there is none. */
    static List<?> withContents(List<?> modules) {
        List<Object> out = new ArrayList<>(modules);
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.addAll(modules);
        boolean added = false;
        for (int i = 0; i < out.size(); i++) { // the list grows: a container's contents are visited too
            Object o = out.get(i);
            if (!(o instanceof rSf m) || m.sut() == null || !ContainerModule.is(m)) continue;
            for (Live live : containers(m.sut())) {
                if (live.module != m) continue;
                for (rSf member : live.members.values()) if (seen.add(member)) { out.add(member); added = true; }
            }
        }
        return added ? out : modules;
    }

    /** Bitwig builds a Container module's widget: the face to put in it. */
    static ContainerFace face(rSf module) {
        ContainerFace face = new ContainerFace(module);
        FACES.computeIfAbsent(module, k -> new ArrayList<>()).add(new WeakReference<>(face));
        fill(face, module);
        return face;
    }

    private static void fill(ContainerFace face, rSf module) {
        IcG graph = module.sut();
        Live live = null;
        if (graph != null) for (Live l : containers(graph)) if (l.module == module) live = l;
        if (live == null) { // a new one from the module list
            face.show("empty", List.of(), List.of(), List.of(), () -> dpN.TVZ().runAsNextEvent(() -> ContainerActions.open(module, face)), null, null);
            return;
        }
        Live container = live;
        List<GridAccess.Port> inputs = GridAccess.inputs(live), outputs = GridAccess.outputs(live);
        List<GridAccess.Knob> knobs = GridAccess.macros(live);
        face.show(state(inputs, outputs) + knobs.stream().map(k -> k.label() + System.identityHashCode(k.parameter())).toList() + "w" + face.width(),
                jacks(inputs), jacks(outputs), knobs,
                () -> dpN.TVZ().runAsNextEvent(() -> ContainerActions.open(module, face)),
                () -> dpN.TVZ().runAsNextEvent(() -> ContainerActions.chooseKnobs(module, face)),
                () -> dpN.TVZ().runAsNextEvent(() -> ContainerActions.unpack(container))); // not while Bitwig handles the click
        int missing = face.missingRows();
        if (missing > 0) GridAccess.grow(container, missing);
    }

    private static List<ContainerFace.Jack> jacks(List<GridAccess.Port> ports) {
        return ports.stream().map(p -> new ContainerFace.Jack(p.label(), p.inside())).toList();
    }

    /** Changes whenever the ports, their names or the modules inside do. */
    private static String state(List<GridAccess.Port> inputs, List<GridAccess.Port> outputs) {
        StringBuilder s = new StringBuilder();
        for (GridAccess.Port p : inputs) s.append(p.label()).append(System.identityHashCode(p.inside())).append(',');
        s.append('|');
        for (GridAccess.Port p : outputs) s.append(p.label()).append(System.identityHashCode(p.inside())).append(',');
        return s.toString();
    }

    /** The graph's containers changed: read them again when next asked. */
    static void changed(IcG graph) {
        watch(graph).scanned = false;
    }

    /** Something about the graph's containers changed: brings its open editors up to date. */
    static void refresh(IcG graph) {
        refresh(graph, true);
    }

    /** @param settle also bring the stored port lists up to date (see {@link #schedule(IcG, boolean)}) */
    private static void refresh(IcG graph, boolean settle) {
        Graph g = watch(graph);
        g.scanned = false;
        List<Live> lives = containers(graph);
        for (Live l : settle ? lives : List.<Live>of()) {
            GridAccess.promoteCrossing(l); // nested ports wired across the edge stay on it
            GridAccess.syncPortOrder(l); // and the panel remembers the order they first appeared in
        }
        if (settle) lives = containers(graph); // what they wrote is read again
        for (Canvas c : new ArrayList<>(CANVASES)) {
            kUM widget = c.widget.get();
            bj modules = c.modules.get();
            if (widget == null || modules == null || widget.MJs() != graph) continue;
            rSf scope = c.scope == null ? null : c.scope.get();
            if (scope != null && scope.sut() == null) ContainerWindow.close(scope); // the container is gone
            modules.cfM(new Visible(graph, scope));
            showEdges(c);
            if (widget.TMF(Ar.class) instanceof Ar cables) cables.jbi(); // no leftovers of the old cables
        }
        for (Live l : lives) {
            for (WeakReference<ContainerFace> r : FACES.getOrDefault(l.module, List.of())) {
                if (r.get() != null) fill(r.get(), l.module);
            }
        }
    }

    /** Refreshes the graph's editors once, at the end of the current event. */
    static void schedule(IcG graph) {
        schedule(graph, true);
    }

    /**
     * @param settle false when only a container's stored data changed, e.g. by undo or redo: the refresh then writes
     *     nothing. A write there would be a new undo step, and undoing that step would change the data again, so the
     *     next refresh would write it again: undo could never get past it.
     */
    static void schedule(IcG graph, boolean settle) {
        Graph state = watch(graph);
        state.scanned = false;
        state.settle |= settle;
        if (state.refreshing) return;
        state.refreshing = true;
        dpN.TVZ().runAtEndOfCurrentEvent(() -> {
            state.refreshing = false;
            boolean write = state.settle;
            state.settle = false;
            try {
                refresh(graph, write);
            } catch (Throwable t) { // never let a failure reach Bitwig's edit
                ContainerActions.MOD.log("refresh failed", t);
            }
        });
    }

    /** A jack shows another connection than before: containers list the ports that are connected to the outside. */
    static void connectionChanged(MN1 port) {
        if (!(port != null && port.IwV(rSf.class) instanceof rSf m) || m.sut() == null) return;
        Graph known = GRAPHS.get(m.sut());
        if (known != null && !known.containers.isEmpty()) schedule(m.sut());
    }

    /** A jack left a canvas's cable layer, e.g. because its module is hidden now: the containers keep theirs for its port. */
    static void jackLeft(Ar cables, LCG jack) {
        for (List<WeakReference<ContainerFace>> faces : FACES.values()) {
            for (WeakReference<ContainerFace> r : faces) {
                ContainerFace face = r.get();
                if (face != null) face.jackLeft(cables, jack);
            }
        }
    }

    /** Selects a module in the open editors that can show it: the patch, or the window of the container holding it. */
    static void select(IcG graph, rSf module) {
        for (Canvas c : CANVASES) {
            kUM widget = c.widget.get();
            if (widget == null || widget.MJs() != graph || widget.TMF(Ar.class) == null) continue;
            rSf scope = c.scope == null ? null : c.scope.get();
            if (scope == null ? hidden(graph).contains(module) : !members(scope).contains(module)) continue;
            widget.nfq().MRY.cfM(List.of(module));
        }
    }

    /** Refreshes once at the end of the current event after modules came or went (edits, undo, paste). */
    private static final class Watcher extends TEG {
        private final WeakReference<IcG> graph;

        Watcher(IcG graph) {
            this.graph = new WeakReference<>(graph);
        }

        private void changed() {
            IcG g = graph.get();
            if (g != null) schedule(g);
        }

        @Override public void insertedItem(pPb list, Object module, int index) { changed(); }
        @Override public void aboutToRemoveItem(pPb list, Object module, int index) { changed(); }
    }
}
