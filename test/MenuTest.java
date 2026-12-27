import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Exercise the numbered menu with the same keystrokes a user would enter. */
public final class MenuTest {
    private static String run(String input, String... args) throws Exception {
        InputStream in = System.in;
        PrintStream out = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(bytes, true, "UTF-8"));
            Main.main(args);
            return bytes.toString("UTF-8");
        } finally {
            System.setIn(in);
            System.setOut(out);
        }
    }

    private static void gateAndTagMenus() throws Exception {
        // View option 7 shows the gate board. Search option 6 follows one bag.
        String text = run("4\n3\n7\n10\n6\np2-1\n5\nMH201\n10\n6\nP2-1\n11\n", "--demo");
        String tag = "P2-1  owner=P2  MH201  A1  Waiting";
        int hall = text.indexOf(tag + " / Hall");
        int gate = text.indexOf(tag + " / At gate");
        if (text.contains("Cannot complete") || !text.contains("A1  Current=MH201  Waiting=1  Departed=0")
                || !text.contains("B2  Current=Free  Waiting=1  Departed=0") || hall < 0 || gate <= hall) {
            throw new AssertionError(text);
        }
    }

    private static void scriptWithBomAndComments(Path file) throws Exception {
        // A UTF-8 BOM precedes the first command. Ignore indented comments and blank lines.
        String script = "\ufeffzone|Gate C\r\n   # Ignore this line\r\n\t# Ignore this too\r\n"
                + "\u3000\r\n  neighbors|Gate C  ";
        Files.write(file, script.getBytes(StandardCharsets.UTF_8));
        String text = run("", "--script", file.toString()).replace("\r\n", "\n");
        String expected = "> zone|Gate C\nAdded Gate C\n> neighbors|Gate C\nGate C -> (none)\n";
        if (!text.equals(expected)) {
            throw new AssertionError(text);
        }
    }

    private static void directFileCommands(Path file) throws Exception {
        // Trim the padding around the path, but keep the space in the file name.
        String text = run("zone|Gate C\nsave|  " + file + "  \nzone|Gate D\nopen|  "
                + file + "  \nyes\nmap\n11\n");
        if (!Files.isRegularFile(file) || text.contains("Cannot complete")
                || !text.contains("Saved a new session file.") || !text.contains("Opened session.")
                || !text.contains("Gate C -> (none)") || text.contains("Gate D ->")) {
            throw new AssertionError(text);
        }
    }

    private static void emptyPaths() throws Exception {
        // A missing path must not consume the next command as confirmation.
        String text = run("zone|A1\nsave|   \nopen|   \nmap\n11\n");
        int first = text.indexOf("Cannot complete:");
        int second = text.indexOf("Cannot complete:", first + 1);
        if (first < 0 || second < 0 || text.contains("yes/no")
                || !text.contains("A1 -> (none)") || text.contains("Saved a new session file.")) {
            throw new AssertionError(text);
        }
    }

    public static void main(String[] args) throws Exception {
        String input = new String(Files.readAllBytes(Paths.get("examples/interactive.txt")), StandardCharsets.UTF_8);
        String trace = run(input);
        if (trace.contains("Cannot complete")) throw new AssertionError(trace);
        for (String value : new String[]{"Removed location Spare", "Hall -> Belt -> A1 (5 s)",
                "Assigned MH201", "Unloaded P3-1", "Undone  depart|MH201", "Removed P2 and 2 bag(s)",
                "Undone  cancel|MH201", "Departed=1", "Mean trip=5.00 s"}) {
            if (!trace.contains(value)) throw new AssertionError("Missing " + value);
        }
        gateAndTagMenus();
        Path folder = Files.createTempDirectory("g1-menu-");
        Path file = folder.resolve("demo.txt");
        Path directFile = folder.resolve("session file.txt");
        Path script = folder.resolve("commands.txt");
        try {
            String text = run("1\n1\nA1\n15\n" + file + "\n1\n1\nB2\n16\n" + file
                    + "\nyes\n1\n3\n11\n");
            if (!text.contains("Opened session.") || !text.contains("A1 -> (none)") || text.contains("B2 ->"))
                throw new AssertionError(text);
            directFileCommands(directFile);
            emptyPaths();
            scriptWithBomAndComments(script);
        } finally {
            Files.deleteIfExists(script);
            Files.deleteIfExists(directFile);
            Files.deleteIfExists(file);
            Files.deleteIfExists(folder);
        }
        System.out.println("MenuTest PASS (16 main choices, graph and search submenus, save/reopen)");
    }
}
