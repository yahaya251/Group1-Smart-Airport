import java.util.Arrays;
import java.util.Random;

/** Standalone checks, including an independent all-pairs distance oracle. */
public final class RouteMapTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected an invalid operation to be rejected.");
        } catch (IllegalArgumentException expected) {
            check(!expected.getMessage().isEmpty(), "Missing error message");
        }
    }

    private static void routesAndEdits() {
        RouteMap map = new RouteMap();
        for (String v : Arrays.asList("A", "B", "C", "D")) map.addVertex(v);
        map.addEdge("A", "C", 9);
        map.addEdge("A", "B", 2);
        map.addEdge("B", "C", 3);
        check(map.contains("A") && !map.contains("X"), "Vertex search");
        check(map.neighbors("C").equals("C -> A (9 s), B (3 s)"), "Reverse links");
        check(String.join(",", map.bfs("A")).equals("A,C,B"), "BFS order and cycle");
        check(map.shortest("A", "C").toString().equals("A -> B -> C (5 s)"), "Weighted route");
        check(String.join(",", map.shortest("C", "A").nodes).equals("C,B,A"), "Reverse path");
        check(map.shortest("D", "D").cost == 0, "Identity route");
        rejects(() -> map.shortest("D", "A"));

        String before = map.describe();
        rejects(() -> map.addVertex("A"));
        rejects(() -> map.addVertex(null));
        rejects(() -> map.addVertex("   "));
        rejects(() -> map.addEdge("C", "A", 1));
        rejects(() -> map.addEdge("A", "X", 1));
        rejects(() -> map.addEdge("A", "A", 1));
        rejects(() -> map.addEdge("A", "D", 0));
        rejects(() -> map.addEdge("A", "D", -3));
        rejects(() -> map.removeEdge("A", "D"));
        rejects(() -> map.removeVertex("X"));
        rejects(() -> map.bfs("X"));
        rejects(() -> map.shortest("A", "X"));
        check(before.equals(map.describe()), "Failed edits must leave all routes intact");

        RouteMap saved = map.copy();
        map.removeEdge("C", "B");
        check(map.shortest("A", "C").cost == 9, "Removed both directions");
        map.removeVertex("A");
        check(!map.contains("A") && map.bfs("B").size() == 1, "Removed incident links");
        check(!map.edges().iterator().hasNext(), "No deleted edges in export");
        check(saved.describe().equals(before), "Copy preserves order and independent state");
        RouteMap loaded = new RouteMap();
        for (String v : saved.vertices()) loaded.addVertex(v);
        for (RouteMap.Edge edge : saved.edges()) loaded.addEdge(edge.from, edge.to, edge.seconds);
        check(before.equals(loaded.describe()), "Round trip including isolated vertices");
        map.addEdge("B", "C", Integer.MAX_VALUE);
        map.addEdge("D", "C", Integer.MAX_VALUE);
        check(map.shortest("B", "D").cost == 4294967294L, "Total exceeds int range");
    }

    // Cross-check the heap algorithm with Floyd-Warshall on small seeded graphs.
    private static void compareAllPairs() {
        Random random = new Random(1002);
        int n = 8;
        int infinity = 1000000;
        for (int round = 0; round < 20; round++) {
            RouteMap graph = new RouteMap();
            int[][] d = new int[n][n];
            for (int i = 0; i < n; i++) {
                graph.addVertex("V" + i);
                Arrays.fill(d[i], infinity);
                d[i][i] = 0;
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < i; j++) {
                    if (random.nextInt(3) == 0) {
                        d[i][j] = d[j][i] = 1 + random.nextInt(12);
                        graph.addEdge("V" + i, "V" + j, d[i][j]);
                    }
                }
            }
            for (int k = 0; k < n; k++)
                for (int i = 0; i < n; i++)
                    for (int j = 0; j < n; j++)
                        d[i][j] = Math.min(d[i][j], d[i][k] + d[k][j]);
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    String a = "V" + i, b = "V" + j;
                    if (d[i][j] == infinity) rejects(() -> graph.shortest(a, b));
                    else check(graph.shortest(a, b).cost == d[i][j], "Wrong cost: " + a + " to " + b);
                }
            }
        }
    }

    public static void main(String[] args) {
        routesAndEdits();
        compareAllPairs();
        System.out.println("RouteMapTest PASS (edits, BFS, paths and 1,280 all-pairs checks)");
    }
}
