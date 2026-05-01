package ksp.algorithms;

import ksp.graph.*;
import java.util.*;

/**
 * Bhandari's Algorithm — finds TWO maximally link-disjoint shortest paths.
 *
 * Unlike Suurballe (which may miss optimal disjoint pairs on some graphs),
 * Bhandari handles negative edge weights in the residual graph via
 * Bellman-Ford for the second Dijkstra pass (after residual graph construction).
 *
 * Steps:
 *  1. Find shortest path P1 using Dijkstra.
 *  2. Replace each edge (u,v) on P1 with a reversed edge (v,u) of negative weight.
 *  3. Find shortest path P2 on the modified graph using Bellman-Ford
 *     (because of potential negative weights).
 *  4. Remove overlapping (interlaced) edges, reconstruct two disjoint paths.
 *
 * Complexity: O(V·E) due to Bellman-Ford.
 *
 * Reference: Bhandari, R. (1999). "Survivable Networks: Algorithms for
 *            Diverse Routing."
 */
public class BhandariAlgorithm {

    private final NetworkGraph original;

    public BhandariAlgorithm(NetworkGraph graph) {
        this.original = graph;
    }

    /**
     * Returns list of 2 link-disjoint paths, or empty if not possible.
     * Can also be called iteratively to produce k disjoint paths.
     */
    public List<Path> findDisjointPaths(int s, int t) {
        // --- Step 1: First shortest path (Dijkstra) ---
        DijkstraAlgorithm dijkstra = new DijkstraAlgorithm(original);
        Path p1 = dijkstra.shortestPath(s, t);
        if (p1 == null) return Collections.emptyList();

        // --- Step 2: Build modified graph with reversed P1 edges (negative weight) ---
        NetworkGraph modified = buildModifiedGraph(p1);

        // --- Step 3: Bellman-Ford on modified graph ---
        Path p2 = bellmanFordShortestPath(modified, s, t);
        if (p2 == null) return Collections.emptyList();

        // --- Step 4: Edge cancellation and path reconstruction ---
        return cancelAndReconstruct(p1, p2, s, t);
    }

    /* ------------------------------------------------------------------ */
    /*  Modified graph construction                                          */
    /* ------------------------------------------------------------------ */

    private NetworkGraph buildModifiedGraph(Path p1) {
        Set<String> p1Edges = new HashSet<>();
        List<Integer> pn = p1.getNodes();
        for (int i = 0; i < pn.size() - 1; i++)
            p1Edges.add(pn.get(i) + ">" + pn.get(i + 1));

        NetworkGraph mod = new NetworkGraph(original.nodeCount(), true);
        for (Node n : original.getNodes()) mod.addNode(new Node(n.getId(), n.getLabel()));

        Set<String> reversed = new HashSet<>();
        for (int i = 0; i < pn.size() - 1; i++) {
            int u = pn.get(i), v = pn.get(i + 1);
            reversed.add(v + ">" + u);
        }

        // Add non-P1 edges normally
        for (Node nd : original.getNodes()) {
            for (Edge e : original.getNeighbors(nd.getId())) {
                String key = e.getSource() + ">" + e.getDestination();
                if (!p1Edges.contains(key)) {
                    // skip if this is the reverse of a P1 edge (undirected mode)
                    mod.addEdge(e.getSource(), e.getDestination(), e.getWeight());
                }
            }
        }

        // Add reversed P1 edges with NEGATIVE original weight
        for (int i = 0; i < pn.size() - 1; i++) {
            int u = pn.get(i), v = pn.get(i + 1);
            double w = getEdgeWeight(u, v);
            mod.addEdge(v, u, -w); // key Bhandari step
        }

        return mod;
    }

    /* ------------------------------------------------------------------ */
    /*  Bellman-Ford (handles negative edge weights)                        */
    /* ------------------------------------------------------------------ */

    private Path bellmanFordShortestPath(NetworkGraph g, int s, int t) {
        int n = g.nodeCount();
        double[] dist    = new double[n];
        int[]    prevNode = new int[n];
        int[]    prevEdge = new int[n];
        Arrays.fill(dist,     Double.MAX_VALUE / 2);
        Arrays.fill(prevNode, -1);
        Arrays.fill(prevEdge, -1);
        dist[s] = 0.0;

        List<Edge> allEdges = new ArrayList<>(g.getEdges());

        // Relax all edges (n-1) times
        for (int iter = 0; iter < n - 1; iter++) {
            boolean updated = false;
            for (Edge e : allEdges) {
                if (!e.isActive()) continue;
                int u = e.getSource(), v = e.getDestination();
                if (dist[u] < Double.MAX_VALUE / 2) {
                    double nd = dist[u] + e.getWeight();
                    if (nd < dist[v]) {
                        dist[v]    = nd;
                        prevNode[v] = u;
                        prevEdge[v] = e.getId();
                        updated = true;
                    }
                }
            }
            if (!updated) break;
        }

        if (dist[t] >= Double.MAX_VALUE / 2) return null;

        // Reconstruct
        List<Integer> nodes   = new ArrayList<>();
        List<Integer> eids    = new ArrayList<>();
        int cur = t;
        Set<Integer> visited  = new HashSet<>();
        while (cur != s) {
            if (!visited.add(cur)) return null; // negative cycle detected
            nodes.add(0, cur);
            if (prevEdge[cur] != -1) eids.add(0, prevEdge[cur]);
            cur = prevNode[cur];
        }
        nodes.add(0, s);
        return new Path(nodes, eids, dist[t]);
    }

    /* ------------------------------------------------------------------ */
    /*  Edge cancellation & path reconstruction                             */
    /* ------------------------------------------------------------------ */

    private List<Path> cancelAndReconstruct(Path p1, Path p2, int s, int t) {
        // Combine all directed edges from both paths
        List<int[]> allEdges = new ArrayList<>();
        List<Integer> p1n = p1.getNodes();
        for (int i = 0; i < p1n.size() - 1; i++)
            allEdges.add(new int[]{p1n.get(i), p1n.get(i + 1)});
        List<Integer> p2n = p2.getNodes();
        for (int i = 0; i < p2n.size() - 1; i++)
            allEdges.add(new int[]{p2n.get(i), p2n.get(i + 1)});

        // Cancel opposing edges
        boolean changed = true;
        while (changed) {
            changed = false;
            outer:
            for (int i = 0; i < allEdges.size(); i++) {
                for (int j = i + 1; j < allEdges.size(); j++) {
                    int[] a = allEdges.get(i), b = allEdges.get(j);
                    if (a[0] == b[1] && a[1] == b[0]) {
                        allEdges.remove(j);
                        allEdges.remove(i);
                        changed = true;
                        break outer;
                    }
                }
            }
        }

        return buildPaths(allEdges, s, t);
    }

    private List<Path> buildPaths(List<int[]> edges, int s, int t) {
        Map<Integer, Deque<Integer>> adj = new HashMap<>();
        for (int[] e : edges) adj.computeIfAbsent(e[0], k -> new ArrayDeque<>()).add(e[1]);

        List<Path> result = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            List<Integer> path = tracePath(s, t, adj);
            if (path == null) break;
            double cost = 0;
            for (int j = 0; j < path.size() - 1; j++)
                cost += getEdgeWeight(path.get(j), path.get(j + 1));
            result.add(new Path(path, new ArrayList<>(), cost, true));
        }
        return result;
    }

    private List<Integer> tracePath(int s, int t, Map<Integer, Deque<Integer>> adj) {
        List<Integer> path = new ArrayList<>();
        path.add(s);
        int cur = s;
        Set<Integer> visited = new HashSet<>();
        visited.add(s);
        while (cur != t) {
            Deque<Integer> nbrs = adj.getOrDefault(cur, new ArrayDeque<>());
            if (nbrs.isEmpty()) return null;
            int next = nbrs.poll();
            if (nbrs.isEmpty()) adj.remove(cur);
            path.add(next);
            if (visited.contains(next) && next != t) return null;
            visited.add(next);
            cur = next;
        }
        return path;
    }

    private double getEdgeWeight(int u, int v) {
        for (Edge e : original.getNeighbors(u))
            if (e.getDestination() == v) return e.getWeight();
        return 0;
    }
}
