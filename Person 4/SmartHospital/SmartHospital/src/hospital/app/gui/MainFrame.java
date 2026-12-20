package hospital.app.gui;

import hospital.model.*;
import hospital.ui.Theme;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Sidebar + screens + status bar. Which screens a user sees depends only on the role. */
public class MainFrame extends JFrame {
    private static final Map<Role, List<String>> SCREENS = Map.of(
        Role.ADMIN, List.of("Dashboard", "Patients", "Doctors", "Appointments", "Queue", "Inventory", "Billing", "Reports", "Users"),
        Role.RECEPTIONIST, List.of("Dashboard", "Patients", "Appointments", "Queue"),
        Role.DOCTOR, List.of("Dashboard", "Appointments", "Queue", "Consultation"),
        Role.PHARMACIST, List.of("Dashboard", "Dispense", "Inventory"),
        Role.ACCOUNTANT, List.of("Dashboard", "Billing", "Reports"));

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel title = new JLabel();
    private final JLabel status = new JLabel("Ready");
    private final Map<String, JComponent> built = new java.util.HashMap<>();
    private final HospitalListener statusUpdater = e -> SwingUtilities.invokeLater(() -> showStatus(e));

    public MainFrame(User user, Services services, EventBus events) {
        super("Smart Hospital");
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(Theme.SIDEBAR);
        sidebar.setBorder(new EmptyBorder(16, 12, 16, 12));

        for (String name : SCREENS.get(user.getRole())) {
            JComponent screen = createScreen(name, services, events);
            built.put(name, screen);
            content.add(screen, name);
            JButton b = Theme.primaryButton(name);
            b.setBackground(Theme.SIDEBAR);
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            b.addActionListener(e -> showScreen(name));
            sidebar.add(b);
            sidebar.add(Box.createVerticalStrut(4));
        }

        JButton logout = Theme.primaryButton("Log out");
        logout.setBackground(Theme.DANGER);
        logout.addActionListener(e -> { dispose(); services.onLogout.run(); });

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.CARD);
        header.setBorder(new EmptyBorder(10, 16, 10, 16));
        title.setFont(Theme.TITLE);
        header.add(title, BorderLayout.WEST);
        JPanel who = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        who.setOpaque(false);
        who.add(new JLabel(user.getFullName()));
        who.add(Theme.badge(user.getRole().name(), Theme.PRIMARY));
        who.add(logout);
        header.add(who, BorderLayout.EAST);

        status.setBorder(new EmptyBorder(4, 16, 4, 16));
        content.setBackground(Theme.BACKGROUND);

        setLayout(new BorderLayout());
        add(sidebar, BorderLayout.WEST);
        add(header, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        events.subscribe(statusUpdater);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { events.unsubscribe(statusUpdater); }
        });

        showScreen(SCREENS.get(user.getRole()).get(0));
        setSize(1180, 720);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    /** Dashboard, Reports and Users are ours; everything else is plugged in through Services. */
    private JComponent createScreen(String name, Services s, EventBus events) {
        return switch (name) {
            case "Dashboard" -> new DashboardPanel(s.reports, events);
            case "Reports" -> new ReportsPanel(s.reports);
            case "Users" -> new UsersPanel(s.auth);
            default -> s.screens.containsKey(name) ? s.screens.get(name).get() : Theme.emptyState("Coming soon");
        };
    }

    private void showScreen(String name) {
        title.setText(name);
        cards.show(content, name);
        refreshIfPossible(built.get(name));
    }

    /** Screens from other modules have a public refresh(); call it so data is fresh every time it is opened. */
    private static void refreshIfPossible(JComponent screen) {
        if (screen == null) return;
        try {
            screen.getClass().getMethod("refresh").invoke(screen);
        } catch (NoSuchMethodException ignored) {
            // this screen keeps itself up to date
        } catch (ReflectiveOperationException e) {
            System.err.println("Could not refresh " + screen.getClass().getSimpleName() + ": " + e.getCause());
        }
    }

    private void showStatus(HospitalEvent e) {
        status.setText(e.message());
        status.setForeground(e.type().equals("SAVE_FAILED") ? Theme.DANGER : Theme.TEXT);
    }
}
