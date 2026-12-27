import java.util.Locale;
import java.util.StringJoiner;

// Data and operations for one terminal.
final class Terminal {
    static final String HALL = "Hall";
    RouteMap map;
    final Dictionary<String, Passenger> people;
    final Dictionary<String, Flight> flights;
    final Dictionary<String, String> occupied;
    final MinHeap<Flight> waiting;
    int lastCheckIn;
    long routedBags;
    long travelSeconds;

    // Constructor
    Terminal() {
        this.map = new RouteMap();
        this.map.addVertex(HALL);
        this.people = new Dictionary<String, Passenger>();
        this.flights = new Dictionary<String, Flight>();
        this.occupied = new Dictionary<String, String>();
        this.waiting = new MinHeap<Flight>(Flight.ORDER);
        this.lastCheckIn = 0;
        this.routedBags = 0;
        this.travelSeconds = 0;
    }

    // Make an independent working copy before changing the airport.
    Terminal copy() {
        Terminal result = new Terminal();
        result.map = map.copy();
        for (Passenger passenger : people.values()) {
            result.people.put(passenger.id, passenger);
        }
        for (String gate : occupied.keys()) {
            result.occupied.put(gate, occupied.get(gate));
        }
        for (Flight oldFlight : flights.values()) {
            Flight flight = oldFlight.copy();
            result.flights.put(flight.number, flight);
            if (flight.status == Flight.Status.Waiting) {
                result.waiting.add(flight);
            }
        }
        result.lastCheckIn = lastCheckIn;
        result.routedBags = routedBags;
        result.travelSeconds = travelSeconds;
        return result;
    }

    static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }

    static String id(String value) {
        require(value.matches("[A-Za-z0-9_-]+"), "Use letters, digits, - or _ for an ID.");
        return value.toUpperCase(Locale.ROOT);
    }

    Flight flight(String key) {
        Flight flight = flights.get(id(key));
        require(flight != null, "Unknown flight " + key);
        return flight;
    }

    Passenger passenger(String key) {
        Passenger passenger = people.get(id(key));
        require(passenger != null, "Unknown passenger " + key);
        return passenger;
    }

    String removeLocation(String location) {
        require(!location.equals(HALL), "Hall is the baggage origin.");
        for (Flight flight : flights.values()) {
            if (flight.status == Flight.Status.Waiting || flight.status == Flight.Status.Boarding) {
                require(!flight.gate.equals(location), "Gate in use by " + flight.number);
            }
        }
        map.removeVertex(location);
        return "Removed location " + location;
    }

    String register(String number, String destination, String time, int priority, String gate) {
        number = id(number);
        require(!flights.containsKey(number), "Duplicate flight " + number);
        require(time.matches("([01][0-9]|2[0-3])[0-5][0-9]"), "Time must be HHmm, 0000 to 2359.");
        require(priority == 1 || priority == 2, "Use priority 1 or 2.");
        require(map.contains(gate) && !gate.equals(HALL), "Choose an existing gate other than Hall.");
        int sequence = flights.size() + 1;
        Flight flight = new Flight(number, destination, time, priority, gate, sequence);
        flights.put(number, flight);
        waiting.add(flight);
        return "Registered " + flight;
    }

    String checkIn(String key, String name, String number, int count) {
        key = id(key);
        require(!people.containsKey(key), "Duplicate passenger " + key);
        Flight flight = flight(number);
        require(flight.status == Flight.Status.Waiting, "Check-in closes when boarding starts.");
        require(count >= 0 && count <= 1000, "Bag count must be 0 to 1000.");
        lastCheckIn++;
        Passenger passenger = new Passenger(key, name, flight.number, count, lastCheckIn);
        people.put(key, passenger);
        StringJoiner tags = new StringJoiner("  ");
        tags.setEmptyValue("(no bags)");
        for (int i = 1; i <= count; i++) {
            String tag = key + "-" + i;
            Baggage bag = new Baggage(tag, key, flight.number, flight.gate, Baggage.Status.Waiting);
            flight.hall.enqueue(bag);
            tags.add(bag.id);
        }
        return passenger + "\nTags for " + flight.gate + "  " + tags;
    }

    String assign() {
        require(!waiting.isEmpty(), "No waiting flights.");
        Fifo<Flight> blocked = new Fifo<Flight>();
        while (!waiting.isEmpty() && occupied.containsKey(waiting.peek().gate)) {
            Flight busy = waiting.remove();
            blocked.enqueue(busy);
        }
        Flight chosen = waiting.remove();
        while (!blocked.isEmpty()) {
            waiting.add(blocked.dequeue());
        }
        require(chosen != null, "All requested gates are occupied.");
        chosen.status = Flight.Status.Boarding;
        occupied.put(chosen.gate, chosen.number);
        return "Assigned " + chosen;
    }

    private static void boarding(Flight flight) {
        require(flight.status == Flight.Status.Boarding, flight.number + " must be Boarding.");
    }

    String route(Flight flight) {
        boarding(flight);
        require(!flight.hall.isEmpty(), "No baggage at Hall for " + flight.number);
        RouteMap.Path path = map.shortest(HALL, flight.gate);
        String order = Flight.ids(flight.hall);
        int count = flight.hall.size();
        routedBags += count;
        travelSeconds += path.cost * count;
        while (!flight.hall.isEmpty()) {
            Baggage bag = flight.hall.dequeue();
            flight.ready.enqueue(bag);
        }
        return flight.number + "  " + path + "\nRouted FIFO      " + order;
    }

    String load(Flight flight) {
        boarding(flight);
        require(!flight.ready.isEmpty(), "No bags at gate. Route baggage first.");
        String order = Flight.ids(flight.ready);
        while (!flight.ready.isEmpty()) {
            Baggage bag = flight.ready.dequeue();
            Baggage loaded = bag.withStatus(Baggage.Status.Loaded);
            flight.hold.push(loaded);
        }
        return "Loaded FIFO      " + order + "\nHold (top first) " + Flight.ids(flight.hold);
    }

    String unload(Flight flight) {
        boarding(flight);
        require(!flight.hold.isEmpty(), "Empty hold.");
        Baggage bag = flight.hold.pop();
        Baggage waitingBag = bag.withStatus(Baggage.Status.Waiting);
        flight.ready.restoreFront(waitingBag);
        return "Unloaded " + bag.id + " at " + flight.gate + ". Ready to reload.";
    }

    String depart(Flight flight) {
        boarding(flight);
        require(flight.hall.isEmpty() && flight.ready.isEmpty(), "Load all remaining bags before departure.");
        while (!flight.hold.isEmpty()) {
            Baggage bag = flight.hold.pop();
            Baggage delivered = bag.withStatus(Baggage.Status.Delivered);
            flight.archive.add(delivered);
        }
        flight.status = Flight.Status.Departed;
        occupied.remove(flight.gate);
        return flight.number + "  Departed. Released " + flight.gate
                + ".\nDelivered LIFO   " + Flight.ids(flight.archive);
    }

    String cancel(Flight flight) {
        require(flight.status == Flight.Status.Waiting || flight.status == Flight.Status.Boarding,
                "Only Waiting or Boarding flights may be cancelled.");
        if (flight.status == Flight.Status.Waiting) {
            waiting.remove(flight);
        } else {
            occupied.remove(flight.gate);
        }
        flight.status = Flight.Status.Cancelled;
        Fifo<String> affected = new Fifo<String>();
        for (Passenger passenger : people.values()) {
            if (passenger.flight.equals(flight.number)) {
                affected.enqueue(passenger.id);
            }
        }
        while (!affected.isEmpty()) {
            people.remove(affected.dequeue());
        }
        flight.hall = new Fifo<Baggage>();
        flight.ready = new Fifo<Baggage>();
        flight.hold = new Lifo<Baggage>();
        return flight.number + "  Cancelled. Removed its passengers and bags.";
    }

    String remove(Passenger passenger) {
        Flight flight = flight(passenger.flight);
        require(flight.status != Flight.Status.Departed, "Departed manifests are read-only.");
        flight.removeBags(passenger.id);
        people.remove(passenger.id);
        return "Removed " + passenger.id + " and " + passenger.count + " bag(s) from " + flight.number;
    }

    String automatic() {
        require(!occupied.isEmpty() || !waiting.isEmpty(), "No active flights.");
        StringJoiner actions = new StringJoiner("\n");
        MinHeap<Flight> boarding = new MinHeap<Flight>(Flight.ORDER);
        for (Flight flight : flights.values()) {
            if (flight.status == Flight.Status.Boarding) {
                boarding.add(flight);
            }
        }
        while (!boarding.isEmpty()) {
            finish(boarding.remove(), actions);
        }
        while (!waiting.isEmpty()) {
            Flight next = waiting.peek();
            actions.add(assign());
            finish(next, actions);
        }
        return actions.toString();
    }

    private void finish(Flight flight, StringJoiner actions) {
        if (!flight.hall.isEmpty()) {
            actions.add(route(flight));
        }
        if (!flight.ready.isEmpty()) {
            actions.add(load(flight));
        }
        actions.add(depart(flight));
    }

    String stats() {
        int urgent = 0;
        int departed = 0;
        int cancelled = 0;
        for (Flight flight : flights.values()) {
            if (flight.priority == 1) {
                urgent++;
            }
            if (flight.status == Flight.Status.Departed) {
                departed++;
            } else if (flight.status == Flight.Status.Cancelled) {
                cancelled++;
            }
        }
        String mean = "n/a";
        if (routedBags > 0) {
            double seconds = (double) travelSeconds / routedBags;
            mean = String.format(Locale.ROOT, "%.2f s", seconds);
        }
        return "Flights=" + flights.size() + "  Urgent=" + urgent + "  Departed=" + departed
                + "  Cancelled=" + cancelled + "\nPassengers on file=" + people.size()
                + "  Occupied gates=" + occupied.size() + "\nBags routed=" + routedBags
                + "  Mean trip=" + mean;
    }

    // A passenger ID may contain hyphens. Only the final hyphen separates the bag number.
    String track(String tag) {
        tag = id(tag);
        int split = tag.lastIndexOf('-');
        require(split > 0 && split < tag.length() - 1, "Use a tag such as P2-1.");
        Passenger owner = people.get(tag.substring(0, split));
        require(owner != null, "Unknown baggage tag " + tag);
        return flight(owner.flight).locate(tag);
    }

    // Count departures separately from current gate reservations.
    String gates() {
        Dictionary<String, Integer> pending = new Dictionary<String, Integer>();
        Dictionary<String, Integer> departures = new Dictionary<String, Integer>();
        int peak = 0;
        for (Flight flight : flights.values()) {
            String gate = flight.gate;
            int count = departures.getOrDefault(gate, 0);
            if (flight.status == Flight.Status.Departed) {
                count++;
                peak = Math.max(peak, count);
            } else if (flight.status == Flight.Status.Waiting) {
                pending.put(gate, pending.getOrDefault(gate, 0) + 1);
            }
            departures.put(gate, count);
        }
        StringJoiner board = new StringJoiner("\n");
        StringJoiner busiest = new StringJoiner(", ");
        busiest.setEmptyValue("n/a");
        for (String gate : departures.keys()) {
            String current = occupied.getOrDefault(gate, "Free");
            if (!map.contains(gate)) {
                current = "Retired";
            }
            int count = departures.get(gate);
            board.add(gate + "  Current=" + current + "  Waiting=" + pending.getOrDefault(gate, 0)
                    + "  Departed=" + count);
            if (count > 0 && count == peak) {
                busiest.add(gate);
            }
        }
        board.add("Busiest by departures=" + busiest + "  Check-ins=" + lastCheckIn);
        return board.toString();
    }
}
