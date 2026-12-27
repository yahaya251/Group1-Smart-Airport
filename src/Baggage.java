// One tag identifies one bag throughout the trip.
public final class Baggage {
    enum Status {
        Waiting, Loaded, Delivered
    }

    final String id;
    final String owner;
    final String flight;
    final String gate;
    final Status status;

    Baggage(String id, String owner, String flight, String gate, Status status) {
        this.id = id;
        this.owner = owner;
        this.flight = flight;
        this.gate = gate;
        this.status = status;
    }

    // Keep the old record intact in case we undo the operation.
    Baggage withStatus(Status next) {
        Baggage updated = new Baggage(id, owner, flight, gate, next);
        return updated;
    }

    @Override
    public String toString() {
        String details = id + "  owner=" + owner + "  " + flight;
        return details + "  " + gate + "  " + status;
    }
}
