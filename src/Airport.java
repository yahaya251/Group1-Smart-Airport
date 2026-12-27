import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.StringJoiner;

// One session for the menu and the demonstration script.
public final class Airport {
    private static final int MAX_UNDO = 20;
    private Terminal state;
    private final Lifo<Terminal> history;
    private final Lifo<String> journal;

    public Airport() {
        this.state = new Terminal();
        this.history = new Lifo<Terminal>();
        this.journal = new Lifo<String>();
    }

    private static String[] parse(String line) {
        Terminal.require(line != null, "Enter one command.");
        Terminal.require(!line.contains("\n") && !line.contains("\r"), "Enter one command.");
        String[] parts = line.split("\\|", -1);
        for (int i = 0; i < parts.length; i++) {
            parts[i] = clean(parts[i]);
            Terminal.require(!parts[i].isEmpty(), "A required field is empty.");
        }
        parts[0] = parts[0].toLowerCase(Locale.ROOT);
        return parts;
    }

    private static void fields(String[] parts, int count) {
        if (parts.length != count + 1) {
            throw new IllegalArgumentException(parts[0] + " expects " + count + " field(s).");
        }
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Expected a whole number, got " + text);
        }
    }

    public String execute(String line) {
        String[] parts = parse(line);
        if (parts[0].equals("undo")) {
            fields(parts, 0);
            Terminal.require(!history.isEmpty(), "Nothing to undo.");
            state = history.pop();
            return "Undone  " + journal.pop();
        }
        String answer = query(parts);
        if (answer != null) {
            return answer;
        }
        Terminal next = state.copy();
        answer = edit(next, parts);
        remember();
        journal.push(String.join("|", parts));
        state = next;
        return answer;
    }

    private void remember() {
        if (history.size() == MAX_UNDO) {
            Lifo<Terminal> recent = new Lifo<Terminal>();
            while (history.size() > 1) {
                recent.push(history.pop());
            }
            history.pop();
            while (!recent.isEmpty()) {
                history.push(recent.pop());
            }
        }
        history.push(state);
    }

    private static String edit(Terminal airport, String[] parts) {
        switch (parts[0]) {
            case "zone":
                fields(parts, 1);
                airport.map.addVertex(parts[1]);
                return "Added " + parts[1];
            case "edge":
                fields(parts, 3);
                int seconds = number(parts[3]);
                airport.map.addEdge(parts[1], parts[2], seconds);
                return airport.map.neighbors(parts[1]);
            case "unedge":
                fields(parts, 2);
                airport.map.removeEdge(parts[1], parts[2]);
                return "Removed route " + parts[1] + " - " + parts[2];
            case "unzone":
                fields(parts, 1);
                return airport.removeLocation(parts[1]);
            case "flight":
                fields(parts, 5);
                int priority = number(parts[4]);
                return airport.register(parts[1], parts[2], parts[3], priority, parts[5]);
            case "checkin":
                fields(parts, 4);
                int count = number(parts[4]);
                return airport.checkIn(parts[1], parts[2], parts[3], count);
            case "assign":
                fields(parts, 0);
                return airport.assign();
            case "route":
                fields(parts, 1);
                return airport.route(airport.flight(parts[1]));
            case "load":
                fields(parts, 1);
                return airport.load(airport.flight(parts[1]));
            case "unload":
                fields(parts, 1);
                return airport.unload(airport.flight(parts[1]));
            case "depart":
                fields(parts, 1);
                return airport.depart(airport.flight(parts[1]));
            case "cancel":
                fields(parts, 1);
                return airport.cancel(airport.flight(parts[1]));
            case "remove":
                fields(parts, 1);
                return airport.remove(airport.passenger(parts[1]));
            case "auto":
                fields(parts, 0);
                return airport.automatic();
            default:
                throw new IllegalArgumentException("Unknown command " + parts[0]);
        }
    }

    private String query(String[] parts) {
        StringJoiner lines = new StringJoiner("\n");
        lines.setEmptyValue("(none)");
        switch (parts[0]) {
            case "map":
                fields(parts, 0);
                return state.map.describe();
            case "neighbors":
                fields(parts, 1);
                return state.map.neighbors(parts[1]);
            case "bfs":
                fields(parts, 1);
                return "BFS  " + String.join(" -> ", state.map.bfs(parts[1]));
            case "path":
                fields(parts, 2);
                return state.map.shortest(parts[1], parts[2]).toString();
            case "stats":
                fields(parts, 0);
                return state.stats();
            case "lookup":
                fields(parts, 1);
                return state.flight(parts[1]).toString();
            case "find":
                fields(parts, 1);
                return state.passenger(parts[1]).toString();
            case "cargo":
                fields(parts, 1);
                return state.flight(parts[1]).cargo();
            case "flights":
                fields(parts, 0);
                for (Flight flight : state.flights.values()) {
                    lines.add(flight.toString());
                }
                break;
            case "priority":
                fields(parts, 0);
                MinHeap<Flight> order = state.waiting.copy();
                while (!order.isEmpty()) {
                    Flight next = order.remove();
                    lines.add(next.toString());
                }
                break;
            case "status":
                fields(parts, 1);
                boolean valid = false;
                for (Flight.Status status : Flight.Status.values()) {
                    if (status.name().equalsIgnoreCase(parts[1])) {
                        valid = true;
                        break;
                    }
                }
                Terminal.require(valid, "Use Waiting, Boarding, Departed or Cancelled.");
                for (Flight flight : state.flights.values()) {
                    if (flight.status.name().equalsIgnoreCase(parts[1])) {
                        lines.add(flight.toString());
                    }
                }
                break;
            case "passengers":
                fields(parts, 0);
                for (Passenger passenger : state.people.values()) {
                    lines.add(passenger.toString());
                }
                break;
            case "name":
                fields(parts, 1);
                String part = parts[1].toLowerCase(Locale.ROOT);
                for (Passenger passenger : state.people.values()) {
                    String name = passenger.name.toLowerCase(Locale.ROOT);
                    if (name.contains(part)) {
                        lines.add(passenger.toString());
                    }
                }
                break;
            case "manifest":
                fields(parts, 1);
                String number = state.flight(parts[1]).number;
                for (Passenger passenger : state.people.values()) {
                    if (passenger.flight.equals(number)) {
                        lines.add(passenger.toString());
                    }
                }
                break;
            case "waiting":
                fields(parts, 0);
                for (Flight flight : state.flights.values()) {
                    for (Baggage bag : flight.hall) {
                        lines.add(bag + " / Hall");
                    }
                    for (Baggage bag : flight.ready) {
                        lines.add(bag + " / At gate");
                    }
                }
                break;
            case "track":
                fields(parts, 1);
                return state.track(parts[1]);
            case "gates":
                fields(parts, 0);
                return state.gates();
            default:
                return null;
        }
        return lines.toString();
    }

    public void save(Path path) throws IOException {
        Lifo<String> chronological = new Lifo<String>();
        for (String event : journal) {
            chronological.push(event);
        }
        Files.write(path, chronological, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }

    public static Airport open(Path path) throws IOException {
        Airport result = new Airport();
        int lineNo = 0;
        try (BufferedReader input = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line = input.readLine();
            while (line != null) {
                lineNo++;
                if (!clean(line).isEmpty()) {
                    String[] parts = parse(line);
                    edit(result.state, parts);
                    result.journal.push(String.join("|", parts));
                }
                line = input.readLine();
            }
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Line " + lineNo + " - " + error.getMessage());
        }
        return result;
    }

    public static Airport demo() {
        Airport result = new Airport();
        String[] commands = {
            "zone|Belt",
            "zone|A1",
            "zone|B2",
            "edge|Hall|A1|9",
            "edge|Hall|Belt|2",
            "edge|Belt|A1|3",
            "edge|Belt|B2|4",
            "flight|MH101|Penang|0800|2|A1",
            "flight|MH202|Kuching|0840|1|B2",
            "flight|MH201|Ipoh|0830|1|A1",
            "checkin|P1|Sara Lim|MH101|1",
            "checkin|P2|Ali Tan|MH201|2",
            "checkin|P3|Mei Lee|MH201|1",
            "checkin|P4|Dan Wong|MH202|1"
        };
        for (int i = 0; i < commands.length; i++) {
            String command = commands[i];
            edit(result.state, parse(command));
            result.journal.push(command);
        }
        return result;
    }

    // Java 8 trim() misses several spaces commonly pasted from documents.
    static String clean(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && isSpace(text.charAt(start))) {
            start++;
        }
        while (end > start && isSpace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    private static boolean isSpace(char value) {
        return Character.isWhitespace(value) || Character.isSpaceChar(value) || value == '\ufeff';
    }
}
