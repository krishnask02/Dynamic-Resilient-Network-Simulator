package ksp.graph;

import java.util.*;

/**
 * Immutable representation of a path in the network.
 * Stores both node sequence and edge sequence for link-disjoint checking.
 */
public class Path implements Comparable<Path> {

    private final List<Integer> nodes;      // node IDs in traversal order
    private final List<Integer> edgeIds;    // edge IDs traversed
    private final double        totalCost;
    private final boolean       linkDisjoint; // true if this is guaranteed link-disjoint

    public Path(List<Integer> nodes, List<Integer> edgeIds, double totalCost, boolean linkDisjoint) {
        this.nodes       = Collections.unmodifiableList(new ArrayList<>(nodes));
        this.edgeIds     = Collections.unmodifiableList(new ArrayList<>(edgeIds));
        this.totalCost   = totalCost;
        this.linkDisjoint = linkDisjoint;
    }

    public Path(List<Integer> nodes, List<Integer> edgeIds, double totalCost) {
        this(nodes, edgeIds, totalCost, false);
    }

    public List<Integer> getNodes()   { return nodes; }
    public List<Integer> getEdgeIds() { return edgeIds; }
    public double getTotalCost()      { return totalCost; }
    public boolean isLinkDisjoint()   { return linkDisjoint; }

    public int getSource()      { return nodes.isEmpty() ? -1 : nodes.get(0); }
    public int getDestination() { return nodes.isEmpty() ? -1 : nodes.get(nodes.size() - 1); }
    public int hopCount()       { return nodes.size() - 1; }

    /** Two paths are link-disjoint if they share no edge IDs. */
    public boolean isLinkDisjointWith(Path other) {
        Set<Integer> myEdges = new HashSet<>(this.edgeIds);
        for (int eid : other.edgeIds)
            if (myEdges.contains(eid)) return false;
        return true;
    }

    /** Two paths are node-disjoint if they share no intermediate nodes. */
    public boolean isNodeDisjointWith(Path other) {
        Set<Integer> mine = new HashSet<>(this.nodes);
        mine.remove(getSource());
        mine.remove(getDestination());
        for (int n : other.nodes) {
            if (n == other.getSource() || n == other.getDestination()) continue;
            if (mine.contains(n)) return false;
        }
        return true;
    }

    @Override
    public int compareTo(Path o) { return Double.compare(this.totalCost, o.totalCost); }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(nodes.toString())
          .append(" | cost=").append(String.format("%.4f", totalCost))
          .append(" | hops=").append(hopCount());
        if (linkDisjoint) sb.append(" [LINK-DISJOINT]");
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Path)) return false;
        return this.nodes.equals(((Path) o).nodes);
    }

    @Override
    public int hashCode() { return nodes.hashCode(); }
}
