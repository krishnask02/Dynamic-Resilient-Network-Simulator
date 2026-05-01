package ksp.graph;

/**
 * Represents a directed/undirected weighted edge in the network graph.
 * For mesh networks, each undirected link is stored as two directed edges.
 */
public class Edge {
    private final int id;
    private final int source;
    private final int destination;
    private final double weight;
    private boolean active; // for Bhandari's edge deletion

    public Edge(int id, int source, int destination, double weight) {
        this.id = id;
        this.source = source;
        this.destination = destination;
        this.weight = weight;
        this.active = true;
    }

    // Copy constructor with modified weight (used in Suurballe's residual graph)
    public Edge(Edge other, double newWeight) {
        this.id = other.id;
        this.source = other.source;
        this.destination = other.destination;
        this.weight = newWeight;
        this.active = other.active;
    }

    public int getId()          { return id; }
    public int getSource()      { return source; }
    public int getDestination() { return destination; }
    public double getWeight()   { return weight; }
    public boolean isActive()   { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return String.format("Edge[%d->%d, w=%.2f]", source, destination, weight);
    }
}
