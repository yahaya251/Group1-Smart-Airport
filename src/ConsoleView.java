import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.EOFException;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

// The window displays the same menu as Main and collects one answer per Enter.
public final class ConsoleView extends JPanel implements Main.Screen, ActionListener {
    private static final long serialVersionUID = 1L;
    private static final Color NAVY = new Color(0x0C1B30);
    private static final Color BAR = new Color(0x17324E);
    private static final Color TEXT = new Color(0xECF4FF);
    private static final Color MINT = new Color(0x6DE8D0);
    final JTextArea output = new JTextArea();
    private final JTextField input = new JTextField();
    private final transient Fifo<String> answers = new Fifo<>();

    ConsoleView(int size) {
        super(new BorderLayout());
        setBackground(NAVY);
        Font mono = new Font(Font.MONOSPACED, Font.PLAIN, size);

        JPanel header = bar(size);
        header.add(label("Dispatch Console", size + 3, TEXT), BorderLayout.WEST);
        header.add(label("WIA1002   /   GROUP 1", size - 4, MINT), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        output.setEditable(false);
        output.setFont(mono);
        output.setLineWrap(true);
        output.setBackground(NAVY);
        output.setForeground(TEXT);
        output.setBorder(BorderFactory.createEmptyBorder(size, size, size, size));
        JScrollPane scroll = new JScrollPane(output);
        scroll.setBorder(null);
        add(scroll, BorderLayout.CENTER);

        JPanel footer = bar(size);
        footer.add(label("Input   >", size - 2, MINT), BorderLayout.WEST);
        input.setFont(mono);
        input.setBackground(BAR);
        input.setForeground(TEXT);
        input.setCaretColor(MINT);
        input.setBorder(BorderFactory.createEmptyBorder(0, size, 0, size));
        input.getAccessibleContext().setAccessibleName("Menu input");
        footer.add(input, BorderLayout.CENTER);
        footer.add(label("Press Enter", size - 4, TEXT), BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private static JPanel bar(int size) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BAR);
        panel.setBorder(BorderFactory.createEmptyBorder(size / 2, size, size / 2, size));
        return panel;
    }

    private static JLabel label(String text, int size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        label.setForeground(color);
        return label;
    }

    // Swing calls this on Enter. Do not wait for the menu here.
    @Override
    public void actionPerformed(ActionEvent event) {
        String line = input.getText();
        input.setText("");
        synchronized (answers) {
            answers.add(line);
            answers.notifyAll();
        }
    }

    // Only the menu thread waits. Keep the window free to handle clicks and typing.
    @Override
    public String readLine() throws EOFException {
        if (SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Run the menu on its own thread.");
        }
        String line;
        synchronized (answers) {
            while (answers.isEmpty()) {
                try {
                    answers.wait();
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                    throw new EOFException();
                }
            }
            line = answers.remove();
        }
        write(line + "\n");
        return line;
    }

    @Override
    public void write(final String text) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                output.append(text);
                output.setCaretPosition(output.getDocument().getLength());
            }
        });
    }

    private void start() {
        input.addActionListener(this);
        final Main menu = new Main(this);
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    menu.interactive(true);
                } finally {
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            input.setEnabled(false);
                        }
                    });
                }
            }
        }, "dispatch-menu");
        worker.start();
    }

    private static void showWindow() {
        ConsoleView view = new ConsoleView(18);
        JFrame window = new JFrame("Group 1 | Dispatch Console");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setContentPane(view);
        window.setSize(1000, 680);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        view.input.requestFocusInWindow();
        view.start();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                showWindow();
            }
        });
    }
}
