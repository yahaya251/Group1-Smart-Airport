import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Persistence, rollback and boundary cases beyond the core workflow. */
public final class SessionTest {
    private static void verify(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void reject(Airport a, String command) {
        try {
            a.execute(command);
            throw new AssertionError("Expected rejection: " + command);
        } catch (IllegalArgumentException expected) {
            verify(!expected.getMessage().isEmpty());
        }
    }

    private static void compare(Airport a, Airport b) {
        for (String command : Arrays.asList("map", "passengers", "flights", "priority",
                "waiting", "stats", "cargo|MH101", "cargo|MH201", "cargo|MH202"))
            verify(a.execute(command).equals(b.execute(command)));
    }

    private static void dispatchTwoBoardingFlights() {
        Airport a = Airport.demo();
        verify(a.execute("assign").contains("Assigned MH201"));
        verify(a.execute("assign").contains("Assigned MH202"));
        String before = a.execute("waiting");

        // MH202 was registered first, but MH201 has the earlier departure.
        String run = a.execute("auto");
        int first = run.indexOf("MH201  Departed.");
        int second = run.indexOf("MH202  Departed.");
        int last = run.indexOf("MH101  Departed.");
        verify(first >= 0 && first < second && second < last);
        verify(a.execute("stats").contains("Occupied gates=0"));

        a.execute("undo");
        verify(a.execute("stats").contains("Occupied gates=2"));
        verify(a.execute("cargo|MH201").contains("MH201 / A1 / Boarding"));
        verify(a.execute("cargo|MH202").contains("MH202 / B2 / Boarding"));
        verify(a.execute("waiting").equals(before));
        // A waiting candidate for each gate must be blocked after undo.
        a.execute("flight|MH300|Johor|0700|1|B2");
        reject(a, "assign");
        a.execute("undo");
        verify(a.execute("auto").equals(run));
    }

    private static void unicodeFieldBoundaries() {
        Airport a = Airport.demo();
        for (String space : Arrays.asList("\u3000", "\u00a0")) {
            reject(a, "zone|" + space);
            reject(a, "flight|MH300|" + space + "|1010|2|A1");
            reject(a, "checkin|P5|" + space + "|MH101|1");
        }
        reject(a, "undo"); // Blank fields must not create history entries.
        String padding = "\u3000\u00a0";
        a.execute("zone|" + padding + "Gate C" + padding);
        verify(a.execute("neighbors|Gate C").equals("Gate C -> (none)"));
        a.execute("checkin|" + padding + "P5| " + padding + "Zo\u00eb Carter" + padding + " |MH101|1" + padding);
        verify(a.execute("find|P5").equals("#5  P5  Zo\u00eb Carter  MH101  bags=1"));
        a.execute("undo");
        reject(a, "find|P5");
    }

    private static void trackBaggage() {
        Airport a = Airport.demo();
        // This passenger's ID is also the tag of another passenger's first bag.
        a.execute("checkin|P2-1|Jo Lim|MH101|1");
        String other = a.execute("track|p2-1-1");
        verify(other.contains("owner=P2-1  MH101  A1  Waiting / Hall"));
        String tag = "track|P2-1";
        verify(a.execute(tag).contains("owner=P2  MH201  A1  Waiting / Hall"));
        reject(a, "track|P2");
        reject(a, "track|P2-");
        reject(a, "track|P2-3");

        a.execute("assign");
        a.execute("route|MH201");
        verify(a.execute(tag).endsWith("Waiting / At gate"));
        a.execute("load|MH201");
        String loaded = a.execute(tag);
        verify(loaded.endsWith("Loaded / In hold"));
        a.execute("unload|MH201"); // P3-1
        a.execute("unload|MH201"); // P2-2
        verify(a.execute(tag).equals(loaded));
        a.execute("unload|MH201"); // P2-1
        verify(a.execute(tag).endsWith("Waiting / At gate"));
        a.execute("load|MH201");

        a.execute("remove|P2");
        reject(a, tag);
        verify(a.execute("track|P2-1-1").equals(other));
        a.execute("undo");
        verify(a.execute(tag).equals(loaded));
        a.execute("cancel|MH201");
        reject(a, tag);
        verify(a.execute("gates").contains("A1  Current=Free  Waiting=1  Departed=0"));
        a.execute("undo");
        verify(a.execute(tag).equals(loaded));
        a.execute("depart|MH201");
        verify(a.execute(tag).endsWith("Delivered / Delivery archive"));
        a.execute("undo");
        verify(a.execute(tag).equals(loaded));
    }

    private static void gateTrafficAndReplay() throws Exception {
        Airport a = Airport.demo();
        String initial = a.execute("gates");
        verify(initial.contains("A1  Current=Free  Waiting=2  Departed=0"));
        verify(initial.endsWith("Busiest by departures=n/a  Check-ins=4"));
        for (String flight : Arrays.asList("MH201", "MH202")) {
            a.execute("assign");
            verify(a.execute("gates").contains("Current=" + flight + "  "));
            a.execute("route|" + flight);
            a.execute("load|" + flight);
            a.execute("depart|" + flight);
        }
        String tied = a.execute("gates");
        verify(tied.contains("A1  Current=Free  Waiting=1  Departed=1"));
        verify(tied.contains("B2  Current=Free  Waiting=0  Departed=1"));
        verify(tied.endsWith("Busiest by departures=A1, B2  Check-ins=4"));
        a.execute("unzone|B2");
        verify(a.execute("gates").contains("B2  Current=Retired  Waiting=0  Departed=1"));
        a.execute("undo");
        verify(a.execute("gates").equals(tied));

        Path dir = Files.createTempDirectory("airport-gates-");
        Path file = dir.resolve("gates.txt");
        try {
            a.save(file);
            Airport b = Airport.open(file);
            verify(b.execute("gates").equals(tied));
            verify(b.execute("track|P2-1").equals(a.execute("track|P2-1")));
            verify(b.execute("track|P1-1").endsWith("Waiting / Hall"));
            b.execute("auto");
            verify(b.execute("gates").endsWith("Busiest by departures=A1  Check-ins=4"));
            verify(b.execute("track|P1-1").endsWith("Delivered / Delivery archive"));
            b.execute("undo");
            verify(b.execute("gates").equals(tied));
            verify(b.execute("track|P1-1").endsWith("Waiting / Hall"));
            reject(b, "undo");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }

    public static void main(String[] args) throws Exception {
        dispatchTwoBoardingFlights();
        unicodeFieldBoundaries();
        trackBaggage();
        gateTrafficAndReplay();
        Airport a = Airport.demo();
        a.execute("checkin|P5|Zo\u00eb Carter|MH101|1");
        a.execute("assign");
        a.execute("route|MH201");
        a.execute("load|MH201");
        String full = a.execute("cargo|MH201");
        a.execute("unload|MH201");
        a.execute("unload|MH201");
        reject(a, "unzone|A1");
        reject(a, "checkin|P9|Late|MH201|1");
        Path dir = Files.createTempDirectory("airport-test-");
        Path file = dir.resolve("session.txt");
        try {
            a.save(file);
            Airport b = Airport.open(file);
            compare(a, b);
            reject(b, "undo");
            try {
                b.save(file);
                throw new AssertionError("Overwrote existing file");
            } catch (FileAlreadyExistsException expected) {
                compare(a, Airport.open(file));
            }
            b.execute("load|MH201");
            verify(full.equals(b.execute("cargo|MH201")));
            b.execute("depart|MH201");
            reject(b, "remove|P2");
            reject(b, "cancel|MH201");
            b.execute("undo");
            b.execute("undo");
            compare(a, b);
            Files.write(file, Arrays.asList("zone|A3", "save|forbidden.txt"), StandardCharsets.UTF_8);
            try {
                Airport.open(file);
                throw new AssertionError("Invalid event accepted");
            } catch (IllegalArgumentException expected) {
                verify(expected.getMessage().contains("Line 2"));
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
        a.execute("unedge|Belt|B2");
        String before = a.execute("stats");
        reject(a, "auto"); // Would finish MH201 before discovering B2 is isolated.
        verify(before.equals(a.execute("stats")));
        verify(a.execute("cargo|MH201").contains("Boarding"));
        a.execute("undo");
        a.execute("auto");
        verify(a.execute("stats").contains("Departed=3"));
        Airport bounded = new Airport();
        for (int i = 1; i <= 21; i++) bounded.execute("zone|Z" + i);
        for (int i = 21; i >= 2; i--) verify(bounded.execute("undo").endsWith("Z" + i));
        reject(bounded, "undo");
        verify(bounded.execute("map").endsWith("Z1 -> (none)"));
        System.out.println("SessionTest PASS (UTF-8 replay, file protection, rollback and undo limit)");
    }
}
