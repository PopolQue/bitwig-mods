package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import patchbaymods.gridcontainers.Container.InputPort;
import patchbaymods.gridcontainers.Container.OutputPort;
import patchbaymods.gridcontainers.Container.Target;
import patchbaymods.gridcontainers.FlatGraph.Edge;

/**
 * Auto-detects the boundary of a module set: incoming cables are grouped by external driver (one input port
 * driving 1..N internal targets), outgoing cables by internal driver (one output port per internal source, 1-to-1).
 */
public final class BoundaryScanner {
    private BoundaryScanner() {}

    public record Boundary(List<InputPort> inputs, List<OutputPort> outputs) {}

    public static Boundary scan(Collection<String> memberIds, List<Edge> edges, Supplier<String> portIds) {
        Set<String> members = new LinkedHashSet<>(memberIds);
        Map<String, List<Target>> incoming = new LinkedHashMap<>();
        Map<Target, Boolean> outgoing = new LinkedHashMap<>();
        for (Edge e : edges) {
            boolean fromInside = members.contains(e.fromNode());
            boolean toInside = members.contains(e.toNode());
            if (!fromInside && toInside) {
                String key = e.fromNode() + "\u0000" + e.fromPort();
                List<Target> targets = incoming.computeIfAbsent(key, k -> new ArrayList<>());
                Target t = new Target(e.toNode(), e.toPort());
                if (!targets.contains(t)) targets.add(t);
            } else if (fromInside && !toInside) {
                outgoing.putIfAbsent(new Target(e.fromNode(), e.fromPort()), Boolean.TRUE);
            }
        }
        List<InputPort> inputs = new ArrayList<>();
        int i = 0;
        for (List<Target> targets : incoming.values()) {
            inputs.add(new InputPort(portIds.get(), i, i == 0 ? "In" : "In " + (i + 1), "auto", List.copyOf(targets)));
            i++;
        }
        List<OutputPort> outputs = new ArrayList<>();
        i = 0;
        for (Target source : outgoing.keySet()) {
            outputs.add(new OutputPort(portIds.get(), i, i == 0 ? "Out" : "Out " + (i + 1), "auto", source));
            i++;
        }
        return new Boundary(inputs, outputs);
    }
}
