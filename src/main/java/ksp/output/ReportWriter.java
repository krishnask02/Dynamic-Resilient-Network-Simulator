package ksp.output;

import ksp.algorithms.KShortestPathFinder;
import ksp.algorithms.KShortestPathFinder.PathResult;
import ksp.graph.*;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Generates a detailed, human-readable text report of k-shortest path results.
 * Output is both written to a file and optionally printed to console.
 */
public class ReportWriter {

    private final NetworkGraph                graph;
    private final Map<String, PathResult>     results;
    private final int                         k;
    private final String                      outputPath;

    private static final String SEP_HEAVY = "═".repeat(80);
    private static final String SEP_LIGHT = "─".repeat(80);
    private static final String SEP_MID   = "·".repeat(80);

    public ReportWriter(NetworkGraph graph, Map<String, PathResult> results,
                        int k, String outputPath) {
        this.graph      = graph;
        this.results    = results;
        this.k          = k;
        this.outputPath = outputPath;
    }

    public void write() throws IOException {
        StringBuilder sb = buildReport();
        try (PrintWriter pw = new PrintWriter(new FileWriter(outputPath))) {
            pw.print(sb.toString());
        }
        System.out.println("[INFO] Report written to: " + outputPath);
    }

    /* ------------------------------------------------------------------ */
    /*  Report construction                                                  */
    /* ------------------------------------------------------------------ */

    private StringBuilder buildReport() {
        StringBuilder sb = new StringBuilder();
        String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

        // ---- Header ----
        sb.append(SEP_HEAVY).append("\n");
        sb.append("  K-SHORTEST PATH ANALYSIS — MESH NETWORK\n");
        sb.append("  Algorithm Pipeline: Dijkstra → Suurballe → Bhandari → Yen\n");
        sb.append("  Link-Disjoint Routing System\n");
        sb.append(SEP_HEAVY).append("\n\n");
        sb.append("  Generated : ").append(ts).append("\n");
        sb.append("  Network   : ").append(graph.nodeCount()).append(" nodes, ")
          .append(graph.edgeCount() / (graph.isDirected() ? 1 : 2)).append(" undirected links\n");
        sb.append("  K value   : ").append(k).append(" shortest paths per node-pair\n\n");

        // ---- Topology summary ----
        appendTopologySection(sb);

        // ---- Per-pair results ----
        sb.append(SEP_HEAVY).append("\n");
        sb.append("  K-SHORTEST PATHS — ALL NODE PAIRS\n");
        sb.append(SEP_HEAVY).append("\n\n");

        int pairIdx = 1;
        for (Map.Entry<String, PathResult> entry : results.entrySet()) {
            appendPairSection(sb, pairIdx++, entry.getKey(), entry.getValue());
        }

        // ---- Summary statistics ----
        appendSummaryStats(sb);

        return sb;
    }

    private void appendTopologySection(StringBuilder sb) {
        sb.append(SEP_HEAVY).append("\n");
        sb.append("  NETWORK TOPOLOGY (NSFNET 14-Node Backbone)\n");
        sb.append(SEP_HEAVY).append("\n\n");
        sb.append("  Nodes:\n");
        for (Node n : graph.getNodes()) {
            sb.append(String.format("    [%2d] %-16s", n.getId(), n.getLabel()));
            if (n.getX() != 0)
                sb.append(String.format(" (%.1f°N, %.1f°W)", n.getX(), Math.abs(n.getY())));
            sb.append("\n");
        }
        sb.append("\n  Links (undirected):\n");
        Set<String> seen = new HashSet<>();
        for (Node nd : graph.getNodes()) {
            for (Edge e : graph.getNeighbors(nd.getId())) {
                String key = Math.min(e.getSource(), e.getDestination()) + "-" +
                             Math.max(e.getSource(), e.getDestination());
                if (!seen.add(key)) continue;
                sb.append(String.format("    %-14s ↔ %-14s  weight=%.2f%n",
                    graph.getNode(e.getSource()).getLabel(),
                    graph.getNode(e.getDestination()).getLabel(),
                    e.getWeight()));
            }
        }
        sb.append("\n");
    }

    private void appendPairSection(StringBuilder sb, int idx, String label, PathResult r) {
        sb.append(SEP_LIGHT).append("\n");
        sb.append(String.format("  PAIR %3d : %s%n", idx, label));
        sb.append(SEP_LIGHT).append("\n");

        // Dijkstra
        sb.append("  [Dijkstra - Shortest Path]\n");
        if (r.getDijkstraPath() != null)
            sb.append("    ").append(formatPath(r.getDijkstraPath())).append("\n");
        else
            sb.append("    (no path)\n");

        // Suurballe
        sb.append("\n  [Suurballe - Link-Disjoint Pair]\n");
        if (r.getSuurballePaths().isEmpty())
            sb.append("    (no disjoint pair found)\n");
        else
            for (Path p : r.getSuurballePaths())
                sb.append("    ").append(formatPath(p)).append("\n");

        // Bhandari
        sb.append("\n  [Bhandari - Link-Disjoint Pair (Bellman-Ford residual)]\n");
        if (r.getBhandariPaths().isEmpty())
            sb.append("    (no disjoint pair found)\n");
        else
            for (Path p : r.getBhandariPaths())
                sb.append("    ").append(formatPath(p)).append("\n");

        // Yen
        sb.append("\n  [Yen - Top-").append(k).append(" Loopless Paths]\n");
        if (r.getYenPaths().isEmpty())
            sb.append("    (no paths found)\n");
        else {
            int rank = 1;
            for (Path p : r.getYenPaths())
                sb.append(String.format("    #%d %s%n", rank++, formatPath(p)));
        }

        // Final merged top-k
        sb.append("\n  ── MERGED TOP-").append(k).append(" RANKING ──\n");
        int rank = 1;
        for (Path p : r.getTopKPaths())
            sb.append(String.format("    #%d %s%n", rank++, formatPath(p)));

        sb.append(String.format("     Link-disjoint pairs in top-%d: %d%n",
                k, r.countLinkDisjointPairs()));
        sb.append("\n");
    }

    private void appendSummaryStats(StringBuilder sb) {
        sb.append(SEP_HEAVY).append("\n");
        sb.append("  SUMMARY STATISTICS\n");
        sb.append(SEP_HEAVY).append("\n\n");

        int totalPairs = results.size();
        int withDisjoint = 0;
        double totalPathsPerPair = 0;
        double minCost = Double.MAX_VALUE, maxCost = 0;

        for (PathResult r : results.values()) {
            if (!r.getSuurballePaths().isEmpty() || !r.getBhandariPaths().isEmpty())
                withDisjoint++;
            totalPathsPerPair += r.getTopKPaths().size();
            for (Path p : r.getTopKPaths()) {
                if (p.getTotalCost() < minCost) minCost = p.getTotalCost();
                if (p.getTotalCost() > maxCost) maxCost = p.getTotalCost();
            }
        }

        sb.append(String.format("  Total node-pairs analyzed   : %d%n", totalPairs));
        sb.append(String.format("  Pairs with disjoint paths   : %d (%.1f%%)%n",
                withDisjoint, 100.0 * withDisjoint / totalPairs));
        sb.append(String.format("  Avg paths per pair          : %.2f%n",
                totalPathsPerPair / totalPairs));
        sb.append(String.format("  Path cost range             : [%.4f , %.4f]%n",
                minCost, maxCost));
        sb.append("\n").append(SEP_HEAVY).append("\n");
        sb.append("  END OF REPORT\n");
        sb.append(SEP_HEAVY).append("\n");
    }

    /* ------------------------------------------------------------------ */
    /*  Formatting helpers                                                   */
    /* ------------------------------------------------------------------ */

    private String formatPath(Path p) {
        StringBuilder sb = new StringBuilder();
        List<Integer> nodes = p.getNodes();
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) sb.append(" → ");
            sb.append(graph.getNode(nodes.get(i)).getLabel());
        }
        sb.append(String.format("  [cost=%.4f, hops=%d]", p.getTotalCost(), p.hopCount()));
        if (p.isLinkDisjoint()) sb.append(" ★DISJOINT★");
        return sb.toString();
    }
}
