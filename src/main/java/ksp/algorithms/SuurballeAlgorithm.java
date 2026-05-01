package ksp.algorithms;

import ksp.graph.*;
import java.util.*;

/**
 * Suurballe's Algorithm — finds TWO link-disjoint shortest paths from s to t.
 *
 * Steps:
 *  1. Run Dijkstra from s to get potential function h(v).
 *  2. Build reduced-cost graph (all weights ≥ 0).
 *  3. Find shortest path P1 from s to t.
 *  4. Build residual graph:
 *       - Reverse edges of P1 with negated cost.
 *       - Remove forward edges of P1 from s→t direction.
 *  5. Run Dijkstra on residual graph to find P2.
 *  6. Combine P1 and P2, cancel overlapping edges → two disjoint paths.
 *
 * Complexity: O((V + E) log V) — two Dijkstra passes.
 *
 * Reference: Suurballe, J.W. (1974). "Disjoint paths in a network."
 */
public class SuurballeAlgorithm {

    private final NetworkGraph original;

    public SuurballeAlgorithm(NetworkGraph graph) {
        this.original = graph;
    }

    /**
     * Returns a list of exactly 2 link-disjoint paths from s to t,
     * or an empty list if two disjoint paths don't exist.
     */
    public List<Path> findDisjointPaths(int s, int t) {
        int n = original.nodeCount();

        // --- Step 1: Dijkstra from s on original graph ---
        DijkstraAlgorithm dijkstra = new DijkstraAlgorithm(original);
        DijkstraAlgorithm.DijkstraResult result1 = dijkstra.runDijkstra(s);
        double[] h = result1.dist; // potential function

        if (h[t] == Double.MAX_VALUE) return Collections.emptyList();

        Path p1 = dijkstra.reconstructPath(result1, s, t);
        if (p1 == null) return Collections.emptyList();

        // --- Step 2 & 3 & 4: Build residual graph with Johnson reweighting ---
        // Reduced cost: w'(u,v) = w(u,v) + h[u] - h[v]  (always >= 0)
        NetworkGraph residual = buildResidualGraph(p1, h, n);

        // --- Step 5: Dijkstra on residual graph ---
        DijkstraAlgorithm dijkstra2 = new DijkstraAlgorithm(residual);
        DijkstraAlgorithm.DijkstraResult result2 = dijkstra2.runDijkstra(s);

        if (result2.dist[t] == Double.MAX_VALUE) return Collections.emptyList();
        Path p2raw = dijkstra2.reconstructPath(result2, s, t);
        if (p2raw == null) return Collections.emptyList();

        // --- Step 6: Interlace and extract two disjoint paths ---
        return extractDisjointPaths(p1, p2raw, s, t, h);
    }

    /* ------------------------------------------------------------------ */
    /*  Internal helpers                                                     */
    /* ------------------------------------------------------------------ */

    private NetworkGraph buildResidualGraph(Path p1, double[] h, int n) {
        Set<Integer> p1EdgeIds = new HashSet<>(p1.getEdgeIds());
        List<Integer> p1Nodes  = p1.getNodes();
        Set<String>   p1Fwd    = new HashSet<>();
        for (int i = 0; i < p1Nodes.size() - 1; i++)
            p1Fwd.add(p1Nodes.get(i) + ">" + p1Nodes.get(i + 1));

        // Build directed residual graph manually
        NetworkGraph res = new NetworkGraph(n, true);
        for (Node nd : original.getNodes()) res.addNode(new Node(nd.getId(), nd.getLabel()));

        // Add all original edges with reduced cost, EXCEPT forward P1 edges
        for (Node nd : original.getNodes()) {
            for (Edge e : original.getNeighbors(nd.getId())) {
                String fwdKey = e.getSource() + ">" + e.getDestination();
                if (p1Fwd.contains(fwdKey)) continue; // remove forward P1 edges
                double reduced = e.getWeight() + h[e.getSource()] - h[e.getDestination()];
                if (reduced < 0) reduced = 0; // floating point guard
                res.addEdge(e.getSource(), e.getDestination(), reduced);
            }
        }

        // Add reversed P1 edges with negated reduced cost
        for (int i = 0; i < p1Nodes.size() - 1; i++) {
            int u = p1Nodes.get(i), v = p1Nodes.get(i + 1);
            // Find original edge weight for u→v on P1
            double origW = getEdgeWeight(u, v);
            double reduced = origW + h[u] - h[v];
            res.addEdge(v, u, -reduced); // reversed, negative
        }

        return res;
    }

    private double getEdgeWeight(int u, int v) {
        for (Edge e : original.getNeighbors(u))
            if (e.getDestination() == v) return e.getWeight();
        return 0;
    }

    /**
     * Given the two raw paths through the residual graph, cancel shared edges
     * and reconstruct the two original link-disjoint paths.
     */
    private List<Path> extractDisjointPaths(Path p1, Path p2raw, int s, int t,
                                             double[] h) {
        // Represent both paths as sets of directed edges (u→v)
        List<int[]> combined = new ArrayList<>();
        List<Integer> p1n = p1.getNodes();
        for (int i = 0; i < p1n.size() - 1; i++)
            combined.add(new int[]{p1n.get(i), p1n.get(i + 1)});
        List<Integer> p2n = p2raw.getNodes();
        for (int i = 0; i < p2n.size() - 1; i++)
            combined.add(new int[]{p2n.get(i), p2n.get(i + 1)});

        // Cancel opposing edges (edge cancellation)
        List<int[]> cancelled = new ArrayList<>(combined);
        boolean changed = true;
        while (changed) {
            changed = false;
            outer:
            for (int i = 0; i < cancelled.size(); i++) {
                for (int j = i + 1; j < cancelled.size(); j++) {
                    int[] a = cancelled.get(i), b = cancelled.get(j);
                    if (a[0] == b[1] && a[1] == b[0]) {
                        cancelled.remove(j); cancelled.remove(i);
                        changed = true;
                        break outer;
                    }
                }
            }
        }

        // Reconstruct two node paths from remaining directed edges
        return reconstructTwoPaths(cancelled, s, t, h);
    }

    private List<Path> reconstructTwoPaths(List<int[]> edges, int s, int t, double[] h) {
        // Build adjacency from remaining edges (multi-graph)
        Map<Integer, List<Integer>> adj = new HashMap<>();
        for (int[] e : edges) adj.computeIfAbsent(e[0], k -> new ArrayList<>()).add(e[1]);

        List<Path> result = new ArrayList<>();
        for (int attempt = 0; attempt < 2; attempt++) {
            List<Integer> path = new ArrayList<>();
            List<Integer> eids = new ArrayList<>();
            if (!tracePath(s, t, adj, path)) break;

            double cost = 0;
            for (int i = 0; i < path.size() - 1; i++) cost += getEdgeWeight(path.get(i), path.get(i + 1));

            result.add(new Path(path, eids, cost, true));
        }
        return result;
    }

    private boolean tracePath(int s, int t, Map<Integer, List<Integer>> adj, List<Integer> path) {
        path.clear();
        path.add(s);
        int cur = s;
        Set<Integer> visited = new HashSet<>();
        visited.add(s);
        while (cur != t) {
            List<Integer> nbrs = adj.getOrDefault(cur, Collections.emptyList());
            if (nbrs.isEmpty()) return false;
            int next = nbrs.remove(0); // consume edge
            if (nbrs.isEmpty()) adj.remove(cur);
            if (visited.contains(next) && next != t) return false; // cycle guard
            path.add(next);
            visited.add(next);
            cur = next;
        }
        return true;
    }
}
