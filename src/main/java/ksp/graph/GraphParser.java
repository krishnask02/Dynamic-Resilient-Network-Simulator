package ksp.graph;

import java.io.*;
import java.util.*;

/**
 * Parses a plain-text graph file into a NetworkGraph.
 *
 * File format:
 * -----------
 * # Lines starting with '#' are comments
 * NODES <count>
 * <id> <label>
 * ...
 * EDGES
 * <u> <v> <weight>
 * ...
 *
 * Example:
 * --------
 * # 4-node test network
 * NODES 4
 * 0 Alpha
 * 1 Beta
 * 2 Gamma
 * 3 Delta
 * EDGES
 * 0 1 5.0
 * 1 2 3.0
 * 2 3 2.5
 * 0 3 10.0
 */
public class GraphParser {

    public static NetworkGraph parse(String filePath) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            return doParse(br);
        }
    }

    public static NetworkGraph parseFromString(String content) throws IOException {
        try (BufferedReader br = new BufferedReader(new StringReader(content))) {
            return doParse(br);
        }
    }

    private static NetworkGraph doParse(BufferedReader br) throws IOException {
        String line;
        int nodeCount = 0;
        boolean readingNodes = false, readingEdges = false;
        List<String[]> nodeLines = new ArrayList<>();
        List<String[]> edgeLines = new ArrayList<>();

        while ((line = br.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("NODES")) {
                nodeCount = Integer.parseInt(line.split("\\s+")[1]);
                readingNodes = true; readingEdges = false;
                continue;
            }
            if (line.equals("EDGES")) {
                readingNodes = false; readingEdges = true;
                continue;
            }
            if (readingNodes) nodeLines.add(line.split("\\s+"));
            else if (readingEdges) edgeLines.add(line.split("\\s+"));
        }

        NetworkGraph g = new NetworkGraph(nodeCount, false);
        for (String[] parts : nodeLines) {
            int id = Integer.parseInt(parts[0]);
            String label = parts.length > 1 ? parts[1] : "N" + id;
            g.addNode(new Node(id, label));
        }
        for (String[] parts : edgeLines) {
            int u = Integer.parseInt(parts[0]);
            int v = Integer.parseInt(parts[1]);
            double w = parts.length > 2 ? Double.parseDouble(parts[2]) : 1.0;
            g.addEdge(u, v, w);
        }
        return g;
    }
}
