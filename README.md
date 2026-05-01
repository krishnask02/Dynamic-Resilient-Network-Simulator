# K-Shortest Path System — Link-Disjoint Mesh Network Routing
### Algorithm Pipeline: Dijkstra → Suurballe → Bhandari → Yen

---

## Overview

This system computes the **k shortest paths** for every node-pair in a mesh network using a **four-algorithm pipeline**, with a strong emphasis on **link-disjoint path discovery** for fault-tolerant routing. Built for the NSFNET 14-node backbone topology, with support for any custom network via file input.

---

## Project Structure

```
ksp/
├── src/main/java/ksp/
│   ├── graph/
│   │   ├── Node.java              — Network node (router/switch)
│   │   ├── Edge.java              — Directed weighted link
│   │   ├── NetworkGraph.java      — Adjacency-list graph + deep copy
│   │   ├── Path.java              — Immutable path with disjoint-check API
│   │   ├── NSFNETTopology.java    — NSFNET 14-node built-in topology
│   │   └── GraphParser.java       — Custom .txt network file parser
│   ├── algorithms/
│   │   ├── DijkstraAlgorithm.java       — Stage 1: SSSP baseline
│   │   ├── SuurballeAlgorithm.java      — Stage 2: 2 disjoint paths (Johnson)
│   │   ├── BhandariAlgorithm.java       — Stage 3: 2 disjoint paths (Bellman-Ford)
│   │   ├── YenKShortestPaths.java       — Stage 4: k loopless paths
│   │   └── KShortestPathFinder.java     — Orchestrator + PathResult container
│   ├── output/
│   │   └── ReportWriter.java      — Formatted .txt report generator
│   └── main/
│       └── Main.java              — CLI entry point
└── README.md
```

---

## Algorithm Pipeline

```
INPUT: Network Graph G(V, E), integer k
         │
         ▼
┌─────────────────────────────────────────┐
│  STAGE 1 — DIJKSTRA                     │
│  Single-Source Shortest Path            │
│  → Optimal baseline path P₁             │
│  → Also used as sub-routine by          │
│    Suurballe and Yen                    │
│  Complexity: O((V+E) log V)             │
└─────────────────┬───────────────────────┘
                  │
                  ▼
┌─────────────────────────────────────────┐
│  STAGE 2 — SUURBALLE                    │
│  Johnson-reweighted residual graph      │
│  → 2 link-disjoint paths                │
│  → Optimal when weights ≥ 0             │
│  Complexity: O((V+E) log V)  [2 passes] │
└─────────────────┬───────────────────────┘
                  │
                  ▼
┌─────────────────────────────────────────┐
│  STAGE 3 — BHANDARI                     │
│  Edge deletion + Bellman-Ford residual  │
│  → 2 link-disjoint paths                │
│  → Handles negative residual edges      │
│  → More robust than Suurballe on        │
│    asymmetric/degenerate topologies     │
│  Complexity: O(V·E)                     │
└─────────────────┬───────────────────────┘
                  │
                  ▼
┌─────────────────────────────────────────┐
│  STAGE 4 — YEN'S K-SHORTEST             │
│  Spur-node based candidate generation   │
│  → k loopless shortest paths           │
│  → Deduplicates against Stages 1-3     │
│  Complexity: O(k·V·(V+E) log V)        │
└─────────────────┬───────────────────────┘
                  │
                  ▼
        MERGE + DEDUPLICATE
        RANK BY TOTAL COST
        SELECT TOP-K
                  │
                  ▼
          OUTPUT: ksp_results.txt
```

---

## Algorithms — Detailed Notes

### 1. Dijkstra (Stage 1 + Sub-routine)
Standard binary-heap Dijkstra for Single-Source Shortest Paths. All other algorithms use it as a sub-routine. Returns a `DijkstraResult` containing distance array and predecessor maps for efficient path reconstruction.

### 2. Suurballe (Stage 2 — Link-Disjoint)
Finds **two link-disjoint shortest paths** using Johnson's potential function for reweighting:
- Reduced cost: `w'(u,v) = w(u,v) + h(u) - h(v)` ensures all reduced weights ≥ 0
- Reverses P₁ edges in residual graph with negated reduced cost
- Second Dijkstra pass on residual → then edge cancellation extracts two disjoint paths
- **Optimal** for non-negative weight graphs

### 3. Bhandari (Stage 3 — Link-Disjoint, More Robust)
Identical goal to Suurballe but uses a different residual construction:
- Reverses P₁ edges with **negative original weights** (not reduced cost)
- Uses **Bellman-Ford** for the second pass (handles negative edge weights correctly)
- Performs edge cancellation on the two raw paths
- On some topologies where Suurballe fails to cancel correctly, Bhandari succeeds
- Reference: *Bhandari (1999), "Survivable Networks: Algorithms for Diverse Routing"*

### 4. Yen's K-Shortest Loopless Paths (Stage 4)
Generalizes shortest-path to k paths:
- **Spur node** iteration: for each position on the last confirmed path, removes conflicting edges and runs Dijkstra for a spur path
- Combines root segment + spur path into candidates
- Priority queue selects minimum-cost candidates
- Guarantees loopless (simple) paths, sorted by cost
- Reference: *Yen (1971), Management Science 17(11)*

---

## Link-Disjoint Routing

Paths from Suurballe and Bhandari are **tagged as link-disjoint** (`★DISJOINT★` in output).

The `Path` class provides:
- `isLinkDisjointWith(Path other)` — checks edge-ID intersection
- `isNodeDisjointWith(Path other)` — checks intermediate-node intersection

Link-disjoint paths are critical for:
- **Survivable routing** (if one link fails, the disjoint path is unaffected)
- **Load balancing** across multiple physical routes
- **Protection switching** in SONET/SDH and optical networks

---

## NSFNET Topology

The National Science Foundation Network (14-node backbone, 1992):

```
Seattle ──── PaloAlto ──── SanDiego
   │    \       │               │
   │     \   SaltLakeCity      Houston
   │      \     │    \           │
AnnArbor   ──Boulder  ──       Atlanta
   │  \  \      │                │
   │   \  Lincoln──Champaign  CollegePark
   │    \            │    \   /    │
   │     ─────────Pittsburgh─    Ithaca
   │                              │
   └──────────────────────────Princeton
```

Nodes: Seattle, PaloAlto, SanDiego, SaltLakeCity, Boulder, Houston, Lincoln,
       Champaign, Pittsburgh, Atlanta, CollegePark, Ithaca, Princeton, AnnArbor

---

## Build & Run

### Compile
```bash
find src -name "*.java" > sources.txt
javac -d out @sources.txt
```

### Run (NSFNET default, k=3)
```bash
java -cp out ksp.main.Main
```

### Run with options
```bash
java -cp out ksp.main.Main -k 5                         # k=5 paths
java -cp out ksp.main.Main -f mynetwork.txt             # custom graph
java -cp out ksp.main.Main -k 4 -o report.txt -f net.txt
```

### Create JAR
```bash
jar cfe ksp.jar ksp.main.Main -C out .
java -jar ksp.jar -k 3
```

---

## Custom Input Format

```
# Comments start with #
NODES 6
0 Seattle
1 Denver
2 Chicago
3 NewYork
4 Atlanta
5 Dallas
EDGES
0 1 8.3
1 2 7.0
2 3 4.5
3 4 6.2
4 5 5.1
5 0 14.0
1 3 9.0
2 4 7.3
```

---

## Output Format

The report (`ksp_results.txt`) contains for every node-pair:

```
────────────────────────────────────────────────────────────────────────────────
  PAIR   1 : Seattle -> PaloAlto
────────────────────────────────────────────────────────────────────────────────
  [Dijkstra - Shortest Path]
    Seattle → PaloAlto  [cost=12.1000, hops=1]

  [Suurballe - Link-Disjoint Pair]
    Seattle → PaloAlto  [cost=12.1000, hops=1] ★DISJOINT★
    Seattle → SaltLakeCity → PaloAlto  [cost=16.1000, hops=2] ★DISJOINT★

  [Bhandari - Link-Disjoint Pair (Bellman-Ford residual)]
    Seattle → PaloAlto  [cost=12.1000, hops=1] ★DISJOINT★
    Seattle → SaltLakeCity → PaloAlto  [cost=16.1000, hops=2] ★DISJOINT★

  [Yen - Top-3 Loopless Paths]
    #1 Seattle → PaloAlto  [cost=12.1000, hops=1]
    #2 Seattle → SaltLakeCity → PaloAlto  [cost=16.1000, hops=2]
    #3 Seattle → AnnArbor → ... → PaloAlto  [cost=35.2000, hops=5]

  ── MERGED TOP-3 RANKING ──
    #1 Seattle → PaloAlto  [cost=12.1000, hops=1]
    #2 Seattle → SaltLakeCity → PaloAlto  [cost=16.1000, hops=2]
    #3 Seattle → AnnArbor → ... → PaloAlto  [cost=35.2000, hops=5]
     Link-disjoint pairs in top-3: 1
```

---

## Complexity Summary

| Algorithm  | Time Complexity        | Space  | Disjoint? | Notes                    |
|------------|------------------------|--------|-----------|--------------------------|
| Dijkstra   | O((V+E) log V)         | O(V+E) | No        | Baseline, sub-routine    |
| Suurballe  | O((V+E) log V)         | O(V+E) | Yes       | Optimal, non-neg weights |
| Bhandari   | O(V·E)                 | O(V+E) | Yes       | Bellman-Ford, robust     |
| Yen        | O(k·V·(V+E) log V)     | O(kV)  | No        | k loopless paths         |

---

## References

1. Dijkstra, E.W. (1959). "A note on two problems in connexion with graphs." *Numerische Mathematik*, 1, 269–271.
2. Suurballe, J.W. (1974). "Disjoint paths in a network." *Networks*, 4(2), 125–145.
3. Bhandari, R. (1999). *Survivable Networks: Algorithms for Diverse Routing.* Springer.
4. Yen, J.Y. (1971). "Finding the k Shortest Loopless Paths in a Network." *Management Science*, 17(11), 712–716.
5. Johnson, D.B. (1977). "Efficient algorithms for shortest paths in sparse networks." *JACM*, 24(1), 1–13.
