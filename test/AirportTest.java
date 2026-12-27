/** End-to-end checks through the same commands used by the console. */
public final class AirportTest {
    private static int checks;

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
        checks++;
    }

    private static void has(String output, String... values) {
        for (String value : values)
            check(output.contains(value), "Expected " + value + " in: " + output);
    }

    private static void lacks(String output, String... values) {
        for (String value : values)
            check(!output.contains(value), "Unexpected " + value + " in: " + output);
    }

    private static String state(Airport a) {
        return a.execute("map") + "\n" + a.execute("flights") + "\n"
                + a.execute("passengers") + "\n" + a.execute("waiting");
    }

    private static void reject(Airport a, String command) {
        String before = state(a);
        try {
            a.execute(command);
            throw new AssertionError("Should reject: " + command);
        } catch (IllegalArgumentException expected) {
            check(before.equals(state(a)), "Failed command changed state: " + command);
        }
    }

    private static Airport terminal() {
        Airport a = new Airport();
        a.execute("zone|GateA");
        a.execute("zone|GateB");
        a.execute("edge|Hall|GateA|5");
        a.execute("edge|Hall|GateB|7");
        return a;
    }

    private static void validationAndUndo() {
        Airport a = new Airport();
        has(a.execute("map"), "Hall");
        reject(a, "undo");
        reject(a, "assign");
        reject(a, "zone|Hall");
        reject(a, "edge|Hall|Missing|5");
        a.execute("zone|GateA");
        reject(a, "edge|Hall|GateA|0");
        reject(a, "flight|MH101|Penang|2460|2|GateA");
        reject(a, "flight|MH101|Penang|0830|2|Missing");
        reject(a, "checkin|P1|Alice Lee|MH101|2");
        a.execute("flight|MH101|Penang|0830|2|GateA");
        reject(a, "flight|MH101|Ipoh|1000|1|GateA");
        reject(a, "checkin|P1|Alice Lee|MH101|-1");
        String before = state(a);
        a.execute("checkin|P1|Alice Lee|MH101|2");
        reject(a, "checkin|P1|Duplicate|MH101|0");
        has(a.execute("find|P1"), "Alice Lee", "MH101");
        has(a.execute("name|Alice"), "P1");
        has(a.execute("manifest|MH101"), "P1");
        has(a.execute("waiting"), "P1-1", "P1-2");
        // Neither a failed edit nor a successful query should consume an undo.
        a.execute("undo");
        check(before.equals(state(a)), "Undo check-in must also remove both bags");
    }

    private static void priorityAndGates() {
        Airport a = terminal();
        a.execute("flight|MH101|Ipoh|0715|2|GateB");
        a.execute("flight|MH102|Kuching|0900|1|GateA");
        a.execute("flight|MH104|Penang|0800|1|GateA");
        a.execute("flight|MH103|Malacca|0800|1|GateA");
        // Registration order wins an exact tie, even against a smaller flight number.
        has(a.execute("assign"), "MH104");
        has(a.execute("lookup|MH104"), "Boarding");
        has(a.execute("assign"), "MH101");
        has(a.execute("status|Waiting"), "MH102", "MH103");
        reject(a, "assign");
        a.execute("cancel|MH104");
        has(a.execute("assign"), "MH103");
        a.execute("undo");
        a.execute("undo");
        has(a.execute("status|Boarding"), "MH104", "MH101");
        reject(a, "assign");
    }

    private static void bagsAndDeparture() {
        Airport a = terminal();
        a.execute("flight|MH201|Penang|0800|1|GateA");
        a.execute("flight|MH202|Ipoh|0900|2|GateA");
        a.execute("checkin|P1|Alice Lee|MH201|2");
        a.execute("checkin|P2|Bob Tan|MH202|1");
        a.execute("checkin|P3|Cindy Lim|MH201|1");
        reject(a, "route|MH201");
        has(a.execute("assign"), "MH201");
        reject(a, "depart|MH201");
        reject(a, "unload|MH201");
        has(a.execute("route|MH201"), "Hall", "GateA", "5");
        a.execute("load|MH201");
        has(a.execute("waiting"), "P2-1");
        lacks(a.execute("waiting"), "P1-1", "P1-2", "P3-1");
        String loaded = a.execute("cargo|MH201");
        has(loaded, "P1-1", "P1-2", "P3-1");
        lacks(loaded, "P2-1");
        // FIFO within MH201 followed by stack loading produces this reverse order.
        has(a.execute("unload|MH201"), "P3-1");
        reject(a, "depart|MH201");
        has(a.execute("unload|MH201"), "P1-2");
        has(a.execute("unload|MH201"), "P1-1");
        a.execute("load|MH201");
        String reloaded = a.execute("cargo|MH201");
        has(reloaded, "P1-1", "P1-2", "P3-1");
        a.execute("depart|MH201");
        has(a.execute("lookup|MH201"), "Departed");
        has(a.execute("assign"), "MH202");
        a.execute("undo");
        a.execute("undo");
        has(a.execute("lookup|MH201"), "Boarding");
        check(reloaded.equals(a.execute("cargo|MH201")), "Undo departure must restore the hold");
        reject(a, "assign");
    }

    private static void removalAndCancellation() {
        Airport a = terminal();
        a.execute("flight|MH301|Kuching|0930|1|GateB");
        a.execute("checkin|P4|Diana|MH301|2");
        a.execute("checkin|P5|Eddie|MH301|1");
        String before = state(a);
        a.execute("remove|P4");
        lacks(a.execute("passengers"), "P4");
        lacks(a.execute("waiting"), "P4-1", "P4-2");
        has(a.execute("waiting"), "P5-1");
        a.execute("undo");
        check(before.equals(state(a)), "Undo removal must restore check-in order");
        a.execute("cancel|MH301");
        has(a.execute("lookup|MH301"), "Cancelled");
        lacks(a.execute("passengers"), "P4", "P5");
        lacks(a.execute("waiting"), "P4-1", "P4-2", "P5-1");
        reject(a, "assign");
        a.execute("undo");
        check(before.equals(state(a)), "Undo cancellation must restore passengers and bags");
        has(a.execute("assign"), "MH301");
        a.execute("route|MH301");
        a.execute("load|MH301");
        a.execute("remove|P4");
        lacks(a.execute("cargo|MH301"), "P4-1", "P4-2");
        has(a.execute("unload|MH301"), "P5-1");
    }

    private static void disconnectedAndAutomatic() {
        Airport a = terminal();
        a.execute("flight|MH401|Ipoh|0830|2|GateA");
        a.execute("flight|MH402|Penang|1030|1|GateA");
        a.execute("checkin|P6|Farah|MH401|0");
        a.execute("checkin|P7|Gan|MH402|1");
        String ready = state(a);
        a.execute("unedge|Hall|GateA");
        reject(a, "path|Hall|GateA");
        has(a.execute("assign"), "MH402");
        reject(a, "route|MH402");
        has(a.execute("waiting"), "P7-1");
        a.execute("undo");
        a.execute("undo");
        check(ready.equals(state(a)), "Undo should restore the map and dispatch order");
        a.execute("auto");
        has(a.execute("status|Departed"), "MH401", "MH402");
        lacks(a.execute("waiting"), "P7-1");
        a.execute("undo");
        check(ready.equals(state(a)), "Automatic dispatch must undo as one operation");
        has(a.execute("assign"), "MH402");
    }

    public static void main(String[] args) {
        validationAndUndo();
        priorityAndGates();
        bagsAndDeparture();
        removalAndCancellation();
        disconnectedAndAutomatic();
        System.out.println("AirportTest PASS (" + checks + " checks)");
    }
}
