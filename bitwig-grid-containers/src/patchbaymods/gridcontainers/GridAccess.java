package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.bitwig.base.async.oRV; // a result callback
import bitwig.obf.bTA; // loads module files for a document (cfM(IG1, oRV): they are loaded)
import com.bitwig.flt.document.core.master.IG1; // loaded modules (FzB: the list)
import bitwig.obf.hSh; // a decimal parameter
import bitwig.obf.VR3; // a whole-number parameter
import bitwig.obf.uN3; // a parameter (av_: its name as shown; ax_: its name inside)
import bitwig.obf.MN1; // a Grid port
import bitwig.obf.big; // a view's selection, as a right-click menu gets it (MRY: the selection itself)
import bitwig.obf.zRo; // base of selections (FzB: the selected objects)
import com.bitwig.flt.document.core.master.device.JXO; // a Grid module's base, as the graph adds and removes it
import com.bitwig.flt.document.core.master.device.IcG; // a Grid's module graph
import com.bitwig.flt.document.core.master.device.cXR; // a module's input port (Scv: the output it is wired to; ax_: its name)
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.document.core.master.device.xOa; // a module's output port (IwV(rSf.class): its module; ax_: its name)

import patchbaymods.gridcontainers.BoxPlacer.Cells;
import patchbaymods.gridcontainers.FlatGraph.Edge;
import patchbaymods.gridcontainers.FlatGraph.Node;

/** Everything Grid Containers does with Bitwig's Grid objects. Runs on Bitwig's UI thread. */
final class GridAccess {
    private GridAccess() {}

    static final class ContainerException extends Exception {
        ContainerException(String message) {
            super(message);
        }
    }

    /** The Grid modules in a selection object, unwrapping a view selection or the last module selection. */
    static List<rSf> modules(Object selection) {
        if (selection instanceof big view) selection = view.MRY;
        List<rSf> out = new ArrayList<>();
        if (selection instanceof zRo s) {
            for (Object o : s.FzB()) if (o instanceof rSf m) out.add(m);
        }
        return out;
    }


    /** A member's tag: kept in the module's own comment field, which Bitwig saves and copies with it but never shows in the Grid. */
    static String tag(rSf module) {
        return module.gCt().getValue() instanceof String s ? s : "";
    }

    static void setTag(rSf module, String tag) {
        module.gCt().setValue(tag);
    }

    /** A module's cell and type. */
    static Membership.Spot spot(rSf module) {
        return new Membership.Spot(module.FzB(), module.UNj(), module.QOl().hUR());
    }

    /** Gives members their tag back where it got lost (see Membership). */
    static void tagMembers(Canvases.Live live) {
        live.members().forEach((key, m) -> {
            if (!live.container().isMember(key)) return; // added in the container's window: recognised by its place
            String tag = Membership.tag(live.container().containerId, key);
            if (!tag.equals(tag(m))) setTag(m, tag);
        });
    }

    /** Checks a selection for {@link #encapsulate}. */
    private static IcG graphOf(List<rSf> modules) throws ContainerException {
        if (modules.isEmpty()) throw new ContainerException("Select one or more Grid modules first");
        IcG graph = modules.get(0).sut();
        for (rSf m : modules) {
            if (m.sut() != graph) throw new ContainerException("Select modules from one Grid only");
        }
        return graph;
    }

    /**
     * Puts the modules into a new container: inserts a Container module in their place, stores the container in it, tags the
     * modules as its members and parks them. {@code done} gets the new container, or null with the problem logged.
     */
    static void encapsulate(List<rSf> modules, Consumer<Container> done) throws ContainerException {
        IcG graph = graphOf(modules);
        // Which container, if any, directly holds each selected module. Parked members cannot be clicked in the
        // patch, so a selection mixing them with visible modules is a patch-level one (select all): only the
        // visible modules count. A selection of members only was made inside that container's window.
        Map<rSf, Canvases.Live> owners = new IdentityHashMap<>();
        for (Canvases.Live l : Canvases.containers(graph)) for (rSf m : l.members().values()) owners.putIfAbsent(m, l);
        List<rSf> picked = new ArrayList<>(), hidden = new ArrayList<>();
        for (rSf m : modules) (owners.containsKey(m) ? hidden : picked).add(m);
        Canvases.Live parent = null;
        if (!hidden.isEmpty()) {
            if (picked.isEmpty()) { // a container's window: everything selected belongs to it
                parent = owners.get(hidden.get(0));
                for (rSf m : hidden) if (owners.get(m) != parent) throw new ContainerException("Select modules from one container only");
                modules = hidden;
            } // else a patch selection that swept up hidden members: they stay where they are
        }
        if (picked.isEmpty() && parent == null) throw new ContainerException("Select modules that are not inside a container");
        if (!picked.isEmpty()) modules = picked;
        final List<rSf> sel = modules;
        final Canvases.Live scope = parent;
        Map<String, String> keys = new LinkedHashMap<>();
        Container draft = new Container();
        draft.name = ContainerModule.NAME;
        for (rSf m : sel) {
            draft.memberNodeIds.add(m.ax_());
            keys.put(m.ax_(), "m" + (keys.size() + 1));
        }
        java.util.Set<String> nested = new java.util.HashSet<>(); // contents of containers going in: not on the new edge
        for (rSf m : sel) for (rSf inner : descendants(m)) nested.add(inner.ax_());
        Container c = ContainerOps.renameMembers(ContainerOps.encapsulate(draft, ContainerOps.without(new LiveGraph(graph), nested)), keys);
        if (scope != null) c.parentContainerId = scope.container().containerId;
        int inputs = c.inputs.stream().mapToInt(p -> p.internalTargets().size()).sum();
        int rows = BoxPlacer.rows(inputs, c.outputs.size(), 0);

        List<Cells> inside = new ArrayList<>(), outside = new ArrayList<>();
        for (Object o : graph.cg_().toList()) {
            if (!(o instanceof rSf m)) continue;
            if (sel.contains(m)) inside.add(cells(m));
            else if (scope == null && Canvases.hidden(graph).contains(m)) continue; // parked members are no obstacle
            else outside.add(cells(m)); // inside a window every other module, parked or not, is in the way
        }
        Cells spot = BoxPlacer.place(3, rows, inside, outside);
        // The members keep their layout and go to a free block of the parking band. Containers among them keep their
        // contents where they are parked: only their stored places change.
        List<Cells> taken = taken(graph, sel);
        if (scope != null) taken.add(new Cells(spot.x(), spot.y(), 3, rows)); // the new container stands in the band too
        Cells block = Parking.bounds(inside);
        Cells to = Parking.spot(block.columns(), block.rows(), patchBottom(graph), taken);
        int dx = to.x() - block.x(), dy = to.y() - block.y();

        // Bitwig loads the module's file, then calls back before anything is inserted. All edits happen there, between MRY(name)
        // and tp2(), because one undo step has to begin and end within one event.
        String[] files = { ContainerModule.file().getPath() };
        graph.cb_().cfM(files, new Loader(error -> {
            ContainerActions.MOD.log("could not load the Container module", error);
            done.accept(null);
        }, module -> {
            boolean ok = false;
            graph.MRY("Encapsulate");
            try {
                module.Hnt(spot.x()); // Hnt: the column
                module.TtY(spot.y()); // TtY: the row
                graph.FzB((JXO) module); // add it to the graph
                if (module.E1b() != rows) module.OzW(rows); // OzW: the height in cells
                for (rSf m : sel) {
                    String key = keys.get(m.ax_());
                    setTag(m, Membership.tag(c.containerId, key));
                    c.park(key, new Container.Parked(m.FzB() + dx - spot.x(), m.UNj() + dy - spot.y(), m.QOl().hUR()));
                }
                c.setArea(to.x() - spot.x(), to.y() - spot.y()); // stays the place for new modules when all members are gone
                ContainerModule.setData(module, c.toJson());
                Canvases.changed(graph); // from here the members count as hidden, so the patch is measured without them
                for (rSf m : sel) {
                    m.Hnt(m.FzB() + dx);
                    m.TtY(m.UNj() + dy);
                    rebase(m, dx, dy); // a container's contents stay where they are parked
                }
                if (scope != null) { // made inside a container's window: it is a member of that container now
                    Container outer = scope.container().copy();
                    String key = ContainerOps.enroll(outer, new Container.Parked(module.FzB() - scope.module().FzB(),
                            module.UNj() - scope.module().UNj(), module.QOl().hUR()));
                    setTag(module, Membership.tag(outer.containerId, key));
                    ContainerModule.setData(scope.module(), outer.toJson());
                }
                ok = true;
                Canvases.refresh(graph);
                Canvases.select(graph, module);
            } catch (Throwable t) {
                ContainerActions.MOD.log("encapsulate failed", t);
            } finally {
                graph.tp2();
            }
            done.accept(ok ? c : null);
        }));
    }

    /** Every module inside a container module, at any depth. Empty for a plain module. */
    static java.util.Set<rSf> descendants(rSf module) {
        java.util.Set<rSf> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        Canvases.Live live = Canvases.current(module);
        if (live == null) return out;
        java.util.ArrayDeque<rSf> queue = new java.util.ArrayDeque<>(live.members().values());
        while (!queue.isEmpty()) {
            rSf m = queue.poll();
            if (!out.add(m)) continue;
            Canvases.Live inner = Canvases.current(m);
            if (inner != null) queue.addAll(inner.members().values());
        }
        return out;
    }

    /** Every module inside, at any depth, each with the container that directly holds it. */
    private static Map<rSf, Canvases.Live> withinMap(Canvases.Live live) {
        Map<rSf, Canvases.Live> out = new LinkedHashMap<>();
        java.util.ArrayDeque<Canvases.Live> queue = new java.util.ArrayDeque<>();
        queue.add(live);
        while (!queue.isEmpty()) {
            Canvases.Live d = queue.poll();
            for (rSf m : d.members().values()) {
                if (out.putIfAbsent(m, d) != null) continue;
                Canvases.Live inner = Canvases.current(m);
                if (inner != null) queue.add(inner);
            }
        }
        return out;
    }

    /** Loads a module file through the document, as Bitwig does for its module palette. */
    private static final class Loader extends bTA {
        private final Consumer<rSf> onLoaded;

        Loader(Consumer<Exception> onError, Consumer<rSf> onLoaded) {
            super(new oRV() {
                @Override public void cfM(Object inserted) {}
                @Override public void cfM(Exception error) { onError.accept(error); }
            });
            this.onLoaded = onLoaded;
        }

        @Override
        public void cfM(IG1 loaded, oRV ignored) { // the loaded modules, not inserted yet
            onLoaded.accept((rSf) loaded.FzB().get(0));
        }
    }

    /** Brings a container's modules back, laid out as before next to where the container is, and removes the container. */
    static void unpack(Canvases.Live live) {
        IcG graph = live.module().sut();
        if (graph == null) return; // deleted meanwhile
        List<rSf> members = new ArrayList<>(live.members().values());
        List<Cells> group = new ArrayList<>(), visible = new ArrayList<>();
        int left = members.stream().mapToInt(m -> m.FzB()).min().orElse(0);
        int top = members.stream().mapToInt(m -> m.UNj()).min().orElse(0);
        for (rSf m : members) {
            group.add(new Cells(live.module().FzB() + m.FzB() - left, live.module().UNj() + m.UNj() - top, m.HL(), m.E1b()));
        }
        for (Object o : Canvases.visible(graph, graph.cg_().toList())) {
            if (o instanceof rSf m && m != live.module()) visible.add(cells(m));
        }
        List<Cells> to = group.isEmpty() ? group : BoxPlacer.place(group, visible);
        graph.MRY("Unpack Container");
        try {
            graph.cfM((JXO) live.module()); // remove the Container module first: its cells get free
            for (int i = 0; i < members.size(); i++) {
                rSf m = members.get(i);
                int dx = to.get(i).x() - m.FzB(), dy = to.get(i).y() - m.UNj();
                m.Hnt(to.get(i).x());
                m.TtY(to.get(i).y());
                rebase(m, dx, dy); // a container's contents stay where they are parked
            }
        } finally {
            try {
                Canvases.refresh(graph); // inside the step: what it writes is undone with it
            } finally {
                graph.tp2();
            }
        }
    }

    private static Cells cells(rSf m) {
        return new Cells(m.FzB(), m.UNj(), m.HL(), m.E1b());
    }

    /** A port on a container's edge: the member's port, the port outside it is connected to (null: none), and its place in the panel's order. */
    record Port(String label, MN1 inside, MN1 outside, Runnable remove, String order) {}

    /** A port candidate: its real port, its stored label (null: none), the container whose data manages it, and its pass-through fingerprint. */
    private record Candidate(MN1 port, String label, Canvases.Live owner, String fid) {}

    /**
     * The container's inputs: every port inside it a cable from outside can reach — stored ports of it and of the
     * containers inside it, plus member inputs already fed from outside. One per internal port.
     */
    static List<Port> inputs(Canvases.Live live) {
        Map<rSf, Canvases.Live> within = withinMap(live);
        Map<Object, Candidate> ports = new LinkedHashMap<>();
        for (Canvases.Live d : descendantLives(live)) {
            for (Container.InputPort p : d.container().inputs) {
                if (d != live && !promoted(live).contains(fid(d.container(), p.id(), true))) continue;
                for (Container.Target t : p.internalTargets()) {
                    cXR in = input(d.members().get(t.nodeId()), t.portKey());
                    if (in != null) ports.putIfAbsent(in, new Candidate((MN1) in, p.label(), d, d == live ? null : fid(d.container(), p.id(), true)));
                }
            }
        }
        for (Map.Entry<rSf, Canvases.Live> e : within.entrySet()) {
            for (Object o : e.getKey().BBT().toList()) {
                if (o instanceof cXR in && in.Scv() != null && !within.containsKey(sourceModule(in.Scv())))
                    ports.putIfAbsent(in, new Candidate((MN1) in, null, e.getValue(), null));
            }
        }
        List<Port> out = new ArrayList<>();
        ports.values().forEach(c -> {
            cXR in = (cXR) c.port();
            MN1 source = in.Scv() instanceof MN1 s && !within.containsKey(sourceModule(in.Scv())) ? s : null;
            String label = c.label() == null ? "In" : c.label();
            out.add(new Port(jack(c.owner(), c.port(), name(c.port(), label)), c.port(), source, c.fid() != null ? () -> unroute(live, c.port(), true, c.fid()) : () -> remove(c.owner(), c.port(), true), orderFid(live, c.port(), true)));
        });
        return sortByOrder(live, out);
    }

    /** The container's outputs: the stored sources of it and the containers inside it, plus member outputs feeding outside. */
    static List<Port> outputs(Canvases.Live live) {
        Map<rSf, Canvases.Live> within = withinMap(live);
        Map<Object, Candidate> ports = new LinkedHashMap<>();
        for (Canvases.Live d : descendantLives(live)) {
            for (Container.OutputPort p : d.container().outputs) {
                if (d != live && !promoted(live).contains(fid(d.container(), p.id(), false))) continue;
                Container.Target t = p.internalSource();
                xOa source = t == null ? null : output(d.members().get(t.nodeId()), t.portKey());
                if (source != null) ports.putIfAbsent(source, new Candidate((MN1) source, p.label(), d, d == live ? null : fid(d.container(), p.id(), false)));
            }
        }
        Map<Object, MN1> fed = fedOutside(live, within);
        for (Object source : fed.keySet()) {
            rSf module = sourceModule((xOa) source);
            Canvases.Live owner = module == null ? null : within.get(module);
            if (owner != null) ports.putIfAbsent((MN1) source, new Candidate((MN1) source, null, owner, null));
        }
        List<Port> out = new ArrayList<>();
        ports.values().forEach(c -> {
            String label = c.label() == null ? "Out" : c.label();
            out.add(new Port(jack(c.owner(), c.port(), name(c.port(), label)), c.port(), fed.get(c.port()), c.fid() != null ? () -> unroute(live, c.port(), false, c.fid()) : () -> remove(c.owner(), c.port(), false), orderFid(live, c.port(), false)));
        });
        return sortByOrder(live, out);
    }

    /** A port's place in this container's panel: owner container, member key, port name and direction. */
    private static String orderFid(Canvases.Live live, MN1 port, boolean input) {
        if (!(port.IwV(rSf.class) instanceof rSf m)) return null;
        Canvases.Live owner = withinMap(live).get(m);
        if (owner == null) return null;
        String key = keyOf(owner, m);
        return owner.container().containerId + "|" + key + "|" + portKey(port) + "|" + (input ? "i" : "o");
    }

    /** This container's remembered port order (extra: "portOrder"). */
    private static List<String> portOrder(Canvases.Live live) {
        Object v = live.container().extra.get("portOrder");
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> l) for (Object o : l) if (o instanceof String s) out.add(s);
        return out;
    }

    /** Ports in the order they first appeared on this container's panel; newcomers at the bottom. */
    private static List<Port> sortByOrder(Canvases.Live live, List<Port> ports) {
        Map<String, Integer> order = new java.util.HashMap<>();
        List<String> seq = portOrder(live);
        for (int i = 0; i < seq.size(); i++) order.put(seq.get(i), i);
        ports.sort(java.util.Comparator.comparingInt(p -> p.order() == null ? Integer.MAX_VALUE : order.getOrDefault(p.order(), Integer.MAX_VALUE)));
        return ports;
    }

    /**
     * Remembers the order ports first appeared on this container's panel: keeps surviving entries, appends new
     * ones at the bottom, forgets ports that are gone (so a re-added port lands at the bottom again).
     */
    static void syncPortOrder(Canvases.Live live) {
        List<String> present = new ArrayList<>();
        for (Port p : inputs(live)) if (p.order() != null) present.add(p.order());
        for (Port p : outputs(live)) if (p.order() != null) present.add(p.order());
        List<String> next = new ArrayList<>(portOrder(live));
        next.retainAll(present);
        for (String f : present) if (!next.contains(f)) next.add(f);
        if (!next.equals(portOrder(live))) {
            Canvases.Live fresh = Canvases.current(live.module());
            if (fresh != null) live = fresh;
            Container c = live.container().copy();
            c.extra.put("portOrder", next);
            ContainerModule.setData(live.module(), c.toJson());
        }
    }

    /** Member outputs that feed modules outside, each with the first input it feeds there. */
    private static Map<Object, MN1> fedOutside(Canvases.Live live, Map<rSf, Canvases.Live> within) {
        Map<Object, MN1> fed = new LinkedHashMap<>();
        for (Object o : live.module().sut().cg_().toList()) {
            if (!(o instanceof rSf m) || within.containsKey(m)) continue;
            for (Object p : m.BBT().toList()) {
                if (p instanceof cXR in && in.Scv() != null && within.containsKey(sourceModule(in.Scv()))) fed.putIfAbsent(in.Scv(), (MN1) in);
            }
        }
        return fed;
    }

    private static rSf sourceModule(xOa port) {
        return port.IwV(rSf.class) instanceof rSf m ? m : null;
    }

    /**
     * A port of a container inside that is wired across this container's edge joins this container's pass-through
     * list, so it stays listed (and keeps its place) even when the outside wire is later removed.
     */
    static void promoteCrossing(Canvases.Live live) {
        Map<rSf, Canvases.Live> within = withinMap(live);
        java.util.Set<String> pts = promoted(live);
        boolean changed = false;
        for (Canvases.Live d : descendantLives(live)) {
            if (d == live) continue;
            for (Container.OutputPort p : d.container().outputs) {
                String f = fid(d.container(), p.id(), false);
                if (pts.contains(f) || p.internalSource() == null) continue;
                xOa source = output(d.members().get(p.internalSource().nodeId()), p.internalSource().portKey());
                if (source != null && feedsOutside(live.module().sut(), source, within)) { pts.add(f); changed = true; }
            }
            for (Container.InputPort p : d.container().inputs) {
                String f = fid(d.container(), p.id(), true);
                if (pts.contains(f)) continue;
                for (Container.Target t : p.internalTargets()) {
                    cXR in = input(d.members().get(t.nodeId()), t.portKey());
                    if (in != null && in.Scv() != null && !within.containsKey(sourceModule(in.Scv()))) { pts.add(f); changed = true; break; }
                }
            }
        }
        if (changed) {
            Canvases.Live fresh = Canvases.current(live.module());
            if (fresh != null) live = fresh;
            Container c = live.container().copy();
            java.util.Set<String> now = promoted(live);
            now.addAll(pts);
            c.extra.put("passThrough", new ArrayList<>(now));
            ContainerModule.setData(live.module(), c.toJson());
        }
    }

    /** Does this output feed an input on a module outside the container? */
    private static boolean feedsOutside(IcG graph, xOa source, Map<rSf, Canvases.Live> within) {
        if (graph == null) return false;
        for (Object m : graph.cg_().toList()) {
            if (!(m instanceof rSf mod) || within.containsKey(mod)) continue;
            for (Object p : mod.BBT().toList())
                if (p instanceof cXR in && in.Scv() == source) return true;
        }
        return false;
    }

    /** A pass-through fingerprint: which port of which container a container inside shows on its own edge. */
    private static String fid(Container owner, String portId, boolean input) {
        return owner.containerId + "|" + portId + "|" + (input ? "i" : "o");
    }

    /**
     * Takes a port of a container inside off this container's edge: disconnects the wires crossing this container's
     * boundary and stops showing it here. The port itself, and wires staying inside, are untouched.
     */
    private static void unroute(Canvases.Live live, MN1 port, boolean input, String f) {
        IcG graph = live.module().sut();
        if (graph == null) return;
        Map<rSf, Canvases.Live> within = withinMap(live);
        graph.MRY(input ? "Remove Container Input" : "Remove Container Output");
        try {
            if (input) {
                if (port instanceof cXR in && in.Scv() != null && !within.containsKey(sourceModule(in.Scv()))) in.MRY((xOa) null);
            } else {
                for (Object o : graph.cg_().toList()) {
                    if (!(o instanceof rSf m) || within.containsKey(m)) continue;
                    for (Object p : m.BBT().toList()) if (p instanceof cXR in && in.Scv() == port) in.MRY((xOa) null);
                }
            }
            unpromote(live, f);
        } finally {
            try {
                Canvases.refresh(graph); // inside the step: what it writes is undone with it
            } finally {
                graph.tp2();
            }
        }
    }

    /** Stops showing a port of a container inside on this container's edge; the port itself stays. */
    private static void unpromote(Canvases.Live live, String f) {
        java.util.Set<String> pts = promoted(live);
        if (!pts.remove(f)) return;
        Container c = live.container().copy();
        c.extra.put("passThrough", new ArrayList<>(pts));
        ContainerModule.setData(live.module(), c.toJson());
        Canvases.schedule(live.module().sut());
    }

    /** The port fingerprints this container shows from the containers inside it (extra: "passThrough"). */
    private static java.util.Set<String> promoted(Canvases.Live live) {
        Object v = live.container().extra.get("passThrough");
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        if (v instanceof List<?> l) for (Object o : l) if (o instanceof String s) out.add(s);
        return out;
    }

    /** Every container inside, at any depth, each once. */
    private static List<Canvases.Live> descendantLives(Canvases.Live live) {
        List<Canvases.Live> out = new ArrayList<>();
        java.util.Set<Canvases.Live> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.ArrayDeque<Canvases.Live> queue = new java.util.ArrayDeque<>();
        queue.add(live);
        while (!queue.isEmpty()) {
            Canvases.Live d = queue.poll();
            if (!seen.add(d)) continue;
            out.add(d);
            for (rSf m : d.members().values()) {
                Canvases.Live inner = Canvases.current(m);
                if (inner != null) queue.add(inner);
            }
        }
        return out;
    }

    /** A port's own name, e.g. "Gate In", unless the container's port was named. */
    private static String name(MN1 port, String label) {
        if (!label.matches("(In|Out)( \\d+)?")) return label;
        String own = port.av_() == null ? null : port.av_().f_();
        return own == null || own.isBlank() ? label : own;
    }

    /** A cable from a member's port was dropped on the container's edge: gives the port a jack on its owner. Part of the drag's undo step. */
    static void expose(Canvases.Live live, MN1 port, boolean input) {
        rSf member = (rSf) port.IwV(rSf.class);
        Canvases.Live owner = withinMap(live).get(member);
        if (owner == null) return;
        Canvases.Live shown = live;
        live = owner;
        String key = keyOf(live, member);
        if (key == null) return;
        Container c = live.container().copy();
        if (!c.isMember(key)) { // added in the window: from now on a full member
            key = enroll(live, c, member);
        }
        Container.Target target = new Container.Target(key, portKey(port));
        c = ContainerOps.expose(c, input, target, name(port, input ? "In" : "Out"));
        ContainerModule.setData(live.module(), c.toJson());
        if (owner != shown) { // dropped on an outer edge: the inner port shows there too, until routed or removed
            String id = portIdOf(c, key, target.portKey(), input);
            if (id != null) {
                Container pc = shown.container().copy();
                java.util.Set<String> pts = promoted(shown);
                pts.add(fid(c, id, input));
                pc.extra.put("passThrough", new ArrayList<>(pts));
                ContainerModule.setData(shown.module(), pc.toJson());
            }
        }
        resize(live, BoxPlacer.rows(inputs(live).size() + (input ? 1 : 0), outputs(live).size() + (input ? 0 : 1), live.container().macros.size()));
        Canvases.schedule(live.module().sut());
    }

    /** Takes a port off the container and disconnects it from everything outside, in one undo step. */
    private static void remove(Canvases.Live live, MN1 port, boolean input) {
        IcG graph = live.module().sut();
        if (graph == null) return;
        Map<rSf, Canvases.Live> within = withinMap(live);
        graph.MRY(input ? "Remove Container Input" : "Remove Container Output");
        try {
            if (input) {
                if (port instanceof cXR in && in.Scv() != null && !within.containsKey(sourceModule(in.Scv()))) in.MRY((xOa) null);
            } else {
                for (Object o : graph.cg_().toList()) {
                    if (!(o instanceof rSf m) || within.containsKey(m)) continue;
                    for (Object p : m.BBT().toList()) if (p instanceof cXR in && in.Scv() == port) in.MRY((xOa) null);
                }
            }
            String key = keyOf(live, (rSf) port.IwV(rSf.class));
            String portId = key == null ? null : portIdOf(live.container(), key, portKey(port), input);
            Container c = key == null ? live.container() : ContainerOps.conceal(live.container(), input, new Container.Target(key, portKey(port)));
            if (c != live.container()) {
                ContainerModule.setData(live.module(), c.toJson());
                resize(live, BoxPlacer.rows(Math.max(0, inputs(live).size() - (input ? 1 : 0)), Math.max(0, outputs(live).size() - (input ? 0 : 1)), c.macros.size()));
            }
            if (portId != null) { // no container above keeps showing a port that is gone
                for (Canvases.Live p = parentLive(live); p != null; p = parentLive(p)) {
                    java.util.Set<String> pts = promoted(p);
                    if (pts.remove(fid(live.container(), portId, input))) {
                        Container pc = p.container().copy();
                        pc.extra.put("passThrough", new ArrayList<>(pts));
                        ContainerModule.setData(p.module(), pc.toJson());
                    }
                }
            }
        } finally {
            try {
                Canvases.refresh(graph); // inside the step: what it writes is undone with it
            } finally {
                graph.tp2();
            }
        }
    }

    private static String keyOf(Canvases.Live live, rSf member) {
        for (Map.Entry<String, rSf> e : live.members().entrySet()) if (e.getValue() == member) return e.getKey();
        return null;
    }

    /** The stored id of the port on {@code key}/{@code portKey}, or null. */
    private static String portIdOf(Container c, String key, String portKey, boolean input) {
        if (input) {
            for (Container.InputPort p : c.inputs) for (Container.Target t : p.internalTargets())
                if (t.nodeId().equals(key) && t.portKey().equals(portKey)) return p.id();
        } else {
            for (Container.OutputPort p : c.outputs) {
                Container.Target t = p.internalSource();
                if (t != null && t.nodeId().equals(key) && t.portKey().equals(portKey)) return p.id();
            }
        }
        return null;
    }

    /** The container holding this one, or null. */
    private static Canvases.Live parentLive(Canvases.Live live) {
        String pid = live.container().parentContainerId;
        IcG graph = live.module().sut();
        if (pid == null || graph == null) return null;
        for (Object o : graph.cg_().toList()) {
            if (o instanceof rSf m && ContainerModule.is(m)) {
                Canvases.Live p = Canvases.current(m);
                if (p != null && pid.equals(p.container().containerId)) return p;
            }
        }
        return null;
    }

    private static String portKey(MN1 port) {
        return port instanceof cXR in ? in.ax_() : ((xOa) port).ax_();
    }

    /** A member's parameter that can be a knob: Bitwig's parameter object and where it is. */
    record Knob(String label, uN3 parameter, String key, String name) {}

    /** Every knob parameter inside, by module. */
    static Map<String, List<Knob>> knobs(Canvases.Live live) {
        Map<String, List<Knob>> out = new LinkedHashMap<>();
        live.members().forEach((key, m) -> {
            List<Knob> knobs = new ArrayList<>();
            for (Object o : m.tB1().toList()) if (knob(key, o) instanceof Knob k) knobs.add(k);
            if (knobs.isEmpty()) return;
            String title = memberName(m);
            String unique = title;
            for (int i = 2; out.containsKey(unique); i++) unique = title + " " + i;
            out.put(unique, knobs);
        });
        return out;
    }

    /** A member's name as shown: its title, or its module type when untitled. */
    private static String memberName(rSf m) {
        return m.Hnt().getValue() instanceof String s && !s.isBlank() ? s : m.QOl().hUR();
    }

    /** "Module · Port" for a member's port; the bare port name when the member is gone. */
    private static String jack(Canvases.Live live, MN1 port, String portName) {
        rSf member = port.IwV(rSf.class) instanceof rSf m ? m : null;
        if (member == null || !live.members().containsValue(member)) return portName;
        return memberName(member) + " · " + portName;
    }

    /** Decimal and whole-number parameters (hSh, VR3), as Bitwig's own panels make knobs for. */
    private static Knob knob(String key, Object parameter) {
        if (!(parameter instanceof hSh || parameter instanceof VR3) || !(parameter instanceof uN3 p)) return null;
        String label = p.av_() == null ? "" : p.av_().f_();
        return new Knob(label == null || label.isBlank() ? p.ax_() : label, p, key, p.ax_());
    }

    /** The container's knobs, in order. Those whose module is gone are left out. */
    static List<Knob> macros(Canvases.Live live) {
        List<Knob> out = new ArrayList<>();
        for (Container.Macro macro : live.container().macros) {
            rSf m = live.members().get(macro.nodeId());
            if (m == null) continue;
            for (Object o : m.tB1().toList()) {
                if (knob(macro.nodeId(), o) instanceof Knob k && k.name().equals(macro.paramKey())) {
                    out.add(k);
                    break;
                }
            }
        }
        return out;
    }

    /** Puts these knobs on the container, in one undo step. */
    static void setMacros(Canvases.Live live, List<Knob> knobs) {
        IcG graph = live.module().sut();
        if (graph == null) return;
        Container c = live.container().copy();
        graph.MRY("Set Container Knobs");
        try {
            Map<String, String> keys = new LinkedHashMap<>();
            List<Container.Target> targets = new ArrayList<>();
            for (Knob k : knobs) { // a module added in the window becomes a full member now
                String key = keys.computeIfAbsent(k.key(), was -> c.isMember(was) ? was : enroll(live, c, live.members().get(was)));
                targets.add(new Container.Target(key, k.name()));
            }
            Container n = ContainerOps.setMacros(c, targets, knobs.stream().map(Knob::label).toList());
            ContainerModule.setData(live.module(), n.toJson());
            resize(live, BoxPlacer.rows(inputs(live).size(), outputs(live).size(), knobs.size()));
        } finally {
            try {
                Canvases.refresh(graph); // inside the step: what it writes is undone with it
            } finally {
                graph.tp2();
            }
        }
    }

    private static String enroll(Canvases.Live live, Container c, rSf member) {
        String key = ContainerOps.enroll(c, new Container.Parked(member.FzB() - live.module().FzB(), member.UNj() - live.module().UNj(), member.QOl().hUR()));
        setTag(member, Membership.tag(c.containerId, key));
        return key;
    }

    /** Grows the container so its face's content fits inside; moves it if the growth would cover a module. */
    static void grow(Canvases.Live live, int rows) {
        rSf module = live.module();
        if (!GROWING.add(module)) return; // already on its way
        // Not here: this runs while the face is drawn, outside any undo step. An undo step of its own, one event later.
        bitwig.obf.dpN.TVZ().runAsNextEvent(() -> {
            GROWING.remove(module);
            IcG graph = module.sut();
            if (graph == null) return; // deleted meanwhile
            int target = module.E1b() + rows;
            graph.MRY("Fit Container");
            try {
                resize(live, target);
            } finally {
                try {
                    Canvases.refresh(graph); // inside the step: what it writes is undone with it
                } finally {
                    graph.tp2();
                }
            }
        });
    }

    private static final java.util.Set<rSf> GROWING = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /** Changes the container's height. If it would cover a visible module it moves to the nearest free place; its contents stay parked. */
    private static void resize(Canvases.Live live, int rows) {
        rSf module = live.module();
        if (module.E1b() == rows) return;
        IcG graph = module.sut();
        List<Cells> visible = new ArrayList<>();
        for (Object o : Canvases.visible(graph, graph.cg_().toList())) if (o instanceof rSf m && m != module) visible.add(cells(m));
        Cells from = new Cells(module.FzB(), module.UNj(), module.HL(), rows);
        Cells to = BoxPlacer.place(List.of(from), visible).get(0);
        module.OzW(rows); // OzW: the height in cells
        int dx = to.x() - from.x(), dy = to.y() - from.y();
        if (dx == 0 && dy == 0) return;
        module.Hnt(to.x());
        module.TtY(to.y());
        rebase(module, dx, dy); // the members stay where they are parked
    }

    /** A Container module moved by dx, dy while its members stayed: its stored places follow, so they still point at them. */
    private static void rebase(rSf module, int dx, int dy) {
        if ((dx == 0 && dy == 0) || !ContainerModule.is(module)) return;
        String text = ContainerModule.data(module);
        if (text.isBlank()) return; // a new Container without data yet
        Container c = Container.fromJson(text);
        c.shift(-dx, -dy);
        ContainerModule.setData(module, c.toJson());
    }

    /** The cells parking keeps clear of: every parked module except {@code moving}, and the areas of empty containers. */
    private static List<Cells> taken(IcG graph, java.util.Collection<rSf> moving) {
        List<Cells> out = new ArrayList<>();
        java.util.Set<Object> hidden = Canvases.hidden(graph);
        for (Object o : graph.cg_().toList()) if (o instanceof rSf m && hidden.contains(m) && !moving.contains(m)) out.add(cells(m));
        for (Canvases.Live l : Canvases.containers(graph)) {
            Container.Parked area = l.container().area();
            if (l.members().isEmpty() && area != null) out.add(new Cells(l.module().FzB() + area.dx(), l.module().UNj() + area.dy(), 6, 2));
        }
        return out;
    }

    /** The row below the lowest module of the patch itself, parked ones not counted. */
    private static int patchBottom(IcG graph) {
        int bottom = 0;
        java.util.Set<Object> hidden = Canvases.hidden(graph);
        for (Object o : graph.cg_().toList()) if (o instanceof rSf m && !hidden.contains(m)) bottom = Math.max(bottom, m.UNj() + m.E1b());
        return bottom;
    }

    /** Gives a new Container from the module list its data, so modules can go into it. */
    static void initialize(rSf module) {
        IcG graph = module.sut();
        Cells to = Parking.spot(6, 2, patchBottom(graph), taken(graph, List.of()));
        Container c = new Container();
        c.containerId = Ids.next("c");
        c.name = ContainerModule.NAME;
        c.setArea(to.x() - module.FzB(), to.y() - module.UNj());
        graph.MRY("Open Container");
        try {
            ContainerModule.setData(module, c.toJson());
        } finally {
            try {
                Canvases.refresh(graph); // inside the step: what it writes is undone with it
            } finally {
                graph.tp2();
            }
        }
    }

    private static cXR input(rSf m, String port) {
        if (m == null) return null;
        for (Object o : m.BBT().toList()) if (o instanceof cXR p && port.equals(p.ax_())) return p;
        return null;
    }

    private static xOa output(rSf m, String port) {
        if (m == null) return null;
        for (Object o : m.Cuu().toList()) if (o instanceof xOa p && port.equals(p.ax_())) return p;
        return null;
    }

    /** FlatGraph over one live Grid graph; edge ports are addressed by port names (ax_). */
    static final class LiveGraph implements FlatGraph {
        private final IcG graph;
        private final Map<String, rSf> byId = new LinkedHashMap<>();

        LiveGraph(IcG graph) {
            this.graph = graph;
            for (Object o : graph.cg_().toList()) if (o instanceof rSf m) byId.put(m.ax_(), m);
        }

        @Override
        public List<Node> nodes() {
            List<Node> out = new ArrayList<>();
            for (rSf m : byId.values()) out.add(new Node(m.ax_(), typeName(m), m.FzB(), m.UNj()));
            return out;
        }

        @Override
        public List<Edge> edges() {
            List<Edge> out = new ArrayList<>();
            for (rSf m : byId.values()) {
                for (Object p : m.BBT().toList()) {
                    if (!(p instanceof cXR input)) continue;
                    xOa source = input.Scv();
                    if (source == null) continue;
                    Object from = source.IwV(rSf.class);
                    if (!(from instanceof rSf fm)) continue;
                    out.add(new Edge(fm.ax_(), source.ax_(), m.ax_(), input.ax_()));
                }
            }
            return out;
        }

        @Override
        public void connect(Edge e) {
            xOa out = output(byId.get(e.fromNode()), e.fromPort());
            cXR in = input(byId.get(e.toNode()), e.toPort());
            if (out == null || in == null) throw new IllegalArgumentException("no such port: " + e);
            in.MRY(out);
        }

        @Override
        public void disconnect(Edge e) {
            cXR in = input(byId.get(e.toNode()), e.toPort());
            if (in != null) in.MRY((xOa) null);
        }

        @Override
        public void removeNode(String nodeId) {
            rSf m = byId.get(nodeId);
            if (m != null) graph.cfM(List.of(m));
        }

        private static String typeName(rSf m) {
            String type = m.QOl().hUR(); // the module's type name, e.g. "LFO"
            return type == null || type.isEmpty() ? "Module" : type;
        }
    }
}
