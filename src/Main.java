import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Scanner;

// Both the keyboard and the Swing window use the same numbered menu.
public final class Main {
    interface Screen {
        void write(String text);
        String readLine() throws EOFException;
    }

    private static class Keyboard implements Screen {
        private final Scanner input = new Scanner(System.in, "UTF-8");

        @Override
        public void write(String text) {
            System.out.print(text);
            System.out.flush();
        }

        @Override
        public String readLine() throws EOFException {
            if (!input.hasNextLine()) {
                throw new EOFException();
            }
            return input.nextLine();
        }
    }

    private final Screen screen;
    private Airport airport;

    public Main() {
        this(new Keyboard());
    }

    Main(Screen screen) {
        this.screen = screen;
    }

    private void println(String text) {
        screen.write(text + System.lineSeparator());
    }

    private void displayMainMenu() {
        screen.write("\nWIA1002  /  GROUP 1      AIRPORT DISPATCH\n"
                + " 1  Terminal map          2  Check in a passenger\n"
                + " 3  View data             4  Assign next flight\n"
                + " 5  Route baggage         6  Load or unload\n"
                + " 7  Depart                8  Cancel or remove\n"
                + " 9  Undo                 10  Search\n"
                + "11  Exit                 12  Register a flight\n"
                + "13  Statistics           14  Automatic dispatch\n"
                + "15  Save session         16  Open session\n");
    }

    private String ask(String label) throws EOFException {
        screen.write(label + " > ");
        return Airport.clean(screen.readLine());
    }

    // Each field supplies its own separator, e.g. "|MH201".
    private String field(String label) throws EOFException {
        String value = ask(label);
        if (value.contains("|")) {
            throw new IllegalArgumentException("The | symbol separates fields.");
        }
        return "|" + value;
    }

    private String choose(String label, String[] actions) throws EOFException {
        for (int i = 0; i < actions.length; i++) {
            screen.write((i + 1) + " " + actions[i] + "   ");
        }
        println("");
        String answer = ask(label);
        for (int i = 0; i < actions.length; i++) {
            if (answer.equals(String.valueOf(i + 1))) {
                return actions[i];
            }
        }
        throw new IllegalArgumentException("Invalid menu option.");
    }

    private String mapMenu() throws EOFException {
        String[] actions = {"zone", "edge", "map", "neighbors", "bfs", "path", "unedge", "unzone"};
        String action = choose("Map", actions);
        switch (action) {
            case "map":
                return action;
            case "edge":
                return action + field("From") + field("To") + field("Seconds");
            case "unedge":
            case "path":
                return action + field("From") + field("To");
            default:
                return action + field("Location");
        }
    }

    private String viewMenu() throws EOFException {
        String[] actions = {"passengers", "flights", "status", "waiting", "cargo", "priority", "gates"};
        String action = choose("View", actions);
        if (action.equals("cargo")) {
            return action + field("Flight");
        }
        if (action.equals("status")) {
            return action + field("Flight status");
        }
        return action;
    }

    private String searchMenu() throws EOFException {
        String[] actions = {"find", "name", "manifest", "lookup", "status", "track"};
        String action = choose("Search", actions);
        switch (action) {
            case "track":
                return action + field("Baggage tag");
            case "find":
                return action + field("Passenger ID");
            case "name":
                return action + field("Part of passenger name");
            case "status":
                return action + field("Flight status");
            default:
                return action + field("Flight");
        }
    }

    private String menu(String selection) throws EOFException {
        switch (selection) {
            case "1":
                return mapMenu();
            case "2":
                return "checkin" + field("Passenger ID") + field("Full name")
                        + field("Flight") + field("Bag count");
            case "3":
                return viewMenu();
            case "4":
                return "assign";
            case "5":
                return "route" + field("Flight");
            case "6":
                String[] hold = {"load", "unload"};
                return choose("Hold", hold) + field("Flight");
            case "7":
                return "depart" + field("Flight");
            case "8":
                String[] release = {"cancel", "remove"};
                String action = choose("Release", release);
                if (action.equals("cancel")) {
                    return action + field("Flight");
                }
                return action + field("Passenger ID");
            case "9":
                return "undo";
            case "10":
                return searchMenu();
            case "11":
                return "exit";
            case "12":
                return "flight" + field("Flight") + field("Destination")
                        + field("Time HHmm") + field("Priority 1/2") + field("Gate");
            case "13":
                return "stats";
            case "14":
                return "auto";
            case "15":
                return "save" + field("New file path");
            case "16":
                return "open" + field("File path");
            default:
                return selection;
        }
    }

    private String fileName(String command) {
        String name = Airport.clean(command.substring(5));
        Terminal.require(!name.isEmpty(), "Enter a file path.");
        return name;
    }

    private void execute(String command) throws IOException {
        String lower = command.toLowerCase(Locale.ROOT);
        if (lower.startsWith("save|")) {
            airport.save(Paths.get(fileName(command)));
            println("Saved a new session file.");
        } else if (lower.startsWith("open|")) {
            String path = fileName(command);
            String confirm = ask("Replace in-memory session and reset undo? yes/no");
            if (confirm.equalsIgnoreCase("yes")) {
                airport = Airport.open(Paths.get(path));
                println("Opened session.");
            }
        } else {
            println(airport.execute(command));
        }
    }

    void interactive(boolean demo) {
        if (demo) {
            airport = Airport.demo();
            println("Demo ready. Try 4, then 5 with MH201.");
        } else {
            airport = new Airport();
            println("Hall is ready. Add a gate, a route and a flight.");
        }

        while (true) {
            try {
                displayMainMenu();
                String selection = ask("Choice or command");
                String command = menu(selection);
                if (command.equalsIgnoreCase("exit")) {
                    return;
                }
                execute(command);
            } catch (EOFException end) {
                return;
            } catch (IllegalArgumentException | IOException error) {
                println("Cannot complete: " + error.getMessage());
            }
        }
    }

    private static void runScript(String file) throws IOException {
        Airport airport = new Airport();
        try (BufferedReader script = Files.newBufferedReader(Paths.get(file), StandardCharsets.UTF_8)) {
            String line = script.readLine();
            while (line != null) {
                String command = Airport.clean(line);
                if (!command.isEmpty() && !command.startsWith("#")) {
                    System.out.println("> " + command);
                    System.out.println(airport.execute(command));
                }
                line = script.readLine();
            }
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            new Main().interactive(false);
        } else if (args.length == 1 && args[0].equals("--demo")) {
            new Main().interactive(true);
        } else if (args.length == 2 && args[0].equals("--script")) {
            runScript(args[1]);
        } else {
            System.out.println("Usage: java Main [--demo | --script FILE]");
        }
    }
}
