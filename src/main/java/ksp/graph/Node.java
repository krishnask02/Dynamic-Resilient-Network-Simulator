package ksp.graph;

/**
 * Represents a node (router/switch) in the mesh network.
 */
public class Node {
    private final int id;
    private final String label;
    private double x, y; // optional geographic coordinates

    public Node(int id, String label) {
        this.id = id;
        this.label = label;
    }

    public Node(int id, String label, double x, double y) {
        this.id = id;
        this.label = label;
        this.x = x;
        this.y = y;
    }

    public int getId()     { return id; }
    public String getLabel() { return label; }
    public double getX()   { return x; }
    public double getY()   { return y; }

    @Override
    public String toString() { return label + "(" + id + ")"; }
}
