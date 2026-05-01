package ksp.test;

import ksp.algorithms.*;
import ksp.graph.*;

import java.util.*;

/**
 * Self-contained test suite — no JUnit dependency required.
 * Tests all four algorithms on known topologies with verifiable results.
 *
 * Run:  java -cp out ksp.test.AlgorithmTests
 */
public class AlgorithmTests {

    private static int passed = 0, failed = 0;

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║  KSP Algorithm Test Suite                ║");
        System.out.println("╚══════════════════════════════════════════╝\n");

        testDijkstraSimple();
        testDijkstraNoPath();
        testSuurballeSimpleDiamond();
        testBhandariSimpleDiamond();
        testYenSimpleGraph();
        testYenKGreaterThanPaths();
        testLinkDisjointCheck();
        testNSFNETDijkstra();
        testPipelineSmallGraph();

        System.out.println("\n══════════════════════════════════════════");
        System.out.printf("  Results: %d passed, %d failed%n", passed, failed);
        if (failed == 0) System.out.println("  ALL TESTS PASSED ✓");
        else             System.out.println("  SOME TESTS FAILED ✗");
        System.out.println("══════════════════════════════════════════");
    }

    /* ═══════════════════════════════════════════════ */
    /*  DIJKSTRA TESTS                                 */
    /* ═══════════════════════════════════════════════ */

    static void testDijkstraSimple() {
        // Linear chain: 0-1-2-3 with weights 1,2,3
        NetworkGraph g = new NetworkGraph(4, false);
        for (int i = 0; i < 4; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 1); g.addEdge(1, 2, 2); g.addEdge(2, 3, 3);

        DijkstraAlgorithm d = new DijkstraAlgorithm(g);
        Path p = d.shortestPath(0, 3);

        assertNotNull("dijkstra_simple: path exists", p);
        assertEquals("dijkstra_simple: cost=6", 6.0, p.getTotalCost(), 1e-9);
        assertEquals("dijkstra_simple: hops=3", 3, p.hopCount());
        assertListEquals("dijkstra_simple: nodes", List.of(0,1,2,3), p.getNodes());
    }

    static void testDijkstraNoPath() {
        NetworkGraph g = new NetworkGraph(3, true); // directed
        for (int i = 0; i < 3; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 5);
        // No edge to node 2

        DijkstraAlgorithm d = new DijkstraAlgorithm(g);
        Path p = d.shortestPath(0, 2);
        assertNull("dijkstra_no_path: returns null", p);
    }

    /* ═══════════════════════════════════════════════ */
    /*  SUURBALLE TESTS                                */
    /* ═══════════════════════════════════════════════ */

    static void testSuurballeSimpleDiamond() {
        // Diamond: 0→{1,2}→3, weights: 0-1=1, 0-2=2, 1-3=2, 2-3=1
        NetworkGraph g = new NetworkGraph(4, false);
        for (int i = 0; i < 4; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 1);
        g.addEdge(0, 2, 2);
        g.addEdge(1, 3, 2);
        g.addEdge(2, 3, 1);

        SuurballeAlgorithm s = new SuurballeAlgorithm(g);
        List<Path> paths = s.findDisjointPaths(0, 3);

        assertEquals("suurballe_diamond: 2 paths found", 2, paths.size());

        // Both paths must be link-disjoint
        if (paths.size() == 2) {
            assertTrue("suurballe_diamond: paths are link-disjoint",
                    paths.get(0).isLinkDisjointWith(paths.get(1)));
        }
    }

    /* ═══════════════════════════════════════════════ */
    /*  BHANDARI TESTS                                 */
    /* ═══════════════════════════════════════════════ */

    static void testBhandariSimpleDiamond() {
        NetworkGraph g = new NetworkGraph(4, false);
        for (int i = 0; i < 4; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 1);
        g.addEdge(0, 2, 2);
        g.addEdge(1, 3, 2);
        g.addEdge(2, 3, 1);

        BhandariAlgorithm b = new BhandariAlgorithm(g);
        List<Path> paths = b.findDisjointPaths(0, 3);

        assertEquals("bhandari_diamond: 2 paths found", 2, paths.size());
        if (paths.size() == 2) {
            // Combined cost of two disjoint paths must be 1+2+2+1 = 6
            double totalCost = paths.get(0).getTotalCost() + paths.get(1).getTotalCost();
            assertEquals("bhandari_diamond: combined cost=6", 6.0, totalCost, 1e-6);
        }
    }

    /* ═══════════════════════════════════════════════ */
    /*  YEN TESTS                                      */
    /* ═══════════════════════════════════════════════ */

    static void testYenSimpleGraph() {
        // Square + diagonal: 0-1-3, 0-2-3, 0-1-2-3 with various weights
        NetworkGraph g = new NetworkGraph(4, false);
        for (int i = 0; i < 4; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 1);
        g.addEdge(1, 3, 1);
        g.addEdge(0, 2, 2);
        g.addEdge(2, 3, 2);
        g.addEdge(1, 2, 1);

        YenKShortestPaths yen = new YenKShortestPaths(g);
        List<Path> paths = yen.findKShortestPaths(0, 3, 3);

        assertTrue("yen_simple: at least 2 paths", paths.size() >= 2);
        // First path must be the cheapest
        for (int i = 1; i < paths.size(); i++) {
            assertTrue("yen_simple: paths sorted by cost",
                    paths.get(i).getTotalCost() >= paths.get(i-1).getTotalCost());
        }
        assertEquals("yen_simple: first path cost=2", 2.0, paths.get(0).getTotalCost(), 1e-9);
    }

    static void testYenKGreaterThanPaths() {
        // Chain 0-1-2: only 1 path exists, k=5 should return just 1
        NetworkGraph g = new NetworkGraph(3, true);
        for (int i = 0; i < 3; i++) g.addNode(new Node(i, "N" + i));
        g.addEdge(0, 1, 1);
        g.addEdge(1, 2, 1);

        YenKShortestPaths yen = new YenKShortestPaths(g);
        List<Path> paths = yen.findKShortestPaths(0, 2, 5);

        assertEquals("yen_k_overflow: returns available paths only", 1, paths.size());
    }

    /* ═══════════════════════════════════════════════ */
    /*  LINK-DISJOINT CHECK TESTS                      */
    /* ═══════════════════════════════════════════════ */

    static void testLinkDisjointCheck() {
        // Path 1: 0→1→2, edge IDs [0, 1]
        // Path 2: 0→3→2, edge IDs [2, 3]
        Path p1 = new Path(List.of(0,1,2), List.of(0,1), 5.0, true);
        Path p2 = new Path(List.of(0,3,2), List.of(2,3), 6.0, true);
        Path p3 = new Path(List.of(0,1,3), List.of(0,4), 4.0, false);

        assertTrue("disjoint_check: p1 and p2 are disjoint", p1.isLinkDisjointWith(p2));
        assertFalse("disjoint_check: p1 and p3 share edge 0", p1.isLinkDisjointWith(p3));
    }

    /* ═══════════════════════════════════════════════ */
    /*  NSFNET INTEGRATION TEST                        */
    /* ═══════════════════════════════════════════════ */

    static void testNSFNETDijkstra() {
        NetworkGraph nsfnet = NSFNETTopology.build();

        assertEquals("nsfnet: 14 nodes", 14, nsfnet.nodeCount());
        assertTrue("nsfnet: edges present", nsfnet.edgeCount() > 0);

        DijkstraAlgorithm d = new DijkstraAlgorithm(nsfnet);
        // Seattle (0) → Princeton (12) — path must exist
        Path p = d.shortestPath(0, 12);
        assertNotNull("nsfnet: Seattle->Princeton path exists", p);
        assertTrue("nsfnet: cost > 0", p.getTotalCost() > 0);
        assertEquals("nsfnet: path starts at Seattle", 0, p.getSource());
        assertEquals("nsfnet: path ends at Princeton", 12, p.getDestination());

        System.out.println("  [INFO] NSFNET Seattle→Princeton: " + p);
    }

    /* ═══════════════════════════════════════════════ */
    /*  FULL PIPELINE TEST                             */
    /* ═══════════════════════════════════════════════ */

    static void testPipelineSmallGraph() {
        NetworkGraph g = NSFNETTopology.buildSmallRing();
        KShortestPathFinder finder = new KShortestPathFinder(g, 3);
        KShortestPathFinder.PathResult result = finder.compute(0, 3);

        assertNotNull("pipeline: result not null", result);
        assertTrue("pipeline: top-k not empty", !result.getTopKPaths().isEmpty());
        assertTrue("pipeline: top-k sorted",
                result.getTopKPaths().size() < 2 ||
                result.getTopKPaths().get(0).getTotalCost() <=
                result.getTopKPaths().get(1).getTotalCost());

        System.out.println("  [INFO] Pipeline small ring (0→3):");
        for (Path p : result.getTopKPaths())
            System.out.println("    " + p);
    }

    /* ═══════════════════════════════════════════════ */
    /*  Assertion helpers                              */
    /* ═══════════════════════════════════════════════ */

    static void assertTrue(String name, boolean condition) {
        if (condition) { System.out.println("  ✓ " + name); passed++; }
        else           { System.out.println("  ✗ " + name + " [EXPECTED true]"); failed++; }
    }

    static void assertFalse(String name, boolean condition) {
        assertTrue(name, !condition);
    }

    static void assertNotNull(String name, Object obj) {
        assertTrue(name, obj != null);
    }

    static void assertNull(String name, Object obj) {
        assertTrue(name + " [expected null]", obj == null);
    }

    static void assertEquals(String name, int expected, int actual) {
        if (expected == actual) { System.out.println("  ✓ " + name); passed++; }
        else { System.out.println("  ✗ " + name + " [expected=" + expected + ", actual=" + actual + "]"); failed++; }
    }

    static void assertEquals(String name, double expected, double actual, double eps) {
        if (Math.abs(expected - actual) <= eps) { System.out.println("  ✓ " + name); passed++; }
        else { System.out.println("  ✗ " + name + " [expected=" + expected + ", actual=" + actual + "]"); failed++; }
    }

    static void assertListEquals(String name, List<?> expected, List<?> actual) {
        assertTrue(name, expected.equals(actual));
    }
}
