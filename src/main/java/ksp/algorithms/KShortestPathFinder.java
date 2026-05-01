package ksp.algorithms;

import ksp.graph.*;
import java.util.*;

/**
 * KShortestPathFinder — Master orchestrator for the four-algorithm pipeline.
 *
 * Pipeline for each (source, destination) pair:
 *
 *   Stage 1 — Dijkstra:   Find the single shortest path (optimal baseline).
 *   Stage 2 — Suurballe:  Find 2 link-disjoint paths (optimality guaranteed
 *                          when no negative cycles; uses Johnson reweighting).
 *   Stage 3 — Bhandari:   Find 2 link-disjoint paths using edge deletion +
 *                          Bellman-Ford (handles negative residual edges;
 *                          more robust than Suurballe on some topologies).
 *   Stage 4 — Yen:        Find k shortest simple (loopless) paths, using
 *                          the previous stages' paths as seeds when possible.
 *
 * The final k-path set returned merges all unique paths and ranks by cost.
 *
 * Link-Disjoint Guarantee:
 *   Paths from Suurballe and Bhandari are tagged as link-disjoint.
 *   Yen's paths are loopless but NOT guaranteed to be link-disjoint.
 */
public class KShortestPathFinder {

    private final NetworkGraph graph;
    private final int          k;

    // Per-run statistics
    private final Map<String, Long> runtimeStats = new LinkedHashMap<>();

    public KShortestPathFinder(NetworkGraph graph, int k) {
        this.graph = graph;
        this.k     = k;
    }

    /* ------------------------------------------------------------------ */
    /*  Main entry point                                                     */
    /* ------------------------------------------------------------------ */

    /**
     * Computes k shortest paths for a single (source, destination) pair.
     * Returns a result bundle containing paths from all algorithm stages.
     */
    public PathResult compute(int source, int destination) {
        PathResult result = new PathResult(source, destination, k);

        // --- Stage 1: Dijkstra ---
        long t0 = System.nanoTime();
        DijkstraAlgorithm dijkstra = new DijkstraAlgorithm(graph);
        Path shortestPath = dijkstra.shortestPath(source, destination);
        runtimeStats.put("dijkstra_ns", System.nanoTime() - t0);
        if (shortestPath != null) result.addDijkstraPath(shortestPath);

        // --- Stage 2: Suurballe (2 link-disjoint paths) ---
        t0 = System.nanoTime();
        SuurballeAlgorithm suurballe = new SuurballeAlgorithm(graph);
        List<Path> suurballePaths = suurballe.findDisjointPaths(source, destination);
        runtimeStats.put("suurballe_ns", System.nanoTime() - t0);
        result.addSuurballePaths(suurballePaths);

        // --- Stage 3: Bhandari (2 link-disjoint paths) ---
        t0 = System.nanoTime();
        BhandariAlgorithm bhandari = new BhandariAlgorithm(graph);
        List<Path> bhandariPaths = bhandari.findDisjointPaths(source, destination);
        runtimeStats.put("bhandari_ns", System.nanoTime() - t0);
        result.addBhandariPaths(bhandariPaths);

        // --- Stage 4: Yen's K-Shortest ---
        t0 = System.nanoTime();
        YenKShortestPaths yen = new YenKShortestPaths(graph);
        List<Path> yenPaths = yen.findKShortestPaths(source, destination, k);
        runtimeStats.put("yen_ns", System.nanoTime() - t0);
        result.addYenPaths(yenPaths);

        result.finalizeTopK();
        return result;
    }

    /**
     * Computes k shortest paths for ALL node pairs in the graph.
     */
    public Map<String, PathResult> computeAll() {
        Map<String, PathResult> allResults = new LinkedHashMap<>();
        List<Node> nodes = graph.getNodes();
        for (int i = 0; i < nodes.size(); i++) {
            for (int j = 0; j < nodes.size(); j++) {
                if (i == j) continue;
                String key = nodes.get(i).getLabel() + " -> " + nodes.get(j).getLabel();
                allResults.put(key, compute(i, j));
            }
        }
        return allResults;
    }

    public Map<String, Long> getRuntimeStats() { return Collections.unmodifiableMap(runtimeStats); }

    /* ================================================================== */
    /*  PathResult — Container for results of one (s,t) computation        */
    /* ================================================================== */

    public static class PathResult {
        private final int source;
        private final int destination;
        private final int k;

        private Path       dijkstraPath;
        private List<Path> suurballePaths = new ArrayList<>();
        private List<Path> bhandariPaths  = new ArrayList<>();
        private List<Path> yenPaths       = new ArrayList<>();
        private List<Path> topKPaths      = new ArrayList<>();

        PathResult(int source, int destination, int k) {
            this.source      = source;
            this.destination = destination;
            this.k           = k;
        }

        void addDijkstraPath(Path p)       { this.dijkstraPath = p; }
        void addSuurballePaths(List<Path> p) { this.suurballePaths = p; }
        void addBhandariPaths(List<Path> p)  { this.bhandariPaths = p; }
        void addYenPaths(List<Path> p)       { this.yenPaths = p; }

        /**
         * Merge all paths, deduplicate by node sequence, sort by cost,
         * keep top-k.
         */
        void finalizeTopK() {
            Set<Path> unique = new LinkedHashSet<>();
            if (dijkstraPath != null)   unique.add(dijkstraPath);
            unique.addAll(suurballePaths);
            unique.addAll(bhandariPaths);
            unique.addAll(yenPaths);

            List<Path> sorted = new ArrayList<>(unique);
            Collections.sort(sorted);
            topKPaths = sorted.subList(0, Math.min(k, sorted.size()));
        }

        public int getSource()            { return source; }
        public int getDestination()       { return destination; }
        public Path getDijkstraPath()     { return dijkstraPath; }
        public List<Path> getSuurballePaths() { return suurballePaths; }
        public List<Path> getBhandariPaths()  { return bhandariPaths; }
        public List<Path> getYenPaths()       { return yenPaths; }
        public List<Path> getTopKPaths()      { return topKPaths; }

        /**
         * Count how many of the top-k paths are link-disjoint with each other.
         */
        public int countLinkDisjointPairs() {
            int count = 0;
            for (int i = 0; i < topKPaths.size(); i++)
                for (int j = i + 1; j < topKPaths.size(); j++)
                    if (topKPaths.get(i).isLinkDisjointWith(topKPaths.get(j)))
                        count++;
            return count;
        }
    }
}
