// Keep the check-in details together for one passenger.
public final class Passenger {
    final String id;
    final String name;
    final String flight;
    final int count;
    final int sequence;

    Passenger(String id, String name, String flight, int count, int sequence) {
        this.id = id;
        this.name = name;
        this.flight = flight;
        this.count = count;
        this.sequence = sequence;
    }

    @Override
    public String toString() {
        String details = "#" + sequence + "  " + id + "  " + name;
        return details + "  " + flight + "  bags=" + count;
    }
}
