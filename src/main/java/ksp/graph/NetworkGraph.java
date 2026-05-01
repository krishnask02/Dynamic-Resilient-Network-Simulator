package ksp.graph;

import java.util.*;

/**
 * Adjacency-list network graph supporting both directed and undirected modes.
 * Used by all four algorithms (Dijkstra, Suurballe, Bhandari, Yen).
 */
public class NetworkGraph {

    private final List<Node>       nodes;
    private final List<Edge>       edges;
    private final List<List<Edge>> adjList;   // adjList.get(u) = outgoing edges from u
    private final boolean          directed;
    private int                    edgeIdCounter = 0;

    public NetworkGraph(int nodeCount, boolean directed) {
        this.directed = directed;
        this.nodes    = new ArrayList<>(nodeCount);
        this.edges    = new ArrayList<>();
        this.adjList  = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) adjList.add(new ArrayList<>());
    }

    /* ------------------------------------------------------------------ */
    /*  Node management                                                      */
    /* ------------------------------------------------------------------ */

    public void addNode(Node n) {
        nodes.add(n);
        while (adjList.size() <= n.getId()) adjList.add(new ArrayList<>());
    }

    public Node getNode(int id) { return nodes.get(id); }
    public List<Node> getNodes() { return Collections.unmodifiableList(nodes); }
    public int nodeCount() { return nodes.size(); }

    /* ------------------------------------------------------------------ */
    /*  Edge management                                                      */
    /* ------------------------------------------------------------------ */

    public Edge addEdge(int u, int v, double weight) {
        Edge e = new Edge(edgeIdCounter++, u, v, weight);
        edges.add(e);
        adjList.get(u).add(e);
        if (!directed) {
            // reverse edge shares same id to allow link-disjoint pairing
            Edge rev = new Edge(edgeIdCounter++, v, u, weight);
            edges.add(rev);
            adjList.get(v).add(rev);
        }
        return e;
    }

    public List<Edge> getEdges() { return Collections.unmodifiableList(edges); }

    public List<Edge> getNeighbors(int u) {
        return Collections.unmodifiableList(adjList.get(u));
    }

    public int edgeCount() { return edges.size(); }
    public boolean isDirected() { return directed; }

    /* ------------------------------------------------------------------ */
    /*  Deep copy – needed by Bhandari & Suurballe to mutate graph          */
    /* ------------------------------------------------------------------ */

    /**
     * Returns a mutable deep copy of this graph (same topology, fresh Edge objects).
     */
    public NetworkGraph deepCopy() {
        NetworkGraph copy = new NetworkGraph(nodes.size(), directed);
        for (Node n : nodes) copy.addNode(new Node(n.getId(), n.getLabel(), n.getX(), n.getY()));

        // Only add original directed edges (skip auto-generated reverses for undirected)
        // We re-add them through addEdge so adjacency lists are rebuilt correctly.
        // But we need to track which pairs have already been added for undirected.
        Set<String> added = new HashSet<>();
        for (Edge e : edges) {
            String key = e.getSource() + "-" + e.getDestination();
            String rev  = e.getDestination() + "-" + e.getSource();
            if (!added.contains(key)) {
                copy.addEdge(e.getSource(), e.getDestination(), e.getWeight());
                added.add(key);
                if (!directed) added.add(rev);
            }
        }
        return copy;
    }

    /* ------------------------------------------------------------------ */
    /*  Utility                                                              */
    /* ------------------------------------------------------------------ */

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Graph [nodes=").append(nodes.size())
          .append(", edges=").append(edges.size())
          .append(", directed=").append(directed).append("]\n");
        for (Node n : nodes) {
            sb.append("  ").append(n).append(" -> ");
            for (Edge e : adjList.get(n.getId()))
                sb.append(getNode(e.getDestination()).getLabel())
                  .append("(").append(e.getWeight()).append(") ");
            sb.append("\n");
        }
        return sb.toString();
    }
}
