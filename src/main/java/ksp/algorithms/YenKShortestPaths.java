package ksp.algorithms;

import ksp.graph.*;
import java.util.*;

/**
 * Yen's K-Shortest Loopless Paths Algorithm.
 *
 * Finds the k shortest simple (loopless) paths from source to destination
 * in a weighted directed or undirected graph with non-negative edge weights.
 *
 * Steps (per iteration):
 *  1. Take the latest confirmed path A[k-1].
 *  2. For each spur node on A[k-1] (every node except destination):
 *       a. Remove edges already used in confirmed paths sharing the same root.
 *       b. Remove nodes in the root path (except spur node) from graph.
 *       c. Run Dijkstra from spur node.
 *       d. Candidate = rootPath + spurPath.
 *  3. Select the minimum-cost candidate, add to A.
 *  4. Repeat until k paths found or candidates exhausted.
 *
 * Complexity: O(k · V · (V + E) log V)
 *
 * Reference: Yen, J.Y. (1971). "Finding the k Shortest Loopless Paths
 *            in a Network." Management Science, 17(11), 712-716.
 *
 * Integration: Yen's algorithm operates on top of Dijkstra as its
 * shortest-path sub-routine, forming the final tier of the pipeline.
 */
public class YenKShortestPaths {

    private final NetworkGraph graph;

    public YenKShortestPaths(NetworkGraph graph) {
        this.graph = graph;
    }

    /**
     * Returns up to k shortest loopless paths from source to destination.
     * Returned list is sorted by total cost (ascending).
     *
     * @param source      starting node
     * @param destination target node
     * @param k           maximum number of paths to find
     * @return sorted list of at most k paths
     */
    public List<Path> findKShortestPaths(int source, int destination, int k) {
        List<Path>             A = new ArrayList<>();   // confirmed shortest paths
        PriorityQueue<Path>    B = new PriorityQueue<>(); // candidate paths

        // --- A[0]: Find the first shortest path ---
        DijkstraAlgorithm dijkstra = new DijkstraAlgorithm(graph);
        Path first = dijkstra.shortestPath(source, destination);
        if (first == null) return A;
        A.add(first);

        // --- Iterations for k-1 more paths ---
        for (int ki = 1; ki < k; ki++) {
            Path prev = A.get(ki - 1);
            List<Integer> prevNodes = prev.getNodes();

            // Iterate over each spur node position
            for (int i = 0; i < prevNodes.size() - 1; i++) {
                int spurNode = prevNodes.get(i);
                List<Integer> rootPath = prevNodes.subList(0, i + 1);

                // Build subgraph: remove conflicting edges and root nodes
                NetworkGraph sub = buildSubgraph(A, rootPath, spurNode, i);

                // Find spur path from spurNode to destination
                DijkstraAlgorithm subDijkstra = new DijkstraAlgorithm(sub);
                Path spurPath = subDijkstra.shortestPath(spurNode, destination);
                if (spurPath == null) continue;

                // Combine root + spur
                Path candidate = combine(rootPath, spurPath, destination);
                if (candidate != null && !A.contains(candidate) && !B.contains(candidate)) {
                    B.offer(candidate);
                }
            }

            if (B.isEmpty()) break; // no more candidates
            A.add(B.poll());
        }

        return A;
    }

    /* ------------------------------------------------------------------ */
    /*  Sub-graph construction for spur path search                         */
    /* ------------------------------------------------------------------ */

    /**
     * Build a modified graph for spur path calculation:
     * - Remove edges from spurNode that are already used by root-sharing confirmed paths.
     * - Remove all intermediate nodes in rootPath (except spurNode itself).
     */
    private NetworkGraph buildSubgraph(List<Path> confirmed, List<Integer> rootPath,
                                       int spurNode, int spurIndex) {
        int n = graph.nodeCount();
        NetworkGraph sub = new NetworkGraph(n, true);
        for (Node nd : graph.getNodes()) sub.addNode(new Node(nd.getId(), nd.getLabel()));

        // Collect edges to remove: edges (spurNode → next) where confirmed path shares root
        Set<String> removedEdges = new HashSet<>();
        for (Path p : confirmed) {
            List<Integer> pn = p.getNodes();
            if (pn.size() > spurIndex && pn.subList(0, spurIndex + 1).equals(rootPath)) {
                if (pn.size() > spurIndex + 1) {
                    removedEdges.add(spurNode + ">" + pn.get(spurIndex + 1));
                }
            }
        }

        // Nodes to skip: all root path nodes except spur node
        Set<Integer> removedNodes = new HashSet<>(rootPath);
        removedNodes.remove(spurNode);

        // Add edges to subgraph
        for (Node nd : graph.getNodes()) {
            int u = nd.getId();
            if (removedNodes.contains(u)) continue;
            for (Edge e : graph.getNeighbors(u)) {
                int v = e.getDestination();
                if (removedNodes.contains(v)) continue;
                String key = u + ">" + v;
                if (removedEdges.contains(key)) continue;
                sub.addEdge(u, v, e.getWeight());
            }
        }
        return sub;
    }

    /* ------------------------------------------------------------------ */
    /*  Path combination                                                     */
    /* ------------------------------------------------------------------ */

    private Path combine(List<Integer> rootNodes, Path spurPath, int destination) {
        List<Integer> nodes = new ArrayList<>(rootNodes);
        List<Integer> spurNodes = spurPath.getNodes();

        // spurNodes[0] == spurNode already in rootNodes; skip it
        for (int i = 1; i < spurNodes.size(); i++) {
            int n = spurNodes.get(i);
            if (nodes.contains(n) && n != destination) return null; // loop — skip
            nodes.add(n);
        }

        // Compute total cost
        double cost = 0;
        for (int i = 0; i < nodes.size() - 1; i++) {
            double w = getEdgeWeight(nodes.get(i), nodes.get(i + 1));
            if (w < 0) return null; // invalid
            cost += w;
        }

        return new Path(nodes, new ArrayList<>(), cost);
    }

    private double getEdgeWeight(int u, int v) {
        for (Edge e : graph.getNeighbors(u))
            if (e.getDestination() == v) return e.getWeight();
        return -1; // edge not found
    }
}
