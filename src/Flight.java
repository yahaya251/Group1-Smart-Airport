import java.util.Comparator;

public final class Flight {
    enum Status {
        Waiting, Boarding, Departed, Cancelled
    }

    final String number;
    final String destination;
    final String time;
    final int priority;
    final String gate;
    final int sequence;
    Status status;

    // Each flight has its own two queues, hold and delivery record.
    Fifo<Baggage> hall;
    Fifo<Baggage> ready;
    Lifo<Baggage> hold;
    final LinkedList<Baggage> archive;

    Flight(String number, String destination, String time, int priority, String gate, int sequence) {
        this.number = number;
        this.destination = destination;
        this.time = time;
        this.priority = priority;
        this.gate = gate;
        this.sequence = sequence;
        this.status = Status.Waiting;
        this.hall = new Fifo<Baggage>();
        this.ready = new Fifo<Baggage>();
        this.hold = new Lifo<Baggage>();
        this.archive = new LinkedList<Baggage>();
    }

    // A negative result means that the heap should put the first flight earlier.
    private static class FlightOrder implements Comparator<Flight> {
        @Override
        public int compare(Flight first, Flight second) {
            if (first.priority < second.priority) {
                return -1;
            }
            if (first.priority > second.priority) {
                return 1;
            }
            int byTime = first.time.compareTo(second.time);
            if (byTime != 0) {
                return byTime;
            }
            return Integer.compare(first.sequence, second.sequence);
        }
    }

    static final Comparator<Flight> ORDER = new FlightOrder();

    // Copy the containers so the previous flight can still be restored.
    Flight copy() {
        Flight result = new Flight(number, destination, time, priority, gate, sequence);
        result.status = status;
        result.hall = hall.copy();
        result.ready = ready.copy();
        result.hold = hold.copy();
        for (Baggage bag : archive) {
            result.archive.add(bag);
        }
        return result;
    }

    private Fifo<Baggage> without(Fifo<Baggage> source, String owner) {
        Fifo<Baggage> kept = new Fifo<Baggage>();
        for (Baggage bag : source) {
            if (!bag.owner.equals(owner)) {
                kept.enqueue(bag);
            }
        }
        return kept;
    }

    void removeBags(String owner) {
        hall = without(hall, owner);
        ready = without(ready, owner);

        // Two stack transfers restore the original order of the remaining bags.
        Lifo<Baggage> temporary = new Lifo<Baggage>();
        while (!hold.isEmpty()) {
            Baggage bag = hold.pop();
            if (!bag.owner.equals(owner)) {
                temporary.push(bag);
            }
        }
        while (!temporary.isEmpty()) {
            Baggage bag = temporary.pop();
            hold.push(bag);
        }
    }

    static String ids(Iterable<Baggage> bags) {
        StringBuilder tags = new StringBuilder();
        for (Baggage bag : bags) {
            if (tags.length() > 0) {
                tags.append("  ");
            }
            tags.append(bag.id);
        }
        if (tags.length() == 0) {
            return "-";
        }
        return tags.toString();
    }

    String cargo() {
        String details = number + " / " + gate + " / " + status;
        details += "\nHall (FIFO)      " + ids(hall);
        details += "\nAt gate (FIFO)   " + ids(ready);
        details += "\nHold (top first) " + ids(hold);
        details += "\nDelivered        " + ids(archive);
        return details;
    }

    @Override
    public String toString() {
        String departure = time.substring(0, 2) + ":" + time.substring(2);
        String details = number + "  " + departure + "  P" + priority;
        return details + "  " + gate + "  " + status + "  " + destination;
    }

    private Baggage findTag(Iterable<Baggage> bags, String tag) {
        for (Baggage bag : bags) {
            if (bag.id.equals(tag)) {
                return bag;
            }
        }
        return null;
    }

    String locate(String tag) {
        Baggage bag = findTag(hall, tag);
        if (bag != null) {
            return bag + " / Hall";
        }
        bag = findTag(ready, tag);
        if (bag != null) {
            return bag + " / At gate";
        }
        bag = findTag(hold, tag);
        if (bag != null) {
            return bag + " / In hold";
        }
        bag = findTag(archive, tag);
        if (bag != null) {
            return bag + " / Delivery archive";
        }
        throw new IllegalArgumentException("Unknown baggage tag " + tag);
    }
}
