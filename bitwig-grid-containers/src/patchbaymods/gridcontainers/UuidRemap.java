package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import patchbaymods.gridcontainers.Container.InputPort;
import patchbaymods.gridcontainers.Container.Macro;
import patchbaymods.gridcontainers.Container.OutputPort;
import patchbaymods.gridcontainers.Container.PendingEdge;
import patchbaymods.gridcontainers.Container.Pos;
import patchbaymods.gridcontainers.Container.RemoteControls;
import patchbaymods.gridcontainers.Container.Target;

/**
 * Duplicate/paste remap (design doc §6.3): a cloned Container gets fresh containerId, port ids, macro ids and
 * devicePageId, and every reference to a member node goes through the paste handler's clone map.
 */
public final class UuidRemap {
    private UuidRemap() {}

    /** {@code nodeIdMap} maps old member node ids to their clones; unmapped external ids are left as they are. */
    public static Container clone(Container src, Map<String, String> nodeIdMap, Supplier<String> idGen) {
        Container c = src.copy();
        c.containerId = idGen.get();
        c.memberNodeIds = new ArrayList<>();
        for (String id : src.memberNodeIds) {
            String mapped = nodeIdMap.get(id);
            if (mapped == null) throw new Container.InvalidContainerException("no clone for member " + id);
            c.memberNodeIds.add(mapped);
        }
        Map<String, Pos> layout = new LinkedHashMap<>();
        for (Map.Entry<String, Pos> e : src.internalLayout.entrySet()) {
            String mapped = nodeIdMap.get(e.getKey());
            if (mapped == null) throw new Container.InvalidContainerException("no clone for layout node " + e.getKey());
            layout.put(mapped, e.getValue());
        }
        c.internalLayout = layout;
        Map<String, String> portIds = new LinkedHashMap<>();
        c.inputs = new ArrayList<>();
        for (InputPort p : src.inputs) {
            String id = idGen.get();
            portIds.put(p.id(), id);
            List<Target> targets = new ArrayList<>();
            for (Target t : p.internalTargets()) targets.add(new Target(mapNode(nodeIdMap, t.nodeId()), t.portKey()));
            c.inputs.add(new InputPort(id, p.index(), p.label(), p.signalKind(), targets));
        }
        c.outputs = new ArrayList<>();
        for (OutputPort p : src.outputs) {
            String id = idGen.get();
            portIds.put(p.id(), id);
            Target source = p.internalSource() == null ? null
                    : new Target(mapNode(nodeIdMap, p.internalSource().nodeId()), p.internalSource().portKey());
            c.outputs.add(new OutputPort(id, p.index(), p.label(), p.signalKind(), source));
        }
        c.pendingExternalEdges = new ArrayList<>();
        for (PendingEdge e : src.pendingExternalEdges) {
            String portId = portIds.get(e.portId());
            if (portId == null) throw new Container.InvalidContainerException("pending edge port not found: " + e.portId());
            String ext = nodeIdMap.getOrDefault(e.externalNodeId(), e.externalNodeId());
            c.pendingExternalEdges.add(new PendingEdge(portId, e.direction(), ext, e.externalPortKey()));
        }
        c.macros = new ArrayList<>();
        for (Macro m : src.macros) {
            String nodeId = m.assigned() ? mapNode(nodeIdMap, m.nodeId()) : m.nodeId();
            c.macros.add(new Macro(idGen.get(), m.slotIndex(), m.label(), nodeId, m.paramKey(), m.min(), m.max(),
                    m.inverted(), m.rangeMode()));
        }
        RemoteControls rc = src.remoteControls;
        String pageId = rc.devicePageId() == null ? null : idGen.get();
        c.remoteControls = new RemoteControls(rc.exposeAsDevicePage(), pageId, rc.pageTitle(), rc.bindingMode());
        c.validate();
        return c;
    }

    private static String mapNode(Map<String, String> nodeIdMap, String id) {
        String mapped = nodeIdMap.get(id);
        if (mapped == null) throw new Container.InvalidContainerException("no clone for node " + id);
        return mapped;
    }
}
