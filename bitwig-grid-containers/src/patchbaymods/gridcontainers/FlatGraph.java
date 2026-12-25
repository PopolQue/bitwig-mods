package patchbaymods.gridcontainers;

import java.util.List;

/** The slice of a Grid graph the container commands need. Implemented over Bitwig's graph in the adapter, over a list in tests. */
public interface FlatGraph {
    record Node(String id, String type, int x, int y) {}
    record Edge(String fromNode, String fromPort, String toNode, String toPort) {}

    List<Node> nodes();
    List<Edge> edges();
    void connect(Edge edge);
    void disconnect(Edge edge);
    void removeNode(String nodeId);
}
