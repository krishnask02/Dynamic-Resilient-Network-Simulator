package ksp.main;

import ksp.algorithms.KShortestPathFinder;
import ksp.algorithms.KShortestPathFinder.PathResult;
import ksp.graph.*;
import ksp.output.ReportWriter;

import java.io.*;
import java.util.*;

/**
 * ┌─────────────────────────────────────────────────────────────────────┐
 * │   K-Shortest Path System — Mesh Network Routing                     │
 * │   Algorithm Pipeline: Dijkstra → Suurballe → Bhandari → Yen        │
 * │   Features: Link-Disjoint Paths, NSFNET topology, Custom input      │
 * └─────────────────────────────────────────────────────────────────────┘
 *
 * Usage:
 *   java -jar ksp.jar                    → NSFNET, k=3, output=ksp_results.txt
 *   java -jar ksp.jar -k 5               → k=5 paths per pair
 *   java -jar ksp.jar -f my_network.txt  → custom network file
 *   java -jar ksp.jar -k 4 -o results.txt -f net.txt
 */
public class Main {

    public static void main(String[] args) throws Exception {
        System.out.println("╔══════════════════════════════════════════════════════════╗");
        System.out.println("║   K-Shortest Path System  |  Link-Disjoint Mesh Routing ║");
        System.out.println("║   Dijkstra + Suurballe + Bhandari + Yen Pipeline        ║");
        System.out.println("╚══════════════════════════════════════════════════════════╝");
        System.out.println();

        // --- Parse CLI arguments ---
        int    k          = 3;
        String inputFile  = null;
        String outputFile = "ksp_results.txt";

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-k": k         = Integer.parseInt(args[++i]); break;
                case "-f": inputFile  = args[++i]; break;
                case "-o": outputFile = args[++i]; break;
                case "-h": printHelp(); return;
            }
        }

        // --- Load graph ---
        NetworkGraph graph;
        if (inputFile != null) {
            System.out.println("[INFO] Loading graph from: " + inputFile);
            graph = GraphParser.parse(inputFile);
        } else {
            System.out.println("[INFO] Using NSFNET 14-node backbone topology");
            graph = NSFNETTopology.build();
        }
        System.out.printf("[INFO] Graph loaded: %d nodes, %d undirected links%n",
                graph.nodeCount(), graph.edgeCount() / 2);
        System.out.printf("[INFO] Computing k=%d shortest paths for all %d node-pairs...%n",
                k, graph.nodeCount() * (graph.nodeCount() - 1));
        System.out.println();

        // --- Run algorithm pipeline ---
        long start = System.currentTimeMillis();
        KShortestPathFinder finder = new KShortestPathFinder(graph, k);
        Map<String, PathResult> results = finder.computeAll();
        long elapsed = System.currentTimeMillis() - start;

        System.out.printf("[INFO] Computation complete in %d ms%n", elapsed);

        // --- Preview to console ---
        printConsolePreview(graph, results, k);

        // --- Write full report ---
        ReportWriter writer = new ReportWriter(graph, results, k, outputFile);
        writer.write();

        System.out.println("\n[INFO] Done. Open '" + outputFile + "' for the complete report.");
    }

    /* ------------------------------------------------------------------ */
    /*  Console preview (first few pairs)                                   */
    /* ------------------------------------------------------------------ */

    private static void printConsolePreview(NetworkGraph graph,
                                            Map<String, PathResult> results, int k) {
        System.out.println("══════════════════════════════════════════════════");
        System.out.println("  CONSOLE PREVIEW — First 3 node-pairs");
        System.out.println("══════════════════════════════════════════════════");

        int count = 0;
        for (Map.Entry<String, PathResult> entry : results.entrySet()) {
            if (count++ >= 3) break;
            PathResult r = entry.getValue();
            System.out.println("\n  ▶ " + entry.getKey());

            System.out.println("    Dijkstra  : " +
                (r.getDijkstraPath() != null ? formatPath(graph, r.getDijkstraPath()) : "N/A"));

            if (!r.getBhandariPaths().isEmpty()) {
                System.out.println("    Bhandari  :");
                for (Path p : r.getBhandariPaths())
                    System.out.println("      → " + formatPath(graph, p));
            }

            System.out.println("    Yen Top-" + k + " :");
            int rank = 1;
            for (Path p : r.getTopKPaths())
                System.out.printf("      #%d %s%n", rank++, formatPath(graph, p));
        }
        System.out.println("\n  [Full results in output file]");
        System.out.println("══════════════════════════════════════════════════\n");
    }

    private static String formatPath(NetworkGraph g, Path p) {
        StringBuilder sb = new StringBuilder();
        List<Integer> nodes = p.getNodes();
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) sb.append("→");
            sb.append(g.getNode(nodes.get(i)).getLabel());
        }
        sb.append(String.format(" (cost=%.2f)", p.getTotalCost()));
        if (p.isLinkDisjoint()) sb.append(" ★");
        return sb.toString();
    }

    private static void printHelp() {
        System.out.println("Usage: java -jar ksp.jar [options]");
        System.out.println("  -k <int>    Number of shortest paths per node-pair (default: 3)");
        System.out.println("  -f <file>   Input graph file (default: NSFNET built-in)");
        System.out.println("  -o <file>   Output report file (default: ksp_results.txt)");
        System.out.println("  -h          Show this help");
        System.out.println("\nInput file format:");
        System.out.println("  NODES <count>");
        System.out.println("  <id> <label>");
        System.out.println("  EDGES");
        System.out.println("  <u> <v> <weight>");
    }
}
