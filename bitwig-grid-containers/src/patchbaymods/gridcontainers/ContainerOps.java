package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import patchbaymods.gridcontainers.Container.InputPort;
import patchbaymods.gridcontainers.Container.InvalidContainerException;
import patchbaymods.gridcontainers.Container.Macro;
import patchbaymods.gridcontainers.Container.OutputPort;
import patchbaymods.gridcontainers.Container.PendingEdge;
import patchbaymods.gridcontainers.Container.Pos;
import patchbaymods.gridcontainers.Container.RemoteControls;
import patchbaymods.gridcontainers.Container.Target;
import patchbaymods.gridcontainers.FlatGraph.Edge;
import patchbaymods.gridcontainers.FlatGraph.Node;

/**
 * Headless container commands (design doc §3, §4, §6.3). Real DSP edges are never rewritten: encapsulated modules
 * stay in the flat graph and external edges stay attached to their internal targets. Graph mutations (port
 * disconnect, cascade delete) are returned as plans so the adapter can apply them inside one undo transaction.
 */
public final class ContainerOps {
    private ContainerOps() {}

    /** A new container from the selected members. Scans the boundary; keeps label/signalKind overrides from draft ports by index. */
    /**
     * The graph without the cables that touch {@code hidden}: the contents of containers being put into a new one.
     * Such a cable either stays inside the new container, or already belongs to a port of the inner container,
     * which is promoted to the new container's edge on its own. Either way it is no port of the new container.
     */
    public static FlatGraph without(FlatGraph graph, java.util.Set<String> hidden) {
        if (hidden.isEmpty()) return graph;
        return new FlatGraph() {
            @Override public List<Node> nodes() { return graph.nodes(); }
            @Override public List<Edge> edges() {
                return graph.edges().stream().filter(e -> !hidden.contains(e.fromNode()) && !hidden.contains(e.toNode())).toList();
            }
            @Override public void connect(Edge edge) { graph.connect(edge); }
            @Override public void disconnect(Edge edge) { graph.disconnect(edge); }
            @Override public void removeNode(String nodeId) { graph.removeNode(nodeId); }
        };
    }

    public static Container encapsulate(Container draft, FlatGraph graph) {
        if (draft.memberNodeIds.isEmpty()) throw new InvalidContainerException("select at least one module");
        List<Node> nodes = new ArrayList<>();
        for (String id : draft.memberNodeIds) {
            Node n = find(graph.nodes(), id);
            if (n == null) throw new InvalidContainerException("member not in graph: " + id);
            nodes.add(n);
        }
        Container c = draft.copy();
        if (c.containerId == null || c.containerId.isBlank()) c.containerId = Ids.next("c");
        if (c.name == null || c.name.isBlank()) c.name = "Container";
        if (c.remoteControls == null) c.remoteControls = new RemoteControls(true, null, c.name, "devicePageRef");
        if (c.remoteControls.devicePageId() == null || c.remoteControls.devicePageId().isBlank()) {
            c.remoteControls = new RemoteControls(c.remoteControls.exposeAsDevicePage(), Ids.next("rc-page"),
                    c.remoteControls.pageTitle() == null || c.remoteControls.pageTitle().isBlank() ? c.name : c.remoteControls.pageTitle(),
                    c.remoteControls.bindingMode());
        }
        BoundaryScanner.Boundary boundary = BoundaryScanner.scan(c.memberNodeIds, graph.edges(), () -> Ids.next("p"));
        c.inputs = new ArrayList<>();
        for (int i = 0; i < boundary.inputs().size(); i++) {
            InputPort scanned = boundary.inputs().get(i);
            InputPort override = i < draft.inputs.size() ? draft.inputs.get(i) : null;
            c.inputs.add(override == null ? scanned : new InputPort(scanned.id(), i,
                    override.label().isBlank() ? scanned.label() : override.label(),
                    override.signalKind().isBlank() ? "auto" : override.signalKind(), scanned.internalTargets()));
        }
        c.outputs = new ArrayList<>();
        for (int i = 0; i < boundary.outputs().size(); i++) {
            OutputPort scanned = boundary.outputs().get(i);
            OutputPort override = i < draft.outputs.size() ? draft.outputs.get(i) : null;
            c.outputs.add(override == null ? scanned : new OutputPort(scanned.id(), i,
                    override.label().isBlank() ? scanned.label() : override.label(),
                    override.signalKind().isBlank() ? "auto" : override.signalKind(), scanned.internalSource()));
        }
        c.position = LayoutPacker.centroid(nodes);
        c.internalLayout = LayoutPacker.relativeLayout(nodes);
        c.macros = new ArrayList<>();
        for (Macro m : draft.macros) {
            if (m.assigned() && !c.memberNodeIds.contains(m.nodeId())) {
                throw new InvalidContainerException("macro target is not a selected module: " + m.nodeId());
            }
            if (m.assigned()) c.macros.add(m);
        }
        c.pendingExternalEdges = new ArrayList<>(draft.pendingExternalEdges);
        c.validate();
        return c;
    }

    /** The same container with its members addressed by other ids ({@code ids}: old to new; every member must be in it). */
    public static Container renameMembers(Container c, Map<String, String> ids) {
        Container n = c.copy();
        n.memberNodeIds = new ArrayList<>();
        for (String id : c.memberNodeIds) n.memberNodeIds.add(renamed(ids, id));
        n.internalLayout = new LinkedHashMap<>();
        c.internalLayout.forEach((id, pos) -> n.internalLayout.put(renamed(ids, id), pos));
        n.inputs = new ArrayList<>();
        for (InputPort p : c.inputs) {
            List<Target> targets = new ArrayList<>();
            for (Target t : p.internalTargets()) targets.add(new Target(renamed(ids, t.nodeId()), t.portKey()));
            n.inputs.add(new InputPort(p.id(), p.index(), p.label(), p.signalKind(), targets));
        }
        n.outputs = new ArrayList<>();
        for (OutputPort p : c.outputs) {
            Target s = p.internalSource();
            n.outputs.add(new OutputPort(p.id(), p.index(), p.label(), p.signalKind(),
                    s == null ? null : new Target(renamed(ids, s.nodeId()), s.portKey())));
        }
        n.macros = new ArrayList<>();
        for (Macro m : c.macros) {
            n.macros.add(new Macro(m.id(), m.slotIndex(), m.label(), renamed(ids, m.nodeId()), m.paramKey(), m.min(), m.max(),
                    m.inverted(), m.rangeMode()));
        }
        n.validate();
        return n;
    }

    private static String renamed(Map<String, String> ids, String id) {
        String to = ids.get(id);
        if (to == null) throw new InvalidContainerException("no new id for " + id);
        return to;
    }

    // --- ports ---------------------------------------------------------------------------------

    public record PortChange(Container container, List<Edge> edgesRemoved) {}

    public static Container addPort(Container c, String direction, String label, String signalKind) {
        Container n = c.copy();
        boolean in = "in".equals(direction);
        if (!in && !"out".equals(direction)) throw new InvalidContainerException("direction must be in or out");
        String kind = signalKind == null || signalKind.isBlank() ? "auto" : signalKind;
        if (!Container.SIGNAL_KINDS.contains(kind)) throw new InvalidContainerException("bad signalKind " + kind);
        if (in) {
            int i = n.inputs.size();
            n.inputs.add(new InputPort(Ids.next("p"), i, label == null || label.isBlank() ? (i == 0 ? "In" : "In " + (i + 1)) : label, kind, List.of()));
        } else {
            int i = n.outputs.size();
            n.outputs.add(new OutputPort(Ids.next("p"), i, label == null || label.isBlank() ? (i == 0 ? "Out" : "Out " + (i + 1)) : label, kind, null));
        }
        n.validate();
        return n;
    }

    /**
     * Removes a port and returns the real DSP edges to disconnect with it: external edges into the input's targets,
     * or from the output's internal source, plus any pending (virtual) edges for that port. Surviving ports keep ids.
     */
    public static PortChange removePort(Container c, String portId, FlatGraph graph) {
        Container n = c.copy();
        List<Edge> removed = new ArrayList<>();
        InputPort in = c.input(portId);
        OutputPort out = c.output(portId);
        if (in != null) {
            for (Target t : in.internalTargets()) {
                for (Edge e : graph.edges()) {
                    if (e.toNode().equals(t.nodeId()) && e.toPort().equals(t.portKey())
                            && !c.isMember(e.fromNode())) removed.add(e);
                }
            }
            n.inputs.removeIf(p -> p.id().equals(portId));
            reindexInputs(n);
        } else if (out != null) {
            if (out.internalSource() != null) {
                for (Edge e : graph.edges()) {
                    if (e.fromNode().equals(out.internalSource().nodeId()) && e.fromPort().equals(out.internalSource().portKey())
                            && !c.isMember(e.toNode())) removed.add(e);
                }
            }
            n.outputs.removeIf(p -> p.id().equals(portId));
            reindexOutputs(n);
        } else {
            throw new InvalidContainerException("port not found: " + portId);
        }
        n.pendingExternalEdges.removeIf(e -> e.portId().equals(portId));
        n.validate();
        return new PortChange(n, removed);
    }

    /** Adds a jack for a member's port. The same container if the port has one already. */
    public static Container expose(Container c, boolean input, Target port, String label) {
        if (!c.isMember(port.nodeId())) throw new InvalidContainerException("not a member: " + port.nodeId());
        for (InputPort p : c.inputs) if (input && p.internalTargets().contains(port)) return c;
        for (OutputPort p : c.outputs) if (!input && port.equals(p.internalSource())) return c;
        Container n = c.copy();
        if (input) n.inputs.add(new InputPort(Ids.next("p"), n.inputs.size(), label, "auto", List.of(port)));
        else n.outputs.add(new OutputPort(Ids.next("p"), n.outputs.size(), label, "auto", port));
        n.validate();
        return n;
    }

    /** Takes a member's port off the container. The same container if the port has no jack of its own. */
    public static Container conceal(Container c, boolean input, Target port) {
        Container n = c.copy();
        if (input) {
            n.inputs = new ArrayList<>();
            for (InputPort p : c.inputs) {
                List<Target> left = new ArrayList<>(p.internalTargets());
                left.remove(port);
                if (!left.isEmpty() || p.internalTargets().isEmpty()) n.inputs.add(new InputPort(p.id(), 0, p.label(), p.signalKind(), left));
            }
            reindexInputs(n);
        } else {
            n.outputs.removeIf(p -> port.equals(p.internalSource()));
            reindexOutputs(n);
        }
        n.pendingExternalEdges.removeIf(e -> n.input(e.portId()) == null && n.output(e.portId()) == null);
        n.validate();
        return n.toMap().equals(c.toMap()) ? c : n;
    }

    /** Makes a module that was added in the container's window a full member; returns its key. */
    public static String enroll(Container c, Container.Parked at) {
        int i = c.memberNodeIds.size() + 1;
        while (c.isMember("m" + i)) i++;
        String key = "m" + i;
        c.memberNodeIds.add(key);
        c.internalLayout.put(key, new Pos(at.dx(), at.dy()));
        c.park(key, at);
        return key;
    }

    public static Container renamePort(Container c, String portId, String label, String signalKind) {
        Container n = c.copy();
        String kind = signalKind == null || signalKind.isBlank() ? null : signalKind;
        if (kind != null && !Container.SIGNAL_KINDS.contains(kind)) throw new InvalidContainerException("bad signalKind " + kind);
        InputPort in = c.input(portId);
        if (in != null) {
            for (int i = 0; i < n.inputs.size(); i++) {
                InputPort p = n.inputs.get(i);
                if (p.id().equals(portId)) n.inputs.set(i, new InputPort(p.id(), p.index(),
                        label == null ? p.label() : label, kind == null ? p.signalKind() : kind, p.internalTargets()));
            }
        } else {
            OutputPort out = c.output(portId);
            if (out == null) throw new InvalidContainerException("port not found: " + portId);
            for (int i = 0; i < n.outputs.size(); i++) {
                OutputPort p = n.outputs.get(i);
                if (p.id().equals(portId)) n.outputs.set(i, new OutputPort(p.id(), p.index(),
                        label == null ? p.label() : label, kind == null ? p.signalKind() : kind, p.internalSource()));
            }
        }
        n.validate();
        return n;
    }

    // --- macros --------------------------------------------------------------------------------

    public static Container setMacro(Container c, int slot, String label, String nodeId, String paramKey,
                                     double min, double max, boolean inverted, String rangeMode, Supplier<String> macroIds) {
        Container n = c.copy();
        if (slot < 0 || slot >= Container.MAX_MACROS) throw new InvalidContainerException("macro slot out of range: " + slot);
        Macro existing = c.macroAt(slot);
        n.macros.removeIf(m -> m.slotIndex() == slot);
        boolean assigned = nodeId != null && !nodeId.isEmpty() && paramKey != null && !paramKey.isEmpty();
        if (assigned) {
            if (!c.isMember(nodeId)) throw new InvalidContainerException("macro target is not a member: " + nodeId);
            String id = existing != null ? existing.id() : macroIds.get();
            n.macros.add(new Macro(id, slot, label == null ? "" : label, nodeId, paramKey, min, max, inverted,
                    rangeMode == null || rangeMode.isBlank() ? "passthrough" : rangeMode));
            n.macros.sort((a, b) -> Integer.compare(a.slotIndex(), b.slotIndex()));
        }
        n.validate();
        return n;
    }

    /** Replaces all macros: one slot per target, in order. More than the container has slots for is refused. */
    public static Container setMacros(Container c, List<Target> targets, List<String> labels) {
        if (targets.size() > Container.MAX_MACROS) throw new InvalidContainerException("a container has at most " + Container.MAX_MACROS + " knobs");
        Container n = c.copy();
        n.macros = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            Target t = targets.get(i);
            Macro old = null;
            for (Macro m : c.macros) if (t.nodeId().equals(m.nodeId()) && t.portKey().equals(m.paramKey())) old = m;
            n.macros.add(old != null ? new Macro(old.id(), i, old.label(), old.nodeId(), old.paramKey(), old.min(), old.max(), old.inverted(), old.rangeMode())
                    : new Macro(Ids.next("m"), i, labels.get(i), t.nodeId(), t.portKey(), 0, 1, false, "passthrough"));
        }
        n.validate();
        return n;
    }

    // --- members -------------------------------------------------------------------------------

    /** Removes an internal module's references: member list, layout, macro targets, port mappings. Slots stay put. */
    public static Container removeMember(Container c, String nodeId) {
        if (!c.isMember(nodeId)) throw new InvalidContainerException("not a member: " + nodeId);
        Container n = c.copy();
        n.memberNodeIds.remove(nodeId);
        n.internalLayout.remove(nodeId);
        n.macros.removeIf(m -> nodeId.equals(m.nodeId()));
        n.inputs = new ArrayList<>();
        for (InputPort p : c.inputs) {
            List<Target> targets = new ArrayList<>();
            for (Target t : p.internalTargets()) if (!t.nodeId().equals(nodeId)) targets.add(t);
            n.inputs.add(new InputPort(p.id(), p.index(), p.label(), p.signalKind(), targets));
        }
        n.outputs = new ArrayList<>();
        for (OutputPort p : c.outputs) {
            Target source = p.internalSource() != null && p.internalSource().nodeId().equals(nodeId) ? null : p.internalSource();
            n.outputs.add(new OutputPort(p.id(), p.index(), p.label(), p.signalKind(), source));
        }
        if (!n.memberNodeIds.isEmpty()) n.validate();
        else n.validate();
        return n;
    }

    public record DeletePlan(List<String> nodes, List<Edge> edges) {
        /** Applies the plan to a graph (the adapter wraps this in one undo transaction). */
        public void apply(FlatGraph graph) {
            for (Edge e : edges) graph.disconnect(e);
            for (String id : nodes) graph.removeNode(id);
        }
    }

    /** Cascade delete: every member module and every edge touching one (design doc §6.3). */
    public static DeletePlan delete(Container c, FlatGraph graph) {
        List<String> nodes = new ArrayList<>();
        for (String id : c.memberNodeIds) if (find(graph.nodes(), id) != null) nodes.add(id);
        List<Edge> edges = new ArrayList<>();
        for (Edge e : graph.edges()) {
            if (c.isMember(e.fromNode()) || c.isMember(e.toNode())) edges.add(e);
        }
        return new DeletePlan(nodes, edges);
    }

    /** Unpack positions (relative layout restored at the container's position); external edges are already real. */
    public static Map<String, Pos> unpackPositions(Container c) {
        return LayoutPacker.unpackPositions(c);
    }

    private static void reindexInputs(Container c) {
        List<InputPort> out = new ArrayList<>();
        for (int i = 0; i < c.inputs.size(); i++) {
            InputPort p = c.inputs.get(i);
            out.add(new InputPort(p.id(), i, p.label(), p.signalKind(), p.internalTargets()));
        }
        c.inputs = out;
    }

    private static void reindexOutputs(Container c) {
        List<OutputPort> out = new ArrayList<>();
        for (int i = 0; i < c.outputs.size(); i++) {
            OutputPort p = c.outputs.get(i);
            out.add(new OutputPort(p.id(), i, p.label(), p.signalKind(), p.internalSource()));
        }
        c.outputs = out;
    }

    private static Node find(List<Node> nodes, String id) {
        for (Node n : nodes) if (n.id().equals(id)) return n;
        return null;
    }
}
