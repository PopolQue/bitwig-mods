package patchbaymods.gridcontainers;

import static patchbaymods.gridcontainers.TestRunner.check;
import static patchbaymods.gridcontainers.TestRunner.eq;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import patchbaymods.gridcontainers.Container.InputPort;
import patchbaymods.gridcontainers.Container.Macro;
import patchbaymods.gridcontainers.Container.Pos;
import patchbaymods.gridcontainers.Container.Target;
import patchbaymods.gridcontainers.FlatGraph.Edge;
import patchbaymods.gridcontainers.FlatGraph.Node;

/** Pure-Java tests for the container model and commands. */
public final class ContainerTest {
    /** In-memory flat graph. */
    static final class MockGraph implements FlatGraph {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();

        MockGraph node(String id, int x, int y) {
            nodes.add(new Node(id, "Module", x, y));
            return this;
        }

        MockGraph edge(String from, String fp, String to, String tp) {
            edges.add(new Edge(from, fp, to, tp));
            return this;
        }

        @Override public List<Node> nodes() { return List.copyOf(nodes); }
        @Override public List<Edge> edges() { return List.copyOf(edges); }
        @Override public void connect(Edge e) { edges.add(e); }
        @Override public void disconnect(Edge e) { edges.remove(e); }
        @Override public void removeNode(String nodeId) {
            nodes.removeIf(n -> n.id().equals(nodeId));
            edges.removeIf(e -> e.fromNode().equals(nodeId) || e.toNode().equals(nodeId));
        }
    }

    static MockGraph graph() {
        return new MockGraph()
                .node("ext-in", 0, 0).node("ext-in2", 0, 3)
                .node("a", 6, 0).node("b", 9, 0).node("c", 9, 3)
                .node("ext-out", 12, 0)
                .edge("ext-in", "out_0", "a", "in_0")
                .edge("ext-in", "out_0", "b", "in_0")   // fan-out from one external driver
                .edge("ext-in2", "out_0", "a", "freq_mod")
                .edge("a", "out_0", "b", "in_0")        // internal wire
                .edge("b", "out_0", "ext-out", "in_0")
                .edge("c", "out_0", "ext-out", "in_1"); // two internal drivers to external
    }

    static Container draft(String... members) {
        Container c = new Container();
        c.containerId = "c-1";
        c.name = "Test";
        c.memberNodeIds = new ArrayList<>(List.of(members));
        return c;
    }

    static void testShiftMovesEveryStoredPlace() {
        Container c = new Container();
        c.containerId = "c1";
        c.name = "C";
        c.park("m1", new Container.Parked(3, 300, "ADSR"));
        c.setArea(0, 298);
        c.shift(-5, 10);
        eq(new Container.Parked(-2, 310, "ADSR"), c.parked("m1"));
        eq(new Container.Parked(-5, 308, ""), c.area());
        eq(new Container.Parked(-2, 310, "ADSR"), Container.fromJson(c.toJson()).parked("m1")); // and it is saved
    }

    static void testNestedContentsMakeNoPorts() {
        // "box" is a container holding "inner", which drives "out"; "src" drives "inner" from outside
        MockGraph g = new MockGraph().node("src", 0, 0).node("box", 3, 0).node("inner", 3, 300).node("out", 9, 0)
                .edge("inner", "out_0", "out", "in_0").edge("src", "out_0", "inner", "in_0");
        Container c = ContainerOps.encapsulate(draft("box", "out"), ContainerOps.without(g, java.util.Set.of("inner")));
        eq(0, c.inputs.size()); // src -> inner belongs to box's own port, promoted on refresh
        eq(0, c.outputs.size());
        eq(2, g.edges().size()); // the graph itself is untouched
    }

    static void testScanGroupsFanOutAndFanIn() {
        MockGraph g = graph();
        List<String> ids = new ArrayList<>(List.of("p1", "p2", "p3", "p4"));
        var b = BoundaryScanner.scan(List.of("a", "b", "c"), g.edges(), () -> ids.remove(0));
        eq(2, b.inputs().size());
        eq(List.of(new Target("a", "in_0"), new Target("b", "in_0")), b.inputs().get(0).internalTargets());
        eq(List.of(new Target("a", "freq_mod")), b.inputs().get(1).internalTargets());
        eq("In", b.inputs().get(0).label());
        eq("In 2", b.inputs().get(1).label());
        eq(2, b.outputs().size());
        eq(new Target("b", "out_0"), b.outputs().get(0).internalSource()); // a.out_0 -> b is internal
        eq(new Target("c", "out_0"), b.outputs().get(1).internalSource());
    }

    static void testEncapsulateScansLayoutAndLeavesEdgesAlone() {
        MockGraph g = graph();
        List<Edge> before = List.copyOf(g.edges());
        Container c = ContainerOps.encapsulate(draft("a", "b"), g);
        eq(2, c.inputs.size());
        eq(1, c.outputs.size()); // a->b internal, only b->ext-out leaves
        eq(new Pos(7.5, 0.0), c.position);
        eq(new Pos(0.0, 0.0), c.internalLayout.get("a"));
        eq(new Pos(3.0, 0.0), c.internalLayout.get("b"));
        eq(before, g.edges());
        c.validate();
    }

    static void testEncapsulateKeepsLabelAndSignalOverrides() {
        MockGraph g = graph();
        Container d = draft("a", "b");
        d.inputs.add(new InputPort("old", 0, "Cutoff", "pitch", List.of()));
        Container c = ContainerOps.encapsulate(d, g);
        eq("Cutoff", c.inputs.get(0).label());
        eq("pitch", c.inputs.get(0).signalKind());
        check(!c.inputs.get(0).id().equals("old"), "fresh port id");
    }

    static void testAddPortIsIndependentOfOtherDirection() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        int in = c.inputs.size(), out = c.outputs.size();
        Container c2 = ContainerOps.addPort(c, "in", "", "auto");
        eq(in + 1, c2.inputs.size());
        eq(out, c2.outputs.size());
        eq("In " + (in + 1), c2.inputs.get(in).label());
        Container c3 = ContainerOps.addPort(c2, "out", "Out X", "audio");
        eq(in + 1, c3.inputs.size());
        eq(out + 1, c3.outputs.size());
        eq("Out X", c3.outputs.get(out).label());
    }

    static void testRemovePortDisconnectsOnlyItsExternalEdges() {
        MockGraph g = graph();
        Container c = ContainerOps.encapsulate(draft("a", "b"), g);
        String fanOutIn = c.inputs.get(0).id(), cutoffIn = c.inputs.get(1).id();
        var first = ContainerOps.removePort(c, fanOutIn, g);
        // external fan-out edges to a.in_0 and b.in_0 drop; the internal a->b and ext-in2->a.freq_mod stay
        eq(2, first.edgesRemoved().size());
        check(first.edgesRemoved().stream().allMatch(e -> e.fromNode().equals("ext-in")), "only ext-in edges");
        for (Edge e : first.edgesRemoved()) g.disconnect(e);
        eq(1, first.container().inputs.size());
        eq(cutoffIn, first.container().inputs.get(0).id());
        eq(0, first.container().inputs.get(0).index());
        check(g.edges().contains(new Edge("ext-in2", "out_0", "a", "freq_mod")), "cutoff edge kept");
        check(g.edges().contains(new Edge("a", "out_0", "b", "in_0")), "internal edge kept");
        var second = ContainerOps.removePort(first.container(), cutoffIn, g);
        eq(1, second.edgesRemoved().size());
        eq(0, second.container().inputs.size());
        var out = ContainerOps.removePort(second.container(), second.container().outputs.get(0).id(), g);
        eq(1, out.edgesRemoved().size());
        eq("b", out.edgesRemoved().get(0).fromNode());
    }

    static void testMacrosSlotsAndStationaryIndices() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        int[] n = {0};
        java.util.function.Supplier<String> ids = () -> "m-" + (++n[0]);
        c = ContainerOps.setMacro(c, 2, "Reso", "a", "resonance", 0, 1, false, "passthrough", ids);
        c = ContainerOps.setMacro(c, 5, "Cut", "b", "cutoff", 0, 1, false, "passthrough", ids);
        c = ContainerOps.setMacro(c, 7, "tmp", "a", "gain", 0, 1, false, "passthrough", ids);
        c = ContainerOps.setMacro(c, 7, "", "", "", 0, 1, false, "passthrough", ids); // clear
        eq(2, c.macros.size());
        eq(2, c.macroAt(2).slotIndex());
        c = ContainerOps.removeMember(c, "b");
        eq(1, c.macros.size());
        eq(2, c.macros.get(0).slotIndex()); // stationary
        check(c.inputs.stream().flatMap(p -> p.internalTargets().stream()).noneMatch(t -> t.nodeId().equals("b")), "target removed");
        check(c.outputs.stream().allMatch(p -> p.internalSource() == null), "source cleared");
    }

    static void testDeletePlanAppliesCascade() {
        MockGraph g = graph();
        Container c = ContainerOps.encapsulate(draft("a", "b"), g);
        ContainerOps.DeletePlan plan = ContainerOps.delete(c, g);
        eq(List.of("a", "b"), plan.nodes());
        plan.apply(g);
        eq(4, g.nodes().size());
        for (Edge e : g.edges()) check(!e.fromNode().equals("a") && !e.toNode().equals("a") && !e.fromNode().equals("b") && !e.toNode().equals("b"), "no dangling edges");
    }

    static void testUnpackRestoresRelativePositions() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        Map<String, Pos> placed = ContainerOps.unpackPositions(c);
        eq(new Pos(7.5, 0.0), placed.get("a"));
        eq(new Pos(10.5, 0.0), placed.get("b"));
    }

    static void testCloneRemapsAllIds() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        c = ContainerOps.setMacro(c, 0, "Reso", "a", "reso", 0, 1, false, "passthrough", () -> "m-1");
        c.macros = new ArrayList<>(c.macros);
        Map<String, String> map = new LinkedHashMap<>();
        map.put("a", "a2");
        map.put("b", "b2");
        int[] n = {0};
        Container clone = UuidRemap.clone(c, map, () -> "x" + (++n[0]));
        check(!clone.containerId.equals(c.containerId), "container id");
        eq(List.of("a2", "b2"), clone.memberNodeIds);
        eq(new Pos(0, 0), clone.internalLayout.get("a2"));
        check(clone.macros.get(0).nodeId().equals("a2"), "macro node remapped");
        check(!clone.remoteControls.devicePageId().equals(c.remoteControls.devicePageId()), "page id");
        for (int i = 0; i < c.inputs.size(); i++) check(!clone.inputs.get(i).id().equals(c.inputs.get(i).id()), "port ids fresh");
        clone.validate();
    }

    static void testJsonRoundTripKeepsSchemaAndUnknownFields() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        c.color = "#d97742";
        c.macros.add(new Macro("m-1", 0, "Reso", "a", "resonance", 0, 1, false, "passthrough"));
        c.extra.put("futureField", Map.of("k", "v"));
        c.validate();
        Container back = Container.fromJson(c.toJson());
        eq(c.toMap(), back.toMap());
        eq("#d97742", back.color);
        eq("Reso", back.macroAt(0).label());
        eq(Map.of("k", "v"), back.extra.get("futureField"));
    }

    static void testValidationRejectsBrokenRefs() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        Container bad = c.copy();
        bad.internalLayout.remove("b");
        boolean threw = false;
        try { bad.validate(); } catch (Container.InvalidContainerException e) { threw = true; }
        check(threw, "layout mismatch rejected");
        Container bad2 = c.copy();
        bad2.macros.add(new Macro("m", 9, "x", "a", "p", 0, 1, false, "passthrough"));
        threw = false;
        try { bad2.validate(); } catch (Container.InvalidContainerException e) { threw = true; }
        check(threw, "bad slot rejected");
    }

    static void testRenameMembersRemapsEveryReference() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        Container n = ContainerOps.renameMembers(c, Map.of("a", "m1", "b", "m2"));
        eq(List.of("m1", "m2"), n.memberNodeIds);
        eq("m1", n.inputs.get(0).internalTargets().get(0).nodeId());
        eq("m2", n.outputs.get(0).internalSource().nodeId());
        check(n.internalLayout.keySet().equals(java.util.Set.of("m1", "m2")), "layout keys");
        eq(n.toMap(), Container.fromJson(n.toJson()).toMap()); // and survives being stored as text
    }

    static void testExposeAndConcealAPort() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        int inputs = c.inputs.size();
        Container n = ContainerOps.expose(c, true, new Target("b", "gate"), "Gate In");
        eq(inputs + 1, n.inputs.size());
        eq("Gate In", n.inputs.get(inputs).label());
        check(ContainerOps.expose(n, true, new Target("b", "gate"), "x") == n, "a port gets one jack only");
        eq(c.toMap(), ContainerOps.conceal(n, true, new Target("b", "gate")).toMap());
        check(ContainerOps.conceal(c, true, new Target("b", "gate")) == c, "nothing to take off");
        Container out = ContainerOps.expose(c, false, new Target("a", "aux"), "Aux");
        eq(new Target("a", "aux"), out.outputs.get(out.outputs.size() - 1).internalSource());
    }

    static void testConcealKeepsTheOtherTargetsOfAnInput() {
        Container c = ContainerOps.encapsulate(draft("a", "b", "c"), graph()); // ext-in feeds a and b
        Container n = ContainerOps.conceal(c, true, new Target("a", "in_0"));
        eq(List.of(new Target("b", "in_0")), n.inputs.get(0).internalTargets());
        eq(c.inputs.size(), n.inputs.size());
    }

    static void testEnrollIntoAnEmptyContainer() {
        Container c = new Container();
        c.containerId = "c-9";
        c.name = "Empty";
        c.setArea(0, 300);
        Container stored = Container.fromJson(c.toJson());
        eq(new Container.Parked(0, 300, ""), stored.area());
        eq("m1", ContainerOps.enroll(stored, new Container.Parked(2, 301, "LFO")));
        eq("m2", ContainerOps.enroll(stored, new Container.Parked(5, 301, "LFO")));
        stored.validate();
        eq(new Container.Parked(2, 301, "LFO"), stored.parked("m1"));
    }

    static void testSetMacrosKeepsKnownOnesAndOrder() {
        Container c = ContainerOps.encapsulate(draft("a", "b"), graph());
        Container n = ContainerOps.setMacros(c, List.of(new Target("a", "cutoff"), new Target("b", "reso")), List.of("Cutoff", "Reso"));
        eq(2, n.macros.size());
        String cutoff = n.macroAt(0).id();
        Container m = ContainerOps.setMacros(n, List.of(new Target("b", "reso"), new Target("a", "cutoff")), List.of("x", "x"));
        eq(cutoff, m.macroAt(1).id());
        eq("Cutoff", m.macroAt(1).label());
        eq(m.toMap(), Container.fromJson(m.toJson()).toMap());
        List<Target> nine = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < 9; i++) { nine.add(new Target("a", "p" + i)); labels.add("P"); }
        boolean refused = false;
        try { ContainerOps.setMacros(c, nine, labels); } catch (Container.InvalidContainerException e) { refused = true; }
        check(refused, "nine knobs");
    }
}
