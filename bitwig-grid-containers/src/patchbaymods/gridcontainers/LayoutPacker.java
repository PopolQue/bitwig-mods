package patchbaymods.gridcontainers;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import patchbaymods.gridcontainers.Container.Pos;

/** Selection centroid, relative internal layout, and placement of hidden/unpacked members on the canvas. */
public final class LayoutPacker {
    private LayoutPacker() {}

    public static Pos centroid(Collection<FlatGraph.Node> nodes) {
        if (nodes.isEmpty()) return new Pos(0, 0);
        double x = 0, y = 0;
        for (FlatGraph.Node n : nodes) {
            x += n.x();
            y += n.y();
        }
        return new Pos(x / nodes.size(), y / nodes.size());
    }

    /** Member cell positions minus the minimum x/y, so the layout is origin-independent. */
    public static Map<String, Pos> relativeLayout(Collection<FlatGraph.Node> nodes) {
        if (nodes.isEmpty()) return new LinkedHashMap<>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        for (FlatGraph.Node n : nodes) {
            minX = Math.min(minX, n.x());
            minY = Math.min(minY, n.y());
        }
        Map<String, Pos> out = new LinkedHashMap<>();
        for (FlatGraph.Node n : nodes) out.put(n.id(), new Pos(n.x() - minX, n.y() - minY));
        return out;
    }

    /** Places a container's relative layout at an origin (canvas position for unpack, hidden region for vanilla load). */
    public static Map<String, Pos> place(Map<String, Pos> relativeLayout, double originX, double originY) {
        Map<String, Pos> out = new LinkedHashMap<>();
        for (Map.Entry<String, Pos> e : relativeLayout.entrySet()) {
            out.put(e.getKey(), new Pos(originX + e.getValue().x(), originY + e.getValue().y()));
        }
        return out;
    }

    /** Unpack positions: the container's position plus its relative layout. */
    public static Map<String, Pos> unpackPositions(Container c) {
        return place(c.internalLayout, c.position.x(), c.position.y());
    }

    /**
     * Hidden region below the main patch's bounding box (one blank column below, left-aligned with the patch), so
     * someone opening the project without Patchbay sees a legible cluster instead of modules stacked at (0, 0).
     */
    public static Map<String, Pos> hiddenPositions(Container c, int patchMinX, int patchMaxY) {
        return place(c.internalLayout, patchMinX, patchMaxY + 3);
    }
}
