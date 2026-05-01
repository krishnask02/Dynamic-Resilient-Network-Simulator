package ksp.algorithms;

import ksp.graph.*;
import java.util.*;

/**
 * Classic Dijkstra's Single-Source Shortest Path algorithm.
 *
 * Complexity: O((V + E) log V) with a binary-heap priority queue.
 *
 * Role in the pipeline:
 *  - Standalone: produces the single shortest path between any (s,t) pair.
 *  - Used internally by Suurballe and Bhandari as a sub-routine.
 *  - Yen's algorithm calls this repeatedly for spur paths.
 */
public class DijkstraAlgorithm {

    private final NetworkGraph graph;

    public DijkstraAlgorithm(NetworkGraph graph) {
        this.graph = graph;
    }

    /* ------------------------------------------------------------------ */
    /*  Public API                                                           */
    /* ------------------------------------------------------------------ */

    /**
     * Returns the single shortest path from source to destination,
     * or null if no path exists.
     */
    public Path shortestPath(int source, int destination) {
        DijkstraResult result = runDijkstra(source);
        return reconstructPath(result, source, destination);
    }

    /**
     * Full Dijkstra from a source — returns distances and predecessors
     * for all reachable nodes. Used as a sub-routine by other algorithms.
     */
    public DijkstraResult runDijkstra(int source) {
        int n = graph.nodeCount();
        double[] dist    = new double[n];
        int[]    prevNode = new int[n];
        int[]    prevEdge = new int[n];
        Arrays.fill(dist,     Double.MAX_VALUE);
        Arrays.fill(prevNode, -1);
        Arrays.fill(prevEdge, -1);
        dist[source] = 0.0;

        // PQ entry: [distance, nodeId]
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        pq.offer(new double[]{0.0, source});

        boolean[] visited = new boolean[n];

        while (!pq.isEmpty()) {
            double[] cur  = pq.poll();
            int      u    = (int) cur[1];
            double   d    = cur[0];

            if (visited[u]) continue;
            visited[u] = true;

            for (Edge e : graph.getNeighbors(u)) {
                if (!e.isActive()) continue;
                int    v   = e.getDestination();
                double nd  = d + e.getWeight();
                if (nd < dist[v]) {
                    dist[v]    = nd;
                    prevNode[v] = u;
                    prevEdge[v] = e.getId();
                    pq.offer(new double[]{nd, v});
                }
            }
        }
        return new DijkstraResult(source, dist, prevNode, prevEdge);
    }

    /**
     * Reconstruct path from Dijkstra result to a specific destination.
     */
    public Path reconstructPath(DijkstraResult result, int source, int destination) {
        if (result.dist[destination] == Double.MAX_VALUE) return null;

        List<Integer> nodes   = new ArrayList<>();
        List<Integer> edgeIds = new ArrayList<>();
        int cur = destination;
        while (cur != source) {
            nodes.add(0, cur);
            edgeIds.add(0, result.prevEdge[cur]);
            cur = result.prevNode[cur];
        }
        nodes.add(0, source);
        return new Path(nodes, edgeIds, result.dist[destination]);
    }

    /* ------------------------------------------------------------------ */
    /*  Inner result container                                               */
    /* ------------------------------------------------------------------ */

    public static class DijkstraResult {
        public final int      source;
        public final double[] dist;
        public final int[]    prevNode;
        public final int[]    prevEdge;

        public DijkstraResult(int source, double[] dist, int[] prevNode, int[] prevEdge) {
            this.source   = source;
            this.dist     = dist;
            this.prevNode = prevNode;
            this.prevEdge = prevEdge;
        }
    }
}
