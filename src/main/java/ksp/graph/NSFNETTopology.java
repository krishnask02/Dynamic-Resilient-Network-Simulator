package ksp.graph;

/**
 * NSFNET — The National Science Foundation Network (14-node backbone).
 *
 * Topology reference: Zhu & Mukherjee (2002), widely used in network
 * research as a standard mesh/WAN benchmark.
 *
 * Nodes (0-indexed):
 *   0=Seattle,  1=Palo Alto, 2=San Diego, 3=Salt Lake City,
 *   4=Boulder,  5=Houston,   6=Lincoln,   7=Champaign,
 *   8=Pittsburgh, 9=Atlanta, 10=College Park, 11=Ithaca,
 *   12=Princeton, 13=Ann Arbor
 *
 * Edge weights represent approximate link distances in hundreds of miles.
 */
public class NSFNETTopology {

    public static NetworkGraph build() {
        NetworkGraph g = new NetworkGraph(14, false); // undirected mesh

        // Add named nodes
        String[] names = {
            "Seattle", "PaloAlto", "SanDiego", "SaltLakeCity",
            "Boulder", "Houston", "Lincoln", "Champaign",
            "Pittsburgh", "Atlanta", "CollegePark", "Ithaca",
            "Princeton", "AnnArbor"
        };
        // Approximate lat/lon for visualization
        double[][] coords = {
            {47.6, -122.3}, {37.4, -122.1}, {32.7, -117.2}, {40.7, -111.9},
            {40.0, -105.3}, {29.7,  -95.4}, {40.8,  -96.7}, {40.1,  -88.2},
            {40.4,  -80.0}, {33.7,  -84.4}, {38.9,  -76.9}, {42.4,  -76.5},
            {40.3,  -74.7}, {42.3,  -83.7}
        };

        for (int i = 0; i < 14; i++)
            g.addNode(new Node(i, names[i], coords[i][0], coords[i][1]));

        // Edges with distances (hundreds of miles, approximate)
        int[][] links = {
            {0,1}, {0,3}, {0,13},
            {1,2}, {1,3},
            {2,5},
            {3,4}, {3,13},
            {4,5}, {4,6},
            {5,9},
            {6,7}, {6,13},
            {7,8}, {7,13},
            {8,9}, {8,10}, {8,11}, {8,13},
            {9,10},
            {10,11}, {10,12},
            {11,12}, {11,13},
            {12,13}
        };

        double[][] weights = {
            {0,1,12.1}, {0,3,8.3}, {0,13,22.0},
            {1,2,5.5},  {1,3,7.8},
            {2,5,14.0},
            {3,4,4.8},  {3,13,19.0},
            {4,5,13.5}, {4,6,7.3},
            {5,9,11.3},
            {6,7,5.0},  {6,13,11.5},
            {7,8,9.5},  {7,13,6.3},
            {8,9,6.8},  {8,10,2.5}, {8,11,4.3}, {8,13,2.8},
            {9,10,7.2},
            {10,11,4.5},{10,12,2.3},
            {11,12,3.4},{11,13,6.2},
            {12,13,4.5}
        };

        for (double[] w : weights)
            g.addEdge((int)w[0], (int)w[1], w[2]);

        return g;
    }

    /**
     * Returns a smaller 6-node test ring for unit testing.
     */
    public static NetworkGraph buildSmallRing() {
        NetworkGraph g = new NetworkGraph(6, false);
        for (int i = 0; i < 6; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 1); g.addEdge(1, 2, 1); g.addEdge(2, 3, 1);
        g.addEdge(3, 4, 1); g.addEdge(4, 5, 1); g.addEdge(5, 0, 1);
        g.addEdge(0, 3, 2); g.addEdge(1, 4, 2); g.addEdge(2, 5, 2);
        return g;
    }
}
