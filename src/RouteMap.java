import java.util.Comparator;

// A row lists the direct neighbours of one terminal location.
public final class RouteMap {
    private final Dictionary<String, Dictionary<String, Edge>> adj;
    private final Dictionary<Edge, Edge> routes;

    public RouteMap() {
        this.adj = new Dictionary<String, Dictionary<String, Edge>>();
        this.routes = new Dictionary<Edge, Edge>();
    }

    public static final class Edge {
        public final String from;
        public final String to;
        public final int seconds;

        private Edge(String from, String to, int seconds) {
            this.from = from;
            this.to = to;
            this.seconds = seconds;
        }
    }

    public static final class Path {
        public final LinkedList<String> nodes;
        public final long cost;

        private Path(LinkedList<String> nodes, long cost) {
            this.nodes = nodes;
            this.cost = cost;
        }

        @Override
        public String toString() {
            String route = String.join(" -> ", nodes);
            return route + " (" + cost + " s)";
        }
    }

    public boolean contains(String name) {
        if (name == null) {
            return false;
        }
        return adj.containsKey(name);
    }

    private Dictionary<String, Edge> row(String name) {
        if (!contains(name)) {
            throw new IllegalArgumentException("Unknown location: " + name);
        }
        return adj.get(name);
    }

    public void addVertex(String name) {
        if (name == null || name.matches("(?U)\\s*")) {
            throw new IllegalArgumentException("Enter a location name.");
        }
        if (contains(name)) {
            throw new IllegalArgumentException("Location already exists: " + name);
        }
        Dictionary<String, Edge> neighbours = new Dictionary<String, Edge>();
        adj.put(name, neighbours);
    }

    public void addEdge(String from, String to, int seconds) {
        Dictionary<String, Edge> source = row(from);
        Dictionary<String, Edge> destination = row(to);
        if (from.equals(to)) {
            throw new IllegalArgumentException("Choose two different locations.");
        }
        if (seconds <= 0) {
            throw new IllegalArgumentException("Travel time must be positive.");
        }
        if (source.containsKey(to)) {
            throw new IllegalArgumentException("This route already exists.");
        }

        // Both directions share one edge. Keep one entry in insertion order for copy().
        Edge edge = new Edge(from, to, seconds);
        source.put(to, edge);
        destination.put(from, edge);
        routes.put(edge, edge);
    }

    public void removeEdge(String from, String to) {
        Dictionary<String, Edge> source = row(from);
        Dictionary<String, Edge> destination = row(to);
        if (!source.containsKey(to)) {
            throw new IllegalArgumentException("No direct route to remove.");
        }
        Edge edge = source.remove(to);
        destination.remove(from);
        routes.remove(edge);
    }

    public void removeVertex(String name) {
        Dictionary<String, Edge> neighbours = row(name);
        // Leave this row intact while removing the links back to it.
        for (String next : neighbours.keys()) {
            Dictionary<String, Edge> other = adj.get(next);
            Edge edge = other.remove(name);
            routes.remove(edge);
        }
        adj.remove(name);
    }

    public Iterable<String> vertices() {
        return adj.keys();
    }

    public Iterable<Edge> edges() {
        return routes.values();
    }

    public RouteMap copy() {
        RouteMap result = new RouteMap();
        for (String name : vertices()) {
            result.addVertex(name);
        }
        for (Edge edge : edges()) {
            result.addEdge(edge.from, edge.to, edge.seconds);
        }
        return result;
    }

    public String neighbors(String name) {
        Dictionary<String, Edge> outgoing = row(name);
        StringBuilder links = new StringBuilder();
        for (String next : outgoing.keys()) {
            if (links.length() > 0) {
                links.append(", ");
            }
            Edge edge = outgoing.get(next);
            links.append(next + " (" + edge.seconds + " s)");
        }
        if (outgoing.isEmpty()) {
            links.append("(none)");
        }
        return name + " -> " + links.toString();
    }

    public String describe() {
        if (adj.isEmpty()) {
            return "(empty map)";
        }
        StringBuilder lines = new StringBuilder();
        for (String name : vertices()) {
            if (lines.length() > 0) {
                lines.append("\n");
            }
            lines.append(neighbors(name));
        }
        return lines.toString();
    }

    // Breadth-first search visits locations one level at a time.
    public LinkedList<String> bfs(String start) {
        row(start);
        LinkedList<String> order = new LinkedList<String>();
        Dictionary<String, Boolean> seen = new Dictionary<String, Boolean>();
        Fifo<String> queue = new Fifo<String>();
        seen.put(start, true);
        queue.enqueue(start);

        while (!queue.isEmpty()) {
            String here = queue.dequeue();
            order.add(here);
            Dictionary<String, Edge> neighbours = adj.get(here);
            for (String next : neighbours.keys()) {
                if (!seen.containsKey(next)) {
                    seen.put(next, true);
                    queue.enqueue(next);
                }
            }
        }
        return order;
    }

    // A heap entry records the travel time known when we added this location.
    private static class Visit {
        final String name;
        final long cost;

        Visit(String name, long cost) {
            this.name = name;
            this.cost = cost;
        }
    }

    private static class VisitOrder implements Comparator<Visit> {
        @Override
        public int compare(Visit first, Visit second) {
            if (first.cost < second.cost) {
                return -1;
            }
            if (first.cost > second.cost) {
                return 1;
            }
            return first.name.compareTo(second.name);
        }
    }

    // Follow the predecessors from the gate back to the start.
    private Path buildPath(String to, long cost, Dictionary<String, String> previous) {
        Lifo<String> backwards = new Lifo<String>();
        String current = to;
        while (current != null) {
            backwards.push(current);
            current = previous.get(current);
        }
        LinkedList<String> path = new LinkedList<String>();
        while (!backwards.isEmpty()) {
            path.add(backwards.pop());
        }
        return new Path(path, cost);
    }

    // Dijkstra chooses the smallest total time, measured in seconds.
    public Path shortest(String from, String to) {
        row(from);
        row(to);
        Dictionary<String, Long> distance = new Dictionary<String, Long>();
        Dictionary<String, String> previous = new Dictionary<String, String>();
        MinHeap<Visit> frontier = new MinHeap<Visit>(new VisitOrder());
        distance.put(from, 0L);
        frontier.add(new Visit(from, 0L));

        while (!frontier.isEmpty()) {
            Visit here = frontier.remove();
            long best = distance.get(here.name);
            if (here.cost != best) {
                continue;
            }
            if (here.name.equals(to)) {
                return buildPath(to, here.cost, previous);
            }

            Dictionary<String, Edge> outgoing = adj.get(here.name);
            for (String next : outgoing.keys()) {
                Edge edge = outgoing.get(next);
                long candidate = here.cost + edge.seconds;
                long old = distance.getOrDefault(next, Long.MAX_VALUE);
                if (candidate < old) {
                    distance.put(next, candidate);
                    previous.put(next, here.name);
                    frontier.add(new Visit(next, candidate));
                }
            }
        }
        throw new IllegalArgumentException("No route from " + from + " to " + to + ".");
    }
}
