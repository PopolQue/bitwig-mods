package patchbaymods.gridcontainers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Schema v2 Container payload (design doc §6.1). Pure data, no Bitwig dependency. Unknown top-level JSON fields
 * are kept in {@link #extra} and written back on save. {@link #validate()} enforces the invariants commands rely on.
 */
public final class Container {
    public static final int SCHEMA_VERSION = 2;
    public static final int MAX_MACROS = 8;
    public static final Set<String> SIGNAL_KINDS = Set.of("auto", "audio", "pitch", "gate", "phase", "value");

    public static final class InvalidContainerException extends RuntimeException {
        public InvalidContainerException(String message) {
            super(message);
        }
    }

    public record Pos(double x, double y) {}
    public record Target(String nodeId, String portKey) {}
    public record InputPort(String id, int index, String label, String signalKind, List<Target> internalTargets) {}
    public record OutputPort(String id, int index, String label, String signalKind, Target internalSource) {}
    public record PendingEdge(String portId, String direction, String externalNodeId, String externalPortKey) {}
    public record WindowState(boolean isOpen, double x, double y, double w, double h, boolean pinnedOnTop) {
        public static WindowState closed() {
            return new WindowState(false, 160, 120, 840, 520, false);
        }
    }
    public record RemoteControls(boolean exposeAsDevicePage, String devicePageId, String pageTitle, String bindingMode) {}
    public record Macro(String id, int slotIndex, String label, String nodeId, String paramKey,
                        double min, double max, boolean inverted, String rangeMode) {
        public boolean assigned() {
            return nodeId != null && !nodeId.isEmpty() && paramKey != null && !paramKey.isEmpty();
        }
    }

    public int schemaVersion = SCHEMA_VERSION;
    public String containerId;
    public String parentContainerId;
    public String name;
    public String color;
    public Pos position = new Pos(0, 0);
    public List<String> memberNodeIds = new ArrayList<>();
    public Map<String, Pos> internalLayout = new LinkedHashMap<>();
    public List<InputPort> inputs = new ArrayList<>();
    public List<OutputPort> outputs = new ArrayList<>();
    public List<PendingEdge> pendingExternalEdges = new ArrayList<>();
    public WindowState windowState = WindowState.closed();
    public RemoteControls remoteControls = new RemoteControls(true, null, null, "devicePageRef");
    public boolean showMacrosOnFace = true;
    public List<Macro> macros = new ArrayList<>();
    public Map<String, Object> extra = new LinkedHashMap<>();

    public Container() {}

    /** A deep copy, so commands can mutate freely and return the new state. */
    public Container copy() {
        Container c = new Container();
        c.schemaVersion = schemaVersion;
        c.containerId = containerId;
        c.parentContainerId = parentContainerId;
        c.name = name;
        c.color = color;
        c.position = position;
        c.memberNodeIds = new ArrayList<>(memberNodeIds);
        c.internalLayout = new LinkedHashMap<>(internalLayout);
        for (InputPort p : inputs) c.inputs.add(new InputPort(p.id(), p.index(), p.label(), p.signalKind(), new ArrayList<>(p.internalTargets())));
        c.outputs = new ArrayList<>(outputs);
        c.pendingExternalEdges = new ArrayList<>(pendingExternalEdges);
        c.windowState = windowState;
        c.remoteControls = remoteControls;
        c.showMacrosOnFace = showMacrosOnFace;
        c.macros = new ArrayList<>(macros);
        c.extra = new LinkedHashMap<>(extra);
        return c;
    }

    /** Where a parked member stands relative to the Container module, and what type it is: finds it again when its tag is lost. */
    public record Parked(int dx, int dy, String type) {}

    public void park(String nodeId, Parked at) {
        Map<String, Object> all = extra.get("parked") instanceof Map<?, ?> m ? new LinkedHashMap<>(Json.object(m)) : new LinkedHashMap<>();
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("dx", (long) at.dx());
        entry.put("dy", (long) at.dy());
        entry.put("type", at.type());
        all.put(nodeId, entry);
        extra.put("parked", all);
    }

    /** Null if it was never noted. */
    public Parked parked(String nodeId) {
        if (!(extra.get("parked") instanceof Map<?, ?> all) || !(all.get(nodeId) instanceof Map<?, ?> e)) return null;
        Map<String, Object> entry = Json.object(e);
        return new Parked(intOr(entry, "dx", 0), intOr(entry, "dy", 0), optString(entry, "type"));
    }

    /** Where modules added to the container go, relative to the Container module: needed while it has no members. */
    public Parked area() {
        if (!(extra.get("area") instanceof Map<?, ?> a)) return null;
        Map<String, Object> area = Json.object(a);
        return new Parked(intOr(area, "dx", 0), intOr(area, "dy", 0), "");
    }

    public void setArea(int dx, int dy) {
        Map<String, Object> area = new LinkedHashMap<>();
        area.put("dx", (long) dx);
        area.put("dy", (long) dy);
        extra.put("area", area);
    }

    /** Moves every stored place (parked members and the area) by dx, dy: the Container module moved by -dx, -dy, its members stayed. */
    public void shift(int dx, int dy) {
        if (extra.get("parked") instanceof Map<?, ?> all) {
            for (Object key : new ArrayList<>(all.keySet())) {
                Parked p = parked(String.valueOf(key));
                if (p != null) park(String.valueOf(key), new Parked(p.dx() + dx, p.dy() + dy, p.type()));
            }
        }
        Parked area = area();
        if (area != null) setArea(area.dx() + dx, area.dy() + dy);
    }

    public boolean isMember(String nodeId) {
        return memberNodeIds.contains(nodeId);
    }

    public InputPort input(String portId) {
        for (InputPort p : inputs) if (p.id().equals(portId)) return p;
        return null;
    }

    public OutputPort output(String portId) {
        for (OutputPort p : outputs) if (p.id().equals(portId)) return p;
        return null;
    }

    public Macro macroAt(int slot) {
        for (Macro m : macros) if (m.slotIndex() == slot) return m;
        return null;
    }

    // --- validation ----------------------------------------------------------------------------

    /** Throws {@link InvalidContainerException} on any broken reference or duplicate, and reindexes ports? No: checks only. */
    public void validate() {
        require(schemaVersion == SCHEMA_VERSION, "unsupported schemaVersion " + schemaVersion);
        require(containerId != null && !containerId.isBlank(), "missing containerId");
        require(name != null, "missing name");
        require(new LinkedHashSet<>(memberNodeIds).size() == memberNodeIds.size(), "duplicate memberNodeIds");
        require(internalLayout.keySet().equals(new LinkedHashSet<>(memberNodeIds)) && internalLayout.size() == memberNodeIds.size(),
                "internalLayout must hold exactly the member nodes");
        Set<String> portIds = new LinkedHashSet<>();
        for (int i = 0; i < inputs.size(); i++) {
            InputPort p = inputs.get(i);
            require(p.index() == i, "input index out of order: " + p.index());
            require(portIds.add(p.id()), "duplicate port id " + p.id());
            require(SIGNAL_KINDS.contains(p.signalKind()), "bad signalKind " + p.signalKind());
            for (Target t : p.internalTargets()) require(isMember(t.nodeId()), "input target not a member: " + t.nodeId());
        }
        for (int i = 0; i < outputs.size(); i++) {
            OutputPort p = outputs.get(i);
            require(p.index() == i, "output index out of order: " + p.index());
            require(portIds.add(p.id()), "duplicate port id " + p.id());
            require(SIGNAL_KINDS.contains(p.signalKind()), "bad signalKind " + p.signalKind());
            if (p.internalSource() != null) require(isMember(p.internalSource().nodeId()), "output source not a member: " + p.internalSource().nodeId());
        }
        for (PendingEdge e : pendingExternalEdges) require(portIds.contains(e.portId()), "pending edge port not found: " + e.portId());
        Set<Integer> slots = new LinkedHashSet<>();
        for (Macro m : macros) {
            require(m.slotIndex() >= 0 && m.slotIndex() < MAX_MACROS, "macro slot out of range: " + m.slotIndex());
            require(slots.add(m.slotIndex()), "duplicate macro slot " + m.slotIndex());
            if (m.assigned()) require(isMember(m.nodeId()), "macro target not a member: " + m.nodeId());
            require(m.min() <= m.max(), "macro min > max in slot " + m.slotIndex());
        }
        require(remoteControls != null, "missing remoteControls");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new InvalidContainerException(message);
    }

    // --- JSON ----------------------------------------------------------------------------------

    public String toJson() {
        return Json.write(toMap());
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("schemaVersion", (long) schemaVersion);
        m.put("containerId", containerId);
        m.put("parentContainerId", parentContainerId);
        m.put("name", name);
        m.put("color", color);
        m.put("position", pos(position));
        m.put("memberNodeIds", new ArrayList<>(memberNodeIds));
        Map<String, Object> layout = new LinkedHashMap<>();
        for (Map.Entry<String, Pos> e : internalLayout.entrySet()) layout.put(e.getKey(), pos(e.getValue()));
        m.put("internalLayout", layout);
        List<Object> ins = new ArrayList<>();
        for (InputPort p : inputs) {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.id());
            pm.put("index", (long) p.index());
            pm.put("label", p.label());
            pm.put("signalKind", p.signalKind());
            List<Object> targets = new ArrayList<>();
            for (Target t : p.internalTargets()) {
                Map<String, Object> tm = new LinkedHashMap<>();
                tm.put("nodeId", t.nodeId());
                tm.put("portKey", t.portKey());
                targets.add(tm);
            }
            pm.put("internalTargets", targets);
            ins.add(pm);
        }
        m.put("inputs", ins);
        List<Object> outs = new ArrayList<>();
        for (OutputPort p : outputs) {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.id());
            pm.put("index", (long) p.index());
            pm.put("label", p.label());
            pm.put("signalKind", p.signalKind());
            pm.put("internalSource", p.internalSource() == null ? null : target(p.internalSource()));
            outs.add(pm);
        }
        m.put("outputs", outs);
        List<Object> pending = new ArrayList<>();
        for (PendingEdge e : pendingExternalEdges) {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("portId", e.portId());
            pm.put("direction", e.direction());
            pm.put("externalNodeId", e.externalNodeId());
            pm.put("externalPortKey", e.externalPortKey());
            pending.add(pm);
        }
        m.put("pendingExternalEdges", pending);
        Map<String, Object> ws = new LinkedHashMap<>();
        ws.put("isOpen", windowState.isOpen());
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("x", windowState.x());
        b.put("y", windowState.y());
        b.put("w", windowState.w());
        b.put("h", windowState.h());
        ws.put("bounds", b);
        ws.put("pinnedOnTop", windowState.pinnedOnTop());
        m.put("windowState", ws);
        Map<String, Object> rc = new LinkedHashMap<>();
        rc.put("exposeAsDevicePage", remoteControls.exposeAsDevicePage());
        rc.put("devicePageId", remoteControls.devicePageId());
        rc.put("pageTitle", remoteControls.pageTitle());
        rc.put("bindingMode", remoteControls.bindingMode());
        m.put("remoteControls", rc);
        m.put("showMacrosOnFace", showMacrosOnFace);
        List<Object> ms = new ArrayList<>();
        for (Macro x : macros) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("id", x.id());
            mm.put("slotIndex", (long) x.slotIndex());
            mm.put("label", x.label());
            mm.put("nodeId", x.nodeId());
            mm.put("paramKey", x.paramKey());
            mm.put("min", x.min());
            mm.put("max", x.max());
            mm.put("inverted", x.inverted());
            mm.put("rangeMode", x.rangeMode());
            ms.add(mm);
        }
        m.put("macros", ms);
        for (Map.Entry<String, Object> e : extra.entrySet()) m.putIfAbsent(e.getKey(), e.getValue());
        return m;
    }

    public static Container fromJson(String json) {
        return fromMap(Json.object(Json.parse(json)));
    }

    public static Container fromMap(Map<String, Object> m) {
        Container c = new Container();
        if (m.get("schemaVersion") instanceof Long v) c.schemaVersion = (int) (long) v;
        c.containerId = optString(m, "containerId");
        c.parentContainerId = optString(m, "parentContainerId");
        c.name = optString(m, "name");
        c.color = optString(m, "color");
        if (m.get("position") instanceof Map<?, ?> p) c.position = readPos(Json.object(p));
        if (m.get("memberNodeIds") instanceof List<?> l) for (Object o : l) if (o instanceof String s) c.memberNodeIds.add(s);
        if (m.get("internalLayout") instanceof Map<?, ?> l) for (Map.Entry<?, ?> e : l.entrySet()) {
            if (e.getValue() instanceof Map<?, ?> p) c.internalLayout.put(String.valueOf(e.getKey()), readPos(Json.object(p)));
        }
        if (m.get("inputs") instanceof List<?> l) {
            int i = 0;
            for (Object o : l) {
                Map<String, Object> pm = Json.object(o);
                List<Target> targets = new ArrayList<>();
                if (pm.get("internalTargets") instanceof List<?> tl) for (Object t : tl) {
                    Map<String, Object> tm = Json.object(t);
                    targets.add(new Target(optString(tm, "nodeId"), optString(tm, "portKey")));
                }
                c.inputs.add(new InputPort(optString(pm, "id"), intOr(pm, "index", i), optString(pm, "label"),
                        strOrNull(pm, "signalKind", "auto"), targets));
                i++;
            }
        }
        if (m.get("outputs") instanceof List<?> l) {
            int i = 0;
            for (Object o : l) {
                Map<String, Object> pm = Json.object(o);
                Target source = null;
                if (pm.get("internalSource") instanceof Map<?, ?> sm) {
                    Map<String, Object> s = Json.object(sm);
                    source = new Target(optString(s, "nodeId"), optString(s, "portKey"));
                }
                c.outputs.add(new OutputPort(optString(pm, "id"), intOr(pm, "index", i), optString(pm, "label"),
                        strOrNull(pm, "signalKind", "auto"), source));
                i++;
            }
        }
        if (m.get("pendingExternalEdges") instanceof List<?> l) for (Object o : l) {
            Map<String, Object> pm = Json.object(o);
            c.pendingExternalEdges.add(new PendingEdge(optString(pm, "portId"), optString(pm, "direction"),
                    optString(pm, "externalNodeId"), optString(pm, "externalPortKey")));
        }
        if (m.get("windowState") instanceof Map<?, ?> ws) {
            Map<String, Object> w = Json.object(ws);
            double x = 160, y = 120, ww = 840, hh = 520;
            if (w.get("bounds") instanceof Map<?, ?> bm) {
                Map<String, Object> b = Json.object(bm);
                x = dblOr(b, "x", x);
                y = dblOr(b, "y", y);
                ww = dblOr(b, "w", ww);
                hh = dblOr(b, "h", hh);
            }
            c.windowState = new WindowState(Boolean.TRUE.equals(w.get("isOpen")), x, y, ww, hh, Boolean.TRUE.equals(w.get("pinnedOnTop")));
        }
        if (m.get("remoteControls") instanceof Map<?, ?> rm) {
            Map<String, Object> r = Json.object(rm);
            c.remoteControls = new RemoteControls(!Boolean.FALSE.equals(r.get("exposeAsDevicePage")),
                    optString(r, "devicePageId"), optString(r, "pageTitle"), strOrNull(r, "bindingMode", "devicePageRef"));
        }
        if (m.get("showMacrosOnFace") instanceof Boolean b) c.showMacrosOnFace = b;
        if (m.get("macros") instanceof List<?> l) for (Object o : l) {
            Map<String, Object> mm = Json.object(o);
            c.macros.add(new Macro(optString(mm, "id"), intOr(mm, "slotIndex", 0), optString(mm, "label"),
                    optString(mm, "nodeId"), optString(mm, "paramKey"), dblOr(mm, "min", 0), dblOr(mm, "max", 1),
                    Boolean.TRUE.equals(mm.get("inverted")), strOrNull(mm, "rangeMode", "passthrough")));
        }
        Set<String> known = Set.of("schemaVersion", "containerId", "parentContainerId", "name", "color", "position",
                "memberNodeIds", "internalLayout", "inputs", "outputs", "pendingExternalEdges", "windowState",
                "remoteControls", "showMacrosOnFace", "macros");
        for (Map.Entry<String, Object> e : m.entrySet()) if (!known.contains(e.getKey())) c.extra.put(e.getKey(), e.getValue());
        c.validate();
        return c;
    }

    private static Map<String, Object> pos(Pos p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", p.x());
        m.put("y", p.y());
        return m;
    }

    private static Map<String, Object> target(Target t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nodeId", t.nodeId());
        m.put("portKey", t.portKey());
        return m;
    }

    private static Pos readPos(Map<String, Object> m) {
        return new Pos(dblOr(m, "x", 0), dblOr(m, "y", 0));
    }

    private static String optString(Map<String, Object> m, String key) {
        return m.get(key) instanceof String s ? s : null;
    }

    private static String strOrNull(Map<String, Object> m, String key, String fallback) {
        return m.get(key) instanceof String s ? s : fallback;
    }

    private static int intOr(Map<String, Object> m, String key, int fallback) {
        return m.get(key) instanceof Long l ? (int) (long) l : fallback;
    }

    private static double dblOr(Map<String, Object> m, String key, double fallback) {
        return m.get(key) instanceof Number n ? n.doubleValue() : fallback;
    }
}
